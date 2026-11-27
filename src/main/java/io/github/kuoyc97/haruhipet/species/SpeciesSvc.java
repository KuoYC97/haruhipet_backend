package io.github.kuoyc97.haruhipet.species;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.species.quote.CoatEntity;
import io.github.kuoyc97.haruhipet.species.quote.SizeEntity;
import io.github.kuoyc97.haruhipet.species.quote.VarietyEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SpeciesSvc {

    private final SpeciesRepository repository;
    private final EntityManager entityManager;
    private final JdbcTemplate jdbc;

    public SpeciesSvc(
            SpeciesRepository repository, EntityManager entityManager, JdbcTemplate jdbc) {
        this.repository = repository;
        this.entityManager = entityManager;
        this.jdbc = jdbc;
    }

    public SpeciesEntity create() {
        SpeciesEntity entity = new SpeciesEntity();
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    /** 載入單筆；查無資料回 404。 */
    public SpeciesEntity get(String pk) {
        return repository.findById(pk).orElseThrow(() -> notFound("找不到此筆種類資料"));
    }

    @Transactional
    public SpeciesEntity save(SpeciesEntity entity) {
        SpeciesEntity existing =
                entity.pk == null
                        ? null
                        : repository.findById(entity.pk).orElseThrow(() -> notFound("找不到此筆種類資料"));

        validateMain(entity);
        normalizeChildren(entity);
        validateChildren(entity, existing);

        boolean forceVersionIncrement = existing != null && hasChildChanges(existing, entity);

        BaseEntity.keepStoredTimestamps(entity, existing);
        SpeciesEntity saved = repository.saveAndFlush(entity);
        if (forceVersionIncrement) {
            entityManager.lock(saved, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
            entityManager.flush();
        }
        return saved;
    }

    @Transactional
    public SpeciesEntity changeStatus(StatusRequest<ActiveStatus> request) {
        SpeciesEntity entity =
                repository.findById(request.pk()).orElseThrow(() -> notFound("找不到此筆種類資料"));
        if (!entity.getVer().equals(request.ver())) {
            throw new ObjectOptimisticLockingFailureException(SpeciesEntity.class, request.pk());
        }
        entity.status = request.status();
        return repository.saveAndFlush(entity);
    }

    /** 供 pet／basicsvc／extrasvc 存檔時呼叫：所選體型、品種、毛質所屬種類必須等於該筆的 speciesuid。 傳入 null 的選項不檢查。違反回 400。 */
    public void requireSameSpecies(
            String speciesUid, String sizeUid, String varietyUid, String coatUid) {
        requireOption("species_size", sizeUid, speciesUid, "體型");
        requireOption("species_variety", varietyUid, speciesUid, "品種");
        requireOption("species_coat", coatUid, speciesUid, "毛質");
    }

    private void requireOption(String table, String pk, String speciesUid, String label) {
        if (pk == null) {
            return;
        }
        Integer count =
                jdbc.queryForObject(
                        "select count(*) from " + table + " where pk = ? and speciesuid = ?",
                        Integer.class,
                        pk,
                        speciesUid);
        if (count == null || count == 0) {
            throw bad("所選" + label + "不屬於所選物種");
        }
    }

    // ---------------------------------------------------------------- 主表驗證

    /** 單欄位格式（必填、長度、範圍、小數位）由 Entity 驗證註解負責，這裡只檢查業務規則。 */
    private void validateMain(SpeciesEntity entity) {
        repository
                .findBySpeciesId(entity.speciesId)
                .ifPresent(
                        other -> {
                            if (!other.pk.equals(entity.pk)) {
                                throw bad("種類代碼「" + entity.speciesId + "」重複");
                            }
                        });
    }

    /** 主表沒帶的子表視為空；子表 parent 由 Jackson 反向參照帶入，這裡補上避免漏接。 */
    private void normalizeChildren(SpeciesEntity entity) {
        if (entity.sizes == null) {
            entity.sizes = new java.util.ArrayList<>();
        }
        if (entity.varieties == null) {
            entity.varieties = new java.util.ArrayList<>();
        }
        if (entity.coats == null) {
            entity.coats = new java.util.ArrayList<>();
        }
        entity.sizes.forEach(s -> s.species = entity);
        entity.varieties.forEach(v -> v.species = entity);
        entity.coats.forEach(c -> c.species = entity);
    }

    // ---------------------------------------------------------------- 子表驗證

    private void validateChildren(SpeciesEntity entity, SpeciesEntity existing) {
        checkOwnership(entity.sizes, existing == null ? List.of() : existing.sizes, "體型");
        checkOwnership(entity.varieties, existing == null ? List.of() : existing.varieties, "品種");
        checkOwnership(entity.coats, existing == null ? List.of() : existing.coats, "毛質");

        Set<String> sizeNames = new HashSet<>();
        Set<BigDecimal> weights = new HashSet<>();
        for (SizeEntity s : entity.sizes) {
            if (!sizeNames.add(s.name)) {
                throw bad("體型名稱「" + s.name + "」重複");
            }
            if (!weights.add(s.weightMin.stripTrailingZeros())) {
                throw bad("體型「" + s.name + "」的體重下限 " + s.weightMin.toPlainString() + " 與其他體型重複");
            }
        }

        Set<String> coatPks = new HashSet<>();
        Set<String> coatNames = new HashSet<>();
        for (CoatEntity c : entity.coats) {
            if (!coatNames.add(c.name)) {
                throw bad("毛質名稱「" + c.name + "」重複");
            }
            if (c.pk != null) {
                coatPks.add(c.pk);
            }
        }

        rejectSuggestedCoatDeletes(entity, existing);

        Set<String> varietyNames = new HashSet<>();
        for (VarietyEntity v : entity.varieties) {
            if (!varietyNames.add(v.name)) {
                throw bad("品種名稱「" + v.name + "」重複");
            }
            if (v.coattypeUid != null && !coatPks.contains(v.coattypeUid)) {
                throw bad("品種「" + v.name + "」的建議毛質必須是同種類已存檔的毛質");
            }
        }

        if (existing != null) {
            rejectReferencedDeletes(
                    existing.sizes,
                    entity.sizes,
                    "體型",
                    s -> s.name,
                    "pet",
                    "sizeuid",
                    "extrasvc_price",
                    "sizeuid");
            rejectReferencedDeletes(
                    existing.varieties,
                    entity.varieties,
                    "品種",
                    v -> v.name,
                    "pet",
                    "varietyuid",
                    "svcorder_item",
                    "varietyuid");
            rejectReferencedDeletes(
                    existing.coats,
                    entity.coats,
                    "毛質",
                    c -> c.name,
                    "pet",
                    "coattypeuid",
                    "basicsvc_price",
                    "coattypeuid",
                    "extrasvc_price",
                    "coattypeuid");
        }
    }

    /** 送來的子表列若帶 pk，必須是這個種類原有的列，不可搬動其他種類的列。 */
    private <T extends BaseEntity> void checkOwnership(
            List<T> incoming, List<T> current, String label) {
        Set<String> owned = current.stream().map(e -> e.pk).collect(Collectors.toSet());
        for (T row : incoming) {
            if (row.pk != null && !owned.contains(row.pk)) {
                throw bad(label + "資料不屬於此種類，請重新載入後再試");
            }
        }
    }

    /** 要刪除的毛質若仍被送來的品種設為建議毛質，指出是哪個品種。以送來的品種判斷而非查 DB： 同一次存檔清掉品種的建議毛質再刪該毛質是允許的。 */
    private void rejectSuggestedCoatDeletes(SpeciesEntity entity, SpeciesEntity existing) {
        if (existing == null) {
            return;
        }
        Set<String> keep =
                entity.coats.stream()
                        .map(c -> c.pk)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
        for (CoatEntity removed : existing.coats) {
            if (keep.contains(removed.pk)) {
                continue;
            }
            for (VarietyEntity v : entity.varieties) {
                if (removed.pk.equals(v.coattypeUid)) {
                    throw bad("毛質「" + removed.name + "」是品種「" + v.name + "」的建議毛質，無法刪除，請先清除該品種的建議毛質");
                }
            }
        }
    }

    /** 原有列不在這次送來的清單中即視為刪除；被引用者回 400 並指出是哪一筆。 refs 為 (table, column) 成對排列。 */
    private <T extends BaseEntity> void rejectReferencedDeletes(
            List<T> current,
            List<T> incoming,
            String label,
            Function<T, String> nameOf,
            String... refs) {
        Set<String> keep =
                incoming.stream()
                        .map(e -> e.pk)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
        for (T row : current) {
            if (keep.contains(row.pk)) {
                continue;
            }
            for (int i = 0; i < refs.length; i += 2) {
                Integer count =
                        jdbc.queryForObject(
                                "select count(*) from "
                                        + refs[i]
                                        + " where "
                                        + refs[i + 1]
                                        + " = ?",
                                Integer.class,
                                row.pk);
                if (count != null && count > 0) {
                    throw bad(label + "「" + nameOf.apply(row) + "」已被使用，無法刪除，請改設停用");
                }
            }
        }
    }

    /** 子表沒有 @Version，比對現有與送來的內容，決定要不要強制主表版號遞增。 */
    private boolean hasChildChanges(SpeciesEntity existing, SpeciesEntity incoming) {
        return changed(
                        existing.sizes,
                        incoming.sizes,
                        s -> s.name + "|" + s.weightMin + "|" + s.status)
                || changed(
                        existing.varieties,
                        incoming.varieties,
                        v -> v.name + "|" + v.fee + "|" + v.coattypeUid + "|" + v.status)
                || changed(existing.coats, incoming.coats, c -> c.name + "|" + c.status);
    }

    private <T extends BaseEntity> boolean changed(
            List<T> current, List<T> incoming, Function<T, String> sig) {
        if (current.size() != incoming.size()) {
            return true;
        }
        Map<String, String> byPk = new HashMap<>();
        current.forEach(e -> byPk.put(e.pk, sig.apply(e)));
        for (T row : incoming) {
            if (row.pk == null || !Objects.equals(byPk.get(row.pk), sig.apply(row))) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- 工具

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    /** 要操作的那筆資料（request 的 pk）不存在；request 中參照的資料不存在用 bad()。 */
    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
