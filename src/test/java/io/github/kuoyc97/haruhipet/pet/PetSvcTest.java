package io.github.kuoyc97.haruhipet.pet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.idnum.IdNumSvc;
import io.github.kuoyc97.haruhipet.member.MemberEntity;
import io.github.kuoyc97.haruhipet.member.MemberRepository;
import io.github.kuoyc97.haruhipet.member.MemberSvc;
import io.github.kuoyc97.haruhipet.pet.quote.MemberDependEntity;
import io.github.kuoyc97.haruhipet.species.SpeciesRepository;
import io.github.kuoyc97.haruhipet.species.SpeciesSvc;
import jakarta.persistence.EntityManager;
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

/** 驗證 PetSvc 的存檔規則（pet.dbml Table Note）：違反一律 400 並說明原因； 新增時自動編號；狀態切換的樂觀鎖。 */
@ExtendWith(MockitoExtension.class)
class PetSvcTest {

    @Mock private PetRepository repository;

    @Mock private IdNumSvc idNumSvc;

    @Mock private SpeciesSvc speciesSvc;

    @Mock private SpeciesRepository speciesRepository;

    @Mock private MemberRepository memberRepository;

    @Mock private MemberSvc memberSvc;

    @Mock private EntityManager entityManager;

    @InjectMocks private PetSvc svc;

