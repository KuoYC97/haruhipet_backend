package io.github.kuoyc97.haruhipet.species;

import static io.github.kuoyc97.haruhipet.support.EntityValidation.violations;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.species.quote.CoatEntity;
import io.github.kuoyc97.haruhipet.species.quote.SizeEntity;
import io.github.kuoyc97.haruhipet.species.quote.VarietyEntity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 欄位格式驗證（必填、長度、範圍、小數位依 species.dbml），訊息會原文顯示給使用者。 代碼不可變更與重複、子表名稱與體重下限重複、建議毛質歸屬、被引用不可刪屬業務規則，見
 * SpeciesSvcTest。
 */
class SpeciesEntityValidationTest {

    private SpeciesEntity valid() {
        SpeciesEntity entity = new SpeciesEntity();
        entity.speciesId = "D";
        entity.name = "狗";
        entity.status = ActiveStatus.ACTIVE;
        return entity;
    }

    private SizeEntity size(String name, String weightMin) {
        SizeEntity s = new SizeEntity();
        s.name = name;
        s.weightMin = weightMin == null ? null : new BigDecimal(weightMin);
        s.status = ActiveStatus.ACTIVE;
        return s;
    }

    private VarietyEntity variety(String name, String fee) {
        VarietyEntity v = new VarietyEntity();
        v.name = name;
        v.fee = fee == null ? null : new BigDecimal(fee);
        v.status = ActiveStatus.ACTIVE;
        return v;
    }

    private CoatEntity coat(String name) {
        CoatEntity c = new CoatEntity();
        c.name = name;
        c.status = ActiveStatus.ACTIVE;
        return c;
    }

    @Test
    void 邊界值皆合法時無違規_品種加價可不填() {
        SpeciesEntity entity = valid();
        entity.speciesId = "DOGS";
        entity.name = "名".repeat(24);
        entity.sizes = List.of(size("小型", "0"), size("巨型", "999.9"));
        entity.varieties = List.of(variety("貴賓", null), variety("秋田", "99999999.99"));
        entity.coats = List.of(coat("短".repeat(24)));
        assertTrue(violations(entity).isEmpty());
    }

    @Test
    void 主表必填與長度() {
        SpeciesEntity entity = valid();
        entity.speciesId = "";
        entity.name = null;
        entity.status = null;
        Map<String, String> result = violations(entity);
        assertEquals("種類代碼為必填", result.get("speciesId"));
        assertEquals("種類名稱為必填", result.get("name"));
        assertEquals("種類狀態為必填", result.get("status"));

        entity = valid();
        entity.speciesId = "DOGGY";
        entity.name = "名".repeat(25);
        result = violations(entity);
        assertEquals("種類代碼不可超過 4 個字", result.get("speciesId"));
        assertEquals("種類名稱不可超過 24 個字", result.get("name"));
    }

    @Test
    void 三個子表的名稱與狀態必填_路徑指出第幾筆() {
        SpeciesEntity entity = valid();
        SizeEntity s = size(" ", "1");
        s.status = null;
        VarietyEntity v = variety(null, null);
        v.status = null;
        CoatEntity c = coat("長".repeat(25));
        c.status = null;
        entity.sizes = List.of(size("小型", "0"), s);
        entity.varieties = List.of(v);
        entity.coats = List.of(c);
        Map<String, String> result = violations(entity);
        assertEquals("體型名稱為必填", result.get("sizes[1].name"));
        assertEquals("體型狀態為必填", result.get("sizes[1].status"));
        assertEquals("品種名稱為必填", result.get("varieties[0].name"));
        assertEquals("品種狀態為必填", result.get("varieties[0].status"));
        assertEquals("毛質名稱不可超過 24 個字", result.get("coats[0].name"));
        assertEquals("毛質狀態為必填", result.get("coats[0].status"));
    }

    @Test
    void 體重下限必填_介於0到999點9_最多1位小數() {
        SpeciesEntity entity = valid();
        entity.sizes =
                List.of(
                        size("小型", null),
                        size("迷你", "-0.1"),
                        size("巨型", "1000"),
                        size("中型", "5.25"));
        Map<String, String> result = violations(entity);
        assertEquals("體重下限為必填", result.get("sizes[0].weightMin"));
        assertEquals("體重下限須介於 0～999.9", result.get("sizes[1].weightMin"));
        assertEquals("體重下限須介於 0～999.9", result.get("sizes[2].weightMin"));
        assertEquals("體重下限最多 1 位小數", result.get("sizes[3].weightMin"));
    }

    @Test
    void 品種加價有值時須大於0且最多2位小數() {
        SpeciesEntity entity = valid();
        entity.varieties =
                List.of(variety("秋田", "0"), variety("柴犬", "100000000"), variety("貴賓", "1.005"));
        Map<String, String> result = violations(entity);
        assertEquals("加價金額須大於 0 且不超過 99999999.99", result.get("varieties[0].fee"));
        assertEquals("加價金額須大於 0 且不超過 99999999.99", result.get("varieties[1].fee"));
        assertEquals("加價金額最多 2 位小數", result.get("varieties[2].fee"));
    }
}
