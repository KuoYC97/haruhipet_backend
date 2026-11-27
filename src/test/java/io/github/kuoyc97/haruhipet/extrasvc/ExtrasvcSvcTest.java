package io.github.kuoyc97.haruhipet.extrasvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.extrasvc.quote.ExtrasvcPriceEntity;
import io.github.kuoyc97.haruhipet.idnum.IdNumSvc;
import io.github.kuoyc97.haruhipet.species.SpeciesEntity;
import io.github.kuoyc97.haruhipet.species.SpeciesRepository;
import io.github.kuoyc97.haruhipet.species.SpeciesSvc;
import io.github.kuoyc97.haruhipet.species.quote.SizeEntity;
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
 * 驗證 ExtrasvcSvc 的存檔規則（extrasvc.dbml Table Note）：違反一律 400 並指出是哪一筆；
 * 新增時自動編號、修改沿用原值；同項目各列維度一致且不重複；定價列有變才強制主表版號遞增；狀態切換的樂觀鎖。
 */
@ExtendWith(MockitoExtension.class)
class ExtrasvcSvcTest {

    @Mock private ExtrasvcRepository repository;

    @Mock private IdNumSvc idNumSvc;

    @Mock private SpeciesSvc speciesSvc;

    @Mock private SpeciesRepository speciesRepository;

    @Mock private EntityManager entityManager;

    @InjectMocks private ExtrasvcSvc svc;

    @BeforeEach
    void speciesExists() {
        lenient().when(speciesRepository.existsById("sp-d")).thenReturn(true);
        SpeciesEntity dog = new SpeciesEntity();
        SizeEntity small = new SizeEntity();
        small.pk = "size-s";
        small.name = "小";
        dog.sizes.add(small);
        lenient().when(speciesRepository.findById("sp-d")).thenReturn(Optional.of(dog));
        lenient()
                .when(repository.findBySpeciesUidAndName(anyString(), anyString()))
                .thenReturn(Optional.empty());
    }

    private ExtrasvcEntity extrasvc(String pk, String name) {
        ExtrasvcEntity e = svc.create();
        e.pk = pk;
        e.name = name;
        e.speciesUid = "sp-d";
        e.prices = new ArrayList<>();
        return e;
    }

    private ExtrasvcPriceEntity price(
            String pk, String size, String coat, String unit, String unitQty, String amount) {
        ExtrasvcPriceEntity p = new ExtrasvcPriceEntity();
        p.pk = pk;
        p.sizeUid = size;
        p.coattypeUid = coat;
        p.unit = unit;
        p.unitQty = unitQty == null ? null : new BigDecimal(unitQty);
        p.price = new BigDecimal(amount);
        return p;
    }

    private ExtrasvcPriceEntity flat(String amount) {
        return price(null, null, null, null, null, amount);
    }

    /** 模擬資料庫中已存在的一筆，與送來的 entity 是不同實例（如同 JPA 從 DB 載入）。 */
    private ExtrasvcEntity stored(String pk, String extrasvcId, ExtrasvcPriceEntity... prices) {
        ExtrasvcEntity e = extrasvc(pk, "手剪");
        e.extrasvcId = extrasvcId;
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
        ExtrasvcEntity e = svc.create();

        assertEquals(ActiveStatus.ACTIVE, e.status);
        assertTrue(e.prices.isEmpty());
    }

    @Test
    void save_new_assignsExtrasvcIdAndChecksSpecies() {
        ExtrasvcEntity e = extrasvc(null, "手剪");
        e.extrasvcId = "X99999";
        e.prices.add(price(null, "size-s", null, null, null, "500"));
        e.prices.add(price(null, "size-m", null, null, null, "600"));
        when(idNumSvc.getNumAndUpdate("E")).thenReturn(12);
        when(repository.saveAndFlush(e)).thenReturn(e);

        ExtrasvcEntity saved = svc.save(e);

        assertEquals("E00012", saved.extrasvcId);
        assertTrue(saved.prices.get(0).extrasvc == saved);
        verify(speciesSvc).requireSameSpecies("sp-d", "size-s", null, null);
        verify(speciesSvc).requireSameSpecies("sp-d", "size-m", null, null);
    }

    @Test
    void save_existing_keepsExtrasvcIdIgnoringIncoming() {
        stored("x1", "E00001");
        ExtrasvcEntity e = extrasvc("x1", "手剪");
        e.extrasvcId = "E99999";
        when(repository.saveAndFlush(e)).thenReturn(e);

        ExtrasvcEntity saved = svc.save(e);

        assertEquals("E00001", saved.extrasvcId);
        verify(idNumSvc, never()).getNumAndUpdate(anyString());
    }

    @Test
    void save_blankStringsNormalizedToNull() {
        ExtrasvcEntity e = extrasvc(null, "SPA");
        e.prices.add(price(null, "", " ", "", null, "250"));
        when(idNumSvc.getNumAndUpdate("E")).thenReturn(1);
        when(repository.saveAndFlush(e)).thenReturn(e);

        svc.save(e);

        ExtrasvcPriceEntity p = e.prices.get(0);
        assertNull(p.sizeUid);
        assertNull(p.coattypeUid);
        assertNull(p.unit);
    }

    // ---------------------------------------------------------------- 主表規則

