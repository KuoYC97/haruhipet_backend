package io.github.kuoyc97.haruhipet.appointment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.appointment.quote.AppointmentItemEntity;
import io.github.kuoyc97.haruhipet.basicsvc.BasicsvcEntity;
import io.github.kuoyc97.haruhipet.basicsvc.BasicsvcRepository;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.extrasvc.ExtrasvcEntity;
import io.github.kuoyc97.haruhipet.extrasvc.ExtrasvcRepository;
import io.github.kuoyc97.haruhipet.idnum.IdNumSvc;
import io.github.kuoyc97.haruhipet.pet.PetEntity;
import io.github.kuoyc97.haruhipet.pet.PetRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.LocalTime;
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
 * 驗證 AppointmentSvc 的存檔規則（appointment.dbml Table Note）：違反一律 400 並指出是哪一筆； 非 BOOKED
 * 只可改備註；狀態轉換限制；服務項目有變才強制主表版號遞增。
 */
@ExtendWith(MockitoExtension.class)
class AppointmentSvcTest {

    @Mock private AppointmentRepository repository;

    @Mock private IdNumSvc idNumSvc;

    @Mock private PetRepository petRepository;

    @Mock private BasicsvcRepository basicsvcRepository;

    @Mock private ExtrasvcRepository extrasvcRepository;

    @Mock private EntityManager entityManager;

    @InjectMocks private AppointmentSvc svc;

