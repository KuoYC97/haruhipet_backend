package io.github.kuoyc97.haruhipet.basicsvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.basicsvc.quote.BasicsvcPriceEntity;
import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.idnum.IdNumSvc;
import io.github.kuoyc97.haruhipet.species.SpeciesRepository;
import io.github.kuoyc97.haruhipet.species.SpeciesSvc;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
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
 * 驗證 BasicsvcSvc 的存檔規則（basicsvc.dbml Table Note）：違反一律 400 並指出是哪一筆；
 * 新增時自動編號、修改沿用原值；定價列有變才強制主表版號遞增；狀態切換的樂觀鎖。
 */
@ExtendWith(MockitoExtension.class)
class BasicsvcSvcTest {

    @Mock private BasicsvcRepository repository;

    @Mock private IdNumSvc idNumSvc;

    @Mock private SpeciesSvc speciesSvc;

    @Mock private SpeciesRepository speciesRepository;

    @Mock private EntityManager entityManager;

    @InjectMocks private BasicsvcSvc svc;

    @BeforeEach
    void speciesExists() {
        lenient().when(speciesRepository.existsById("sp-d")).thenReturn(true);
        lenient()
                .when(repository.findBySpeciesUidAndName(anyString(), anyString()))
                .thenReturn(Optional.empty());
    }

    private BasicsvcEntity basicsvc(String pk, String name) {
        BasicsvcEntity e = svc.create();
        e.pk = pk;
        e.name = name;
        e.speciesUid = "sp-d";
        e.prices = new ArrayList<>();
        return e;
    }

    private BasicsvcPriceEntity price(
            String pk, String coat, String min, String max, String amount) {
        BasicsvcPriceEntity p = new BasicsvcPriceEntity();
        p.pk = pk;
        p.coattypeUid = coat;
        p.weightMin = new BigDecimal(min);
        p.weightMax = new BigDecimal(max);
        p.price = new BigDecimal(amount);
        return p;
    }

