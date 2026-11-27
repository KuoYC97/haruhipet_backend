package io.github.kuoyc97.haruhipet.appointment;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 欄位格式驗證（必填、長度、範圍、選項值依 appointment.dbml），訊息會原文顯示給使用者。 毛孩必填（由唯讀物件帶入）、到府須填地址、非 BOOKED
 * 鎖定、服務項目規則屬業務規則，見 AppointmentSvcTest。
 */
class AppointmentEntityValidationTest {

    private AppointmentEntity valid() {
        AppointmentEntity entity = new AppointmentEntity();
        entity.apptDate = LocalDate.of(2026, 1, 1);
        entity.apptTime = LocalTime.of(10, 0);
        entity.svcPlace = "S";
        return entity;
    }

    @Test
    void 邊界值皆合法時無違規_選填欄位可為null() {
        assertTrue(violations(valid()).isEmpty());
        AppointmentEntity entity = valid();
        entity.svcPlace = "H";
        entity.address = "址".repeat(300);
        entity.km = new BigDecimal("9999.9");
        entity.estMin = 999;
        entity.rmk = "註".repeat(200);
        assertTrue(violations(entity).isEmpty());
    }

    @Test
    void 日期_時間_服務地點必填() {
        Map<String, String> result = violations(new AppointmentEntity());
        assertEquals("預約日期為必填", result.get("apptDate"));
        assertEquals("預約時間為必填", result.get("apptTime"));
        assertEquals("服務地點為必填", result.get("svcPlace"));
    }

    @Test
    void 服務地點只允許S或H() {
        AppointmentEntity entity = valid();
        entity.svcPlace = "X";
        assertEquals("服務地點的值不正確", violations(entity).get("svcPlace"));
    }

    @Test
    void 長度與範圍() {
        AppointmentEntity entity = valid();
        entity.address = "址".repeat(301);
        entity.km = new BigDecimal("1.25");
        entity.estMin = 0;
        entity.rmk = "註".repeat(201);
        Map<String, String> result = violations(entity);
        assertEquals("到府地址不可超過 300 個字", result.get("address"));
        assertEquals("到府距離最多 1 位小數", result.get("km"));
        assertEquals("預估服務時間須介於 1～999 分鐘", result.get("estMin"));
        assertEquals("備註不可超過 200 個字", result.get("rmk"));

        entity = valid();
        entity.km = new BigDecimal("-0.1");
        entity.estMin = 1000;
        result = violations(entity);
        assertEquals("到府距離須介於 0～9999.9", result.get("km"));
        assertEquals("預估服務時間須介於 1～999 分鐘", result.get("estMin"));
    }
}
