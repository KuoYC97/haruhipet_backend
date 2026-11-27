package io.github.kuoyc97.haruhipet.basicsvc;

import io.github.kuoyc97.haruhipet.basicsvc.quote.BasicsvcPriceEntity;
import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.idnum.IdNumSvc;
import io.github.kuoyc97.haruhipet.species.SpeciesRepository;
import io.github.kuoyc97.haruhipet.species.SpeciesSvc;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 基本服務存檔規則見前端 repo docs/specs/basicsvc/basicsvc.dbml 的 Table Note：違反一律 400，訊息給使用者看。 */
@Service
public class BasicsvcSvc {

    private final BasicsvcRepository repository;
    private final IdNumSvc idNumSvc;
    private final SpeciesSvc speciesSvc;
    private final SpeciesRepository speciesRepository;
    private final EntityManager entityManager;

    public BasicsvcSvc(
            BasicsvcRepository repository,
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

    public BasicsvcEntity create() {
        BasicsvcEntity entity = new BasicsvcEntity();
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    /** 載入單筆；查無資料回 404。 */
    public BasicsvcEntity get(String pk) {
        return repository.findById(pk).orElseThrow(() -> notFound("找不到此筆基本服務資料"));
    }

    @Transactional
    public BasicsvcEntity save(BasicsvcEntity entity) {
        BasicsvcEntity existing =
                entity.pk == null
                        ? null
                        : repository.findById(entity.pk).orElseThrow(() -> notFound("找不到此筆基本服務資料"));

        validateMain(entity, existing);
        normalizePrices(entity);
        validatePrices(entity, existing);

        if (existing == null) {
            entity.basicsvcId = "B" + String.format("%05d", idNumSvc.getNumAndUpdate("B"));
        } else {
            entity.basicsvcId = existing.basicsvcId;
        }

        boolean forceVersionIncrement =
                existing != null && pricesChanged(existing.prices, entity.prices);

        BaseEntity.keepStoredTimestamps(entity, existing);
        BasicsvcEntity saved = repository.saveAndFlush(entity);
        if (forceVersionIncrement) {
            entityManager.lock(saved, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
            entityManager.flush();
        }
        return saved;
    }

    @Transactional
    public BasicsvcEntity changeStatus(StatusRequest<ActiveStatus> request) {
        BasicsvcEntity entity =
                repository.findById(request.pk()).orElseThrow(() -> notFound("找不到此筆基本服務資料"));
        if (!entity.getVer().equals(request.ver())) {
            throw new ObjectOptimisticLockingFailureException(BasicsvcEntity.class, request.pk());
        }
        entity.status = request.status();
        return repository.saveAndFlush(entity);
    }

    // ---------------------------------------------------------------- 主表驗證

    /** 單欄位格式（必填、長度、範圍、小數位）由 Entity 驗證註解負責，這裡只檢查業務規則。 */
    private void validateMain(BasicsvcEntity entity, BasicsvcEntity existing) {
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
                                        "同種類已有同名服務「" + other.name + "」（" + other.basicsvcId + "）");
                            }
                        });
    }

    /** 主表沒帶的子表視為空；子表 parent 由 Jackson 反向參照帶入，這裡補上避免漏接。 */
    private void normalizePrices(BasicsvcEntity entity) {
        if (entity.prices == null) {
            entity.prices = new ArrayList<>();
        }
        entity.prices.forEach(p -> p.basicsvc = entity);
    }

    // ---------------------------------------------------------------- 定價列驗證

    private void validatePrices(BasicsvcEntity entity, BasicsvcEntity existing) {
        Set<String> owned =
                existing == null
                        ? Set.of()
                        : existing.prices.stream().map(p -> p.pk).collect(Collectors.toSet());

        for (BasicsvcPriceEntity p : entity.prices) {
            if (p.pk != null && !owned.contains(p.pk)) {
                throw bad("定價資料不屬於此服務，請重新載入後再試");
            }
            String label = "定價列「" + range(p) + "」";
            if (p.weightMin.compareTo(p.weightMax) > 0) {
                throw bad(label + "的體重下限不可大於上限");
            }
            speciesSvc.requireSameSpecies(entity.speciesUid, null, null, p.coattypeUid);
        }

        rejectOverlaps(entity.prices);
    }

    /** 同一毛質下，體重區間（含端點）不可重疊；允許有空隙。 */
    private void rejectOverlaps(List<BasicsvcPriceEntity> prices) {
        Map<String, List<BasicsvcPriceEntity>> byCoat =
                prices.stream().collect(Collectors.groupingBy(p -> p.coattypeUid));
        for (List<BasicsvcPriceEntity> rows : byCoat.values()) {
            List<BasicsvcPriceEntity> sorted =
                    rows.stream()
                            .sorted(Comparator.comparing((BasicsvcPriceEntity p) -> p.weightMin))
                            .toList();
            for (int i = 1; i < sorted.size(); i++) {
                BasicsvcPriceEntity prev = sorted.get(i - 1);
                BasicsvcPriceEntity cur = sorted.get(i);
                if (prev.weightMax.compareTo(cur.weightMin) >= 0) {
                    throw bad("同一毛質的定價列「" + range(prev) + "」與「" + range(cur) + "」體重區間重疊");
                }
            }
        }
    }

    private String range(BasicsvcPriceEntity p) {
        return plain(p.weightMin) + "～" + plain(p.weightMax) + " kg";
    }

    private String plain(BigDecimal value) {
        return value == null ? "?" : value.toPlainString();
    }

    /** 子表沒有 @Version，比對現有與送來的內容，決定要不要強制主表版號遞增。 */
    private boolean pricesChanged(
            List<BasicsvcPriceEntity> current, List<BasicsvcPriceEntity> incoming) {
        if (current.size() != incoming.size()) {
            return true;
        }
        Map<String, String> byPk = new HashMap<>();
        current.forEach(p -> byPk.put(p.pk, signature(p)));
        for (BasicsvcPriceEntity p : incoming) {
            if (p.pk == null || !Objects.equals(byPk.get(p.pk), signature(p))) {
                return true;
            }
        }
        return false;
    }

    private String signature(BasicsvcPriceEntity p) {
        return p.coattypeUid
                + "|"
                + strip(p.weightMin)
                + "|"
                + strip(p.weightMax)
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
