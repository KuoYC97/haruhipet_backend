package io.github.kuoyc97.haruhipet.homevisit;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** 到府費率存檔規則見前端 repo docs/specs/homevisit/homevisit.dbml 的 Table Note：違反一律 400，訊息給使用者看。 */
@Service
public class HomevisitSvc {

    private final HomevisitRepository repository;

    public HomevisitSvc(HomevisitRepository repository) {
        this.repository = repository;
    }

    public HomevisitEntity create() {
        HomevisitEntity entity = new HomevisitEntity();
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    /** 載入單筆；查無資料回 404。 */
    public HomevisitEntity get(String pk) {
        return repository.findById(pk).orElseThrow(() -> notFound("找不到此筆到府費率資料"));
    }

    @Transactional
    public HomevisitEntity save(HomevisitEntity entity) {
        HomevisitEntity existing =
                entity.pk == null
                        ? null
                        : repository.findById(entity.pk).orElseThrow(() -> notFound("找不到此筆到府費率資料"));
        validate(entity);
        if (entity.status == ActiveStatus.ACTIVE) {
            rejectOverlap(entity);
        }
        BaseEntity.keepStoredTimestamps(entity, existing);
        return repository.saveAndFlush(entity);
    }

    @Transactional
    public HomevisitEntity changeStatus(StatusRequest<ActiveStatus> request) {
        HomevisitEntity entity =
                repository.findById(request.pk()).orElseThrow(() -> notFound("找不到此筆到府費率資料"));
        if (!entity.getVer().equals(request.ver())) {
            throw new ObjectOptimisticLockingFailureException(HomevisitEntity.class, request.pk());
        }
        if (request.status() == ActiveStatus.ACTIVE) {
            rejectOverlap(entity);
        }
        entity.status = request.status();
        return repository.saveAndFlush(entity);
    }

    /** 單欄位格式（必填、範圍、小數位）由 HomevisitEntity 的驗證註解負責，這裡只檢查跨欄位規則。 */
    private void validate(HomevisitEntity entity) {
        if (entity.kmMin != null
                && entity.kmMax != null
                && entity.kmMin.compareTo(entity.kmMax) > 0) {
            throw bad("距離下限不可大於上限");
        }
    }

    /** 與其他啟用列的距離區間（含端點）不可重疊；允許有空隙。 */
    private void rejectOverlap(HomevisitEntity entity) {
        for (HomevisitEntity other : repository.findByStatus(ActiveStatus.ACTIVE)) {
            if (other.pk.equals(entity.pk)) {
                continue;
            }
            if (entity.kmMin.compareTo(other.kmMax) <= 0
                    && other.kmMin.compareTo(entity.kmMax) <= 0) {
                throw bad("距離區間「" + range(entity) + "」與啟用中的「" + range(other) + "」重疊");
            }
        }
    }

    private String range(HomevisitEntity e) {
        return e.kmMin.toPlainString() + "～" + e.kmMax.toPlainString() + " km";
    }

    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    /** 要操作的那筆資料（request 的 pk）不存在；request 中參照的資料不存在用 bad()。 */
    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }
}