    @BeforeEach
    void speciesAndMemberExist() {
        org.mockito.Mockito.lenient().when(speciesRepository.existsById("sp-d")).thenReturn(true);
        org.mockito.Mockito.lenient()
                .when(memberRepository.existsById(org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(true);
    }

    private PetEntity pet(String pk, String name) {
        PetEntity e = svc.createEntity();
        e.pk = pk;
        e.name = name;
        e.memberUid = "m1";
        e.speciesUid = "sp-d";
        return e;
    }

    private void assertBadRequest(Runnable action, String messagePart) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertTrue(
                ex.getReason().contains(messagePart),
                "訊息應包含「" + messagePart + "」，實際：" + ex.getReason());
    }

    @Test
    void save_飼主不存在時明確告知() {
        PetEntity e = pet(null, "豆豆");
        e.memberUid = "ghost";
        when(memberRepository.existsById("ghost")).thenReturn(false);

        assertBadRequest(() -> svc.save(e), "找不到所選飼主");
        verify(repository, never()).saveAndFlush(any());
    }

    // ---------------------------------------------------------------- 預設值

    @Test
    void createEntity_defaults() {
        PetEntity e = svc.createEntity();

        assertEquals("M", e.sex);
        assertEquals("N", e.isWafer);
        assertEquals("N", e.isAlone);
        assertEquals("N", e.isNeutered);
        assertEquals(ActiveStatus.ACTIVE, e.status);
        assertNull(e.kilogram);
        assertNull(e.birthday);
    }

    // ---------------------------------------------------------------- 新增

    @Test
    void save_new_assignsPetIdAndTakesMemberFromDialog() {
        PetEntity e = pet(null, "小白");
        e.memberUid = null;
        e.member = new MemberDependEntity();
        e.member.pk = "m1";
        when(repository.findByMemberUidAndName("m1", "小白")).thenReturn(Optional.empty());
        when(idNumSvc.getNumAndUpdate("P")).thenReturn(7);
        when(repository.saveAndFlush(e)).thenReturn(e);

        PetEntity saved = svc.save(e);

        assertEquals("P00007", saved.petId);
        assertEquals("m1", saved.memberUid);
        verify(speciesSvc).requireSameSpecies("sp-d", null, null, null);
    }

    @Test
    void save_missingMember_rejected() {
        PetEntity e = pet(null, "小白");
        e.memberUid = null;

        assertBadRequest(() -> svc.save(e), "飼主");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_unknownSpecies_rejected() {
        PetEntity e = pet(null, "小白");
        e.speciesUid = "nope";

        assertBadRequest(() -> svc.save(e), "物種");
    }

    // ---------------------------------------------------------------- 同飼主名稱不可重複

    @Test
    void save_duplicateNameUnderSameMember_rejectedAndNamesTheExistingPet() {
        PetEntity other = pet("other", "小白");
        other.petId = "P00001";
        when(repository.findByMemberUidAndName("m1", "小白")).thenReturn(Optional.of(other));

        assertBadRequest(() -> svc.save(pet(null, "小白")), "P00001");
    }

    @Test
    void save_sameNameOnItself_allowed() {
        PetEntity existing = pet("p1", "小白");
        existing.petId = "P00001";
        PetEntity incoming = pet("p1", "小白");
        when(repository.findById("p1")).thenReturn(Optional.of(existing));
        when(repository.findByMemberUidAndName("m1", "小白")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(incoming)).thenReturn(incoming);

        PetEntity saved = svc.save(incoming);

        assertEquals("P00001", saved.petId);
    }

    // ---------------------------------------------------------------- 物種不可變更

    @Test
    void save_changingSpecies_rejected() {
        PetEntity existing = pet("p1", "小白");
        PetEntity incoming = pet("p1", "小白");
        incoming.speciesUid = "sp-c";
        org.mockito.Mockito.lenient().when(speciesRepository.existsById("sp-c")).thenReturn(true);
        when(repository.findById("p1")).thenReturn(Optional.of(existing));

        assertBadRequest(() -> svc.save(incoming), "物種建立後不可修改");
    }

    @Test
    void save_updateKeepsOriginalPetId() {
        PetEntity existing = pet("p1", "小白");
        existing.petId = "P00001";
        PetEntity incoming = pet("p1", "小白");
        incoming.petId = "P99999";
        when(repository.findById("p1")).thenReturn(Optional.of(existing));
        when(repository.findByMemberUidAndName("m1", "小白")).thenReturn(Optional.empty());
        when(repository.saveAndFlush(incoming)).thenReturn(incoming);

        assertEquals("P00001", svc.save(incoming).petId);
        verify(idNumSvc, never()).getNumAndUpdate(any());
    }

    // ---------------------------------------------------------------- 晶片

    @Test
    void save_microchipWithoutImplant_rejected() {
        PetEntity e = pet(null, "小白");
        e.isWafer = "N";
        e.microchipNo = "900123456789012";

        assertBadRequest(() -> svc.save(e), "晶片");
    }

    @Test
    void save_blankMicrochipIsStoredAsNull() {
        PetEntity e = pet(null, "小白");
        e.isWafer = "N";
        e.microchipNo = "  ";
        when(repository.findByMemberUidAndName("m1", "小白")).thenReturn(Optional.empty());
        when(idNumSvc.getNumAndUpdate("P")).thenReturn(1);
        when(repository.saveAndFlush(e)).thenReturn(e);

        assertNull(svc.save(e).microchipNo);
    }

    @Test
    void save_implantedWithoutNumber_allowed() {
        PetEntity e = pet(null, "小白");
        e.isWafer = "Y";
        when(repository.findByMemberUidAndName("m1", "小白")).thenReturn(Optional.empty());
        when(idNumSvc.getNumAndUpdate("P")).thenReturn(1);
        when(repository.saveAndFlush(e)).thenReturn(e);

        svc.save(e);
    }

    // ---------------------------------------------------------------- 欄位值

    // ---------------------------------------------------------------- 切換狀態

    @Test
    void changeStatus_versionMismatch_throwsOptimisticLock() {
        PetEntity existing = pet("p1", "小白");
        existing.setVer(3);
        when(repository.findById("p1")).thenReturn(Optional.of(existing));

        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () ->
                        svc.changeStatus(
                                new StatusRequest<ActiveStatus>("p1", ActiveStatus.INACTIVE, 2)));
    }

    @Test
    void changeStatus_matchingVersion_updatesOnlyStatus() {
        PetEntity existing = pet("p1", "小白");
        existing.setVer(3);
        when(repository.findById("p1")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(existing)).thenReturn(existing);

        PetEntity saved =
                svc.changeStatus(new StatusRequest<ActiveStatus>("p1", ActiveStatus.INACTIVE, 3));

        assertEquals(ActiveStatus.INACTIVE, saved.status);
    }

    // ---------------------------------------------------------------- 快速建檔

    private MemberEntity member(String pk, String name, String mobile) {
        MemberEntity m = new MemberEntity();
        m.pk = pk;
        m.name = name;
        m.mobilePhone = mobile;
        return m;
    }

    private void petSavesSucceed() {
        when(idNumSvc.getNumAndUpdate("P")).thenReturn(7);
        when(repository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void quickCreate_newMobile_createsMemberAndPet() {
        when(memberRepository.findFirstByMobilePhoneOrderByMemberIdAsc("0912345678"))
                .thenReturn(Optional.empty());
        when(memberSvc.createEntity()).thenReturn(new MemberEntity());
        when(memberSvc.save(any()))
                .thenAnswer(
                        inv -> {
                            MemberEntity m = inv.getArgument(0);
                            m.pk = "m-new";
                            return m;
                        });
        petSavesSucceed();

        PetEntity saved =
                svc.quickCreate(new PetQuickCreateRequest("王小姐", "0912345678", "咪咪", "sp-d", "F"));

        verify(memberSvc)
                .save(
                        org.mockito.ArgumentMatchers.argThat(
                                m -> "王小姐".equals(m.name) && "0912345678".equals(m.mobilePhone)));
        assertEquals("m-new", saved.memberUid);
        assertEquals("咪咪", saved.name);
        assertEquals("F", saved.sex);
        assertEquals("P00007", saved.petId);
        assertFalse(saved.existingMember);
        verify(entityManager).refresh(saved);
    }

    @Test
    void quickCreate_existingMobile_reusesMemberIgnoringName() {
        when(memberRepository.findFirstByMobilePhoneOrderByMemberIdAsc("0912345678"))
                .thenReturn(Optional.of(member("m1", "王美玲", "0912345678")));
        petSavesSucceed();

        PetEntity saved =
                svc.quickCreate(new PetQuickCreateRequest("", "0912345678", "咪咪", "sp-d", "M"));

        verify(memberSvc, never()).save(any());
        assertEquals("m1", saved.memberUid);
        assertTrue(saved.existingMember);
    }

    @Test
    void quickCreate_newMobileWithoutName_rejected() {
        when(memberRepository.findFirstByMobilePhoneOrderByMemberIdAsc("0912345678"))
                .thenReturn(Optional.empty());

        assertBadRequest(
                () ->
                        svc.quickCreate(
                                new PetQuickCreateRequest(null, "0912345678", "咪咪", "sp-d", "M")),
                "飼主姓名為必填");
        verify(memberSvc, never()).save(any());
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
        assertEquals("找不到此筆毛孩資料", ex.getReason());
    }
}
