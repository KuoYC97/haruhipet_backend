package io.github.kuoyc97.haruhipet.admin;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 欄位格式驗證（必填、長度依 admin 表結構），訊息會原文顯示給使用者。 密碼的必填與雜湊在 AdminSvc.save()，見 AdminSvcTest。 */
class AdminEntityValidationTest {

    private AdminEntity valid() {
        AdminEntity entity = new AdminEntity();
        entity.account = "admin01";
        entity.pwd = "secret";
        entity.name = "店長";
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    @Test
    void 必填與長度皆符合時無違規() {
        AdminEntity entity = valid();
        entity.account = "a".repeat(32);
        entity.name = "名".repeat(20);
        assertTrue(violations(entity).isEmpty());
    }

    @Test
    void 必填欄位() {
        AdminEntity entity = valid();
        entity.account = " ";
        entity.name = null;
        entity.status = null;
        Map<String, String> result = violations(entity);
        assertEquals("狀態為必填", result.get("status"));
        assertEquals("帳號為必填", result.get("account"));
        assertEquals("使用者名稱為必填", result.get("name"));
    }

    @Test
    void 超過長度() {
        AdminEntity entity = valid();
        entity.account = "a".repeat(33);
        entity.name = "名".repeat(21);
        Map<String, String> result = violations(entity);
        assertEquals("帳號不可超過 32 個字", result.get("account"));
        assertEquals("使用者名稱不可超過 20 個字", result.get("name"));
    }

    @ParameterizedTest
    @ValueSource(strings = {" boss", "boss ", "bo ss", "boss\t"})
    void 帳號含空白(String account) {
        AdminEntity entity = valid();
        entity.account = account;
        assertEquals("帳號不可包含空白", violations(entity).get("account"));
    }
}
