package io.github.kuoyc97.haruhipet.core.graphql;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.From;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * 共用的 GraphQL 列表查詢引擎：依 ListArgs 對 XxxQry 篩選、排序、分頁並計算總筆數。includeInactive 只套用於型別為 ActiveStatus 的
 * status 欄位。所有 @ManyToOne 關聯以 LEFT JOIN FETCH 一次取齊。可用的欄位由 XxxQry 上的 @Keyword／@Filterable／@Sortable
 * 決定，其餘回 400。規格見 docs/contracts/api-conventions.md §5。
 */
@Service
public class ListQuerySvc {

    /**
     * 前後端契約（api-conventions.md §5），前端 query-grid.ts 的 GRID_BLOCK_SIZE 依此設定；由 ListQuerySvcTest 鎖住。
     */
    public static final int MAX_PAGE_SIZE = 100;

    private final EntityManager entityManager;

    public ListQuerySvc(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    /** defaultSort（及其後的 thenBy）為未給 sort 時的排序；最後再依 pk 排序，方向與第一個排序欄位相同（pk 為 UUIDv7，即建立先後）。 */
    public <T> ListPage<T> query(
            Class<T> type, ListArgs args, ListSort defaultSort, ListSort... thenBy) {
        ListSpec spec = ListSpec.of(type);
        validate(spec, args);
        String keyword =
                args.keyword() == null || args.keyword().isBlank() ? null : args.keyword().trim();
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<T> countRoot = countQuery.from(type);
        Paths countPaths = new Paths(countRoot, Map.of());
        countQuery
                .select(cb.count(countRoot))
                .where(predicates(cb, spec, countPaths, keyword, args));
        long total = entityManager.createQuery(countQuery).getSingleResult();

        long offset = (long) args.page() * args.size();
        if (offset >= total) {
            return new ListPage<>(List.of(), Math.toIntExact(total));
        }

        CriteriaQuery<T> dataQuery = cb.createQuery(type);
        Root<T> root = dataQuery.from(type);
        Map<String, Join<?, ?>> fetched = new HashMap<>();
        for (String relation : spec.manyToOneFields()) {
            fetched.put(relation, (Join<?, ?>) root.fetch(relation, JoinType.LEFT));
        }
        Paths paths = new Paths(root, fetched);
        List<ListSort> sorts =
                args.sort() != null ? List.of(args.sort()) : defaultSorts(defaultSort, thenBy);
        List<Order> orders = new ArrayList<>();
        for (ListSort sort : sorts) {
            Expression<?> sortPath = paths.get(sort.field());
            orders.add(
                    sort.direction() == SortDirection.DESC ? cb.desc(sortPath) : cb.asc(sortPath));
        }
        orders.add(
                sorts.get(0).direction() == SortDirection.DESC
                        ? cb.desc(root.get("pk"))
                        : cb.asc(root.get("pk")));
        dataQuery.select(root).where(predicates(cb, spec, paths, keyword, args)).orderBy(orders);
        List<T> items =
                entityManager
                        .createQuery(dataQuery)
                        .setFirstResult(Math.toIntExact(offset))
                        .setMaxResults(args.size())
                        .getResultList();
        return new ListPage<>(items, Math.toIntExact(total));
    }

    private static List<ListSort> defaultSorts(ListSort first, ListSort... thenBy) {
        List<ListSort> sorts = new ArrayList<>();
        sorts.add(first);
        sorts.addAll(List.of(thenBy));
        return sorts;
    }

    private static void validate(ListSpec spec, ListArgs args) {
        if (args.page() < 0) {
            throw bad("頁碼不可小於 0");
        }
        if (args.size() < 1 || args.size() > MAX_PAGE_SIZE) {
            throw bad("每頁筆數須介於 1～" + MAX_PAGE_SIZE);
        }
        if (args.sort() != null && !spec.sortPaths().contains(args.sort().field())) {
            throw bad("不支援的排序欄位：" + args.sort().field());
        }
        if (args.filters() == null) {
            return;
        }
        for (ListFilter filter : args.filters()) {
            if (!spec.filterPaths().contains(filter.field())) {
                throw bad("不支援的篩選欄位：" + filter.field());
            }
            boolean needsValue =
                    filter.op() != FilterOp.IN
                            && filter.op() != FilterOp.IS_NULL
                            && filter.op() != FilterOp.IS_NOT_NULL;
            if (needsValue && filter.value() == null) {
                throw bad("篩選條件缺少值：" + filter.field());
            }
            if (filter.op() == FilterOp.IN
                    && (filter.values() == null || filter.values().isEmpty())) {
                throw bad("篩選條件缺少值：" + filter.field());
            }
        }
    }

    private static Predicate[] predicates(
            CriteriaBuilder cb, ListSpec spec, Paths paths, String keyword, ListArgs args) {
        List<Predicate> result = new ArrayList<>();
        if (spec.hasStatus() && !args.includeInactive()) {
            result.add(cb.equal(paths.get("status"), ActiveStatus.ACTIVE));
        }
        if (keyword != null && !spec.keywordPaths().isEmpty()) {
            String pattern = "%" + keyword.toLowerCase() + "%";
            result.add(
                    cb.or(
                            spec.keywordPaths().stream()
                                    .map(
                                            p ->
                                                    cb.like(
                                                            cb.lower(paths.get(p).as(String.class)),
                                                            pattern))
                                    .toArray(Predicate[]::new)));
        }
        if (args.filters() != null) {
            for (ListFilter filter : args.filters()) {
                result.add(filter(cb, paths.get(filter.field()), filter));
            }
        }
        return result.toArray(Predicate[]::new);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Predicate filter(CriteriaBuilder cb, Path<?> path, ListFilter filter) {
        Class<?> type = path.getJavaType();
        return switch (filter.op()) {
            case IS_NULL -> cb.isNull(path);
            case IS_NOT_NULL -> cb.isNotNull(path);
            case IN ->
                    path.in(
                            filter.values().stream()
                                    .map(v -> convert(type, v, filter.field()))
                                    .toList());
            case LIKE ->
                    cb.like(
                            cb.lower(path.as(String.class)),
                            "%" + filter.value().toLowerCase() + "%");
            case EQ -> cb.equal(path, convert(type, filter.value(), filter.field()));
            case NE -> cb.notEqual(path, convert(type, filter.value(), filter.field()));
            case GT ->
                    cb.greaterThan(
                            (Expression<Comparable>) path,
                            (Comparable) convert(type, filter.value(), filter.field()));
            case GTE ->
                    cb.greaterThanOrEqualTo(
                            (Expression<Comparable>) path,
                            (Comparable) convert(type, filter.value(), filter.field()));
            case LT ->
                    cb.lessThan(
                            (Expression<Comparable>) path,
                            (Comparable) convert(type, filter.value(), filter.field()));
            case LTE ->
                    cb.lessThanOrEqualTo(
                            (Expression<Comparable>) path,
                            (Comparable) convert(type, filter.value(), filter.field()));
        };
    }

    /** 篩選值（字串）依欄位型別轉換；轉換失敗回 400。 */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static Object convert(Class<?> type, String value, String field) {
        try {
            if (type == String.class) {
                return value;
            }
            if (type.isEnum()) {
                return Enum.valueOf((Class<Enum>) type, value);
            }
            if (type == LocalDate.class) {
                return LocalDate.parse(value);
            }
            if (type == LocalDateTime.class) {
                return LocalDateTime.parse(value);
            }
            if (type == BigDecimal.class) {
                return new BigDecimal(value);
            }
            if (type == Integer.class || type == int.class) {
                return Integer.valueOf(value);
            }
            if (type == Long.class || type == long.class) {
                return Long.valueOf(value);
            }
            if (type == Boolean.class || type == boolean.class) {
                if (!value.equals("true") && !value.equals("false")) {
                    throw new IllegalArgumentException(value);
                }
                return Boolean.valueOf(value);
            }
        } catch (RuntimeException e) {
            throw bad("篩選值不正確：" + field);
        }
        throw new IllegalStateException("不支援的篩選欄位型別：" + type.getName());
    }

    private static ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    /**
     * 依欄位路徑（如 "member.name"）取得查詢中的欄位。關聯在資料查詢中沿用 LEFT JOIN FETCH，在總筆數查詢中依需要建立 LEFT JOIN， 不用隱含的 inner
     * join，沒有關聯資料的列才不會被濾掉。
     */
    private static final class Paths {
        private final From<?, ?> root;
        private final Map<String, Join<?, ?>> joins;

        Paths(From<?, ?> root, Map<String, Join<?, ?>> joins) {
            this.root = root;
            this.joins = new HashMap<>(joins);
        }

        <Y> Path<Y> get(String path) {
            int dot = path.indexOf('.');
            if (dot < 0) {
                return root.get(path);
            }
            String relation = path.substring(0, dot);
            Join<?, ?> join = joins.computeIfAbsent(relation, r -> root.join(r, JoinType.LEFT));
            return join.get(path.substring(dot + 1));
        }
    }
}
