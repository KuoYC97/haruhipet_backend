package io.github.kuoyc97.haruhipet.pet;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import java.math.BigDecimal;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 欄位格式驗證（必填、長度、範圍、選項值依 pet.dbml），訊息會原文顯示給使用者。 飼主必填（由開窗帶入）、物種存在與不可變更、晶片一致、同飼主名稱重複、快速建檔的飼主姓名屬業務規則，見
 * PetSvcTest。
 */
class PetEntityValidationTest {

    private PetEntity valid() {
        PetEntity entity = new PetEntity();
        entity.name = "小白";
        entity.speciesUid = "sp-d";
        entity.sex = "M";
        entity.isWafer = "N";
        entity.isAlone = "N";
        entity.isNeutered = "N";
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    @Test
    void 邊界值皆合法時無違規_選填欄位可為null() {
        PetEntity entity = valid();
        entity.name = "名".repeat(48);
        entity.kilogram = new BigDecimal("999.9");
        entity.microchipNo = "9".repeat(15);
        entity.rmk = "註".repeat(200);
        assertTrue(violations(entity).isEmpty());
        assertTrue(violations(valid()).isEmpty());
    }

    @Test
    void 必填欄位() {
        PetEntity entity = new PetEntity();
        entity.name = " ";
        Map<String, String> result = violations(entity);
        assertEquals("毛孩名稱為必填", result.get("name"));
        assertEquals("物種為必填", result.get("speciesUid"));
        assertEquals("性別為必填", result.get("sex"));
        assertEquals("是否植入晶片為必填", result.get("isWafer"));
        assertEquals("是否單獨留置為必填", result.get("isAlone"));
        assertEquals("是否結紮為必填", result.get("isNeutered"));
        assertEquals("狀態為必填", result.get("status"));
    }

    @Test
    void 選項值只允許規定的代碼() {
        PetEntity entity = valid();
        entity.sex = "X";
        entity.isWafer = "1";
        entity.isAlone = "y";
        entity.isNeutered = "YN";
        Map<String, String> result = violations(entity);
        assertEquals("性別的值不正確", result.get("sex"));
        assertEquals("是否植入晶片的值不正確", result.get("isWafer"));
        assertEquals("是否單獨留置的值不正確", result.get("isAlone"));
        assertEquals("是否結紮的值不正確", result.get("isNeutered"));
    }

    @Test
    void 長度超過上限() {
        PetEntity entity = valid();
        entity.name = "名".repeat(49);
        entity.microchipNo = "9".repeat(16);
        entity.rmk = "註".repeat(201);
        Map<String, String> result = violations(entity);
        assertEquals("毛孩名稱不可超過 48 個字", result.get("name"));
        assertEquals("晶片號碼不可超過 15 個字", result.get("microchipNo"));
        assertEquals("備註不可超過 200 個字", result.get("rmk"));
    }

    @Test
    void 體重介於0到999點9且最多1位小數() {
        PetEntity entity = valid();
        entity.kilogram = new BigDecimal("1000");
        assertEquals("體重須介於 0～999.9", violations(entity).get("kilogram"));
        entity.kilogram = new BigDecimal("-0.1");
        assertEquals("體重須介於 0～999.9", violations(entity).get("kilogram"));
        entity.kilogram = new BigDecimal("5.25");
        assertEquals("體重最多 1 位小數", violations(entity).get("kilogram"));
    }

    @Test
    void 快速建檔請求_手機_毛孩名稱_物種必填_飼主姓名可空() {
        Map<String, String> result =
                violations(new PetQuickCreateRequest(null, " ", "", null, null));
        assertEquals(3, result.size());
        assertEquals("飼主手機為必填", result.get("mobilePhone"));
        assertEquals("毛孩名稱為必填", result.get("petName"));
        assertEquals("物種為必填", result.get("speciesUid"));
    }

    @Test
    void 快速建檔請求_長度與性別() {
        Map<String, String> result =
                violations(
                        new PetQuickCreateRequest(
                                "名".repeat(21), "0".repeat(11), "名".repeat(49), "sp-d", "X"));
        assertEquals("飼主姓名不可超過 20 個字", result.get("memberName"));
        assertEquals("飼主手機不可超過 10 個字", result.get("mobilePhone"));
        assertEquals("毛孩名稱不可超過 48 個字", result.get("petName"));
        assertEquals("性別的值不正確", result.get("sex"));
    }
}
