package io.github.kuoyc97.haruhipet.species;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.species.quote.CoatEntity;
import io.github.kuoyc97.haruhipet.species.quote.SizeEntity;
import io.github.kuoyc97.haruhipet.species.quote.VarietyEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Optional;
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
 * 驗證 SpeciesSvc 的存檔規則（species.dbml Table Note）：違反一律 400 並指出是哪一筆； 子表有真的變才強制主表版號遞增；狀態切換的樂觀鎖；跨種類一致性檢查。
 */
@ExtendWith(MockitoExtension.class)
class SpeciesSvcTest {

    @Mock private SpeciesRepository repository;

    @Mock private EntityManager entityManager;

    @Mock private JdbcTemplate jdbc;

    @InjectMocks private SpeciesSvc svc;

    private SpeciesEntity species(String pk, String speciesId) {
        SpeciesEntity e = new SpeciesEntity();
        e.pk = pk;
        e.speciesId = speciesId;
        e.name = "狗";
        e.status = ActiveStatus.ACTIVE;
        e.sizes = new ArrayList<>();
        e.varieties = new ArrayList<>();
        e.coats = new ArrayList<>();
        return e;
    }

    private SizeEntity size(String pk, String name, String weightMin) {
        SizeEntity s = new SizeEntity();
        s.pk = pk;
        s.name = name;
        s.weightMin = new BigDecimal(weightMin);
        s.status = ActiveStatus.ACTIVE;
        return s;
    }

    private CoatEntity coat(String pk, String name) {
        CoatEntity c = new CoatEntity();
        c.pk = pk;
        c.name = name;
        c.status = ActiveStatus.ACTIVE;
        return c;
    }

    private VarietyEntity variety(String pk, String name, String fee, String coatPk) {
        VarietyEntity v = new VarietyEntity();
        v.pk = pk;
        v.name = name;
        v.fee = fee == null ? null : new BigDecimal(fee);
        v.coattypeUid = coatPk;
        v.status = ActiveStatus.ACTIVE;
        return v;
    }

