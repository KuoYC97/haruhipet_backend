package io.github.kuoyc97.haruhipet.homevisit;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 欄位格式驗證（必填、範圍、小數位依 homevisit.dbml），訊息會原文顯示給使用者。 跨欄位（下限不可大於上限）與區間重疊屬業務規則，見 HomevisitSvcTest。 */
class HomevisitEntityValidationTest {

    private HomevisitEntity valid() {
        HomevisitEntity entity = new HomevisitEntity();
        entity.kmMin = new BigDecimal("0");
        entity.kmMax = new BigDecimal("9999.9");
        entity.fee = new BigDecimal("99999999.99");
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    @Test
    void 邊界值皆合法時無違規() {
        assertTrue(violations(valid()).isEmpty());
    }

    @Test
    void 距離_費用_狀態為必填() {
        HomevisitEntity entity = valid();
        entity.kmMin = null;
        entity.kmMax = null;
        entity.fee = null;
        entity.status = null;
        Map<String, String> result = violations(entity);
        assertEquals("距離下限為必填", result.get("kmMin"));
        assertEquals("距離上限為必填", result.get("kmMax"));
        assertEquals("費用為必填", result.get("fee"));
        assertEquals("狀態為必填", result.get("status"));
    }

    @Test
    void 距離須介於0到9999點9() {
        HomevisitEntity entity = valid();
        entity.kmMin = new BigDecimal("-0.1");
        entity.kmMax = new BigDecimal("10000.0");
        Map<String, String> result = violations(entity);
        assertEquals("距離下限須介於 0～9999.9", result.get("kmMin"));
        assertEquals("距離上限須介於 0～9999.9", result.get("kmMax"));
    }

    @Test
    void 距離最多1位小數() {
        HomevisitEntity entity = valid();
        entity.kmMax = new BigDecimal("1.5");
        assertTrue(violations(entity).isEmpty());
        entity.kmMax = new BigDecimal("1.05");
        assertEquals("距離上限最多 1 位小數", violations(entity).get("kmMax"));
    }

    @Test
    void 費用須大於0且最多2位小數() {
        HomevisitEntity entity = valid();
        entity.fee = BigDecimal.ZERO;
        assertEquals("費用須大於 0 且不超過 99999999.99", violations(entity).get("fee"));
        entity.fee = new BigDecimal("100000000");
        assertEquals("費用須大於 0 且不超過 99999999.99", violations(entity).get("fee"));
        entity.fee = new BigDecimal("40.005");
        assertEquals("費用最多 2 位小數", violations(entity).get("fee"));
    }
}
