package io.github.kuoyc97.haruhipet.style;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.species.SpeciesRepository;
import io.github.kuoyc97.haruhipet.style.quote.StyleItemEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.server.ResponseStatusException;

/**
 * 驗證 StyleSvc 的存檔規則（style.dbml Table Note）：違反一律 400 並指出是哪一筆； 被訂單使用的選項不可刪；選項有變才強制主表版號遞增；狀態切換的樂觀鎖。
 */
@ExtendWith(MockitoExtension.class)
class StyleSvcTest {

    private static final String REF_SQL =
            "select count(*) from svcorder_style where styleitemuid = ?";

    @Mock private StyleRepository repository;

    @Mock private SpeciesRepository speciesRepository;

    @Mock private EntityManager entityManager;

    @Mock private JdbcTemplate jdbc;

    @InjectMocks private StyleSvc svc;

    @BeforeEach
    void speciesExists() {
        lenient().when(speciesRepository.existsById("sp-d")).thenReturn(true);
        lenient()
                .when(repository.findBySpeciesUidAndName(anyString(), anyString()))
                .thenReturn(Optional.empty());
    }

    private StyleEntity style(String pk, String name) {
        StyleEntity e = svc.create();
        e.pk = pk;
        e.name = name;
        e.speciesUid = "sp-d";
        e.items = new ArrayList<>();
        return e;
    }

    private StyleItemEntity item(String pk, String name, int seq) {
        StyleItemEntity i = new StyleItemEntity();
        i.pk = pk;
        i.name = name;
        i.seq = seq;
        i.status = ActiveStatus.ACTIVE;
        return i;
    }

    /** 模擬資料庫中已存在的一筆，與送來的 entity 是不同實例（如同 JPA 從 DB 載入）。 */
    private StyleEntity stored(String pk, StyleItemEntity... items) {
        StyleEntity e = style(pk, "頭部");
        e.items = new ArrayList<>(List.of(items));
        when(repository.findById(pk)).thenReturn(Optional.of(e));
        return e;
    }

    private void assertBadRequest(Runnable action, String messagePart) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(
                ex.getReason().contains(messagePart),
                "訊息應包含「" + messagePart + "」，實際：" + ex.getReason());
    }

    // ---------------------------------------------------------------- 預設值

    @Test
    void create_defaults() {
        StyleEntity e = svc.create();

        assertEquals("N", e.isMulti);
        assertEquals(0, e.seq);
        assertEquals(ActiveStatus.ACTIVE, e.status);
        assertTrue(e.items.isEmpty());
    }

    @Test
    void save_new_linksItemsToParent() {
        StyleEntity e = style(null, "頭部");
        e.items.add(item(null, "小圓頭", 1));
        when(repository.saveAndFlush(e)).thenReturn(e);

        StyleEntity saved = svc.save(e);

        assertTrue(saved.items.get(0).style == saved);
    }

    // ---------------------------------------------------------------- 主表規則

    @Test
    void save_changeSpecies_rejected() {
        stored("s1");
        StyleEntity e = style("s1", "頭部");
        e.speciesUid = "sp-c";
        when(speciesRepository.existsById("sp-c")).thenReturn(true);

        assertBadRequest(() -> svc.save(e), "適用種類建立後不可修改");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_duplicateNameInSameSpecies_rejected() {
        StyleEntity other = style("s2", "頭部");
        when(repository.findBySpeciesUidAndName("sp-d", "頭部")).thenReturn(Optional.of(other));

        assertBadRequest(() -> svc.save(style(null, "頭部")), "同種類已有同名部位「頭部」");
    }

    @Test
    void save_unknownSpecies_rejected() {
        StyleEntity e = style(null, "頭部");
        e.speciesUid = "nope";

        assertBadRequest(() -> svc.save(e), "找不到所選種類");
    }

    // ---------------------------------------------------------------- 選項規則

    @Test
    void save_duplicateItemName_rejected() {
        StyleEntity e = style(null, "頭部");
        e.items.add(item(null, "小圓頭", 1));
        e.items.add(item(null, "小圓頭", 2));

        assertBadRequest(() -> svc.save(e), "同部位已有同名選項「小圓頭」");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_itemFromOtherStyle_rejected() {
        stored("s1");
        StyleEntity e = style("s1", "頭部");
        e.items.add(item("x9", "小圓頭", 1));

        assertBadRequest(() -> svc.save(e), "選項資料不屬於此部位");
    }

    @Test
    void save_deleteReferencedItem_rejected() {
        stored("s1", item("i1", "小圓頭", 1), item("i2", "大圓頭", 2));
        StyleEntity e = style("s1", "頭部");
        e.items.add(item("i1", "小圓頭", 1));
        when(jdbc.queryForObject(REF_SQL, Integer.class, "i2")).thenReturn(1);

        assertBadRequest(() -> svc.save(e), "選項「大圓頭」已被訂單使用，無法刪除，請改設停用");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_deleteUnreferencedItem_allowedAndBumpsVersion() {
        stored("s1", item("i1", "小圓頭", 1), item("i2", "大圓頭", 2));
        StyleEntity e = style("s1", "頭部");
        e.items.add(item("i1", "小圓頭", 1));
        when(jdbc.queryForObject(REF_SQL, Integer.class, "i2")).thenReturn(0);
        when(repository.saveAndFlush(e)).thenReturn(e);

        svc.save(e);

        verify(entityManager).lock(e, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
    }

    @Test
    void save_renameReferencedItem_allowed() {
        stored("s1", item("i1", "小圓頭", 1));
        StyleEntity e = style("s1", "頭部");
        e.items.add(item("i1", "圓頭（小）", 1));
        when(repository.saveAndFlush(e)).thenReturn(e);

        svc.save(e);

        verify(jdbc, never()).queryForObject(eq(REF_SQL), eq(Integer.class), anyString());
        verify(entityManager).lock(e, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
    }

    @Test
    void save_itemsUnchanged_doesNotBumpVersion() {
        stored("s1", item("i1", "小圓頭", 1));
        StyleEntity e = style("s1", "頭部");
        e.items.add(item("i1", "小圓頭", 1));
        when(repository.saveAndFlush(e)).thenReturn(e);

        svc.save(e);

        verify(entityManager, never()).lock(any(), any());
    }

    // ---------------------------------------------------------------- 狀態切換

    @Test
    void changeStatus_staleVersion_conflict() {
        StyleEntity e = stored("s1");
        e.setVer(3);

        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () ->
                        svc.changeStatus(
                                new StatusRequest<ActiveStatus>("s1", ActiveStatus.INACTIVE, 2)));
    }

    @Test
    void changeStatus_updatesStatusOnly() {
        StyleEntity e = stored("s1", item("i1", "小圓頭", 1));
        e.setVer(3);
        when(repository.saveAndFlush(e)).thenReturn(e);

        StyleEntity saved =
                svc.changeStatus(new StatusRequest<ActiveStatus>("s1", ActiveStatus.INACTIVE, 3));

        assertEquals(ActiveStatus.INACTIVE, saved.status);
        assertEquals(1, saved.items.size());
    }

    @Test
    void changeStatus_unknownPk_notFound() {
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () ->
                                svc.changeStatus(
                                        new StatusRequest<ActiveStatus>(
                                                "nope", ActiveStatus.INACTIVE, 1)));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("找不到此筆造型部位資料", ex.getReason());
    }
}
