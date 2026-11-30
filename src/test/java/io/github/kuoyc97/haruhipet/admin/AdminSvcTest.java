package io.github.kuoyc97.haruhipet.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import io.github.kuoyc97.haruhipet.web.AdminInfo;
import io.github.kuoyc97.haruhipet.web.AdminInfoDto;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

/**
 * 驗證 AdminSvc 的存檔規則：密碼收明文、雜湊後才存，編輯留空沿用原雜湊； 以及刪除規則：查無資料回 404；刪除目前登入的帳號、或無法確認目前登入者回 400，皆不執行刪除。 登入者以
 * pk 辨識，帳號被改名不影響。
 */
@ExtendWith(MockitoExtension.class)
class AdminSvcTest {

    @Mock private AdminRepository repository;

    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks private AdminSvc svc;

    @AfterEach
    void clearCurrentAdmin() {
        AdminInfo.remove();
    }

    private void loginAs(String pk) {
        AdminInfoDto info = new AdminInfoDto();
        info.setPk(pk);
        AdminInfo.set(info);
    }

    private AdminEntity existing(String pk) {
        AdminEntity entity = new AdminEntity();
        entity.pk = pk;
        when(repository.findById(pk)).thenReturn(Optional.of(entity));
        return entity;
    }

    @Test
    void delete_otherAdmin_deleted() {
        AdminEntity entity = existing("ad2");
        loginAs("ad1");

        svc.delete("ad2");

        verify(repository).delete(entity);
    }

