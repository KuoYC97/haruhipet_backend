package io.github.kuoyc97.haruhipet.svcorder;

import io.github.kuoyc97.haruhipet.appointment.AppointmentEntity;
import io.github.kuoyc97.haruhipet.appointment.AppointmentRepository;
import io.github.kuoyc97.haruhipet.appointment.AppointmentStatus;
import io.github.kuoyc97.haruhipet.appointment.quote.AppointmentItemEntity;
import io.github.kuoyc97.haruhipet.basicsvc.BasicsvcEntity;
import io.github.kuoyc97.haruhipet.basicsvc.BasicsvcRepository;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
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
import io.github.kuoyc97.haruhipet.style.quote.StyleItemEntity;
import io.github.kuoyc97.haruhipet.svcorder.quote.AppointmentDependEntity;
import io.github.kuoyc97.haruhipet.svcorder.quote.SvcorderItemEntity;
import io.github.kuoyc97.haruhipet.svcorder.quote.SvcorderStyleEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 訂單存檔規則見前端 repo docs/specs/svcorder/svcorder.dbml 的 Table Note：違反一律 400，訊息給使用者看。 */
@Service
public class SvcorderSvc {

    private static final BigDecimal HOMEVISIT_QTY = new BigDecimal("2");

    private final SvcorderRepository repository;
    private final IdNumSvc idNumSvc;
    private final SuggestPriceSvc suggestPriceSvc;
    private final PetRepository petRepository;
    private final AppointmentRepository appointmentRepository;
    private final BasicsvcRepository basicsvcRepository;
    private final ExtrasvcRepository extrasvcRepository;
    private final EntityManager entityManager;

    public SvcorderSvc(
            SvcorderRepository repository,
            IdNumSvc idNumSvc,
            SuggestPriceSvc suggestPriceSvc,
            PetRepository petRepository,
            AppointmentRepository appointmentRepository,
            BasicsvcRepository basicsvcRepository,
            ExtrasvcRepository extrasvcRepository,
            EntityManager entityManager) {
        this.repository = repository;
        this.idNumSvc = idNumSvc;
        this.suggestPriceSvc = suggestPriceSvc;
        this.petRepository = petRepository;
        this.appointmentRepository = appointmentRepository;
        this.basicsvcRepository = basicsvcRepository;
        this.extrasvcRepository = extrasvcRepository;
        this.entityManager = entityManager;
    }

    /** 新增初始值；帶 petUid 時依 Table Note「開單」第 3 項帶出毛孩、飼主、新客標記， 並複製該毛孩最近一筆已結帳訂單的造型。 */
    public SvcorderEntity create(String petUid) {
        SvcorderEntity entity = new SvcorderEntity();
        entity.status = SvcorderStatus.OPEN;
        entity.orderDate = LocalDate.now();
        entity.discount = BigDecimal.ZERO;
        entity.totalAmount = BigDecimal.ZERO;
        entity.isNew = "N";
        if (petUid == null || petUid.isBlank()) {
            return entity;
        }

        PetEntity pet = petRepository.findById(petUid).orElseThrow(() -> bad("找不到所選毛孩"));
        entity.pet = pet;
        entity.petUid = pet.pk;
        entity.member = pet.member;
        entity.memberUid = pet.memberUid;
        entity.isNew =
                repository.existsByMemberUidAndStatus(pet.memberUid, SvcorderStatus.COMPLETED)
                        ? "N"
                        : "Y";
        repository
                .findFirstByPetUidAndStatusOrderByOrderDateDescCreateTimeDesc(
                        pet.pk, SvcorderStatus.COMPLETED)
                .ifPresent(
                        last ->
                                last.styles.forEach(
                                        s -> {
                                            SvcorderStyleEntity copy = new SvcorderStyleEntity();
                                            copy.styleItemUid = s.styleItemUid;
                                            entity.styles.add(copy);
                                        }));
        return entity;
    }

    /** 載入單筆；查無資料回 404。 */
    public SvcorderEntity get(String pk) {
        return repository.findById(pk).orElseThrow(() -> notFound("找不到此筆訂單資料"));
    }

    /** 現場開單與修改；不接受以本方法變更 status、notifyTime、payMethod，totalAmount 由後端重算。 */
    @Transactional
    public SvcorderEntity save(SvcorderEntity entity) {
        return save(entity, null);
    }

