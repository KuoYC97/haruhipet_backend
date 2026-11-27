package io.github.kuoyc97.haruhipet.core.graphql;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import jakarta.persistence.ManyToOne;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 一個 XxxQry 類別的列表查詢設定：由 @Keyword／@Filterable／@Sortable 標註掃描而來，每個類別只掃描一次。 */
record ListSpec(
        Set<String> keywordPaths,
        Set<String> filterPaths,
        Set<String> sortPaths,
        List<String> manyToOneFields,
        boolean hasStatus) {

    private static final Map<Class<?>, ListSpec> CACHE = new ConcurrentHashMap<>();

    static ListSpec of(Class<?> type) {
        return CACHE.computeIfAbsent(type, ListSpec::scan);
    }

    private static ListSpec scan(Class<?> type) {
        Set<String> keyword = new LinkedHashSet<>();
        Set<String> filter = new LinkedHashSet<>();
        Set<String> sort = new LinkedHashSet<>();
        List<String> manyToOne = new ArrayList<>();
        boolean hasStatus = false;
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                String name = field.getName();
                if (field.isAnnotationPresent(ManyToOne.class)) {
                    manyToOne.add(name);
                }
                if (name.equals("status") && field.getType() == ActiveStatus.class) {
                    hasStatus = true;
                }
                Keyword k = field.getAnnotation(Keyword.class);
                if (k != null) {
                    keyword.add(path(name, k.value()));
                }
                Filterable f = field.getAnnotation(Filterable.class);
                if (f != null) {
                    filter.add(path(name, f.value()));
                }
                Sortable s = field.getAnnotation(Sortable.class);
                if (s != null) {
                    sort.add(path(name, s.value()));
                }
            }
        }
        return new ListSpec(
                Set.copyOf(keyword),
                Set.copyOf(filter),
                Set.copyOf(sort),
                List.copyOf(manyToOne),
                hasStatus);
    }

    private static String path(String field, String sub) {
        return sub.isEmpty() ? field : field + "." + sub;
    }
}
