package io.github.kuoyc97.haruhipet.extrasvc;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.extrasvc.quote.ExtrasvcPriceEntity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 欄位格式驗證（必填、長度、範圍、小數位、計價單位值依 extrasvc.dbml），訊息會原文顯示給使用者。 單位與單位量成對、各列維度一致、組合重複、種類歸屬屬業務規則，見
 * ExtrasvcSvcTest。
 */
class ExtrasvcEntityValidationTest {

    private ExtrasvcEntity valid() {
        ExtrasvcEntity entity = new ExtrasvcEntity();
        entity.name = "逾時費";
        entity.speciesUid = "sp1";
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    private ExtrasvcPriceEntity price(String unit, String unitQty, String price) {
        ExtrasvcPriceEntity p = new ExtrasvcPriceEntity();
        p.unit = unit;
        p.unitQty = unitQty == null ? null : new BigDecimal(unitQty);
        p.price = price == null ? null : new BigDecimal(price);
        return p;
    }

    @Test
    void 邊界值皆合法時無違規_計價單位可留空() {
        ExtrasvcEntity entity = valid();
        entity.name = "名".repeat(100);
        entity.prices =
                List.of(
                        price("HOUR", "9999.9", "99999999.99"),
                        price("", null, "50"),
                        price(null, null, "50"));
        assertTrue(violations(entity).isEmpty());
    }

    @Test
    void 主表必填與長度() {
        ExtrasvcEntity entity = valid();
        entity.name = null;
        entity.speciesUid = "";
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
    void 計價單位只允許三種值() {
        ExtrasvcEntity entity = valid();
        entity.prices = List.of(price("DAY", "1", "100"));
        assertEquals("計價單位只允許 MINUTE、HOUR、PART", violations(entity).get("prices[0].unit"));
    }

    @Test
    void 單位量須大於0且最多1位小數() {
        ExtrasvcEntity entity = valid();
        entity.prices = List.of(price("MINUTE", "0", "100"), price("MINUTE", "10.05", "100"));
        Map<String, String> result = violations(entity);
        assertEquals("單位量須大於 0 且不超過 9999.9", result.get("prices[0].unitQty"));
        assertEquals("單位量最多 1 位小數", result.get("prices[1].unitQty"));
    }

    @Test
    void 建議底價必填_須大於0且最多2位小數() {
        ExtrasvcEntity entity = valid();
        entity.prices =
                List.of(
                        price(null, null, null),
                        price(null, null, "0"),
                        price(null, null, "1.005"));
        Map<String, String> result = violations(entity);
        assertEquals("建議底價為必填", result.get("prices[0].price"));
        assertEquals("建議底價須大於 0 且不超過 99999999.99", result.get("prices[1].price"));
        assertEquals("建議底價最多 2 位小數", result.get("prices[2].price"));
    }
}
