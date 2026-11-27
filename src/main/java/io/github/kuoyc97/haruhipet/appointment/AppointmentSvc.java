package io.github.kuoyc97.haruhipet.appointment;

import io.github.kuoyc97.haruhipet.appointment.quote.AppointmentItemEntity;
import io.github.kuoyc97.haruhipet.basicsvc.BasicsvcEntity;
import io.github.kuoyc97.haruhipet.basicsvc.BasicsvcRepository;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.extrasvc.ExtrasvcEntity;
import io.github.kuoyc97.haruhipet.extrasvc.ExtrasvcRepository;
import io.github.kuoyc97.haruhipet.idnum.IdNumSvc;
import io.github.kuoyc97.haruhipet.pet.PetEntity;
import io.github.kuoyc97.haruhipet.pet.PetRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 預約存檔規則見前端 repo docs/specs/appointment/appointment.dbml 的 Table Note：違反一律 400，訊息給使用者看。 */
@Service
public class AppointmentSvc {

    private final AppointmentRepository repository;
    private final IdNumSvc idNumSvc;
    private final PetRepository petRepository;
    private final BasicsvcRepository basicsvcRepository;
    private final ExtrasvcRepository extrasvcRepository;
    private final EntityManager entityManager;

    public AppointmentSvc(
            AppointmentRepository repository,
            IdNumSvc idNumSvc,
            PetRepository petRepository,
            BasicsvcRepository basicsvcRepository,
            ExtrasvcRepository extrasvcRepository,
            EntityManager entityManager) {
        this.repository = repository;
        this.idNumSvc = idNumSvc;
        this.petRepository = petRepository;
        this.basicsvcRepository = basicsvcRepository;
        this.extrasvcRepository = extrasvcRepository;
        this.entityManager = entityManager;
    }

    public AppointmentEntity create() {
        AppointmentEntity entity = new AppointmentEntity();
        entity.status = AppointmentStatus.BOOKED;
        entity.svcPlace = "S";
        entity.apptDate = LocalDate.now();
        return entity;
    }

    /** 載入單筆；查無資料回 404。 */
    public AppointmentEntity get(String pk) {
        return repository.findById(pk).orElseThrow(() -> notFound("找不到此筆預約資料"));
    }

