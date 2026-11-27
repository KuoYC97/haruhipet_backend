package io.github.kuoyc97.haruhipet.basicsvc;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kuoyc97.haruhipet.basicsvc.quote.BasicsvcPriceEntity;
import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 欄位格式驗證（必填、長度、範圍、小數位依 basicsvc.dbml），訊息會原文顯示給使用者。 下限不可大於上限、毛質所屬種類、區間重疊、名稱重複屬業務規則，見
 * BasicsvcSvcTest。
 */
class BasicsvcEntityValidationTest {

    private BasicsvcEntity valid() {
        BasicsvcEntity entity = new BasicsvcEntity();
        entity.name = "洗澡";
        entity.speciesUid = "sp1";
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    private BasicsvcPriceEntity price(String min, String max, String price) {
        BasicsvcPriceEntity p = new BasicsvcPriceEntity();
        p.coattypeUid = "c1";
        p.weightMin = min == null ? null : new BigDecimal(min);
        p.weightMax = max == null ? null : new BigDecimal(max);
        p.price = price == null ? null : new BigDecimal(price);
        return p;
    }

    @Test
    void 邊界值皆合法時無違規() {
        BasicsvcEntity entity = valid();
        entity.name = "名".repeat(100);
        entity.prices.add(price("0", "9999.9", "99999999.99"));
        assertTrue(violations(entity).isEmpty());
    }

    @Test
    void 主表必填與長度() {
        BasicsvcEntity entity = valid();
        entity.name = " ";
        entity.speciesUid = null;
        entity.status = null;
        Map<String, String> result = violations(entity);
        assertEquals("服務名稱為必填", result.get("name"));
        assertEquals("適用種類為必填", result.get("speciesUid"));
        assertEquals("狀態為必填", result.get("status"));

        entity = valid();
        entity.name = "名".repeat(101);
        assertEquals("服務名稱不可超過 100 個字", violations(entity).get("name"));
    }

    @Test
    void 定價列必填_路徑指出第幾筆() {
        BasicsvcEntity entity = valid();
        BasicsvcPriceEntity empty = price(null, null, null);
        empty.coattypeUid = "";
        entity.prices = List.of(price("0", "5", "400"), empty);
        Map<String, String> result = violations(entity);
        assertEquals(4, result.size());
        assertEquals("毛質類型為必填", result.get("prices[1].coattypeUid"));
        assertEquals("體重下限為必填", result.get("prices[1].weightMin"));
        assertEquals("體重上限為必填", result.get("prices[1].weightMax"));
        assertEquals("建議底價為必填", result.get("prices[1].price"));
    }

    @Test
    void 體重範圍與小數位() {
        BasicsvcEntity entity = valid();
        entity.prices = List.of(price("-0.1", "1.05", "400"));
        Map<String, String> result = violations(entity);
        assertEquals("體重下限須介於 0～9999.9", result.get("prices[0].weightMin"));
        assertEquals("體重上限最多 1 位小數", result.get("prices[0].weightMax"));
    }

    @Test
    void 建議底價須大於0且最多2位小數() {
        BasicsvcEntity entity = valid();
        entity.prices = List.of(price("0", "5", "0"), price("0", "5", "400.005"));
        Map<String, String> result = violations(entity);
        assertEquals("建議底價須大於 0 且不超過 99999999.99", result.get("prices[0].price"));
        assertEquals("建議底價最多 2 位小數", result.get("prices[1].price"));
    }
}
