package io.github.kuoyc97.haruhipet.extrasvc;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.extrasvc.quote.ExtrasvcPriceEntity;
import io.github.kuoyc97.haruhipet.idnum.IdNumSvc;
import io.github.kuoyc97.haruhipet.species.SpeciesEntity;
import io.github.kuoyc97.haruhipet.species.SpeciesRepository;
import io.github.kuoyc97.haruhipet.species.SpeciesSvc;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 加價服務存檔規則見前端 repo docs/specs/extrasvc/extrasvc.dbml 的 Table Note：違反一律 400，訊息給使用者看。 */
@Service
public class ExtrasvcSvc {

    private final ExtrasvcRepository repository;
    private final IdNumSvc idNumSvc;
    private final SpeciesSvc speciesSvc;
    private final SpeciesRepository speciesRepository;
    private final EntityManager entityManager;

    public ExtrasvcSvc(
            ExtrasvcRepository repository,
            IdNumSvc idNumSvc,
            SpeciesSvc speciesSvc,
            SpeciesRepository speciesRepository,
            EntityManager entityManager) {
        this.repository = repository;
        this.idNumSvc = idNumSvc;
        this.speciesSvc = speciesSvc;
        this.speciesRepository = speciesRepository;
        this.entityManager = entityManager;
    }