    /** 模擬資料庫中已存在的一筆，與送來的 entity 是不同實例（如同 JPA 從 DB 載入）。 */
    private BasicsvcEntity stored(String pk, String basicsvcId, BasicsvcPriceEntity... prices) {
        BasicsvcEntity e = basicsvc(pk, "洗澡");
        e.basicsvcId = basicsvcId;
        e.prices = new ArrayList<>(List.of(prices));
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

    // ---------------------------------------------------------------- 預設值與編號

    @Test
    void create_defaults() {
        BasicsvcEntity e = svc.create();

        assertEquals(ActiveStatus.ACTIVE, e.status);
        assertTrue(e.prices.isEmpty());
    }

    @Test
    void save_new_assignsBasicsvcIdAndChecksCoatSpecies() {
        BasicsvcEntity e = basicsvc(null, "洗澡");
        e.basicsvcId = "X99999";
        e.prices.add(price(null, "coat-short", "0", "3.0", "450"));
        when(idNumSvc.getNumAndUpdate("B")).thenReturn(3);
        when(repository.saveAndFlush(e)).thenReturn(e);

        BasicsvcEntity saved = svc.save(e);

        assertEquals("B00003", saved.basicsvcId);
        assertTrue(saved.prices.get(0).basicsvc == saved);
        verify(speciesSvc).requireSameSpecies("sp-d", null, null, "coat-short");
    }

    @Test
    void save_existing_keepsBasicsvcIdIgnoringIncoming() {
        stored("b1", "B00001");
        BasicsvcEntity e = basicsvc("b1", "洗澡");
        e.basicsvcId = "B99999";
        when(repository.saveAndFlush(e)).thenReturn(e);

        BasicsvcEntity saved = svc.save(e);

        assertEquals("B00001", saved.basicsvcId);
        verify(idNumSvc, never()).getNumAndUpdate(anyString());
    }

    // ---------------------------------------------------------------- 主表規則

    @Test
    void save_changeSpecies_rejected() {
        stored("b1", "B00001");
        BasicsvcEntity e = basicsvc("b1", "洗澡");
        e.speciesUid = "sp-c";
        when(speciesRepository.existsById("sp-c")).thenReturn(true);

        assertBadRequest(() -> svc.save(e), "適用種類建立後不可修改");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_duplicateNameInSameSpecies_rejected() {
        BasicsvcEntity other = basicsvc("b2", "洗澡");
        other.basicsvcId = "B00002";
        when(repository.findBySpeciesUidAndName("sp-d", "洗澡")).thenReturn(Optional.of(other));

        assertBadRequest(() -> svc.save(basicsvc(null, "洗澡")), "B00002");
    }

    @Test
    void save_unknownSpecies_rejected() {
        BasicsvcEntity e = basicsvc(null, "洗澡");
        e.speciesUid = "nope";

        assertBadRequest(() -> svc.save(e), "找不到所選種類");
    }

    // ---------------------------------------------------------------- 定價列規則

    @Test
    void save_overlappingWeightInSameCoat_rejected() {
        BasicsvcEntity e = basicsvc(null, "洗澡");
        e.prices.add(price(null, "coat-short", "0", "3.0", "450"));
        e.prices.add(price(null, "coat-short", "3.0", "5.0", "500"));

        assertBadRequest(() -> svc.save(e), "體重區間重疊");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_adjacentWeightAndOtherCoat_allowed() {
        BasicsvcEntity e = basicsvc(null, "洗澡");
        e.prices.add(price(null, "coat-short", "3.1", "5.0", "500"));
        e.prices.add(price(null, "coat-short", "0", "3.0", "450"));
        e.prices.add(price(null, "coat-long", "0", "5.0", "550"));
        when(idNumSvc.getNumAndUpdate("B")).thenReturn(1);
        when(repository.saveAndFlush(e)).thenReturn(e);

        svc.save(e);

        verify(repository).saveAndFlush(e);
    }

    @Test
    void save_weightMinGreaterThanMax_rejected() {
        BasicsvcEntity e = basicsvc(null, "洗澡");
        e.prices.add(price(null, "coat-short", "5.0", "3.0", "450"));

        assertBadRequest(() -> svc.save(e), "定價列「5.0～3.0 kg」的體重下限不可大於上限");
    }

    @Test
    void save_coatOfOtherSpecies_rejected() {
        BasicsvcEntity e = basicsvc(null, "洗澡");
        e.prices.add(price(null, "coat-cat", "0", "3.0", "450"));
        doThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "所選毛質不屬於所選物種"))
                .when(speciesSvc)
                .requireSameSpecies("sp-d", null, null, "coat-cat");

        assertBadRequest(() -> svc.save(e), "毛質");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_priceRowOfOtherBasicsvc_rejected() {
        stored("b1", "B00001", price("p1", "coat-short", "0", "3.0", "450"));
        BasicsvcEntity e = basicsvc("b1", "洗澡");
        e.prices.add(price("p-other", "coat-short", "0", "3.0", "450"));

        assertBadRequest(() -> svc.save(e), "定價資料不屬於此服務");
    }

    // ---------------------------------------------------------------- 版號

    @Test
    void save_priceChanged_forcesVersionIncrement() {
        stored("b1", "B00001", price("p1", "coat-short", "0", "3.0", "450"));
        BasicsvcEntity e = basicsvc("b1", "洗澡");
        e.prices.add(price("p1", "coat-short", "0", "3.0", "500"));
        when(repository.saveAndFlush(e)).thenReturn(e);

        svc.save(e);

        verify(entityManager).lock(e, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
    }

    @Test
    void save_priceUnchanged_noForcedIncrement() {
        stored("b1", "B00001", price("p1", "coat-short", "0", "3.0", "450"));
        BasicsvcEntity e = basicsvc("b1", "洗澡");
        e.prices.add(price("p1", "coat-short", "0.0", "3", "450.00"));
        when(repository.saveAndFlush(e)).thenReturn(e);

        svc.save(e);

        verify(entityManager, never()).lock(any(), eq(LockModeType.OPTIMISTIC_FORCE_INCREMENT));
    }

    // ---------------------------------------------------------------- 狀態切換

    @Test
    void changeStatus_staleVersion_conflict() {
        BasicsvcEntity e = stored("b1", "B00001");
        e.setVer(2);

        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () ->
                        svc.changeStatus(
                                new StatusRequest<ActiveStatus>("b1", ActiveStatus.INACTIVE, 1)));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void changeStatus_updatesOnlyStatus() {
        BasicsvcEntity e = stored("b1", "B00001");
        e.setVer(1);
        when(repository.saveAndFlush(e)).thenReturn(e);

        BasicsvcEntity saved =
                svc.changeStatus(new StatusRequest<ActiveStatus>("b1", ActiveStatus.INACTIVE, 1));

        assertEquals(ActiveStatus.INACTIVE, saved.status);
        assertEquals("B00001", saved.basicsvcId);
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
        assertEquals("找不到此筆基本服務資料", ex.getReason());
    }
}
