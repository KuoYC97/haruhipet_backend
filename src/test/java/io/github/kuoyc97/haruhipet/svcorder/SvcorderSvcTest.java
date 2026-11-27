package io.github.kuoyc97.haruhipet.svcorder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.appointment.AppointmentEntity;
import io.github.kuoyc97.haruhipet.appointment.AppointmentRepository;
import io.github.kuoyc97.haruhipet.appointment.AppointmentStatus;
import io.github.kuoyc97.haruhipet.appointment.quote.AppointmentItemEntity;
import io.github.kuoyc97.haruhipet.basicsvc.BasicsvcEntity;
import io.github.kuoyc97.haruhipet.basicsvc.BasicsvcRepository;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.extrasvc.ExtrasvcEntity;
import io.github.kuoyc97.haruhipet.extrasvc.ExtrasvcRepository;
import io.github.kuoyc97.haruhipet.extrasvc.quote.ExtrasvcPriceEntity;
import io.github.kuoyc97.haruhipet.homevisit.HomevisitEntity;
import io.github.kuoyc97.haruhipet.idnum.IdNumSvc;
import io.github.kuoyc97.haruhipet.pet.PetEntity;
import io.github.kuoyc97.haruhipet.pet.PetRepository;
import io.github.kuoyc97.haruhipet.pet.quote.MemberDependEntity;
import io.github.kuoyc97.haruhipet.pet.quote.VarietyDependEntity;
import io.github.kuoyc97.haruhipet.style.StyleEntity;
import io.github.kuoyc97.haruhipet.style.quote.StyleItemEntity;
import io.github.kuoyc97.haruhipet.svcorder.quote.SvcorderItemEntity;
import io.github.kuoyc97.haruhipet.svcorder.quote.SvcorderStyleEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
 * 驗證 SvcorderSvc 的規則（svcorder.dbml Table Note）：開單帶入、存檔檢查（違反 400 並指出是哪一筆）、 結帳後鎖定、金額重算、通知取件、結帳、取消。
 */
@ExtendWith(MockitoExtension.class)
class SvcorderSvcTest {

    @Mock private SvcorderRepository repository;

    @Mock private IdNumSvc idNumSvc;

    @Mock private SuggestPriceSvc suggestPriceSvc;

    @Mock private PetRepository petRepository;

    @Mock private AppointmentRepository appointmentRepository;

    @Mock private BasicsvcRepository basicsvcRepository;

    @Mock private ExtrasvcRepository extrasvcRepository;

    @Mock private EntityManager entityManager;

    @InjectMocks private SvcorderSvc svc;

    private PetEntity dog;