    @BeforeEach
    void references() {
        PetEntity dog = new PetEntity();
        dog.pk = "pet-1";
        dog.speciesUid = "sp-d";
        lenient().when(petRepository.findById("pet-1")).thenReturn(Optional.of(dog));
        lenient().when(petRepository.existsById("pet-1")).thenReturn(true);

        lenient()
                .when(basicsvcRepository.findById("b-dog"))
                .thenReturn(Optional.of(basicsvc("b-dog", "sp-d")));
        lenient()
                .when(basicsvcRepository.findById("b-cat"))
                .thenReturn(Optional.of(basicsvc("b-cat", "sp-c")));
        lenient()
                .when(extrasvcRepository.findById("e-dog"))
                .thenReturn(Optional.of(extrasvc("e-dog", "sp-d")));
        lenient().when(repository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    private BasicsvcEntity basicsvc(String pk, String speciesUid) {
        BasicsvcEntity e = new BasicsvcEntity();
        e.pk = pk;
        e.name = "洗澡";
        e.speciesUid = speciesUid;
        return e;
    }

    private ExtrasvcEntity extrasvc(String pk, String speciesUid) {
        ExtrasvcEntity e = new ExtrasvcEntity();
        e.pk = pk;
        e.name = "手剪";
        e.speciesUid = speciesUid;
        return e;
    }

    private AppointmentEntity appt(String pk) {
        AppointmentEntity e = svc.create();
        e.pk = pk;
        e.petUid = "pet-1";
        e.apptTime = LocalTime.of(10, 0);
        e.items = new ArrayList<>();
        return e;
    }

    private AppointmentItemEntity item(
            String pk, String svcType, String basicsvcUid, String extrasvcUid) {
        AppointmentItemEntity i = new AppointmentItemEntity();
        i.pk = pk;
        i.svcType = svcType;
        i.basicsvcUid = basicsvcUid;
        i.extrasvcUid = extrasvcUid;
        return i;
    }

    /** 模擬資料庫中已存在的一筆，與送來的 entity 是不同實例（如同 JPA 從 DB 載入）。 */
    private AppointmentEntity stored(
            String pk, AppointmentStatus status, AppointmentItemEntity... items) {
        AppointmentEntity e = appt(pk);
        e.appointmentId = "A00001";
        e.status = status;
        e.setVer(3);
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

    // ---------------------------------------------------------------- 預設值與編號

    @Test
    void create_defaults() {
        AppointmentEntity e = svc.create();

        assertEquals(AppointmentStatus.BOOKED, e.status);
        assertEquals("S", e.svcPlace);
        assertEquals(LocalDate.now(), e.apptDate);
        assertNull(e.apptTime);
        assertTrue(e.items.isEmpty());
        assertNull(e.getVer());
    }

    @Test
    void save_new_assignsIdAndForcesBooked() {
        when(idNumSvc.getNumAndUpdate("A")).thenReturn(7);
        AppointmentEntity e = appt(null);
        e.appointmentId = "X99999";
        e.status = AppointmentStatus.ARRIVED;

        AppointmentEntity saved = svc.save(e);

        assertEquals("A00007", saved.appointmentId);
        assertEquals(AppointmentStatus.BOOKED, saved.status);
    }

    @Test
    void save_existing_keepsIdAndStatus() {
        stored("a1", AppointmentStatus.BOOKED);
        AppointmentEntity e = appt("a1");
        e.appointmentId = "A99999";
        e.status = AppointmentStatus.CANCELLED;

        AppointmentEntity saved = svc.save(e);

        assertEquals("A00001", saved.appointmentId);
        assertEquals(AppointmentStatus.BOOKED, saved.status);
        verify(idNumSvc, never()).getNumAndUpdate(any());
    }

    @Test
    void save_takesPkFromReadOnlyObjects() {
        AppointmentEntity e = appt(null);
        e.petUid = null;
        e.pet = new PetEntity();
        e.pet.pk = "pet-1";
        AppointmentItemEntity i = item(null, "BASIC", null, null);
        i.basicsvc = new io.github.kuoyc97.haruhipet.appointment.quote.BasicsvcDependEntity();
        i.basicsvc.pk = "b-dog";
        e.items.add(i);
        when(idNumSvc.getNumAndUpdate("A")).thenReturn(1);

        AppointmentEntity saved = svc.save(e);

        assertEquals("pet-1", saved.petUid);
        assertEquals("b-dog", saved.items.get(0).basicsvcUid);
        assertTrue(saved.items.get(0).appointment == saved);
    }

    // ---------------------------------------------------------------- 主表規則

    @Test
    void save_missingPet_rejected() {
        AppointmentEntity noPet = appt(null);
        noPet.petUid = null;
        assertBadRequest(() -> svc.save(noPet), "毛孩為必填");
    }

    @Test
    void save_unknownPet_rejected() {
        AppointmentEntity e = appt(null);
        e.petUid = "ghost";

        assertBadRequest(() -> svc.save(e), "找不到所選毛孩");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_homeVisitWithoutAddress_rejected() {
        AppointmentEntity e = appt(null);
        e.svcPlace = "H";
        e.address = "  ";

        assertBadRequest(() -> svc.save(e), "到府地址為必填");
        verify(repository, never()).saveAndFlush(any());
    }

    // ---------------------------------------------------------------- 非 BOOKED 鎖定

    @Test
    void save_notBooked_onlyRmkAllowed() {
        stored("a1", AppointmentStatus.ARRIVED, item("i1", "BASIC", "b-dog", null));
        AppointmentEntity e = appt("a1");
        e.items.add(item("i1", "BASIC", "b-dog", null));
        e.rmk = "改備註";

        AppointmentEntity saved = svc.save(e);

        assertEquals("改備註", saved.rmk);
        assertEquals(AppointmentStatus.ARRIVED, saved.status);
    }

    @Test
    void save_notBooked_otherFieldChanged_rejected() {
        stored("a1", AppointmentStatus.CANCELLED);
        AppointmentEntity e = appt("a1");
        e.apptTime = LocalTime.of(11, 0);

        assertBadRequest(() -> svc.save(e), "只可修改備註");
    }

    @Test
    void save_notBooked_itemsChanged_rejected() {
        stored("a1", AppointmentStatus.NO_SHOW, item("i1", "BASIC", "b-dog", null));
        AppointmentEntity e = appt("a1");

        assertBadRequest(() -> svc.save(e), "只可修改備註");
    }

    // ---------------------------------------------------------------- 服務項目

    @Test
    void save_itemTypeMismatch_rejected() {
        AppointmentEntity e = appt(null);
        e.items.add(item(null, "BASIC", null, "e-dog"));

        assertBadRequest(() -> svc.save(e), "服務項目為基本服務");
    }

    @Test
    void save_itemInvalidType_rejected() {
        AppointmentEntity e = appt(null);
        e.items.add(item(null, "HOMEVISIT", null, null));

        assertBadRequest(() -> svc.save(e), "服務項目的服務類型不正確");
    }

    @Test
    void save_itemOtherSpecies_rejected() {
        AppointmentEntity e = appt(null);
        e.items.add(item(null, "EXTRA", null, "e-dog"));
        e.items.add(item(null, "BASIC", "b-cat", null));

        assertBadRequest(() -> svc.save(e), "服務項目「洗澡」與毛孩的物種不同");
    }

    @Test
    void save_itemFromOtherAppointment_rejected() {
        stored("a1", AppointmentStatus.BOOKED);
        AppointmentEntity e = appt("a1");
        e.items.add(item("foreign", "BASIC", "b-dog", null));

        assertBadRequest(() -> svc.save(e), "不屬於此預約");
    }

    @Test
    void save_itemsChanged_forcesVersionIncrement() {
        stored("a1", AppointmentStatus.BOOKED, item("i1", "BASIC", "b-dog", null));
        AppointmentEntity e = appt("a1");
        e.items.add(item("i1", "BASIC", "b-dog", null));
        e.items.add(item(null, "EXTRA", null, "e-dog"));

        AppointmentEntity saved = svc.save(e);

        verify(entityManager).lock(eq(saved), eq(LockModeType.OPTIMISTIC_FORCE_INCREMENT));
    }

    @Test
    void save_itemsUnchanged_noForcedIncrement() {
        stored("a1", AppointmentStatus.BOOKED, item("i1", "BASIC", "b-dog", null));
        AppointmentEntity e = appt("a1");
        e.items.add(item("i1", "BASIC", "b-dog", null));
        e.rmk = "只改備註";

        svc.save(e);

        verify(entityManager, never()).lock(any(), any());
    }

    // ---------------------------------------------------------------- 狀態切換

    private StatusRequest<AppointmentStatus> status(AppointmentStatus to) {
        return new StatusRequest<AppointmentStatus>("a1", to, 3);
    }

    @Test
    void changeStatus_bookedToCancelledOrNoShow() {
        stored("a1", AppointmentStatus.BOOKED);
        assertEquals(
                AppointmentStatus.CANCELLED,
                svc.changeStatus(status(AppointmentStatus.CANCELLED)).status);

        stored("a1", AppointmentStatus.BOOKED);
        assertEquals(
                AppointmentStatus.NO_SHOW,
                svc.changeStatus(status(AppointmentStatus.NO_SHOW)).status);
    }

    @Test
    void changeStatus_restoreToday_allowed() {
        stored("a1", AppointmentStatus.CANCELLED);

        assertEquals(
                AppointmentStatus.BOOKED,
                svc.changeStatus(status(AppointmentStatus.BOOKED)).status);
    }

    @Test
    void changeStatus_restorePastDate_rejected() {
        AppointmentEntity e = stored("a1", AppointmentStatus.NO_SHOW);
        e.apptDate = LocalDate.now().minusDays(1);

        assertBadRequest(() -> svc.changeStatus(status(AppointmentStatus.BOOKED)), "預約日期已過");
    }

    @Test
    void changeStatus_toArrived_rejected() {
        stored("a1", AppointmentStatus.BOOKED);

        assertBadRequest(() -> svc.changeStatus(status(AppointmentStatus.ARRIVED)), "「已到店」只能由開單產生");
    }

    @Test
    void changeStatus_fromArrived_rejected() {
        stored("a1", AppointmentStatus.ARRIVED);

        assertBadRequest(
                () -> svc.changeStatus(status(AppointmentStatus.CANCELLED)), "預約狀態為「已到店」，不可改為「取消」");
    }

    @Test
    void changeStatus_staleVer_conflict() {
        stored("a1", AppointmentStatus.BOOKED);

        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () ->
                        svc.changeStatus(
                                new StatusRequest<AppointmentStatus>(
                                        "a1", AppointmentStatus.CANCELLED, 2)));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void changeStatus_unknownPk_notFound() {
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () ->
                                svc.changeStatus(
                                        new StatusRequest<AppointmentStatus>(
                                                "nope", AppointmentStatus.CANCELLED, 1)));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("找不到此筆預約資料", ex.getReason());
    }
}
