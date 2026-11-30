package io.github.kuoyc97.haruhipet.menu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.web.AdminInfo;
import io.github.kuoyc97.haruhipet.web.AdminInfoDto;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

/** 選單的存檔與刪除規則（見 menu.dbml Table Note）：選單固定兩層、目錄與頁面互斥、節點代碼唯一且不可變更、有子節點不可刪除。 */
@ExtendWith(MockitoExtension.class)
class MenuSvcTest {

    @Mock private MenuRepository repository;

    @InjectMocks private MenuSvc svc;

    @BeforeEach
    void defaults() {
        // 預設資料庫是空的：沒有同代碼、同路徑、子節點，存檔原樣回傳
        lenient().when(repository.findByNodeId(anyString())).thenReturn(Optional.empty());
        lenient().when(repository.findByPath(anyString())).thenReturn(Optional.empty());
        lenient().when(repository.existsByParentId(anyString())).thenReturn(false);
        lenient()
                .when(repository.saveAndFlush(any(MenuEntity.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static MenuEntity dir(String pk, String nodeId) {
        MenuEntity entity = new MenuEntity();
        entity.pk = pk;
        entity.nodeId = nodeId;
        entity.label = nodeId;
        entity.icon = "folder";
        entity.seq = 0;
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    private static MenuEntity page(String pk, String nodeId, String parentId, String path) {
        MenuEntity entity = dir(pk, nodeId);
        entity.parentId = parentId;
        entity.path = path;
        entity.type = "query";
        return entity;
    }

    private void stored(MenuEntity entity) {
        lenient().when(repository.findById(entity.pk)).thenReturn(Optional.of(entity));
        lenient().when(repository.findByNodeId(entity.nodeId)).thenReturn(Optional.of(entity));
        if (entity.path != null) {
            lenient().when(repository.findByPath(entity.path)).thenReturn(Optional.of(entity));
        }
    }

    private void assertBadRequest(MenuEntity entity, String reason) {
        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.save(entity));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals(reason, ex.getReason());
        verify(repository, never()).saveAndFlush(any());
    }

    // ---------------------------------------------------------------- create

    @Test
    void create_預設啟用且排序為0() {
        MenuEntity entity = svc.create();
        assertEquals(ActiveStatus.ACTIVE, entity.status);
        assertEquals(0, entity.seq);
    }

    // ---------------------------------------------------------------- save

    @Test
    void save_新增第一層目錄() {
        MenuEntity entity = dir(null, "dir_new");
        assertSame(entity, svc.save(entity));
    }

    @Test
    void save_新增掛在第一層目錄底下的頁面() {
        stored(dir("d1", "dir_member"));
        MenuEntity entity = page(null, "root_new", "dir_member", "/new/query");
        assertSame(entity, svc.save(entity));
    }

    @Test
    void save_新增第一層頁面() {
        MenuEntity entity = page(null, "root_new", null, "/new/query");
        assertSame(entity, svc.save(entity));
    }

    @Test
    void save_節點代碼與其他節點重複() {
        stored(dir("d1", "dir_member"));
        assertBadRequest(dir(null, "dir_member"), "節點代碼重複");
    }

    @Test
    void save_修改時不可變更節點代碼() {
        stored(dir("d1", "dir_member"));
        assertBadRequest(dir("d1", "dir_renamed"), "節點代碼不可變更");
    }

    @Test
    void save_修改不存在的節點回404() {
        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.save(dir("nope", "dir_x")));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void save_修改自己且代碼不變可存檔() {
        stored(dir("d1", "dir_member"));
        MenuEntity edited = dir("d1", "dir_member");
        edited.label = "客戶";
        assertSame(edited, svc.save(edited));
    }

    @Test
    void save_路由路徑與其他節點重複() {
        stored(dir("d1", "dir_member"));
        stored(page("p1", "root_member", "dir_member", "/member/query"));
        assertBadRequest(page(null, "root_other", "dir_member", "/member/query"), "路由路徑重複");
    }

    @Test
    void save_目錄節點不可有上層節點() {
        MenuEntity entity = dir(null, "dir_new");
        entity.parentId = "dir_member";
        assertBadRequest(entity, "目錄節點不可有上層節點與頁面型態");
    }

    @Test
    void save_目錄節點不可有頁面型態() {
        MenuEntity entity = dir(null, "dir_new");
        entity.type = "query";
        assertBadRequest(entity, "目錄節點不可有上層節點與頁面型態");
    }

    @Test
    void save_有子節點的目錄不可改為頁面() {
        stored(dir("d1", "dir_member"));
        when(repository.existsByParentId("dir_member")).thenReturn(true);
        assertBadRequest(page("d1", "dir_member", null, "/member/query"), "此節點底下有子節點，不可改為頁面節點");
    }

    @Test
    void save_上層節點不存在() {
        assertBadRequest(page(null, "root_new", "dir_ghost", "/new/query"), "上層節點不存在");
    }

    @Test
    void save_上層節點不可是頁面() {
        stored(page("p1", "root_member", null, "/member/query"));
        assertBadRequest(page(null, "root_new", "root_member", "/new/query"), "上層節點必須是第一層的目錄節點");
    }

    @Test
    void save_上層節點不可是第二層節點_選單固定兩層() {
        MenuEntity secondLevel = dir("d2", "dir_child");
        secondLevel.parentId = "dir_member";
        stored(secondLevel);
        assertBadRequest(page(null, "root_new", "dir_child", "/new/query"), "上層節點必須是第一層的目錄節點");
    }

    // ---------------------------------------------------------------- delete

    @Test
    void delete_無子節點可刪除() {
        stored(page("p1", "root_member", "dir_member", "/member/query"));
        svc.delete("p1");
        verify(repository).deleteById("p1");
    }

    @Test
    void delete_有子節點不可刪除() {
        stored(dir("d1", "dir_member"));
        when(repository.existsByParentId("dir_member")).thenReturn(true);

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.delete("d1"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("此資料有子節點，不得刪除", ex.getReason());
        verify(repository, never()).deleteById(any());
    }

    @Test
    void delete_查無資料回404() {
        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.delete("nope"));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(repository, never()).deleteById(any());
    }

    // ---------------------------------------------------------------- protected account

    @AfterEach
    void clearLogin() {
        AdminInfo.remove();
    }

    private void protect(String account) {
        ReflectionTestUtils.setField(svc, "protectedAccount", account);
    }

    private void loginAs(String account) {
        AdminInfoDto info = new AdminInfoDto();
        info.setAccount(account);
        AdminInfo.set(info);
    }

    private void assertForbidden(Executable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action);
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals("示範帳號不可變更選單設定", ex.getReason());
        verify(repository, never()).saveAndFlush(any());
        verify(repository, never()).deleteById(any());
    }

    @Test
    void save_受保護帳號不可新增或修改() {
        protect("demo");
        loginAs("demo");
        stored(dir("d1", "dir_member"));

        assertForbidden(() -> svc.save(dir(null, "dir_new")));
        assertForbidden(() -> svc.save(dir("d1", "dir_member")));
    }

    @Test
    void delete_受保護帳號不可刪除() {
        protect("demo");
        loginAs("demo");
        stored(page("p1", "root_member", "dir_member", "/member/query"));

        assertForbidden(() -> svc.delete("p1"));
    }

    @Test
    void save_啟用保護時其他帳號可存檔() {
        protect("demo");
        loginAs("boss");
        MenuEntity entity = dir(null, "dir_new");

        assertSame(entity, svc.save(entity));
    }

    @Test
    void delete_未啟用保護時帳號名稱不影響() {
        protect("");
        loginAs("demo");
        stored(page("p1", "root_member", "dir_member", "/member/query"));

        svc.delete("p1");

        verify(repository).deleteById("p1");
    }
}
