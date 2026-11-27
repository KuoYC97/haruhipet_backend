package io.github.kuoyc97.haruhipet.code;

import io.github.kuoyc97.haruhipet.code.quote.ItemEntity;
import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CodeSvc {

    private final CodeRepository repository;
    private final EntityManager entityManager;

    public CodeSvc(CodeRepository repository, EntityManager entityManager) {
        this.repository = repository;
        this.entityManager = entityManager;
    }

    public CodeEntity create() {
        CodeEntity entity = new CodeEntity();
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    /** 載入單筆；查無資料回 404。 */
    public CodeEntity get(String pk) {
        return repository
                .findById(pk)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到此筆資料"));
    }

    @Transactional
    public CodeEntity save(CodeEntity entity) {
        Optional<CodeEntity> existing = repository.findByCodeId(entity.codeId);
        if (existing.isPresent() && !existing.get().pk.equals(entity.pk)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "類別代碼重複");
        }
        if (entity.items != null) {
            Set<String> seen = new HashSet<>();
            for (ItemEntity item : entity.items) {
                if (!seen.add(item.codeItemId)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "同一類別內代碼重複");
                }
            }
        }

        // 編輯時先確認這筆存在：查無資料回 404，不讓 merge 失敗變成誤導的 409
        CodeEntity stored = entity.pk == null ? null : get(entity.pk);
        boolean forceVersionIncrement =
                stored != null && hasItemChanges(stored.items, entity.items);
        BaseEntity.keepStoredTimestamps(entity, stored);

        CodeEntity saved = repository.saveAndFlush(entity);
        if (forceVersionIncrement) {
            entityManager.lock(saved, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
            entityManager.flush();
        }
        return saved;
    }

    /** 明細（code_item）不像主表有 @Version，比對現有明細與這次送來的明細是否真的有差異，決定要不要強制主表版號遞增。 */
    private boolean hasItemChanges(List<ItemEntity> existingItems, List<ItemEntity> incomingItems) {
        List<ItemEntity> incoming = incomingItems == null ? List.of() : incomingItems;
        if (existingItems.size() != incoming.size()) {
            return true;
        }
        Map<String, ItemEntity> existingByPk =
                existingItems.stream().collect(Collectors.toMap(item -> item.pk, item -> item));
        for (ItemEntity item : incoming) {
            ItemEntity match = existingByPk.get(item.pk);
            if (match == null
                    || !Objects.equals(match.codeItemId, item.codeItemId)
                    || !Objects.equals(match.name, item.name)
                    || !Objects.equals(match.seq, item.seq)
                    || match.status != item.status) {
                return true;
            }
        }
        return false;
    }

    @Transactional
    public CodeEntity changeStatus(StatusRequest<ActiveStatus> request) {
        CodeEntity entity =
                repository
                        .findById(request.pk())
                        .orElseThrow(
                                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到此筆資料"));
        if (!entity.getVer().equals(request.ver())) {
            throw new ObjectOptimisticLockingFailureException(CodeEntity.class, request.pk());
        }
        entity.status = request.status();
        return repository.saveAndFlush(entity);
    }
}
