package io.github.kuoyc97.haruhipet.code;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kuoyc97.haruhipet.code.quote.ItemEntity;
import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 欄位格式驗證（必填、長度依 code.dbml），訊息會原文顯示給使用者。 */
class CodeEntityValidationTest {

    private CodeEntity valid() {
        CodeEntity entity = new CodeEntity();
        entity.codeId = "D001";
        entity.name = "付款方式";
        entity.status = ActiveStatus.ACTIVE;
        entity.items = new ArrayList<>();
        return entity;
    }

    private ItemEntity item(String codeItemId, String name) {
        ItemEntity item = new ItemEntity();
        item.codeItemId = codeItemId;
        item.name = name;
        item.seq = 0;
        item.status = ActiveStatus.ACTIVE;
        return item;
    }

    @Test
    void 必填與長度皆符合時無違規() {
        CodeEntity entity = valid();
        entity.items.add(item("CASH", "現金"));
        assertTrue(violations(entity).isEmpty());
    }

    @Test
    void 類別代碼_名稱_狀態為必填() {
        CodeEntity entity = valid();
        entity.codeId = "";
        entity.name = null;
        entity.status = null;
        Map<String, String> result = violations(entity);
        assertEquals("類別代碼為必填", result.get("codeId"));
        assertEquals("類別名稱為必填", result.get("name"));
        assertEquals("類別狀態為必填", result.get("status"));
    }

    @Test
    void 超過dbml長度時指出欄位與上限_剛好上限無違規() {
        CodeEntity entity = valid();
        entity.codeId = "C".repeat(16);
        entity.name = "名".repeat(24);
        assertTrue(violations(entity).isEmpty());

        entity.codeId = "C".repeat(17);
        entity.name = "名".repeat(25);
        Map<String, String> result = violations(entity);
        assertEquals("類別代碼不可超過 16 個字", result.get("codeId"));
        assertEquals("類別名稱不可超過 24 個字", result.get("name"));
    }

    @Test
    void 明細逐筆驗證_路徑指出第幾筆() {
        CodeEntity entity = valid();
        ItemEntity bad = item("C".repeat(17), " ");
        bad.seq = null;
        bad.status = null;
        entity.items = List.of(item("CASH", "現金"), bad);
        Map<String, String> result = violations(entity);
        assertEquals(4, result.size());
        assertEquals("代碼不可超過 16 個字", result.get("items[1].codeItemId"));
        assertEquals("代碼名稱為必填", result.get("items[1].name"));
        assertEquals("排序序號為必填", result.get("items[1].seq"));
        assertEquals("代碼狀態為必填", result.get("items[1].status"));
    }
}
