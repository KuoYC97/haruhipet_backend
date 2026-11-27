package io.github.kuoyc97.haruhipet.svcorder;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kuoyc97.haruhipet.svcorder.quote.SvcorderItemEntity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 欄位格式驗證（必填、長度、範圍、選項值依 svcorder.dbml），訊息會原文顯示給使用者。 明細類型與參照、物種、到府數量、臨時費用名稱、折扣上限、狀態鎖定屬業務規則，見
 * SvcorderSvcTest。
 */
class SvcorderEntityValidationTest {

    private SvcorderEntity valid() {
        SvcorderEntity entity = new SvcorderEntity();
        entity.isNew = "N";
        return entity;
    }

    private SvcorderItemEntity item(String price, String qty) {
        SvcorderItemEntity item = new SvcorderItemEntity();
        item.itemType = "BASIC";
        item.price = price == null ? null : new BigDecimal(price);
        item.qty = qty == null ? null : new BigDecimal(qty);
        return item;
    }

    @Test
    void 邊界值皆合法時無違規_單價可未定價() {
        SvcorderEntity entity = valid();
        entity.discount = new BigDecimal("99999999.99");
        entity.rmk = "註".repeat(200);
        SvcorderItemEntity adhoc = item("0", "9999.9");
        adhoc.svcName = "名".repeat(100);
        entity.items = List.of(adhoc, item(null, "0.5"));
        assertTrue(violations(entity).isEmpty());
    }

    @Test
    void 新客標記必填且只允許Y或N() {
        SvcorderEntity entity = valid();
        entity.isNew = null;
        assertEquals("新客標記為必填", violations(entity).get("isNew"));
        entity.isNew = "X";
        assertEquals("新客標記的值不正確", violations(entity).get("isNew"));
    }

    @Test
    void 折扣與備註() {
        SvcorderEntity entity = valid();
        entity.discount = new BigDecimal("-1");
        entity.rmk = "註".repeat(201);
        Map<String, String> result = violations(entity);
        assertEquals("折扣須介於 0～99999999.99", result.get("discount"));
        assertEquals("備註不可超過 200 個字", result.get("rmk"));
        entity.discount = new BigDecimal("1.005");
        assertEquals("折扣最多 2 位小數", violations(entity).get("discount"));
    }

    @Test
    void 明細單價與數量_路徑指出第幾筆() {
        SvcorderEntity entity = valid();
        SvcorderItemEntity longName = item("100", "1");
        longName.svcName = "名".repeat(101);
        entity.items = List.of(item("-1", null), item("1.005", "0"), item("100", "1.25"), longName);
        Map<String, String> result = violations(entity);
        assertEquals("單價須介於 0～99999999.99", result.get("items[0].price"));
        assertEquals("數量為必填", result.get("items[0].qty"));
        assertEquals("單價最多 2 位小數", result.get("items[1].price"));
        assertEquals("數量須大於 0 且不超過 9999.9", result.get("items[1].qty"));
        assertEquals("數量最多 1 位小數", result.get("items[2].qty"));
        assertEquals("名稱不可超過 100 個字", result.get("items[3].svcName"));
    }

    @Test
    void 結帳請求_付款方式必填且只允許三種() {
        assertEquals(
                "付款方式為必填", violations(new SvcorderCheckoutRequest("o1", " ", 1)).get("payMethod"));
        assertEquals(
                "付款方式的值不正確",
                violations(new SvcorderCheckoutRequest("o1", "CARD", 1)).get("payMethod"));
        assertTrue(violations(new SvcorderCheckoutRequest("o1", "LINEPAY", 1)).isEmpty());
    }
}