    @Test
    void delete_unknownPk_notFound() {
        loginAs("ad1");

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.delete("nope"));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("找不到此筆資料", ex.getReason());
        verify(repository, never()).delete(any());
    }

    @Test
    void delete_currentLoginAdmin_rejected() {
        existing("ad1");
        loginAs("ad1");

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.delete("ad1"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("不可刪除目前登入的帳號", ex.getReason());
        verify(repository, never()).delete(any());
    }

    @Test
    void delete_currentLoginAdminAfterRenamingAccount_stillRejected() {
        AdminEntity entity = existing("ad1");
        entity.account = "boss2";
        loginAs("ad1");

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.delete("ad1"));

        assertEquals("不可刪除目前登入的帳號", ex.getReason());
        verify(repository, never()).delete(any());
    }

    @Test
    void delete_noCurrentAdmin_rejected() {
        existing("ad2");

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.delete("ad2"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("無法確認目前登入者，請重新登入後再試", ex.getReason());
        verify(repository, never()).delete(any());
    }

    @Test
    void delete_currentAdminWithoutPk_rejected() {
        existing("ad2");
        AdminInfo.set(new AdminInfoDto());

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.delete("ad2"));

        assertEquals("無法確認目前登入者，請重新登入後再試", ex.getReason());
        verify(repository, never()).delete(any());
    }

    // ---------------------------------------------------------------- save

    private AdminEntity incoming(String pk, String pwd) {
        AdminEntity entity = new AdminEntity();
        entity.pk = pk;
        entity.account = "boss";
        entity.name = "店長";
        entity.pwd = pwd;
        return entity;
    }

    private void echoSavedEntity() {
        lenient()
                .when(repository.saveAndFlush(any(AdminEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private void encodeAsHash() {
        when(passwordEncoder.encode(any(CharSequence.class)))
                .thenAnswer(inv -> "HASH(" + inv.getArgument(0) + ")");
    }

    @Test
    void save_newWithoutPassword_rejected() {
        ResponseStatusException blank =
                assertThrows(ResponseStatusException.class, () -> svc.save(incoming(null, " ")));
        ResponseStatusException missing =
                assertThrows(ResponseStatusException.class, () -> svc.save(incoming(null, null)));

        assertEquals(HttpStatus.BAD_REQUEST, blank.getStatusCode());
        assertEquals("密碼為必填", blank.getReason());
        assertEquals("密碼為必填", missing.getReason());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_newWithPassword_storedAsHash() {
        encodeAsHash();
        echoSavedEntity();

        AdminEntity saved = svc.save(incoming(null, "abc12345"));

        assertEquals("HASH(abc12345)", saved.pwd);
    }

    @Test
    void save_editWithBlankPassword_keepsExistingHash() {
        AdminEntity stored = new AdminEntity();
        stored.pk = "ad1";
        stored.pwd = "$2a$10$existing";
        when(repository.findById("ad1")).thenReturn(Optional.of(stored));
        echoSavedEntity();

        AdminEntity saved = svc.save(incoming("ad1", ""));

        assertEquals("$2a$10$existing", saved.pwd);
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void save_editWithPassword_replacedWithNewHash() {
        existing("ad1");
        encodeAsHash();
        echoSavedEntity();

        AdminEntity saved = svc.save(incoming("ad1", "newpass1"));

        assertEquals("HASH(newpass1)", saved.pwd);
    }

    @Test
    void save_editUnknownPkWithPassword_notFound() {
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () -> svc.save(incoming("nope", "newpass1")));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(passwordEncoder, never()).encode(any());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_editUnknownPkWithBlankPassword_notFound() {
        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.save(incoming("nope", null)));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_passwordShorterThanMinLength_rejected() {
        existing("ad1");

        for (AdminEntity entity : List.of(incoming(null, "abc1234"), incoming("ad1", "七個中文字密碼"))) {
            ResponseStatusException ex =
                    assertThrows(ResponseStatusException.class, () -> svc.save(entity));
            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
            assertEquals("密碼至少 8 個字", ex.getReason());
        }
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_passwordOfMinLengthInChinese_allowed() {
        encodeAsHash();
        echoSavedEntity();

        AdminEntity saved = svc.save(incoming(null, "八個中文字的密碼"));

        assertEquals("HASH(八個中文字的密碼)", saved.pwd);
    }

    @Test
    void save_passwordLongerThanBcryptLimit_rejected() {
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () -> svc.save(incoming(null, "a".repeat(73))));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("密碼過長，請縮短後再試", ex.getReason());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_newWithTakenAccount_rejected() {
        when(repository.existsByAccount("boss")).thenReturn(true);

        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class, () -> svc.save(incoming(null, "abc12345")));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("帳號已存在，請改用其他帳號", ex.getReason());
        verify(passwordEncoder, never()).encode(any());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_editChangingToAccountOfAnotherAdmin_rejected() {
        existing("ad1");
        when(repository.existsByAccountAndPkNot("boss", "ad1")).thenReturn(true);

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.save(incoming("ad1", "")));

        assertEquals("帳號已存在，請改用其他帳號", ex.getReason());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void save_editKeepingOwnAccount_allowed() {
        existing("ad1");
        echoSavedEntity();

        AdminEntity saved = svc.save(incoming("ad1", ""));

        assertEquals("boss", saved.account);
        verify(repository).existsByAccountAndPkNot("boss", "ad1");
        verify(repository, never()).existsByAccount(any());
    }

    @Test
    void save_returnsRepositoryResult() {
        encodeAsHash();
        AdminEntity persisted = new AdminEntity();
        when(repository.saveAndFlush(any(AdminEntity.class))).thenReturn(persisted);

        assertSame(persisted, svc.save(incoming(null, "abc12345")));
    }

    // ---------------------------------------------------------------- status

    @Test
    void createEntity_defaultsToActive() {
        assertEquals(ActiveStatus.ACTIVE, svc.createEntity().status);
    }

    private AdminEntity stored(String pk, ActiveStatus status, int ver) {
        AdminEntity entity = existing(pk);
        entity.status = status;
        ReflectionTestUtils.setField(entity, "ver", ver);
        return entity;
    }

    /** 鎖定查詢回傳的啟用帳號（模擬當下資料庫的狀態）。 */
    private void activeAdmins(String... pks) {
        java.util.List<AdminEntity> list = new java.util.ArrayList<>();
        for (String pk : pks) {
            AdminEntity admin = new AdminEntity();
            admin.pk = pk;
            admin.status = ActiveStatus.ACTIVE;
            list.add(admin);
        }
        when(repository.lockAllByStatus(ActiveStatus.ACTIVE)).thenReturn(list);
    }

    @Test
    void changeStatus_disableOtherAdmin_updated() {
        AdminEntity entity = stored("ad2", ActiveStatus.ACTIVE, 3);
        loginAs("ad1");
        activeAdmins("ad1", "ad2");
        echoSavedEntity();

        AdminEntity result =
                svc.changeStatus(new StatusRequest<ActiveStatus>("ad2", ActiveStatus.INACTIVE, 3));

        assertEquals(ActiveStatus.INACTIVE, result.status);
        verify(repository).saveAndFlush(entity);
    }

    @Test
    void changeStatus_enableAnyAdminIncludingSelf_updated() {
        stored("ad1", ActiveStatus.INACTIVE, 0);
        loginAs("ad1");
        echoSavedEntity();

        AdminEntity result =
                svc.changeStatus(new StatusRequest<ActiveStatus>("ad1", ActiveStatus.ACTIVE, 0));

        assertEquals(ActiveStatus.ACTIVE, result.status);
    }

    @Test
    void changeStatus_disableCurrentLoginAdmin_rejected() {
        stored("ad1", ActiveStatus.ACTIVE, 0);
        loginAs("ad1");

        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () ->
                                svc.changeStatus(
                                        new StatusRequest<ActiveStatus>(
                                                "ad1", ActiveStatus.INACTIVE, 0)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("不可停用目前登入的帳號", ex.getReason());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void changeStatus_disableWithoutKnownCurrentAdmin_rejected() {
        stored("ad2", ActiveStatus.ACTIVE, 0);

        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () ->
                                svc.changeStatus(
                                        new StatusRequest<ActiveStatus>(
                                                "ad2", ActiveStatus.INACTIVE, 0)));

        assertEquals("無法確認目前登入者，請重新登入後再試", ex.getReason());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void changeStatus_disableWhenNoOtherActiveAdminRemains_rejected() {
        // 模擬兩人同時互相停用：ad1 已在另一筆請求被停用，鎖定後只剩 ad2 是啟用
        stored("ad2", ActiveStatus.ACTIVE, 0);
        loginAs("ad1");
        activeAdmins("ad2");

        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () ->
                                svc.changeStatus(
                                        new StatusRequest<ActiveStatus>(
                                                "ad2", ActiveStatus.INACTIVE, 0)));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("至少需保留一個啟用的管理員", ex.getReason());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void changeStatus_disableAlreadyInactiveAdmin_noActiveCheck() {
        stored("ad2", ActiveStatus.INACTIVE, 0);
        loginAs("ad1");
        echoSavedEntity();

        svc.changeStatus(new StatusRequest<ActiveStatus>("ad2", ActiveStatus.INACTIVE, 0));

        verify(repository, never()).lockAllByStatus(any());
    }

    @Test
    void delete_activeAdminWhenNoOtherActiveAdminRemains_rejected() {
        AdminEntity entity = existing("ad2");
        entity.status = ActiveStatus.ACTIVE;
        loginAs("ad1");
        activeAdmins("ad2");

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.delete("ad2"));

        assertEquals("至少需保留一個啟用的管理員", ex.getReason());
        verify(repository, never()).delete(any());
    }

    @Test
    void delete_activeAdminWithAnotherActiveAdmin_deleted() {
        AdminEntity entity = existing("ad2");
        entity.status = ActiveStatus.ACTIVE;
        loginAs("ad1");
        activeAdmins("ad1", "ad2");

        svc.delete("ad2");

        verify(repository).delete(entity);
    }

    @Test
    void changeStatus_staleVersion_optimisticLockFailure() {
        stored("ad2", ActiveStatus.ACTIVE, 5);
        loginAs("ad1");

        assertThrows(
                ObjectOptimisticLockingFailureException.class,
                () ->
                        svc.changeStatus(
                                new StatusRequest<ActiveStatus>("ad2", ActiveStatus.INACTIVE, 4)));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void changeStatus_unknownPk_notFound() {
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () ->
                                svc.changeStatus(
                                        new StatusRequest<ActiveStatus>(
                                                "nope", ActiveStatus.ACTIVE, 0)));

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void save_editDisablingActiveAdminWhenNoOtherActiveAdminRemains_rejected() {
        AdminEntity stored = existing("ad2");
        stored.status = ActiveStatus.ACTIVE;
        loginAs("ad1");
        activeAdmins("ad2");
        AdminEntity incoming = incoming("ad2", "");
        incoming.status = ActiveStatus.INACTIVE;

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.save(incoming));

        assertEquals("至少需保留一個啟用的管理員", ex.getReason());
        verify(repository, never()).saveAndFlush(any());
    }

    // ---------------------------------------------------------------- protected account

    private void protect(String account) {
        ReflectionTestUtils.setField(svc, "protectedAccount", account);
    }

    private void loginAs(String pk, String account) {
        AdminInfoDto info = new AdminInfoDto();
        info.setPk(pk);
        info.setAccount(account);
        AdminInfo.set(info);
    }

    private void assertForbidden(String reason, Executable action) {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, action);
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        assertEquals(reason, ex.getReason());
        verify(repository, never()).saveAndFlush(any());
        verify(repository, never()).delete(any());
    }

    @Test
    void save_byProtectedAccount_forbidden() {
        protect("demo");
        loginAs("ad1", "demo");
        existing("ad2");

        for (AdminEntity entity : List.of(incoming(null, "abc12345"), incoming("ad2", ""))) {
            assertForbidden("示範帳號不可變更管理員資料", () -> svc.save(entity));
        }
    }

    @Test
    void changeStatusAndDelete_byProtectedAccount_forbidden() {
        protect("demo");
        loginAs("ad1", "demo");
        stored("ad2", ActiveStatus.ACTIVE, 0);

        assertForbidden(
                "示範帳號不可變更管理員資料",
                () ->
                        svc.changeStatus(
                                new StatusRequest<ActiveStatus>("ad2", ActiveStatus.INACTIVE, 0)));
        assertForbidden("示範帳號不可變更管理員資料", () -> svc.delete("ad2"));
    }

    @Test
    void writes_targetingProtectedAccountByOtherAdmin_forbidden() {
        protect("demo");
        loginAs("ad2", "boss");
        AdminEntity target = stored("ad1", ActiveStatus.ACTIVE, 0);
        target.account = "demo";

        assertForbidden("示範帳號受保護，不可變更", () -> svc.save(incoming("ad1", "newpass1")));
        assertForbidden(
                "示範帳號受保護，不可變更",
                () ->
                        svc.changeStatus(
                                new StatusRequest<ActiveStatus>("ad1", ActiveStatus.INACTIVE, 0)));
        assertForbidden("示範帳號受保護，不可變更", () -> svc.delete("ad1"));
    }

    @Test
    void save_otherAccountsWhileProtectionEnabled_allowed() {
        protect("demo");
        loginAs("ad2", "boss");
        encodeAsHash();
        echoSavedEntity();

        AdminEntity saved = svc.save(incoming(null, "abc12345"));

        assertEquals("HASH(abc12345)", saved.pwd);
    }

    @Test
    void delete_protectionDisabled_accountNameHasNoEffect() {
        protect("");
        loginAs("ad1", "demo");
        AdminEntity entity = existing("ad2");
        entity.account = "demo";

        svc.delete("ad2");

        verify(repository).delete(entity);
    }

    @Test
    void save_editDisablingCurrentLoginAdmin_rejected() {
        existing("ad1");
        loginAs("ad1");
        AdminEntity incoming = incoming("ad1", "");
        incoming.status = ActiveStatus.INACTIVE;

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> svc.save(incoming));

        assertEquals("不可停用目前登入的帳號", ex.getReason());
        verify(repository, never()).saveAndFlush(any());
    }
}
