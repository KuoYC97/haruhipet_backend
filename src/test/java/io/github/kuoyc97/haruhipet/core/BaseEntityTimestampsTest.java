package io.github.kuoyc97.haruhipet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.github.kuoyc97.haruhipet.code.CodeEntity;
import io.github.kuoyc97.haruhipet.code.quote.ItemEntity;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** 存檔前以資料庫現值套回 createtime／updatetime：主表與子表（依 pk 對應）皆套回，新增的子表列不處理。 */
class BaseEntityTimestampsTest {

    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 11, 1, 9, 0);
    private static final LocalDateTime UPDATED = LocalDateTime.of(2026, 11, 2, 10, 0);

    private static <T extends BaseEntity> T stamped(T entity, String pk) {
        entity.pk = pk;
        ReflectionTestUtils.setField(entity, "createTime", CREATED);
        ReflectionTestUtils.setField(entity, "updateTime", UPDATED);
        return entity;
    }

    private static ItemEntity item(String pk) {
        ItemEntity item = new ItemEntity();
        item.pk = pk;
        return item;
    }

    @Test
    void 主表與既有子表列套回資料庫的時間_新增列維持空值() {
        CodeEntity stored = stamped(new CodeEntity(), "c1");
        stored.items = new ArrayList<>(List.of(stamped(item("i1"), "i1")));

        CodeEntity incoming = new CodeEntity();
        incoming.pk = "c1";
        incoming.items = new ArrayList<>(List.of(item("i1"), item(null)));

        BaseEntity.keepStoredTimestamps(incoming, stored);

        assertEquals(CREATED, incoming.getCreateTime());
        assertEquals(UPDATED, incoming.getUpdateTime());
        assertEquals(UPDATED, incoming.items.get(0).getUpdateTime());
        assertNull(incoming.items.get(1).getUpdateTime());
    }

    @Test
    void 新增時沒有資料庫資料_不處理() {
        CodeEntity incoming = new CodeEntity();

        BaseEntity.keepStoredTimestamps(incoming, null);

        assertNull(incoming.getUpdateTime());
    }
}
