package io.github.kuoyc97.haruhipet.style;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.style.quote.StyleItemEntity;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 欄位格式驗證（必填、長度依 style.dbml），訊息會原文顯示給使用者。 種類存在、不可變更、名稱重複、選項歸屬與被引用屬業務規則，見 StyleSvcTest。 */
class StyleEntityValidationTest {

    private StyleEntity valid() {
        StyleEntity entity = new StyleEntity();
        entity.speciesUid = "sp1";
        entity.name = "頭部";
        entity.isMulti = "N";
        entity.seq = 0;
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    private StyleItemEntity item(String name) {
        StyleItemEntity item = new StyleItemEntity();
        item.name = name;
        item.seq = 0;
        item.status = ActiveStatus.ACTIVE;
        return item;
    }

    @Test
    void 必填與長度皆符合時無違規() {
        StyleEntity entity = valid();
        entity.name = "名".repeat(24);
        entity.items.add(item("小".repeat(24)));
        assertTrue(violations(entity).isEmpty());
    }

    @Test
    void 主表必填欄位() {
        StyleEntity entity = valid();
        entity.speciesUid = " ";
        entity.name = null;
        entity.isMulti = null;
        entity.seq = null;
        entity.status = null;
        Map<String, String> result = violations(entity);
        assertEquals("適用種類為必填", result.get("speciesUid"));
        assertEquals("部位名稱為必填", result.get("name"));
        assertEquals("選取方式為必填", result.get("isMulti"));
        assertEquals("排序為必填", result.get("seq"));
        assertEquals("狀態為必填", result.get("status"));
    }

    @Test
    void 部位名稱超過24字() {
        StyleEntity entity = valid();
        entity.name = "名".repeat(25);
        assertEquals("部位名稱不可超過 24 個字", violations(entity).get("name"));
    }

    @Test
    void 選取方式只允許Y或N() {
        StyleEntity entity = valid();
        entity.isMulti = "X";
        assertEquals("選取方式只允許 Y 或 N", violations(entity).get("isMulti"));
    }

    @Test
    void 選項逐筆驗證_路徑指出第幾筆() {
        StyleEntity entity = valid();
        StyleItemEntity bad = item("");
        bad.seq = null;
        bad.status = null;
        entity.items = List.of(item("小圓頭"), bad, item("長".repeat(25)));
        Map<String, String> result = violations(entity);
        assertEquals(4, result.size());
        assertEquals("選項名稱為必填", result.get("items[1].name"));
        assertEquals("選項排序為必填", result.get("items[1].seq"));
        assertEquals("選項狀態為必填", result.get("items[1].status"));
        assertEquals("選項名稱不可超過 24 個字", result.get("items[2].name"));
    }
}
