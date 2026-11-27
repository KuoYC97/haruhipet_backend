package io.github.kuoyc97.haruhipet.member;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.idnum.IdNumSvc;
import io.github.kuoyc97.haruhipet.member.quote.MemberEmrEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MemberSvc {
    private final MemberRepository repository;
    private final IdNumSvc idNumSvc;
    private final EntityManager entityManager;

    public MemberSvc(MemberRepository repository, IdNumSvc idNumSvc, EntityManager entityManager) {
        this.repository = repository;
        this.idNumSvc = idNumSvc;
        this.entityManager = entityManager;
    }

    public MemberEntity get(String pk) {
        return repository
                .findById(pk)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到此筆資料"));
    }

    public MemberEntity createEntity() {
        MemberEntity entity = new MemberEntity();
        entity.emrs = new ArrayList<MemberEmrEntity>();
        entity.status = ActiveStatus.ACTIVE;

        return entity;
    }

    /**
     * 存檔。新增時自動編號；編輯時先確認這筆存在（查無資料回 404），會員編號沿用原本的，不接受前端改寫。 緊急聯絡人沒有自己的版號，有變動時強制主表版號遞增，讓同時編輯的另一方存檔時回
     * 409，不會互相覆蓋。
     */
    @Transactional
    public MemberEntity save(MemberEntity entity) {
        if (entity.pk == null) {
            entity.memberId = "M" + String.format("%05d", idNumSvc.getNumAndUpdate("M"));
            return repository.saveAndFlush(entity);
        }

        MemberEntity existing = get(entity.pk);
        entity.memberId = existing.memberId;
        boolean emrsChanged = hasEmrChanges(existing.emrs, entity.emrs);

        BaseEntity.keepStoredTimestamps(entity, existing);
        MemberEntity saved = repository.saveAndFlush(entity);
        if (emrsChanged) {
            entityManager.lock(saved, LockModeType.OPTIMISTIC_FORCE_INCREMENT);
            entityManager.flush();
        }
        return saved;
    }

    /** 比對現有與送來的緊急聯絡人是否真的有差異（增、刪、改）。 */
    private boolean hasEmrChanges(List<MemberEmrEntity> existing, List<MemberEmrEntity> incoming) {
        List<MemberEmrEntity> current = existing == null ? List.of() : existing;
        List<MemberEmrEntity> next = incoming == null ? List.of() : incoming;
        if (current.size() != next.size()) {
            return true;
        }
        Map<String, String> byPk = new HashMap<>();
        current.forEach(e -> byPk.put(e.pk, e.name + "|" + e.mobilePhone));
        for (MemberEmrEntity e : next) {
            if (e.pk == null || !Objects.equals(byPk.get(e.pk), e.name + "|" + e.mobilePhone)) {
                return true;
            }
        }
        return false;
    }

    @Transactional
    public MemberEntity changeStatus(StatusRequest<ActiveStatus> request) {
        MemberEntity entity =
                repository
                        .findById(request.pk())
                        .orElseThrow(
                                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到此筆資料"));
        if (!entity.getVer().equals(request.ver())) {
            throw new ObjectOptimisticLockingFailureException(MemberEntity.class, request.pk());
        }
        entity.status = request.status();
        return repository.saveAndFlush(entity);
    }
}