    private SvcorderEntity save(SvcorderEntity entity, String appointmentUid) {
        SvcorderEntity existing =
                entity.pk == null
                        ? null
                        : repository.findById(entity.pk).orElseThrow(() -> notFound("找不到此筆訂單資料"));

        normalize(entity);
        if (existing == null) {
            entity.status = SvcorderStatus.OPEN;
            entity.orderDate = LocalDate.now();
            entity.appointmentUid = appointmentUid;
            entity.notifyTime = null;
            entity.payMethod = null;
        } else {
            entity.svcorderId = existing.svcorderId;
            entity.status = existing.status;
            entity.orderDate = existing.orderDate;
            entity.appointmentUid = existing.appointmentUid;
            entity.notifyTime = existing.notifyTime;
            entity.payMethod = existing.payMethod;
            entity.memberUid = existing.memberUid;
        }

        if (existing != null
                && existing.status != SvcorderStatus.OPEN
                && !onlyFreeFieldsChanged(existing, entity)) {
            throw bad("訂單已結帳或取消，只可修改備註與造型");
        }
        if (entity.petUid == null || entity.petUid.isBlank()) {
            throw bad("毛孩為必填");
        }
        PetEntity pet = petRepository.findById(entity.petUid).orElseThrow(() -> bad("找不到所選毛孩"));
        if (existing == null || !existing.petUid.equals(entity.petUid)) {
            if (existing != null && existing.appointmentUid != null) {
                throw bad("從預約開立的訂單不可更換毛孩");
            }
            entity.memberUid = pet.memberUid;
        }
        // 唯讀關聯物件依存檔欄位重新取得，回傳值不沿用前端送來的舊資料（如換毛孩後的飼主）
        entity.pet = pet;
        entity.member = entityManager.find(MemberDependEntity.class, entity.memberUid);
        entity.appointment =
                entity.appointmentUid == null
                        ? null
                        : entityManager.find(AppointmentDependEntity.class, entity.appointmentUid);

        // 單欄位格式（必填、長度、範圍、選項值）由 Entity 驗證註解負責，這裡只檢查業務規則
        validateItems(entity, existing, pet);
        validateStyles(entity, existing, pet);

        BigDecimal itemTotal = itemTotal(entity.items);
        if (entity.discount.compareTo(itemTotal) > 0) {
            throw bad("折扣不可大於明細合計 " + itemTotal.toPlainString());
        }
        entity.totalAmount = itemTotal.subtract(entity.discount);

        if (existing == null) {
            entity.svcorderId = "S" + String.format("%05d", idNumSvc.getNumAndUpdate("S"));
        }

        boolean forceVersionIncrement =
                existing != null
                        && (!itemSignatures(existing.items).equals(itemSignatures(entity.items))
                                || !styleSignatures(existing.styles)
                                        .equals(styleSignatures(entity.styles)));

        BaseEntity.keepStoredTimestamps(entity, existing);
        SvcorderEntity saved = repository.saveAndFlush(entity);
        if (forceVersionIncrement) {
            entityManager.lock(saved, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
            entityManager.flush();
        }
        return saved;
    }

    /**
     * 從預約開單（Table Note「開單」第 1、3、4 項）：預約明細轉為訂單明細並查建議價，到府加到府費， 有基本服務且品種有加費時加品種加費；同一交易內將預約改為 ARRIVED。
     */
    @Transactional
    public SvcorderEntity fromAppointment(SvcorderVerRequest request) {
        AppointmentEntity appt =
                appointmentRepository
                        .findById(request.pk())
                        .orElseThrow(() -> notFound("找不到此筆預約資料"));
        if (!appt.getVer().equals(request.ver())) {
            throw new ObjectOptimisticLockingFailureException(
                    AppointmentEntity.class, request.pk());
        }
        if (appt.status != AppointmentStatus.BOOKED) {
            throw bad("預約狀態不是「已預約」，無法開單");
        }
        if (repository.existsByAppointmentUid(appt.pk)) {
            throw bad("此預約已開過訂單");
        }

        SvcorderEntity order = create(appt.petUid);
        PetEntity pet = order.pet;
        boolean hasBasic = false;
        for (AppointmentItemEntity ai : appt.items) {
            SvcorderItemEntity item = new SvcorderItemEntity();
            item.itemType = ai.svcType;
            item.qty = BigDecimal.ONE;
            if ("BASIC".equals(ai.svcType)) {
                hasBasic = true;
                item.basicsvcUid = ai.basicsvcUid;
                item.price = suggestPriceSvc.basic(pet, ai.basicsvcUid);
            } else {
                item.extrasvcUid = ai.extrasvcUid;
                item.price = suggestPriceSvc.extra(pet, ai.extrasvcUid);
            }
            order.items.add(item);
        }
        BigDecimal fee = suggestPriceSvc.varietyFee(pet);
        if (hasBasic && fee != null) {
            SvcorderItemEntity item = new SvcorderItemEntity();
            item.itemType = "VARIETYFEE";
            item.varietyUid = pet.varietyUid;
            item.price = fee;
            item.qty = BigDecimal.ONE;
            order.items.add(item);
        }
        if ("H".equals(appt.svcPlace)) {
            HomevisitEntity rate = suggestPriceSvc.homevisit(appt.km);
            SvcorderItemEntity item = new SvcorderItemEntity();
            item.itemType = "HOMEVISIT";
            item.homevisitUid = rate == null ? null : rate.pk;
            item.price = rate == null ? null : rate.fee;
            item.qty = HOMEVISIT_QTY;
            order.items.add(item);
        }

        SvcorderEntity saved = save(order, appt.pk);
        appt.status = AppointmentStatus.ARRIVED;
        appointmentRepository.saveAndFlush(appt);
        return saved;
    }

    /** 通知取件：只記第一次。 */
    @Transactional
    public SvcorderEntity notifyPickup(SvcorderVerRequest request) {
        SvcorderEntity entity = load(request.pk(), request.ver());
        if (entity.status != SvcorderStatus.OPEN) {
            throw bad("訂單已結帳或取消，無法通知取件");
        }
        if (entity.notifyTime != null) {
            throw bad("已通知過取件");
        }
        entity.notifyTime = LocalDateTime.now();
        return repository.saveAndFlush(entity);
    }

    /** 結帳（Table Note 存檔檢查第 3 項）：付款方式必填、所有明細須已定價。 */
    @Transactional
    public SvcorderEntity checkout(SvcorderCheckoutRequest request) {
        SvcorderEntity entity = load(request.pk(), request.ver());
        if (entity.status != SvcorderStatus.OPEN) {
            throw bad("訂單已結帳或取消，無法結帳");
        }
        for (int n = 0; n < entity.items.size(); n++) {
            SvcorderItemEntity item = entity.items.get(n);
            if (item.price == null) {
                throw bad("服務明細「" + item.svcName + "」尚未定價");
            }
        }
        entity.payMethod = request.payMethod();
        entity.status = SvcorderStatus.COMPLETED;
        return repository.saveAndFlush(entity);
    }

    /** 只允許 OPEN → CANCELLED；結帳走 checkout。 */
    @Transactional
    public SvcorderEntity changeStatus(StatusRequest<SvcorderStatus> request) {
        SvcorderEntity entity = load(request.pk(), request.ver());
        if (request.status() != SvcorderStatus.CANCELLED || entity.status != SvcorderStatus.OPEN) {
            throw bad("只有服務中、待取件的訂單可以取消");
        }
        entity.status = SvcorderStatus.CANCELLED;
        return repository.saveAndFlush(entity);
    }

    private SvcorderEntity load(String pk, Integer ver) {
        SvcorderEntity entity = repository.findById(pk).orElseThrow(() -> notFound("找不到此筆訂單資料"));
        if (!entity.getVer().equals(ver)) {
            throw new ObjectOptimisticLockingFailureException(SvcorderEntity.class, pk);
        }
        return entity;
    }

    // ---------------------------------------------------------------- 主表

    /** 唯讀關聯物件帶回的 pk 補到參照欄位；子表沒帶視為空並補上 parent。 */
    private void normalize(SvcorderEntity entity) {
        if (entity.pet != null && entity.pet.pk != null) {
            entity.petUid = entity.pet.pk;
        }
        if (entity.discount == null) {
            entity.discount = BigDecimal.ZERO;
        }
        if (entity.items == null) {
            entity.items = new ArrayList<>();
        }
        if (entity.styles == null) {
            entity.styles = new ArrayList<>();
        }
        for (SvcorderItemEntity item : entity.items) {
            item.svcorder = entity;
            if (item.basicsvc != null && item.basicsvc.pk != null) {
                item.basicsvcUid = item.basicsvc.pk;
            }
            if (item.extrasvc != null && item.extrasvc.pk != null) {
                item.extrasvcUid = item.extrasvc.pk;
            }
        }
        entity.styles.forEach(s -> s.svcorder = entity);
    }

    /** 已結帳、取消後只有 rmk 與造型可改。 */
    private boolean onlyFreeFieldsChanged(SvcorderEntity existing, SvcorderEntity entity) {
        return Objects.equals(existing.petUid, entity.petUid)
                && Objects.equals(existing.isNew, entity.isNew)
                && existing.discount.compareTo(entity.discount) == 0
                && itemSignatures(existing.items).equals(itemSignatures(entity.items));
    }

    // ---------------------------------------------------------------- 服務明細

    private void validateItems(SvcorderEntity entity, SvcorderEntity existing, PetEntity pet) {
        Map<String, SvcorderItemEntity> owned = new HashMap<>();
        if (existing != null) {
            existing.items.forEach(i -> owned.put(i.pk, i));
        }
        int varietyFees = 0;

        for (int n = 0; n < entity.items.size(); n++) {
            SvcorderItemEntity item = entity.items.get(n);
            // 畫面明細依類型排序，與送出順序不同，訊息不寫筆數，改以項目名稱指出是哪一筆
            String row = "服務明細";
            if (item.pk != null && !owned.containsKey(item.pk)) {
                throw bad(row + "不屬於此訂單，請重新載入後再試");
            }
            if (item.itemType == null) {
                throw bad(row + "的類型不正確");
            }
            String name =
                    switch (item.itemType) {
                        case "BASIC" -> {
                            requireRefs(item, row, "基本服務", item.basicsvcUid, true);
                            BasicsvcEntity svc =
                                    basicsvcRepository
                                            .findById(item.basicsvcUid)
                                            .orElseThrow(() -> bad(row + "找不到所選基本服務"));
                            requireSpecies(svc.speciesUid, pet, row + "「" + svc.name + "」");
                            yield svc.name;
                        }
                        case "EXTRA" -> {
                            requireRefs(item, row, "加價服務", item.extrasvcUid, true);
                            ExtrasvcEntity svc =
                                    extrasvcRepository
                                            .findById(item.extrasvcUid)
                                            .orElseThrow(() -> bad(row + "找不到所選加價服務"));
                            requireSpecies(svc.speciesUid, pet, row + "「" + svc.name + "」");
                            yield svc.name;
                        }
                        case "VARIETYFEE" -> {
                            requireRefs(item, row, "品種", item.varietyUid, true);
                            varietyFees++;
                            VarietyDependEntity variety =
                                    entityManager.find(VarietyDependEntity.class, item.varietyUid);
                            if (variety == null) {
                                throw bad(row + "找不到所選品種");
                            }
                            yield "品種加費（" + variety.name + "）";
                        }
                        case "HOMEVISIT" -> {
                            requireRefs(item, row, "到府費率", item.homevisitUid, false);
                            if (item.qty == null || item.qty.compareTo(HOMEVISIT_QTY) != 0) {
                                throw bad(row + "為到府費，數量須為 2（來回）");
                            }
                            yield "到府費";
                        }
                        case "ADHOC" -> {
                            requireRefs(item, row, null, null, false);
                            if (item.svcName == null || item.svcName.isBlank()) {
                                throw bad(row + "為臨時費用，名稱為必填");
                            }
                            yield item.svcName;
                        }
                        default -> throw bad(row + "的類型不正確");
                    };

            // 名稱為建立當下的快照：既有列且參照未變時沿用原名稱
            SvcorderItemEntity before = item.pk == null ? null : owned.get(item.pk);
            boolean keepSnapshot =
                    before != null && !"ADHOC".equals(item.itemType) && sameRefs(before, item);
            item.svcName = keepSnapshot ? before.svcName : name;

            // 單位同為快照，不信任前端送來的值：既有列且參照未變時沿用，否則依毛孩查級距；非 EXTRA 與查無級距為 null
            if (keepSnapshot) {
                item.unit = before.unit;
                item.unitQty = before.unitQty;
            } else {
                ExtrasvcPriceEntity tier =
                        "EXTRA".equals(item.itemType)
                                ? suggestPriceSvc.extraPrice(pet, item.extrasvcUid)
                                : null;
                item.unit = tier == null ? null : tier.unit;
                item.unitQty = tier == null ? null : tier.unitQty;
            }
        }
        if (varietyFees > 1) {
            throw bad("品種加費至多一筆");
        }
    }

    /** 類型對應的參照欄位：ref 為該類型使用的欄位，required 為是否必填；其餘參照欄位必須為空。 */
    private void requireRefs(
            SvcorderItemEntity item, String row, String refLabel, String ref, boolean required) {
        if (required && (ref == null || ref.isBlank())) {
            throw bad(row + "須選擇" + refLabel);
        }
        long filled =
                java.util.stream.Stream.of(
                                item.basicsvcUid,
                                item.extrasvcUid,
                                item.varietyUid,
                                item.homevisitUid)
                        .filter(Objects::nonNull)
                        .count();
        if (filled > (ref == null ? 0 : 1)) {
            throw bad(row + "的類型與所選項目不符");
        }
    }

    private void requireSpecies(String speciesUid, PetEntity pet, String label) {
        if (!Objects.equals(speciesUid, pet.speciesUid)) {
            throw bad(label + "與毛孩的物種不同");
        }
    }

    private boolean sameRefs(SvcorderItemEntity a, SvcorderItemEntity b) {
        return Objects.equals(a.itemType, b.itemType)
                && Objects.equals(a.basicsvcUid, b.basicsvcUid)
                && Objects.equals(a.extrasvcUid, b.extrasvcUid)
                && Objects.equals(a.varietyUid, b.varietyUid)
                && Objects.equals(a.homevisitUid, b.homevisitUid);
    }

    /** Σ(price × qty)，未定價的列以 0 計。 */
    private BigDecimal itemTotal(List<SvcorderItemEntity> items) {
        return items.stream()
                .filter(i -> i.price != null)
                .map(i -> i.price.multiply(i.qty))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, java.math.RoundingMode.HALF_UP);
    }

