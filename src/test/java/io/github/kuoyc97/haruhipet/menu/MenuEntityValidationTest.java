package io.github.kuoyc97.haruhipet.menu;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 欄位格式驗證（必填、長度依 menu.dbml），訊息會原文顯示給使用者。 節點種類的跨欄位規則（目錄／頁面）屬業務規則，留在 MenuSvc。 */
class MenuEntityValidationTest {

    private MenuEntity valid() {
        MenuEntity entity = new MenuEntity();
        entity.nodeId = "member";
        entity.label = "會員資料";
        entity.icon = "person";
        entity.seq = 0;
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    @Test
    void 目錄節點_選填欄位皆為null時無違規() {
        assertTrue(violations(valid()).isEmpty());
    }

    @Test
    void 節點代碼_顯示名稱_圖示_排序_狀態為必填() {
        MenuEntity entity = valid();
        entity.nodeId = " ";
        entity.label = "";
        entity.icon = null;
        entity.seq = null;
        entity.status = null;
        Map<String, String> result = violations(entity);
        assertEquals(5, result.size());
        assertEquals("節點代碼為必填", result.get("nodeId"));
        assertEquals("顯示名稱為必填", result.get("label"));
        assertEquals("圖示為必填", result.get("icon"));
        assertEquals("排序為必填", result.get("seq"));
        assertEquals("狀態為必填", result.get("status"));
    }

    @Test
    void 超過dbml長度時指出欄位與上限_剛好上限無違規() {
        MenuEntity entity = valid();
        entity.nodeId = "n".repeat(32);
        entity.label = "名".repeat(24);
        entity.parentId = "p".repeat(32);
        entity.path = "/".repeat(100);
        entity.icon = "i".repeat(32);
        entity.type = "t".repeat(10);
        assertTrue(violations(entity).isEmpty());

        entity.nodeId = "n".repeat(33);
        entity.label = "名".repeat(25);
        entity.parentId = "p".repeat(33);
        entity.path = "/".repeat(101);
        entity.icon = "i".repeat(33);
        entity.type = "t".repeat(11);
        Map<String, String> result = violations(entity);
        assertEquals("節點代碼不可超過 32 個字", result.get("nodeId"));
        assertEquals("顯示名稱不可超過 24 個字", result.get("label"));
        assertEquals("上層節點不可超過 32 個字", result.get("parentId"));
        assertEquals("路由路徑不可超過 100 個字", result.get("path"));
        assertEquals("圖示不可超過 32 個字", result.get("icon"));
        assertEquals("頁面型態不可超過 10 個字", result.get("type"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ZZ_QA", "dir-member", "dir member", "目錄", "dir.x"})
    void 節點代碼只允許小寫英文數字底線(String nodeId) {
        MenuEntity entity = valid();
        entity.nodeId = nodeId;
        assertEquals("節點代碼只允許小寫英文、數字、底線", violations(entity).get("nodeId"));
    }
}