    @Transactional
    public AppointmentEntity save(AppointmentEntity entity) {
        AppointmentEntity existing =
                entity.pk == null
                        ? null
                        : repository.findById(entity.pk).orElseThrow(() -> notFound("找不到此筆預約資料"));

        normalize(entity);
        // 狀態只能由 /status 或開單變更，存檔一律沿用
        entity.status = existing == null ? AppointmentStatus.BOOKED : existing.status;

        if (existing != null
                && existing.status != AppointmentStatus.BOOKED
                && !onlyRmkChanged(existing, entity)) {
            throw bad("預約狀態不是「已預約」，只可修改備註");
        }
        validateMain(entity);
        validateItems(entity, existing);

        if (existing == null) {
            entity.appointmentId = "A" + String.format("%05d", idNumSvc.getNumAndUpdate("A"));
        } else {
            entity.appointmentId = existing.appointmentId;
        }

        boolean forceVersionIncrement =
                existing != null
                        && !itemSignatures(existing.items).equals(itemSignatures(entity.items));

        BaseEntity.keepStoredTimestamps(entity, existing);
        AppointmentEntity saved = repository.saveAndFlush(entity);
        if (forceVersionIncrement) {
            entityManager.lock(saved, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
            entityManager.flush();
        }
        return saved;
    }

    /**
     * 人工切換狀態：BOOKED → CANCELLED／NO_SHOW；CANCELLED／NO_SHOW → BOOKED（限 apptDate >= 今日）。 BOOKED →
     * ARRIVED 只能由從預約開單觸發，不經此方法。
     */
    @Transactional
    public AppointmentEntity changeStatus(StatusRequest<AppointmentStatus> request) {
        AppointmentEntity entity =
                repository.findById(request.pk()).orElseThrow(() -> notFound("找不到此筆預約資料"));
        if (!entity.getVer().equals(request.ver())) {
            throw new ObjectOptimisticLockingFailureException(
                    AppointmentEntity.class, request.pk());
        }

        AppointmentStatus from = entity.status;
        AppointmentStatus to = request.status();
        boolean allowed =
                switch (to) {
                    case CANCELLED, NO_SHOW -> from == AppointmentStatus.BOOKED;
                    case BOOKED ->
                            from == AppointmentStatus.CANCELLED
                                    || from == AppointmentStatus.NO_SHOW;
                    case ARRIVED -> false;
                };
        if (!allowed) {
            throw bad(
                    to == AppointmentStatus.ARRIVED
                            ? "「已到店」只能由開單產生"
                            : "預約狀態為「" + label(from) + "」，不可改為「" + label(to) + "」");
        }
        if (to == AppointmentStatus.BOOKED && entity.apptDate.isBefore(LocalDate.now())) {
            throw bad("預約日期已過，不可恢復預約");
        }

        entity.status = to;
        return repository.saveAndFlush(entity);
    }

    // ---------------------------------------------------------------- 主表

    /** 唯讀關聯物件帶回的 pk 補到參照欄位；子表沒帶視為空並補上 parent。 */
    private void normalize(AppointmentEntity entity) {
        if (entity.pet != null && entity.pet.pk != null) {
            entity.petUid = entity.pet.pk;
        }
        if (entity.address != null && entity.address.isBlank()) {
            entity.address = null;
        }
        if (entity.items == null) {
            entity.items = new ArrayList<>();
        }
        for (AppointmentItemEntity item : entity.items) {
            item.appointment = entity;
            if (item.basicsvc != null && item.basicsvc.pk != null) {
                item.basicsvcUid = item.basicsvc.pk;
            }
            if (item.extrasvc != null && item.extrasvc.pk != null) {
                item.extrasvcUid = item.extrasvc.pk;
            }
        }
    }

    private boolean onlyRmkChanged(AppointmentEntity existing, AppointmentEntity entity) {
        return Objects.equals(existing.petUid, entity.petUid)
                && Objects.equals(existing.apptDate, entity.apptDate)
                && Objects.equals(existing.apptTime, entity.apptTime)
                && Objects.equals(existing.svcPlace, entity.svcPlace)
                && Objects.equals(existing.address, entity.address)
                && sameDecimal(existing.km, entity.km)
                && Objects.equals(existing.estMin, entity.estMin)
                && itemSignatures(existing.items).equals(itemSignatures(entity.items));
    }

    /** 單欄位格式（必填、長度、範圍、選項值）由 AppointmentEntity 的驗證註解負責，這裡只檢查業務規則。 */
    private void validateMain(AppointmentEntity entity) {
        // petUid 由 normalize() 從唯讀的 pet 物件帶入，請求當下可能為空，故不用驗證註解
        if (entity.petUid == null || entity.petUid.isBlank()) {
            throw bad("毛孩為必填");
        }
        // 先檢查再存檔，否則 FK 違規只會回籠統的「請求內容有誤」
        if (!petRepository.existsById(entity.petUid)) {
            throw bad("找不到所選毛孩");
        }
        if ("H".equals(entity.svcPlace) && entity.address == null) {
            throw bad("到府服務時，到府地址為必填");
        }
    }

    // ---------------------------------------------------------------- 服務項目

    private void validateItems(AppointmentEntity entity, AppointmentEntity existing) {
        Set<String> owned =
                existing == null
                        ? Set.of()
                        : existing.items.stream().map(i -> i.pk).collect(Collectors.toSet());
        if (entity.items.isEmpty()) {
            return;
        }
        PetEntity pet = petRepository.findById(entity.petUid).orElseThrow(() -> bad("找不到所選毛孩"));

        for (int n = 0; n < entity.items.size(); n++) {
            AppointmentItemEntity item = entity.items.get(n);
            // 畫面明細依類型排序，與送出順序不同，訊息不寫筆數，改以服務名稱指出是哪一筆
            String row = "服務項目";
            if (item.pk != null && !owned.contains(item.pk)) {
                throw bad(row + "不屬於此預約，請重新載入後再試");
            }
            String speciesUid;
            String label;
            if ("BASIC".equals(item.svcType)) {
                if (item.basicsvcUid == null || item.extrasvcUid != null) {
                    throw bad(row + "為基本服務，須選擇基本服務且不可選加價服務");
                }
                BasicsvcEntity svc =
                        basicsvcRepository
                                .findById(item.basicsvcUid)
                                .orElseThrow(() -> bad(row + "找不到所選基本服務"));
                speciesUid = svc.speciesUid;
                label = row + "「" + svc.name + "」";
            } else if ("EXTRA".equals(item.svcType)) {
                if (item.extrasvcUid == null || item.basicsvcUid != null) {
                    throw bad(row + "為加價服務，須選擇加價服務且不可選基本服務");
                }
                ExtrasvcEntity svc =
                        extrasvcRepository
                                .findById(item.extrasvcUid)
                                .orElseThrow(() -> bad(row + "找不到所選加價服務"));
                speciesUid = svc.speciesUid;
                label = row + "「" + svc.name + "」";
            } else {
                throw bad(row + "的服務類型不正確");
            }
            if (!Objects.equals(speciesUid, pet.speciesUid)) {
                throw bad(label + "與毛孩的物種不同");
            }
        }
    }

    /** 子表沒有 @Version，以內容比對決定要不要強制主表版號遞增，也用於鎖定時判斷有無變更。 */
    private List<String> itemSignatures(List<AppointmentItemEntity> items) {
        return items.stream()
                .map(i -> i.pk + "|" + i.svcType + "|" + i.basicsvcUid + "|" + i.extrasvcUid)
                .sorted()
                .toList();
    }

    private boolean sameDecimal(BigDecimal a, BigDecimal b) {
        return a == null ? b == null : b != null && a.compareTo(b) == 0;
    }

    private String label(AppointmentStatus status) {
        return switch (status) {
            case BOOKED -> "已預約";
            case ARRIVED -> "已到店";
            case CANCELLED -> "取消";
            case NO_SHOW -> "未到";
        };
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    /** 要操作的那筆資料（request 的 pk）不存在；request 中參照的資料不存在用 bad()。 */
    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
