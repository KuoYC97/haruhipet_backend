package io.github.kuoyc97.haruhipet.admin;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.web.AdminInfo;
import io.github.kuoyc97.haruhipet.web.AdminInfoDto;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminSvc {
    /** BCrypt 只處理前 72 bytes，超過會拋例外，須先擋下。 */
    private static final int PASSWORD_MAX_BYTES = 72;

    /** 密碼最少字數（以字計，中英文都算一個字）；只在新增或修改密碼時檢查，既有密碼不受影響 */
    static final int PASSWORD_MIN_LENGTH = 8;

    private final AdminRepository repository;
    private final PasswordEncoder passwordEncoder;

    /** 帳密公開的帳號（公開示範站使用）；空字串表示不啟用保護。 */
    @Value("${app.protected-account}")
    private String protectedAccount = "";

    public AdminSvc(AdminRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    /** 載入單筆；查無資料回 404。 */
    public AdminEntity get(String pk) {
        return repository
                .findById(pk)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到此筆資料"));
    }

    /** 存檔。帳號不可與其他管理員重複。密碼收到的是明文，雜湊後才存：新增必須填密碼；編輯密碼留空表示不修改，沿用原本的雜湊。 */
    @Transactional
    public AdminEntity save(AdminEntity entity) {
        boolean blank = entity.pwd == null || entity.pwd.isBlank();
        boolean isNew = entity.pk == null || entity.pk.isBlank();

        if (isNew && blank) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "密碼為必填");
        }
        // 編輯時不論有沒有填密碼，都先確認這筆存在（查無資料回 404）
        AdminEntity existing = isNew ? null : get(entity.pk);
        requireUnprotected(existing);
        if (!isNew && entity.status == ActiveStatus.INACTIVE) {
            requireNotCurrentAdmin(entity.pk, "不可停用目前登入的帳號");
            if (existing.status == ActiveStatus.ACTIVE) {
                requireAnotherActiveAdmin(entity.pk);
            }
        }
        if (entity.account != null && accountTakenByOther(entity, isNew)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "帳號已存在，請改用其他帳號");
        }
        if (blank) {
            entity.pwd = existing.pwd;
        } else {
            if (entity.pwd.codePointCount(0, entity.pwd.length()) < PASSWORD_MIN_LENGTH) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "密碼至少 " + PASSWORD_MIN_LENGTH + " 個字");
            }
            if (entity.pwd.getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX_BYTES) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "密碼過長，請縮短後再試");
            }
            entity.pwd = passwordEncoder.encode(entity.pwd);
        }
        BaseEntity.keepStoredTimestamps(entity, existing);
        return repository.saveAndFlush(entity);
    }

    /** 改變狀態：停用目前登入的帳號回 400；版號不符回 409（樂觀鎖）。 */
    @Transactional
    public AdminEntity changeStatus(StatusRequest<ActiveStatus> request) {
        AdminEntity entity = get(request.pk());
        requireUnprotected(entity);
        if (request.status() == ActiveStatus.INACTIVE) {
            requireNotCurrentAdmin(request.pk(), "不可停用目前登入的帳號");
        }
        if (!entity.getVer().equals(request.ver())) {
            throw new ObjectOptimisticLockingFailureException(AdminEntity.class, request.pk());
        }
        if (request.status() == ActiveStatus.INACTIVE && entity.status == ActiveStatus.ACTIVE) {
            requireAnotherActiveAdmin(request.pk());
        }
        entity.status = request.status();
        return repository.saveAndFlush(entity);
    }

    /**
     * 受保護帳號不能變更任何管理員（否則可另建帳號再停用它），其他人也不能變更它；違反回 403。
     *
     * @param target 資料庫內被變更的那筆；新增時為 null
     */
    private void requireUnprotected(AdminEntity target) {
        if (protectedAccount.isBlank()) {
            return;
        }
        AdminInfoDto current = AdminInfo.get();
        if (current != null && protectedAccount.equals(current.getAccount())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "示範帳號不可變更管理員資料");
        }
        if (target != null && protectedAccount.equals(target.account)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "示範帳號受保護，不可變更");
        }
    }

    /** 對自己做會讓自己無法登入的動作（刪除、停用）時擋下，保證至少留下一個可登入的帳號。 以 pk 比對，不受帳號被改名影響；無法確認目前登入者時一律擋下。 */
    private void requireNotCurrentAdmin(String pk, String selfMessage) {
        AdminInfoDto current = AdminInfo.get();
        if (current == null || current.getPk() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "無法確認目前登入者，請重新登入後再試");
        }
        if (pk.equals(current.getPk())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, selfMessage);
        }
    }

    /**
     * 停用或刪除一個啟用中的帳號前，確認之後仍有其他啟用帳號。先鎖住所有啟用帳號再判斷：兩人同時停用對方時， 後執行的那筆會等前一筆結束、看到對方已停用而被擋下，不會兩筆都成功而沒人能登入。
     */
    private void requireAnotherActiveAdmin(String pk) {
        boolean anotherActive =
                repository.lockAllByStatus(ActiveStatus.ACTIVE).stream()
                        .anyMatch(admin -> !admin.pk.equals(pk));
        if (!anotherActive) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "至少需保留一個啟用的管理員");
        }
    }

    private boolean accountTakenByOther(AdminEntity entity, boolean isNew) {
        return isNew
                ? repository.existsByAccount(entity.account)
                : repository.existsByAccountAndPkNot(entity.account, entity.pk);
    }

    /** 刪除單筆；查無資料回 404。刪除目前登入的帳號、或無法確認目前登入者時回 400 （保證至少留下一個可登入的帳號）。以 pk 比對，不受帳號被改名影響。 */
    @Transactional
    public void delete(String pk) {
        AdminEntity entity = get(pk);
        requireUnprotected(entity);
        requireNotCurrentAdmin(pk, "不可刪除目前登入的帳號");
        if (entity.status == ActiveStatus.ACTIVE) {
            requireAnotherActiveAdmin(pk);
        }
        repository.delete(entity);
    }

    public AdminEntity createEntity() {
        AdminEntity newEntity = new AdminEntity();

        newEntity.status = ActiveStatus.ACTIVE;

        return newEntity;
    }
}