    @Test
    void save_changeSpecies_rejected() {
        stored("x1", "E00001");
        ExtrasvcEntity e = extrasvc("x1", "手剪");
        e.speciesUid = "sp-c";
        when(speciesRepository.existsById("sp-c")).thenReturn(true);

        assertBadRequest(() -> svc.save(e), "適用種類建立後不可修改");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_duplicateNameInSameSpecies_rejected() {
        ExtrasvcEntity other = extrasvc("x2", "手剪");
        other.extrasvcId = "E00002";
        when(repository.findBySpeciesUidAndName("sp-d", "手剪")).thenReturn(Optional.of(other));

        assertBadRequest(() -> svc.save(extrasvc(null, "手剪")), "E00002");
    }

    // ---------------------------------------------------------------- 定價列規則

    @Test
    void save_sizeAndHourlyUnit_allowed() {
        ExtrasvcEntity e = extrasvc(null, "逾時費");
        e.prices.add(price(null, "size-s", null, "HOUR", "1", "50"));
        e.prices.add(price(null, "size-m", null, "HOUR", "1", "100"));
        when(idNumSvc.getNumAndUpdate("E")).thenReturn(1);
        when(repository.saveAndFlush(e)).thenReturn(e);

        svc.save(e);

        verify(repository).saveAndFlush(e);
    }

    @Test
    void save_mixedSizeShape_rejected() {
        ExtrasvcEntity e = extrasvc(null, "手剪");
        e.prices.add(price(null, "size-s", null, null, null, "500"));
        e.prices.add(flat("600"));

        assertBadRequest(() -> svc.save(e), "「體型」須全部填寫或全部留空");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_mixedCoatShape_rejected() {
        ExtrasvcEntity e = extrasvc(null, "皮毛調理");
        e.prices.add(price(null, null, "coat-single", null, null, "100"));
        e.prices.add(flat("150"));

        assertBadRequest(() -> svc.save(e), "「毛質」須全部填寫或全部留空");
    }

    @Test
    void save_mixedUnitShape_rejected() {
        ExtrasvcEntity e = extrasvc(null, "逾時費");
        e.prices.add(price(null, "size-s", null, "HOUR", "1", "50"));
        e.prices.add(price(null, "size-m", null, null, null, "100"));

        assertBadRequest(() -> svc.save(e), "「計價單位」須全部填寫或全部留空");
    }

    @Test
    void save_duplicateDimension_rejected() {
        ExtrasvcEntity e = extrasvc(null, "手剪");
        e.prices.add(price(null, "size-s", null, null, null, "500"));
        e.prices.add(price(null, "size-s", null, null, null, "550"));

        assertBadRequest(() -> svc.save(e), "定價列「體型 小」與其他定價列重複");
    }

    @Test
    void save_twoFlatRows_rejected() {
        ExtrasvcEntity e = extrasvc(null, "刷牙");
        e.prices.add(flat("50"));
        e.prices.add(flat("60"));

        assertBadRequest(() -> svc.save(e), "定價列「不分體型毛質」與其他定價列重複");
    }

    @Test
    void save_unitWithoutQty_rejected() {
        ExtrasvcEntity e = extrasvc(null, "拆結");
        e.prices.add(price(null, null, null, "MINUTE", null, "100"));

        assertBadRequest(() -> svc.save(e), "定價列「不分體型毛質」的計價單位與單位量須同時填寫或同時留空");
    }

    @Test
    void save_sizeOfOtherSpecies_rejected() {
        ExtrasvcEntity e = extrasvc(null, "手剪");
        e.prices.add(price(null, "size-cat", null, null, null, "500"));
        doThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "所選體型不屬於所選物種"))
                .when(speciesSvc)
                .requireSameSpecies("sp-d", "size-cat", null, null);

        assertBadRequest(() -> svc.save(e), "體型");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_priceRowOfOtherExtrasvc_rejected() {
        stored("x1", "E00001", flat("50"));
        ExtrasvcEntity e = extrasvc("x1", "手剪");
        e.prices.add(price("p-other", null, null, null, null, "50"));

        assertBadRequest(() -> svc.save(e), "定價資料不屬於此服務");
    }

    // ---------------------------------------------------------------- 版號

    @Test
    void save_priceChanged_forcesVersionIncrement() {
        ExtrasvcPriceEntity old = flat("50");
        old.pk = "p1";
        stored("x1", "E00001", old);
        ExtrasvcEntity e = extrasvc("x1", "手剪");
        e.prices.add(price("p1", null, null, null, null, "60"));
        when(repository.saveAndFlush(e)).thenReturn(e);

        svc.save(e);

        verify(entityManager).lock(e, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
    }

    @Test
    void save_priceUnchanged_noForcedIncrement() {
        ExtrasvcPriceEntity old = price("p1", null, null, "MINUTE", "10", "100");
        stored("x1", "E00001", old);
        ExtrasvcEntity e = extrasvc("x1", "手剪");
        e.prices.add(price("p1", null, null, "MINUTE", "10.0", "100.00"));
        when(repository.saveAndFlush(e)).thenReturn(e);

        svc.save(e);

        verify(entityManager, never()).lock(any(), eq(LockModeType.OPTIMISTIC_FORCE_INCREMENT));
    }

    // ---------------------------------------------------------------- 狀態切換

    @Test
    void changeStatus_staleVersion_conflict() {
        ExtrasvcEntity e = stored("x1", "E00001");
        e.setVer(2);

        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () ->
                        svc.changeStatus(
                                new StatusRequest<ActiveStatus>("x1", ActiveStatus.INACTIVE, 1)));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void changeStatus_updatesOnlyStatus() {
        ExtrasvcEntity e = stored("x1", "E00001");
        e.setVer(1);
        when(repository.saveAndFlush(e)).thenReturn(e);

        ExtrasvcEntity saved =
                svc.changeStatus(new StatusRequest<ActiveStatus>("x1", ActiveStatus.INACTIVE, 1));

        assertEquals(ActiveStatus.INACTIVE, saved.status);
        assertEquals("E00001", saved.extrasvcId);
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
        assertEquals("找不到此筆加價服務資料", ex.getReason());
    }
}
