package io.github.kuoyc97.haruhipet.menu;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.BaseEntity;
import io.github.kuoyc97.haruhipet.web.AdminInfo;
import io.github.kuoyc97.haruhipet.web.AdminInfoDto;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MenuSvc {

    private final MenuRepository repository;

    /** 帳密公開的帳號（公開示範站使用）；空字串表示不啟用保護。 */
    @Value("${app.protected-account}")
    private String protectedAccount = "";

    public MenuSvc(MenuRepository repository) {
        this.repository = repository;
    }

    public MenuEntity create() {
        MenuEntity entity = new MenuEntity();
        entity.status = ActiveStatus.ACTIVE;
        entity.seq = 0;
        return entity;
    }

    public void delete(String pk) {
        requireUnprotectedLogin();
        MenuEntity entity =
                repository
                        .findById(pk)
                        .orElseThrow(
                                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到此筆資料"));

        if (repository.existsByParentId(entity.nodeId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "此資料有子節點，不得刪除");
        }
        repository.deleteById(pk);
    }

    /** 載入單筆；查無資料回 404。 */
    public MenuEntity get(String pk) {
        return repository
                .findById(pk)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到此筆資料"));
    }

    public MenuEntity save(MenuEntity entity) {
        requireUnprotectedLogin();
        checkNodeIdUnique(entity);
        checkNodeIdUnchanged(entity);
        checkPathUnique(entity);
        checkNodeKind(entity);
        checkParent(entity);
        if (entity.pk != null) {
            BaseEntity.keepStoredTimestamps(entity, repository.findById(entity.pk).orElse(null));
        }
        return repository.saveAndFlush(entity);
    }

    /** 選單決定所有人的導覽列，受保護帳號不能新增、修改、刪除；違反回 403。 */
    private void requireUnprotectedLogin() {
        if (protectedAccount.isBlank()) {
            return;
        }
        AdminInfoDto current = AdminInfo.get();
        if (current != null && protectedAccount.equals(current.getAccount())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "示範帳號不可變更選單設定");
        }
    }

    private void checkNodeIdUnique(MenuEntity entity) {
        Optional<MenuEntity> existing = repository.findByNodeId(entity.nodeId);
        if (existing.isPresent() && !existing.get().pk.equals(entity.pk)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "節點代碼重複");
        }
    }

    /** 改動 nodeId 會讓所有以它為 parentId 的子節點失效。 */
    private void checkNodeIdUnchanged(MenuEntity entity) {
        if (entity.pk == null) {
            return;
        }
        MenuEntity original =
                repository
                        .findById(entity.pk)
                        .orElseThrow(
                                () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到此筆資料"));
        if (!original.nodeId.equals(entity.nodeId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "節點代碼不可變更");
        }
    }

    private void checkPathUnique(MenuEntity entity) {
        if (entity.path == null) {
            return;
        }
        Optional<MenuEntity> existing = repository.findByPath(entity.path);
        if (existing.isPresent() && !existing.get().pk.equals(entity.pk)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "路由路徑重複");
        }
    }

    /** path 為 null 即目錄節點，反之為頁面節點。 */
    private void checkNodeKind(MenuEntity entity) {
        if (entity.path == null) {
            if (entity.parentId != null || entity.type != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "目錄節點不可有上層節點與頁面型態");
            }
        } else if (repository.existsByParentId(entity.nodeId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "此節點底下有子節點，不可改為頁面節點");
        }
    }

    /** 選單固定兩層：上層只能是第一層的目錄節點。 */
    private void checkParent(MenuEntity entity) {
        if (entity.parentId == null) {
            return;
        }
        MenuEntity parent =
                repository
                        .findByNodeId(entity.parentId)
                        .orElseThrow(
                                () ->
                                        new ResponseStatusException(
                                                HttpStatus.BAD_REQUEST, "上層節點不存在"));
        if (parent.path != null || parent.parentId != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "上層節點必須是第一層的目錄節點");
        }
    }
}
