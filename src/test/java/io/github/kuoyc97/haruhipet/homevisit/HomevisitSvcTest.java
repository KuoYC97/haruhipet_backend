package io.github.kuoyc97.haruhipet.homevisit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.server.ResponseStatusException;

/**
 * 驗證 HomevisitSvc 的存檔規則（homevisit.dbml Table Note）：違反一律 400； 啟用列之間距離區間（含端點）不可重疊並指出與哪一列重疊；/status
 * 改為啟用時同樣檢查；狀態切換的樂觀鎖。
 */
@ExtendWith(MockitoExtension.class)
class HomevisitSvcTest {

    @Mock private HomevisitRepository repository;

    @InjectMocks private HomevisitSvc svc;

    /** 資料庫中的啟用列，由各測試加入。 */
    private final List<HomevisitEntity> activeRows = new ArrayList<>();

    @BeforeEach
    void activeRowsFromDb() {
        lenient().when(repository.findByStatus(ActiveStatus.ACTIVE)).thenReturn(activeRows);
        lenient().when(repository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private HomevisitEntity homevisit(String pk, String kmMin, String kmMax, String fee) {
        HomevisitEntity e = svc.create();
        e.pk = pk;
        e.kmMin = new BigDecimal(kmMin);
        e.kmMax = new BigDecimal(kmMax);
        e.fee = new BigDecimal(fee);
        return e;
    }

    /** 模擬資料庫中已存在的一筆，與送來的 entity 是不同實例（如同 JPA 從 DB 載入）。 */
    private HomevisitEntity stored(String pk, String kmMin, String kmMax, ActiveStatus status) {
        HomevisitEntity e = homevisit(pk, kmMin, kmMax, "40");
        e.status = status;
        e.setVer(1);
        lenient().when(repository.findById(pk)).thenReturn(Optional.of(e));
        if (status == ActiveStatus.ACTIVE) {
            activeRows.add(e);
        }
        return e;
    }

    private void assertBadRequest(Runnable action, String messagePart) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(
                ex.getReason().contains(messagePart),
                "訊息應包含「" + messagePart + "」，實際：" + ex.getReason());
        verify(repository, never()).saveAndFlush(any());
    }

    // ---------------------------------------------------------------- 預設值

    @Test
    void create_defaults() {
        HomevisitEntity e = svc.create();

        assertEquals(ActiveStatus.ACTIVE, e.status);
        assertNull(e.getVer());
        assertNull(e.pk);
        assertNull(e.kmMin);
        assertNull(e.kmMax);
        assertNull(e.fee);
    }

    // ---------------------------------------------------------------- 欄位規則

    @Test
    void save_kmMinGreaterThanMax_rejected() {
        assertBadRequest(() -> svc.save(homevisit(null, "2.0", "1.0", "40")), "距離下限不可大於上限");
    }

    @Test
    void save_unknownPk_notFound() {
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () -> svc.save(homevisit("nope", "0", "1.0", "40")));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("找不到此筆到府費率資料", ex.getReason());
    }

    // ---------------------------------------------------------------- 啟用列區間重疊

    @Test
    void save_overlapWithActiveRow_rejectedNamingThatRow() {
        stored("h2", "1.1", "2.0", ActiveStatus.ACTIVE);

        assertBadRequest(() -> svc.save(homevisit(null, "1.5", "3.0", "120")), "1.1～2.0 km");
    }

    @Test
    void save_sharedEndpoint_rejected() {
        stored("h2", "1.1", "2.0", ActiveStatus.ACTIVE);

        assertBadRequest(() -> svc.save(homevisit(null, "2.0", "3.0", "120")), "重疊");
    }

    @Test
    void save_containingActiveRow_rejected() {
        stored("h2", "1.1", "2.0", ActiveStatus.ACTIVE);

        assertBadRequest(() -> svc.save(homevisit(null, "0", "5.0", "120")), "1.1～2.0 km");
    }

    @Test
    void save_adjacentWithGap_allowed() {
        stored("h1", "0", "1.0", ActiveStatus.ACTIVE);
        stored("h2", "1.1", "2.0", ActiveStatus.ACTIVE);
        HomevisitEntity e = homevisit(null, "2.1", "3.0", "120");

        svc.save(e);

        verify(repository).saveAndFlush(e);
    }

    @Test
    void save_editOwnRange_notComparedWithItself() {
        stored("h2", "1.1", "2.0", ActiveStatus.ACTIVE);
        HomevisitEntity e = homevisit("h2", "1.1", "2.5", "100");

        svc.save(e);

        verify(repository).saveAndFlush(e);
    }

    @Test
    void save_inactiveRow_overlapAllowed() {
        stored("h2", "1.1", "2.0", ActiveStatus.ACTIVE);
        HomevisitEntity e = homevisit(null, "1.5", "3.0", "120");
        e.status = ActiveStatus.INACTIVE;

        svc.save(e);

        verify(repository).saveAndFlush(e);
    }

    @Test
    void save_overlapWithInactiveRowOnly_allowed() {
        stored("h2", "1.1", "2.0", ActiveStatus.INACTIVE);
        HomevisitEntity e = homevisit(null, "1.5", "3.0", "120");

        svc.save(e);

        verify(repository).saveAndFlush(e);
    }

    // ---------------------------------------------------------------- 狀態切換

    @Test
    void changeStatus_toActiveOverlapping_rejected() {
        stored("h1", "0", "1.0", ActiveStatus.ACTIVE);
        stored("h9", "0.5", "1.5", ActiveStatus.INACTIVE);

        assertBadRequest(
                () ->
                        svc.changeStatus(
                                new StatusRequest<ActiveStatus>("h9", ActiveStatus.ACTIVE, 1)),
                "0～1.0 km");
    }

    @Test
    void changeStatus_toActiveWithoutOverlap_saved() {
        stored("h1", "0", "1.0", ActiveStatus.ACTIVE);
        stored("h9", "1.1", "2.0", ActiveStatus.INACTIVE);

        HomevisitEntity saved =
                svc.changeStatus(new StatusRequest<ActiveStatus>("h9", ActiveStatus.ACTIVE, 1));

        assertEquals(ActiveStatus.ACTIVE, saved.status);
        assertEquals(new BigDecimal("2.0"), saved.kmMax);
    }

    @Test
    void changeStatus_toInactive_skipsOverlapCheck() {
        stored("h1", "0", "1.0", ActiveStatus.ACTIVE);

        HomevisitEntity saved =
                svc.changeStatus(new StatusRequest<ActiveStatus>("h1", ActiveStatus.INACTIVE, 1));

        assertEquals(ActiveStatus.INACTIVE, saved.status);
        verify(repository, never()).findByStatus(any());
    }

    @Test
    void changeStatus_staleVersion_conflict() {
        stored("h1", "0", "1.0", ActiveStatus.ACTIVE);

        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () ->
                        svc.changeStatus(
                                new StatusRequest<ActiveStatus>("h1", ActiveStatus.INACTIVE, 0)));
        verify(repository, never()).saveAndFlush(any());
    }
}