    private void assertBadRequest(Runnable action, String messagePart) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(
                ex.getReason().contains(messagePart),
                "訊息應含「" + messagePart + "」，實際：" + ex.getReason());
    }

    private void stubReferenceCount(int count) {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), any(Object[].class)))
                .thenReturn(count);
    }

    // ---------------------------------------------------------------- create / status

    @Test
    void create_defaultsToActiveWithNullVerAndEmptyChildren() {
        SpeciesEntity e = svc.create();

        assertEquals(ActiveStatus.ACTIVE, e.status);
        assertEquals(null, e.getVer());
        assertTrue(e.sizes.isEmpty() && e.varieties.isEmpty() && e.coats.isEmpty());
    }

    @Test
    void changeStatus_verMismatch_throwsOptimisticLock() {
        SpeciesEntity existing = species("sp", "D");
        existing.setVer(3);
        when(repository.findById("sp")).thenReturn(Optional.of(existing));

        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () ->
                        svc.changeStatus(
                                new StatusRequest<ActiveStatus>("sp", ActiveStatus.INACTIVE, 2)));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void changeStatus_verMatch_updatesOnlyStatus() {
        SpeciesEntity existing = species("sp", "D");
        existing.setVer(3);
        when(repository.findById("sp")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(existing)).thenReturn(existing);

        SpeciesEntity result =
                svc.changeStatus(new StatusRequest<ActiveStatus>("sp", ActiveStatus.INACTIVE, 3));

        assertEquals(ActiveStatus.INACTIVE, result.status);
    }

    // ---------------------------------------------------------------- 主表驗證

    @Test
    void save_duplicateSpeciesIdOfAnotherSpecies_rejected() {
        SpeciesEntity incoming = species(null, "D");
        when(repository.findBySpeciesId("D")).thenReturn(Optional.of(species("other", "D")));

        assertBadRequest(() -> svc.save(incoming), "重複");
    }

    @Test
    void get_unknownPk_notFound() {
        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.get("nope"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("找不到此筆種類資料", ex.getReason());
    }

    @Test
    void save_speciesIdChanged_allowed() {
        SpeciesEntity existing = species("sp", "D");
        SpeciesEntity incoming = species("sp", "DOG");
        when(repository.findById("sp")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(incoming)).thenReturn(incoming);

        svc.save(incoming);

        verify(repository).saveAndFlush(incoming);
    }

    // ---------------------------------------------------------------- 子表驗證

    @Test
    void save_duplicateSizeName_rejectedWithName() {
        SpeciesEntity incoming = species(null, "D");
        incoming.sizes.add(size(null, "小型", "0"));
        incoming.sizes.add(size(null, "小型", "5"));

        assertBadRequest(() -> svc.save(incoming), "體型名稱「小型」重複");
    }

    @Test
    void save_duplicateSizeWeightMin_rejectedEvenWithDifferentScale() {
        SpeciesEntity incoming = species(null, "D");
        incoming.sizes.add(size(null, "小型", "5.0"));
        incoming.sizes.add(size(null, "中型", "5.00"));

        assertBadRequest(() -> svc.save(incoming), "中型");
    }

    @Test
    void save_duplicateCoatOrVarietyName_rejected() {
        SpeciesEntity coats = species(null, "D");
        coats.coats.add(coat(null, "短毛"));
        coats.coats.add(coat(null, "短毛"));
        assertBadRequest(() -> svc.save(coats), "毛質名稱「短毛」重複");

        SpeciesEntity varieties = species(null, "D");
        varieties.varieties.add(variety(null, "貴賓", null, null));
        varieties.varieties.add(variety(null, "貴賓", null, null));
        assertBadRequest(() -> svc.save(varieties), "品種名稱「貴賓」重複");
    }

    @Test
    void save_varietyCoatNotInSameSpecies_rejected() {
        SpeciesEntity existing = species("sp", "D");
        existing.coats.add(coat("c1", "短毛"));
        SpeciesEntity incoming = species("sp", "D");
        incoming.coats.add(coat("c1", "短毛"));
        incoming.varieties.add(variety(null, "秋田", null, "foreign-coat"));
        when(repository.findById("sp")).thenReturn(Optional.of(existing));

        assertBadRequest(() -> svc.save(incoming), "秋田");
    }

    @Test
    void save_childPkFromAnotherSpecies_rejected() {
        SpeciesEntity existing = species("sp", "D");
        existing.coats.add(coat("c1", "短毛"));
        SpeciesEntity incoming = species("sp", "D");
        incoming.coats.add(coat("someone-elses", "長毛"));
        when(repository.findById("sp")).thenReturn(Optional.of(existing));

        assertBadRequest(() -> svc.save(incoming), "不屬於此種類");
    }

    // ---------------------------------------------------------------- 刪除被引用的子表列

    @Test
    void save_removingReferencedCoat_rejectedWithName() {
        SpeciesEntity existing = species("sp", "D");
        existing.coats.add(coat("c1", "短毛"));
        SpeciesEntity incoming = species("sp", "D");
        when(repository.findById("sp")).thenReturn(Optional.of(existing));
        stubReferenceCount(1);

        assertBadRequest(() -> svc.save(incoming), "毛質「短毛」已被使用");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_removingCoatSuggestedByVariety_rejectedNamingVariety() {
        SpeciesEntity existing = species("sp", "D");
        existing.coats.add(coat("c1", "短毛"));
        existing.varieties.add(variety("v1", "柴犬", null, "c1"));
        SpeciesEntity incoming = species("sp", "D");
        incoming.varieties.add(variety("v1", "柴犬", null, "c1"));
        when(repository.findById("sp")).thenReturn(Optional.of(existing));

        assertBadRequest(() -> svc.save(incoming), "毛質「短毛」是品種「柴犬」的建議毛質，無法刪除");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_removingCoatAfterClearingSuggestionInSameSave_allowed() {
        SpeciesEntity existing = species("sp", "D");
        existing.coats.add(coat("c1", "短毛"));
        existing.varieties.add(variety("v1", "柴犬", null, "c1"));
        SpeciesEntity incoming = species("sp", "D");
        incoming.varieties.add(variety("v1", "柴犬", null, null));
        when(repository.findById("sp")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(incoming)).thenReturn(incoming);
        stubReferenceCount(0);

        svc.save(incoming);

        verify(repository).saveAndFlush(incoming);
    }

    @Test
    void save_removingUnreferencedSize_allowed() {
        SpeciesEntity existing = species("sp", "D");
        existing.sizes.add(size("s1", "小型", "0"));
        SpeciesEntity incoming = species("sp", "D");
        when(repository.findById("sp")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(incoming)).thenReturn(incoming);
        stubReferenceCount(0);

        svc.save(incoming);

        verify(repository).saveAndFlush(incoming);
    }

    // ---------------------------------------------------------------- 版號遞增

    @Test
    void save_newEntity_skipsForceVersionIncrement() {
        SpeciesEntity incoming = species(null, "D");
        when(repository.saveAndFlush(incoming)).thenReturn(incoming);

        svc.save(incoming);

        verify(entityManager, never()).lock(any(), any());
    }

    @Test
    void save_childrenUnchanged_skipsForceVersionIncrement() {
        SpeciesEntity existing = species("sp", "D");
        existing.sizes.add(size("s1", "小型", "0"));
        SpeciesEntity incoming = species("sp", "D");
        incoming.sizes.add(size("s1", "小型", "0"));
        when(repository.findById("sp")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(incoming)).thenReturn(incoming);

        svc.save(incoming);

        verify(entityManager, never()).lock(any(), any());
    }

    @Test
    void save_childChanged_forcesVersionIncrement() {
        SpeciesEntity existing = species("sp", "D");
        existing.sizes.add(size("s1", "小型", "0"));
        SpeciesEntity incoming = species("sp", "D");
        incoming.sizes.add(size("s1", "迷你型", "0"));
        when(repository.findById("sp")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(incoming)).thenReturn(incoming);

        svc.save(incoming);

        verify(entityManager).lock(incoming, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        verify(entityManager).flush();
    }

    // ---------------------------------------------------------------- 跨種類一致性

    @Test
    void requireSameSpecies_allNull_skipsQueries() {
        svc.requireSameSpecies("D", null, null, null);

        verify(jdbc, never()).queryForObject(anyString(), eq(Integer.class), any(Object[].class));
    }

    @Test
    void requireSameSpecies_optionOfOtherSpecies_rejected() {
        stubReferenceCount(0);

        assertBadRequest(() -> svc.requireSameSpecies("D", "size-of-cat", null, null), "體型");
    }

    @Test
    void requireSameSpecies_optionOfSameSpecies_passes() {
        stubReferenceCount(1);

        svc.requireSameSpecies("D", "s1", "v1", "c1");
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
        assertEquals("找不到此筆種類資料", ex.getReason());
    }
}