    // ---------------------------------------------------------------- 造型

    private void validateStyles(SvcorderEntity entity, SvcorderEntity existing, PetEntity pet) {
        Set<String> owned = new HashSet<>();
        if (existing != null) {
            existing.styles.forEach(s -> owned.add(s.pk));
        }
        Set<String> seenItems = new HashSet<>();
        Set<String> singleStyles = new HashSet<>();

        for (int n = 0; n < entity.styles.size(); n++) {
            SvcorderStyleEntity s = entity.styles.get(n);
            String row = "造型第 " + (n + 1) + " 筆";
            if (s.pk != null && !owned.contains(s.pk)) {
                throw bad(row + "不屬於此訂單，請重新載入後再試");
            }
            if (s.styleItemUid == null || s.styleItemUid.isBlank()) {
                throw bad(row + "未選擇造型選項");
            }
            StyleItemEntity option = entityManager.find(StyleItemEntity.class, s.styleItemUid);
            if (option == null) {
                throw bad(row + "找不到所選造型選項");
            }
            String label = "造型「" + option.style.name + "－" + option.name + "」";
            if (!Objects.equals(option.style.speciesUid, pet.speciesUid)) {
                throw bad(label + "與毛孩的物種不同");
            }
            if (!seenItems.add(s.styleItemUid)) {
                throw bad(label + "重複選取");
            }
            if ("N".equals(option.style.isMulti) && !singleStyles.add(option.style.pk)) {
                throw bad("造型部位「" + option.style.name + "」只能選一個選項");
            }
        }
    }

    // ---------------------------------------------------------------- 比對

    /** 子表沒有 @Version，以內容比對決定要不要強制主表版號遞增，也用於鎖定時判斷有無變更。 */
    private List<String> itemSignatures(List<SvcorderItemEntity> items) {
        return items.stream()
                .map(
                        i ->
                                String.join(
                                        "|",
                                        i.pk,
                                        i.itemType,
                                        i.basicsvcUid,
                                        i.extrasvcUid,
                                        i.varietyUid,
                                        i.homevisitUid,
                                        "ADHOC".equals(i.itemType) ? i.svcName : null,
                                        strip(i.price),
                                        strip(i.qty)))
                .sorted()
                .toList();
    }

    private List<String> styleSignatures(List<SvcorderStyleEntity> styles) {
        return styles.stream().map(s -> s.pk + "|" + s.styleItemUid).sorted().toList();
    }

    private String strip(BigDecimal value) {
        return value == null ? null : value.stripTrailingZeros().toPlainString();
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    /** 要操作的那筆資料（request 的 pk）不存在；request 中參照的資料不存在用 bad()。 */
    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