    @BeforeEach
    void references() {
        dog = pet("pet-1", "mem-1");
        lenient().when(petRepository.findById("pet-1")).thenReturn(Optional.of(dog));
        PetEntity other = pet("pet-2", "mem-2");
        lenient().when(petRepository.findById("pet-2")).thenReturn(Optional.of(other));

        lenient()
                .when(basicsvcRepository.findById("b-dog"))
                .thenReturn(Optional.of(basicsvc("b-dog", "洗澡", "sp-d")));
        lenient()
                .when(basicsvcRepository.findById("b-cat"))
                .thenReturn(Optional.of(basicsvc("b-cat", "貓洗澡", "sp-c")));
        lenient()
                .when(extrasvcRepository.findById("e-dog"))
                .thenReturn(Optional.of(extrasvc("e-dog", "手剪", "sp-d")));

        VarietyDependEntity poodle = new VarietyDependEntity();
        poodle.pk = "var-poodle";
        poodle.name = "貴賓";
        lenient()
                .when(entityManager.find(VarietyDependEntity.class, "var-poodle"))
                .thenReturn(poodle);

        StyleEntity head = style("st-head", "頭部", "sp-d", "N");
        StyleEntity tail = style("st-tail", "特殊", "sp-d", "Y");
        StyleEntity catHead = style("st-cat", "貓頭", "sp-c", "N");
        stubOption("opt-round", "小圓頭", head);
        stubOption("opt-square", "方頭", head);
        stubOption("opt-heart", "愛心", tail);
        stubOption("opt-bolt", "閃電", tail);
        stubOption("opt-cat", "貓圓頭", catHead);

        lenient().when(repository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient()
                .when(appointmentRepository.saveAndFlush(any()))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private PetEntity pet(String pk, String memberUid) {
        PetEntity p = new PetEntity();
        p.pk = pk;
        p.memberUid = memberUid;
        p.speciesUid = "sp-d";
        return p;
    }

    private BasicsvcEntity basicsvc(String pk, String name, String speciesUid) {
        BasicsvcEntity e = new BasicsvcEntity();
        e.pk = pk;
        e.name = name;
        e.speciesUid = speciesUid;
        return e;
    }

    private ExtrasvcEntity extrasvc(String pk, String name, String speciesUid) {
        ExtrasvcEntity e = new ExtrasvcEntity();
        e.pk = pk;
        e.name = name;
        e.speciesUid = speciesUid;
        return e;
    }

    private StyleEntity style(String pk, String name, String speciesUid, String isMulti) {
        StyleEntity s = new StyleEntity();
        s.pk = pk;
        s.name = name;
        s.speciesUid = speciesUid;
        s.isMulti = isMulti;
        return s;
    }

    private void stubOption(String pk, String name, StyleEntity style) {
        StyleItemEntity o = new StyleItemEntity();
        o.pk = pk;
        o.name = name;
        o.style = style;
        lenient().when(entityManager.find(StyleItemEntity.class, pk)).thenReturn(o);
    }

    private SvcorderEntity order(String pk) {
        SvcorderEntity e = svc.create(null);
        e.pk = pk;
        e.petUid = "pet-1";
        return e;
    }

    private SvcorderItemEntity item(String pk, String type, String ref, String price, String qty) {
        SvcorderItemEntity i = new SvcorderItemEntity();
        i.pk = pk;
        i.itemType = type;
        switch (type) {
            case "BASIC" -> i.basicsvcUid = ref;
            case "EXTRA" -> i.extrasvcUid = ref;
            case "VARIETYFEE" -> i.varietyUid = ref;
            case "HOMEVISIT" -> i.homevisitUid = ref;
            default -> i.svcName = ref;
        }
        i.price = price == null ? null : new BigDecimal(price);
        i.qty = new BigDecimal(qty);
        return i;
    }

    private SvcorderStyleEntity styleRow(String pk, String option) {
        SvcorderStyleEntity s = new SvcorderStyleEntity();
        s.pk = pk;
        s.styleItemUid = option;
        return s;
    }

    /** 模擬資料庫中已存在的一筆，與送來的 entity 是不同實例（如同 JPA 從 DB 載入）。 */
    private SvcorderEntity stored(String pk, SvcorderStatus status, SvcorderItemEntity... items) {
        SvcorderEntity e = order(pk);
        e.svcorderId = "S00001";
        e.memberUid = "mem-1";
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

    // ---------------------------------------------------------------- 新增初始值

    @Test
    void create_withoutPet_defaults() {
        SvcorderEntity e = svc.create(null);

        assertEquals(SvcorderStatus.OPEN, e.status);
        assertEquals(LocalDate.now(), e.orderDate);
        assertEquals(0, e.discount.signum());
        assertEquals(0, e.totalAmount.signum());
        assertTrue(e.items.isEmpty());
        assertTrue(e.styles.isEmpty());
        assertNull(e.getVer());
    }

    @Test
    void create_withPet_newCustomerAndCopiesLastStyles() {
        SvcorderEntity last = order("old");
        last.styles.add(styleRow("s-old", "opt-round"));
        when(repository.existsByMemberUidAndStatus("mem-1", SvcorderStatus.COMPLETED))
                .thenReturn(false);
        when(repository.findFirstByPetUidAndStatusOrderByOrderDateDescCreateTimeDesc(
                        "pet-1", SvcorderStatus.COMPLETED))
                .thenReturn(Optional.of(last));

        SvcorderEntity e = svc.create("pet-1");

        assertEquals("mem-1", e.memberUid);
        assertEquals("Y", e.isNew);
        assertEquals(1, e.styles.size());
        assertEquals("opt-round", e.styles.get(0).styleItemUid);
        assertNull(e.styles.get(0).pk);
    }

    @Test
    void create_withPet_returningCustomer() {
        when(repository.existsByMemberUidAndStatus("mem-1", SvcorderStatus.COMPLETED))
                .thenReturn(true);

        assertEquals("N", svc.create("pet-1").isNew);
    }

    // ---------------------------------------------------------------- 存檔：伺服器端欄位

    @Test
    void save_new_assignsServerFieldsAndTotal() {
        when(idNumSvc.getNumAndUpdate("S")).thenReturn(12);
        SvcorderEntity e = order(null);
        e.status = SvcorderStatus.COMPLETED;
        e.payMethod = "CASH";
        e.notifyTime = LocalDateTime.now();
        e.totalAmount = new BigDecimal("1");
        e.discount = new BigDecimal("50");
        e.items.add(item(null, "BASIC", "b-dog", "500", "1"));
        e.items.add(item(null, "EXTRA", "e-dog", "100", "1.5"));
        e.items.add(item(null, "ADHOC", "情緒保定費", null, "1"));

        SvcorderEntity saved = svc.save(e);

        assertEquals("S00012", saved.svcorderId);
        assertEquals(SvcorderStatus.OPEN, saved.status);
        assertNull(saved.payMethod);
        assertNull(saved.notifyTime);
        assertNull(saved.appointmentUid);
        assertEquals("mem-1", saved.memberUid);
        assertEquals(0, new BigDecimal("600").compareTo(saved.totalAmount));
        assertEquals("洗澡", saved.items.get(0).svcName);
        assertTrue(saved.items.get(0).svcorder == saved);
    }

    @Test
    void save_new_snapshotsExtraUnitFromPriceTierIgnoringClientValues() {
        when(idNumSvc.getNumAndUpdate("S")).thenReturn(1);
        ExtrasvcPriceEntity tier = new ExtrasvcPriceEntity();
        tier.unit = "MINUTE";
        tier.unitQty = new BigDecimal("10");
        when(suggestPriceSvc.extraPrice(dog, "e-dog")).thenReturn(tier);
        SvcorderEntity e = order(null);
        SvcorderItemEntity basic = item(null, "BASIC", "b-dog", "500", "1");
        basic.unit = "HOUR";
        basic.unitQty = new BigDecimal("99");
        SvcorderItemEntity extra = item(null, "EXTRA", "e-dog", "100", "3");
        extra.unit = "HOUR";
        extra.unitQty = new BigDecimal("99");
        e.items.add(basic);
        e.items.add(extra);

        SvcorderEntity saved = svc.save(e);

        assertNull(saved.items.get(0).unit);
        assertNull(saved.items.get(0).unitQty);
        assertEquals("MINUTE", saved.items.get(1).unit);
        assertEquals(0, new BigDecimal("10").compareTo(saved.items.get(1).unitQty));
    }

    @Test
    void save_existing_keepsSnapshotNameWhenRefUnchanged() {
        SvcorderItemEntity old = item("i1", "BASIC", "b-dog", "500", "1");
        old.svcName = "舊名稱洗澡";
        stored("o1", SvcorderStatus.OPEN, old);
        SvcorderEntity e = order("o1");
        SvcorderItemEntity incoming = item("i1", "BASIC", "b-dog", "550", "1");
        incoming.svcName = "前端亂送";
        e.items.add(incoming);

        SvcorderEntity saved = svc.save(e);

        assertEquals("舊名稱洗澡", saved.items.get(0).svcName);
        assertEquals("S00001", saved.svcorderId);
    }

    @Test
    void save_existing_keepsSnapshotUnitWhenRefUnchanged() {
        SvcorderItemEntity old = item("i1", "EXTRA", "e-dog", "100", "3");
        old.unit = "HOUR";
        old.unitQty = new BigDecimal("1");
        stored("o1", SvcorderStatus.OPEN, old);
        ExtrasvcPriceEntity changedTier = new ExtrasvcPriceEntity();
        changedTier.unit = "MINUTE";
        changedTier.unitQty = new BigDecimal("10");
        lenient().when(suggestPriceSvc.extraPrice(dog, "e-dog")).thenReturn(changedTier);
        SvcorderEntity e = order("o1");
        SvcorderItemEntity incoming = item("i1", "EXTRA", "e-dog", "120", "3");
        incoming.unit = "PART";
        incoming.unitQty = new BigDecimal("99");
        e.items.add(incoming);

        SvcorderEntity saved = svc.save(e);

        assertEquals("HOUR", saved.items.get(0).unit);
        assertEquals(0, new BigDecimal("1").compareTo(saved.items.get(0).unitQty));
    }

    @Test
    void save_varietyAndHomevisitNames() {
        when(idNumSvc.getNumAndUpdate("S")).thenReturn(1);
        SvcorderEntity e = order(null);
        e.items.add(item(null, "VARIETYFEE", "var-poodle", "200", "1"));
        e.items.add(item(null, "HOMEVISIT", null, null, "2"));

        SvcorderEntity saved = svc.save(e);

        assertEquals("品種加費（貴賓）", saved.items.get(0).svcName);
        assertEquals("到府費", saved.items.get(1).svcName);
    }

    // ---------------------------------------------------------------- 存檔：毛孩

    @Test
    void save_walkInChangePet_updatesMember() {
        stored("o1", SvcorderStatus.OPEN);
        SvcorderEntity e = order("o1");
        e.petUid = "pet-2";
        MemberDependEntity stale = new MemberDependEntity();
        stale.pk = "mem-1";
        e.member = stale;
        MemberDependEntity fresh = new MemberDependEntity();
        fresh.pk = "mem-2";
        when(entityManager.find(MemberDependEntity.class, "mem-2")).thenReturn(fresh);

        SvcorderEntity saved = svc.save(e);

        assertEquals("mem-2", saved.memberUid);
        // 回傳的飼主依新毛孩重新取得，不沿用前端送來的舊飼主
        assertSame(fresh, saved.member);
        assertEquals("pet-2", saved.pet.pk);
    }

    @Test
    void save_appointmentOrderChangePet_rejected() {
        SvcorderEntity s = stored("o1", SvcorderStatus.OPEN);
        s.appointmentUid = "appt-1";
        SvcorderEntity e = order("o1");
        e.petUid = "pet-2";

        assertBadRequest(() -> svc.save(e), "從預約開立的訂單不可更換毛孩");
    }

    // ---------------------------------------------------------------- 存檔：明細規則

    @Test
    void save_itemRefMismatch_rejected() {
        SvcorderEntity e = order(null);
        SvcorderItemEntity bad = item(null, "BASIC", "b-dog", "500", "1");
        bad.extrasvcUid = "e-dog";
        e.items.add(bad);

        assertBadRequest(() -> svc.save(e), "服務明細的類型與所選項目不符");
    }

    @Test
    void save_itemOtherSpecies_rejected() {
        SvcorderEntity e = order(null);
        e.items.add(item(null, "BASIC", "b-cat", "500", "1"));

        assertBadRequest(() -> svc.save(e), "服務明細「貓洗澡」與毛孩的物種不同");
    }

    @Test
    void save_homevisitQtyNotTwo_rejected() {
        SvcorderEntity e = order(null);
        e.items.add(item(null, "HOMEVISIT", null, "40", "1"));

        assertBadRequest(() -> svc.save(e), "數量須為 2");
    }

    @Test
    void save_twoVarietyFees_rejected() {
        SvcorderEntity e = order(null);
        e.items.add(item(null, "VARIETYFEE", "var-poodle", "200", "1"));
        e.items.add(item(null, "VARIETYFEE", "var-poodle", "200", "1"));

        assertBadRequest(() -> svc.save(e), "品種加費至多一筆");
    }

    @Test
    void save_adhocWithoutName_rejected() {
        SvcorderEntity e = order(null);
        e.items.add(item(null, "ADHOC", " ", "300", "1"));

        assertBadRequest(() -> svc.save(e), "臨時費用，名稱為必填");
    }

    @Test
    void save_discountOverTotal_rejected() {
        SvcorderEntity e = order(null);
        e.items.add(item(null, "BASIC", "b-dog", "500", "1"));
        e.discount = new BigDecimal("500.01");

        assertBadRequest(() -> svc.save(e), "折扣不可大於明細合計 500.00");
    }

    @Test
    void save_itemFromOtherOrder_rejected() {
        stored("o1", SvcorderStatus.OPEN);
        SvcorderEntity e = order("o1");
        e.items.add(item("foreign", "BASIC", "b-dog", "500", "1"));

        assertBadRequest(() -> svc.save(e), "不屬於此訂單");
    }

    // ---------------------------------------------------------------- 存檔：造型

    @Test
    void save_styles_multiAllowedSingleLimited() {
        when(idNumSvc.getNumAndUpdate("S")).thenReturn(1);
        SvcorderEntity ok = order(null);
        ok.styles.add(styleRow(null, "opt-round"));
        ok.styles.add(styleRow(null, "opt-heart"));
        ok.styles.add(styleRow(null, "opt-bolt"));
        assertEquals(3, svc.save(ok).styles.size());

        SvcorderEntity twoHeads = order(null);
        twoHeads.styles.add(styleRow(null, "opt-round"));
        twoHeads.styles.add(styleRow(null, "opt-square"));
        assertBadRequest(() -> svc.save(twoHeads), "造型部位「頭部」只能選一個選項");
    }

    @Test
    void save_styles_duplicateOrOtherSpecies_rejected() {
        SvcorderEntity dup = order(null);
        dup.styles.add(styleRow(null, "opt-heart"));
        dup.styles.add(styleRow(null, "opt-heart"));
        assertBadRequest(() -> svc.save(dup), "造型「特殊－愛心」重複選取");

        SvcorderEntity cat = order(null);
        cat.styles.add(styleRow(null, "opt-cat"));
        assertBadRequest(() -> svc.save(cat), "造型「貓頭－貓圓頭」與毛孩的物種不同");
    }

    // ---------------------------------------------------------------- 存檔：結帳、取消後鎖定

    @Test
    void save_completed_rmkAndStylesAllowed() {
        stored("o1", SvcorderStatus.COMPLETED, item("i1", "BASIC", "b-dog", "500", "1"));
        SvcorderEntity e = order("o1");
        e.items.add(item("i1", "BASIC", "b-dog", "500.00", "1.0"));
        e.styles.add(styleRow(null, "opt-round"));
        e.rmk = "下次剪短一點";

        SvcorderEntity saved = svc.save(e);

        assertEquals(SvcorderStatus.COMPLETED, saved.status);
        assertEquals("下次剪短一點", saved.rmk);
        verify(entityManager).lock(eq(saved), eq(LockModeType.OPTIMISTIC_FORCE_INCREMENT));
    }

    @Test
    void save_completed_priceChanged_rejected() {
        stored("o1", SvcorderStatus.COMPLETED, item("i1", "BASIC", "b-dog", "500", "1"));
        SvcorderEntity e = order("o1");
        e.items.add(item("i1", "BASIC", "b-dog", "450", "1"));

        assertBadRequest(() -> svc.save(e), "只可修改備註與造型");
    }

    @Test
    void save_cancelled_discountChanged_rejected() {
        stored("o1", SvcorderStatus.CANCELLED);
        SvcorderEntity e = order("o1");
        e.discount = new BigDecimal("10");

        assertBadRequest(() -> svc.save(e), "只可修改備註與造型");
    }

    @Test
    void save_unchangedChildren_noForcedIncrement() {
        stored("o1", SvcorderStatus.OPEN, item("i1", "BASIC", "b-dog", "500", "1"));
        SvcorderEntity e = order("o1");
        e.items.add(item("i1", "BASIC", "b-dog", "500", "1"));
        e.rmk = "只改備註";

        svc.save(e);

        verify(entityManager, never()).lock(any(), any());
    }

    // ---------------------------------------------------------------- 從預約開單

    private AppointmentEntity booked(String svcPlace, AppointmentItemEntity... items) {
        AppointmentEntity a = new AppointmentEntity();
        a.pk = "appt-1";
        a.petUid = "pet-1";
        a.status = AppointmentStatus.BOOKED;
        a.svcPlace = svcPlace;
        a.km = new BigDecimal("3.0");
        a.setVer(5);
        a.items = new ArrayList<>(List.of(items));
        when(appointmentRepository.findById("appt-1")).thenReturn(Optional.of(a));
        return a;
    }

    private AppointmentItemEntity apptItem(String type, String ref) {
        AppointmentItemEntity i = new AppointmentItemEntity();
        i.svcType = type;
        if ("BASIC".equals(type)) {
            i.basicsvcUid = ref;
        } else {
            i.extrasvcUid = ref;
        }
        return i;
    }

    @Test
    void fromAppointment_buildsItemsAndMarksArrived() {
        dog.variety = new VarietyDependEntity();
        dog.variety.pk = "var-poodle";
        dog.varietyUid = "var-poodle";
        AppointmentEntity appt =
                booked("H", apptItem("BASIC", "b-dog"), apptItem("EXTRA", "e-dog"));
        HomevisitEntity rate = new HomevisitEntity();
        rate.pk = "hv-3";
        rate.fee = new BigDecimal("120");
        when(suggestPriceSvc.basic(dog, "b-dog")).thenReturn(new BigDecimal("500"));
        when(suggestPriceSvc.extra(dog, "e-dog")).thenReturn(null);
        when(suggestPriceSvc.varietyFee(dog)).thenReturn(new BigDecimal("200"));
        when(suggestPriceSvc.homevisit(new BigDecimal("3.0"))).thenReturn(rate);
        when(idNumSvc.getNumAndUpdate("S")).thenReturn(3);

        SvcorderEntity saved = svc.fromAppointment(new SvcorderVerRequest("appt-1", 5));

        assertEquals("appt-1", saved.appointmentUid);
        assertEquals(
                List.of("BASIC", "EXTRA", "VARIETYFEE", "HOMEVISIT"),
                saved.items.stream().map(i -> i.itemType).toList());
        assertEquals(new BigDecimal("500"), saved.items.get(0).price);
        assertNull(saved.items.get(1).price);
        assertEquals("品種加費（貴賓）", saved.items.get(2).svcName);
        assertEquals("hv-3", saved.items.get(3).homevisitUid);
        assertEquals(0, new BigDecimal("2").compareTo(saved.items.get(3).qty));
        assertEquals(0, new BigDecimal("940").compareTo(saved.totalAmount));
        assertEquals(AppointmentStatus.ARRIVED, appt.status);
        verify(appointmentRepository).saveAndFlush(appt);
    }

    @Test
    void fromAppointment_extraItem_snapshotsPriceTierUnit() {
        booked("S", apptItem("BASIC", "b-dog"), apptItem("EXTRA", "e-dog"));
        ExtrasvcPriceEntity tier = new ExtrasvcPriceEntity();
        tier.price = new BigDecimal("100");
        tier.unit = "MINUTE";
        tier.unitQty = new BigDecimal("10");
        when(suggestPriceSvc.extraPrice(dog, "e-dog")).thenReturn(tier);
        when(idNumSvc.getNumAndUpdate("S")).thenReturn(4);

        SvcorderEntity saved = svc.fromAppointment(new SvcorderVerRequest("appt-1", 5));

        assertNull(saved.items.get(0).unit);
        assertEquals("MINUTE", saved.items.get(1).unit);
        assertEquals(0, new BigDecimal("10").compareTo(saved.items.get(1).unitQty));
    }

    @Test
    void fromAppointment_noBasic_noVarietyFee_noRate() {
        booked("H", apptItem("EXTRA", "e-dog"));
        when(suggestPriceSvc.varietyFee(dog)).thenReturn(new BigDecimal("200"));
        when(suggestPriceSvc.homevisit(any())).thenReturn(null);
        when(idNumSvc.getNumAndUpdate("S")).thenReturn(1);

        SvcorderEntity saved = svc.fromAppointment(new SvcorderVerRequest("appt-1", 5));

        assertEquals(
                List.of("EXTRA", "HOMEVISIT"), saved.items.stream().map(i -> i.itemType).toList());
        assertNull(saved.items.get(1).homevisitUid);
        assertNull(saved.items.get(1).price);
    }

    @Test
    void fromAppointment_notBooked_rejected() {
        booked("S").status = AppointmentStatus.CANCELLED;

        assertBadRequest(() -> svc.fromAppointment(new SvcorderVerRequest("appt-1", 5)), "無法開單");
    }

    @Test
    void fromAppointment_alreadyOpened_rejected() {
        booked("S");
        when(repository.existsByAppointmentUid("appt-1")).thenReturn(true);

        assertBadRequest(
                () -> svc.fromAppointment(new SvcorderVerRequest("appt-1", 5)), "此預約已開過訂單");
    }

    @Test
    void fromAppointment_staleVer_conflict() {
        booked("S");

        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () -> svc.fromAppointment(new SvcorderVerRequest("appt-1", 4)));
        verify(repository, never()).saveAndFlush(any());
    }

    // ---------------------------------------------------------------- 通知取件、結帳、取消

    @Test
    void notify_firstTimeOnly() {
        stored("o1", SvcorderStatus.OPEN);
        SvcorderEntity notified = svc.notifyPickup(new SvcorderVerRequest("o1", 3));
        assertNotNull(notified.notifyTime);

        assertBadRequest(() -> svc.notifyPickup(new SvcorderVerRequest("o1", 3)), "已通知過取件");
    }

    @Test
    void notify_completed_rejected() {
        stored("o1", SvcorderStatus.COMPLETED);

        assertBadRequest(() -> svc.notifyPickup(new SvcorderVerRequest("o1", 3)), "無法通知取件");
    }

    @Test
    void checkout_success() {
        stored("o1", SvcorderStatus.OPEN, item("i1", "BASIC", "b-dog", "500", "1"));

        SvcorderEntity done = svc.checkout(new SvcorderCheckoutRequest("o1", "LINEPAY", 3));

        assertEquals(SvcorderStatus.COMPLETED, done.status);
        assertEquals("LINEPAY", done.payMethod);
    }

    @Test
    void checkout_unpricedItem_rejected() {
        SvcorderItemEntity unpriced = item("i2", "EXTRA", "e-dog", null, "1");
        unpriced.svcName = "手剪";
        stored("o1", SvcorderStatus.OPEN, item("i1", "BASIC", "b-dog", "500", "1"), unpriced);

        assertBadRequest(
                () -> svc.checkout(new SvcorderCheckoutRequest("o1", "CASH", 3)), "服務明細「手剪」尚未定價");
    }

    @Test
    void checkout_staleVer_conflict() {
        stored("o1", SvcorderStatus.OPEN);

        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () -> svc.checkout(new SvcorderCheckoutRequest("o1", "CASH", 2)));
    }

    @Test
    void changeStatus_onlyOpenToCancelled() {
        stored("o1", SvcorderStatus.OPEN);
        assertEquals(
                SvcorderStatus.CANCELLED,
                svc.changeStatus(
                                new StatusRequest<SvcorderStatus>(
                                        "o1", SvcorderStatus.CANCELLED, 3))
                        .status);

        stored("o2", SvcorderStatus.OPEN);
        assertBadRequest(
                () ->
                        svc.changeStatus(
                                new StatusRequest<SvcorderStatus>(
                                        "o2", SvcorderStatus.COMPLETED, 3)),
                "只有服務中、待取件的訂單可以取消");

        stored("o3", SvcorderStatus.COMPLETED);
        assertBadRequest(
                () ->
                        svc.changeStatus(
                                new StatusRequest<SvcorderStatus>(
                                        "o3", SvcorderStatus.CANCELLED, 3)),
                "只有服務中、待取件的訂單可以取消");
    }

    @Test
    void save_requiresPet() {
        SvcorderEntity e = order(null);
        e.petUid = null;

        assertBadRequest(() -> svc.save(e), "毛孩為必填");
        verify(idNumSvc, never()).getNumAndUpdate(anyString());
    }

    @Test
    void changeStatus_unknownPk_notFound() {
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () ->
                                svc.changeStatus(
                                        new StatusRequest<SvcorderStatus>(
                                                "nope", SvcorderStatus.CANCELLED, 1)));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("找不到此筆訂單資料", ex.getReason());
    }
}
