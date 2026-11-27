package io.github.kuoyc97.haruhipet.core;

import io.github.kuoyc97.haruhipet.core.graphql.Sortable;
import jakarta.persistence.Column;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.OneToMany;
import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

@MappedSuperclass
public abstract class BaseEntity {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "pk")
    public String pk;

    /** 各模組的 GraphQL 列表都可依建立時間排序 */
    @Sortable
    @CreationTimestamp
    @Column(name = "createtime", nullable = false, updatable = false)
    private LocalDateTime createTime;

    @UpdateTimestamp
    @Column(name = "updatetime")
    private LocalDateTime updateTime;

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    /**
     * 修改存檔前呼叫：createtime／updatetime 由後端維護，一律以資料庫現值為準，不採用前端送來的值。 前端表單沒有這兩欄，送來的是空值；
     * 不套回的話，存檔會把空值當成「有變更」，內容沒改也會遞增版號、刷新主表與全部子表列的 updatetime（違反 ADR 0002）。 子表（@OneToMany）依 pk
     * 對應套回；新增的列（資料庫沒有）不處理，由 Hibernate 寫入建立時間。
     */
    public static void keepStoredTimestamps(BaseEntity incoming, BaseEntity stored) {
        if (incoming == null || stored == null) {
            return;
        }
        incoming.createTime = stored.createTime;
        incoming.updateTime = stored.updateTime;
        for (Class<?> type = incoming.getClass();
                type != null && type != Object.class;
                type = type.getSuperclass()) {
            for (Field field : type.getDeclaredFields()) {
                if (field.isAnnotationPresent(OneToMany.class)
                        && List.class.isAssignableFrom(field.getType())) {
                    keepChildren(readList(field, incoming), readList(field, stored));
                }
            }
        }
    }

    private static void keepChildren(List<?> incoming, List<?> stored) {
        if (incoming == null || stored == null) {
            return;
        }
        Map<String, BaseEntity> storedByPk = new HashMap<>();
        for (Object row : stored) {
            if (row instanceof BaseEntity entity && entity.pk != null) {
                storedByPk.put(entity.pk, entity);
            }
        }
        for (Object row : incoming) {
            if (row instanceof BaseEntity entity && entity.pk != null) {
                keepStoredTimestamps(entity, storedByPk.get(entity.pk));
            }
        }
    }

    private static List<?> readList(Field field, Object owner) {
        try {
            field.setAccessible(true);
            return (List<?>) field.get(owner);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("無法讀取子表欄位 " + field.getName(), e);
        }
    }
}