    public ExtrasvcEntity create() {
        ExtrasvcEntity entity = new ExtrasvcEntity();
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    /** 載入單筆；查無資料回 404。 */
    public ExtrasvcEntity get(String pk) {
        return repository.findById(pk).orElseThrow(() -> notFound("找不到此筆加價服務資料"));
    }

    @Transactional
    public ExtrasvcEntity save(ExtrasvcEntity entity) {
        ExtrasvcEntity existing =
                entity.pk == null
                        ? null
                        : repository.findById(entity.pk).orElseThrow(() -> notFound("找不到此筆加價服務資料"));

        validateMain(entity, existing);
        normalizePrices(entity);
        validatePrices(entity, existing);

        if (existing == null) {
            entity.extrasvcId = "E" + String.format("%05d", idNumSvc.getNumAndUpdate("E"));
        } else {
            entity.extrasvcId = existing.extrasvcId;
        }

        boolean forceVersionIncrement =
                existing != null && pricesChanged(existing.prices, entity.prices);

        BaseEntity.keepStoredTimestamps(entity, existing);
        ExtrasvcEntity saved = repository.saveAndFlush(entity);
        if (forceVersionIncrement) {
            entityManager.lock(saved, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
            entityManager.flush();
        }
        return saved;
    }

    @Transactional
    public ExtrasvcEntity changeStatus(StatusRequest<ActiveStatus> request) {
        ExtrasvcEntity entity =
                repository.findById(request.pk()).orElseThrow(() -> notFound("找不到此筆加價服務資料"));
        if (!entity.getVer().equals(request.ver())) {
            throw new ObjectOptimisticLockingFailureException(ExtrasvcEntity.class, request.pk());
        }
        entity.status = request.status();
        return repository.saveAndFlush(entity);
    }

    // ---------------------------------------------------------------- 主表驗證

    /** 單欄位格式（必填、長度、範圍、小數位、計價單位值）由 Entity 驗證註解負責，這裡只檢查業務規則。 */
    private void validateMain(ExtrasvcEntity entity, ExtrasvcEntity existing) {
        if (!speciesRepository.existsById(entity.speciesUid)) {
            throw bad("找不到所選種類");
        }
        if (existing != null && !existing.speciesUid.equals(entity.speciesUid)) {
            throw bad("適用種類建立後不可修改");
        }
        repository
                .findBySpeciesUidAndName(entity.speciesUid, entity.name)
                .ifPresent(
                        other -> {
                            if (!other.pk.equals(entity.pk)) {
                                throw bad(
                                        "同種類已有同名服務「" + other.name + "」（" + other.extrasvcId + "）");
                            }
                        });
    }

    /** 主表沒帶的子表視為空；空字串視為 null；子表 parent 由 Jackson 反向參照帶入，這裡補上避免漏接。 */
    private void normalizePrices(ExtrasvcEntity entity) {
        if (entity.prices == null) {
            entity.prices = new ArrayList<>();
        }
        for (ExtrasvcPriceEntity p : entity.prices) {
            p.extrasvc = entity;
            p.sizeUid = blankToNull(p.sizeUid);
            p.coattypeUid = blankToNull(p.coattypeUid);
            p.unit = blankToNull(p.unit);
        }
    }

    // ---------------------------------------------------------------- 定價列驗證

    private void validatePrices(ExtrasvcEntity entity, ExtrasvcEntity existing) {
        Set<String> owned =
                existing == null
                        ? Set.of()
                        : existing.prices.stream().map(p -> p.pk).collect(Collectors.toSet());

        Set<String> dimensions = new HashSet<>();
        for (int i = 0; i < entity.prices.size(); i++) {
            ExtrasvcPriceEntity p = entity.prices.get(i);
            if (p.pk != null && !owned.contains(p.pk)) {
                throw bad("定價資料不屬於此服務，請重新載入後再試");
            }
            if ((p.unit == null) != (p.unitQty == null)) {
                throw bad(priceLabel(entity.speciesUid, p) + "的計價單位與單位量須同時填寫或同時留空");
            }
            if (!dimensions.add(p.sizeUid + "|" + p.coattypeUid)) {
                throw bad(priceLabel(entity.speciesUid, p) + "與其他定價列重複");
            }
            speciesSvc.requireSameSpecies(entity.speciesUid, p.sizeUid, null, p.coattypeUid);
        }

        requireSameShape(entity.prices, p -> p.sizeUid, "體型");
        requireSameShape(entity.prices, p -> p.coattypeUid, "毛質");
        requireSameShape(entity.prices, p -> p.unit, "計價單位");
    }

    /** 畫面定價列依體型、毛質排序，與送出順序不同，訊息不寫筆數，改以體型與毛質名稱指出是哪一列。 只在組錯誤訊息時查詢一次種類，不影響正常存檔。 */
    private String priceLabel(String speciesUid, ExtrasvcPriceEntity p) {
        SpeciesEntity species = speciesRepository.findById(speciesUid).orElse(null);
        List<String> parts = new ArrayList<>();
        if (p.sizeUid != null) {
            parts.add(
                    "體型 " + nameOf(species == null ? null : species.sizes, s -> s.name, p.sizeUid));
        }
        if (p.coattypeUid != null) {
            parts.add(
                    "毛質 "
                            + nameOf(
                                    species == null ? null : species.coats,
                                    c -> c.name,
                                    p.coattypeUid));
        }
        return "定價列「" + (parts.isEmpty() ? "不分體型毛質" : String.join("／", parts)) + "」";
    }

    /** 查無對應列時退回顯示 pk，訊息仍可追查。 */
    private <T extends BaseEntity> String nameOf(
            List<T> rows, Function<T, String> name, String pk) {
        return rows == null
                ? pk
                : rows.stream().filter(r -> pk.equals(r.pk)).findFirst().map(name).orElse(pk);
    }

    /** 同一項目下各列的某個維度須全填或全空，查價時才保證至多命中一列。 */
    private void requireSameShape(
            List<ExtrasvcPriceEntity> prices,
            Function<ExtrasvcPriceEntity, Object> field,
            String label) {
        long filled = prices.stream().filter(p -> field.apply(p) != null).count();
        if (filled != 0 && filled != prices.size()) {
            throw bad("同一服務的定價列「" + label + "」須全部填寫或全部留空");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    /** 子表沒有 @Version，比對現有與送來的內容，決定要不要強制主表版號遞增。 */
    private boolean pricesChanged(
            List<ExtrasvcPriceEntity> current, List<ExtrasvcPriceEntity> incoming) {
        if (current.size() != incoming.size()) {
            return true;
        }
        Map<String, String> byPk = new HashMap<>();
        current.forEach(p -> byPk.put(p.pk, signature(p)));
        for (ExtrasvcPriceEntity p : incoming) {
            if (p.pk == null || !Objects.equals(byPk.get(p.pk), signature(p))) {
                return true;
            }
        }
        return false;
    }

    private String signature(ExtrasvcPriceEntity p) {
        return p.sizeUid
                + "|"
                + p.coattypeUid
                + "|"
                + p.unit
                + "|"
                + strip(p.unitQty)
                + "|"
                + strip(p.price);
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
