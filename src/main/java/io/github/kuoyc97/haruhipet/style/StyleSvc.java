package io.github.kuoyc97.haruhipet.style;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.species.SpeciesRepository;
import io.github.kuoyc97.haruhipet.style.quote.StyleItemEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 造型存檔規則見前端 repo docs/specs/style/style.dbml 的 Table Note：違反一律 400，訊息給使用者看。 */
@Service
public class StyleSvc {

    private final StyleRepository repository;
    private final SpeciesRepository speciesRepository;
    private final EntityManager entityManager;
    private final JdbcTemplate jdbc;

    public StyleSvc(
            StyleRepository repository,
            SpeciesRepository speciesRepository,
            EntityManager entityManager,
            JdbcTemplate jdbc) {
        this.repository = repository;
        this.speciesRepository = speciesRepository;
        this.entityManager = entityManager;
        this.jdbc = jdbc;
    }

    public StyleEntity create() {
        StyleEntity entity = new StyleEntity();
        entity.isMulti = "N";
        entity.seq = 0;
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    /** 載入單筆；查無資料回 404。 */
    public StyleEntity get(String pk) {
        return repository.findById(pk).orElseThrow(() -> notFound("找不到此筆造型部位資料"));
    }

    @Transactional
    public StyleEntity save(StyleEntity entity) {
        StyleEntity existing =
                entity.pk == null
                        ? null
                        : repository.findById(entity.pk).orElseThrow(() -> notFound("找不到此筆造型部位資料"));

        validateMain(entity, existing);
        normalizeItems(entity);
        validateItems(entity, existing);

        boolean forceVersionIncrement =
                existing != null && itemsChanged(existing.items, entity.items);

        BaseEntity.keepStoredTimestamps(entity, existing);
        StyleEntity saved = repository.saveAndFlush(entity);
        if (forceVersionIncrement) {
            entityManager.lock(saved, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
            entityManager.flush();
        }
        return saved;
    }

    @Transactional
    public StyleEntity changeStatus(StatusRequest<ActiveStatus> request) {
        StyleEntity entity =
                repository.findById(request.pk()).orElseThrow(() -> notFound("找不到此筆造型部位資料"));
        if (!entity.getVer().equals(request.ver())) {
            throw new ObjectOptimisticLockingFailureException(StyleEntity.class, request.pk());
        }
        entity.status = request.status();
        return repository.saveAndFlush(entity);
    }

    // ---------------------------------------------------------------- 主表驗證

    /** 單欄位格式（必填、長度、Y/N）由 StyleEntity 的驗證註解負責，這裡只檢查業務規則。 */
    private void validateMain(StyleEntity entity, StyleEntity existing) {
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
                                throw bad("同種類已有同名部位「" + other.name + "」");
                            }
                        });
    }

    /** 主表沒帶的子表視為空；子表 parent 由 Jackson 反向參照帶入，這裡補上避免漏接。 */
    private void normalizeItems(StyleEntity entity) {
        if (entity.items == null) {
            entity.items = new ArrayList<>();
        }
        entity.items.forEach(i -> i.style = entity);
    }

    // ---------------------------------------------------------------- 選項驗證

    private void validateItems(StyleEntity entity, StyleEntity existing) {
        List<StyleItemEntity> current = existing == null ? List.of() : existing.items;
        Set<String> owned = current.stream().map(i -> i.pk).collect(Collectors.toSet());
        Set<String> names = new HashSet<>();

        for (StyleItemEntity item : entity.items) {
            if (item.pk != null && !owned.contains(item.pk)) {
                throw bad("選項資料不屬於此部位，請重新載入後再試");
            }
            if (!names.add(item.name)) {
                throw bad("同部位已有同名選項「" + item.name + "」");
            }
        }

        rejectReferencedDeletes(current, entity.items);
    }

    /** 原有選項不在這次送來的清單中即視為刪除；已被訂單使用者回 400 並指出是哪一個。 */
    private void rejectReferencedDeletes(
            List<StyleItemEntity> current, List<StyleItemEntity> incoming) {
        Set<String> keep =
                incoming.stream()
                        .map(i -> i.pk)
                        .filter(Objects::nonNull)
                        .collect(Collectors.toSet());
        for (StyleItemEntity row : current) {
            if (keep.contains(row.pk)) {
                continue;
            }
            Integer count =
                    jdbc.queryForObject(
                            "select count(*) from svcorder_style where styleitemuid = ?",
                            Integer.class,
                            row.pk);
            if (count != null && count > 0) {
                throw bad("選項「" + row.name + "」已被訂單使用，無法刪除，請改設停用");
            }
        }
    }

    /** 子表沒有 @Version，比對現有與送來的內容，決定要不要強制主表版號遞增。 */
    private boolean itemsChanged(List<StyleItemEntity> current, List<StyleItemEntity> incoming) {
        if (current.size() != incoming.size()) {
            return true;
        }
        Map<String, String> byPk = new HashMap<>();
        current.forEach(i -> byPk.put(i.pk, signature(i)));
        for (StyleItemEntity i : incoming) {
            if (i.pk == null || !Objects.equals(byPk.get(i.pk), signature(i))) {
                return true;
            }
        }
        return false;
    }

    private String signature(StyleItemEntity i) {
        return i.name + "|" + i.seq + "|" + i.status;
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    /** 要操作的那筆資料（request 的 pk）不存在；request 中參照的資料不存在用 bad()。 */
    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
