package io.github.kuoyc97.haruhipet.member;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.member.quote.MemberEmrEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 欄位格式驗證（必填、長度依 member.dbml），訊息會原文顯示給使用者。 */
class MemberEntityValidationTest {

    private MemberEntity valid() {
        MemberEntity entity = new MemberEntity();
        entity.name = "王小明";
        entity.mobilePhone = "0912345678";
        entity.status = ActiveStatus.ACTIVE;
        entity.emrs = new ArrayList<>();
        return entity;
    }

    private MemberEmrEntity emr(String name, String mobilePhone) {
        MemberEmrEntity emr = new MemberEmrEntity();
        emr.name = name;
        emr.mobilePhone = mobilePhone;
        return emr;
    }

    @Test
    void 必填與長度皆符合時無違規() {
        MemberEntity entity = valid();
        entity.emrs.add(emr("王媽媽", "0987654321"));
        assertTrue(violations(entity).isEmpty());
    }

    @Test
    void 會員姓名與行動電話為必填_空白也算未填() {
        MemberEntity entity = valid();
        entity.name = " ";
        entity.mobilePhone = null;
        Map<String, String> result = violations(entity);
        assertEquals("會員姓名為必填", result.get("name"));
        assertEquals("行動電話為必填", result.get("mobilePhone"));
    }

    @Test
    void 會員狀態為必填() {
        MemberEntity entity = valid();
        entity.status = null;
        assertEquals("會員狀態為必填", violations(entity).get("status"));
    }

    @Test
    void 超過dbml長度時指出欄位與上限() {
        MemberEntity entity = valid();
        entity.name = "名".repeat(21);
        entity.mobilePhone = "0".repeat(11);
        entity.phone = "0".repeat(11);
        entity.address = "址".repeat(301);
        entity.rmk = "註".repeat(201);
        Map<String, String> result = violations(entity);
        assertEquals("會員姓名不可超過 20 個字", result.get("name"));
        assertEquals("行動電話不可超過 10 個字", result.get("mobilePhone"));
        assertEquals("市話不可超過 10 個字", result.get("phone"));
        assertEquals("地址不可超過 300 個字", result.get("address"));
        assertEquals("備註不可超過 200 個字", result.get("rmk"));
    }

    @Test
    void 長度剛好等於上限時無違規() {
        MemberEntity entity = valid();
        entity.name = "名".repeat(20);
        entity.address = "址".repeat(300);
        entity.rmk = "註".repeat(200);
        assertTrue(violations(entity).isEmpty());
    }

    @Test
    void 身分證字號可不填_填了須為10碼() {
        MemberEntity entity = valid();
        entity.identityNo = "";
        assertTrue(violations(entity).isEmpty());
        entity.identityNo = "A12345678";
        assertEquals("身分證字數不正確", violations(entity).get("identityNo"));
    }

    @Test
    void 緊急聯絡人逐筆驗證_路徑指出第幾筆() {
        MemberEntity entity = valid();
        entity.emrs = List.of(emr("王媽媽", "0987654321"), emr("", "0".repeat(11)));
        Map<String, String> result = violations(entity);
        assertEquals(2, result.size());
        assertEquals("緊急聯絡人姓名為必填", result.get("emrs[1].name"));
        assertEquals("緊急聯絡人手機不可超過 10 個字", result.get("emrs[1].mobilePhone"));
    }
}
