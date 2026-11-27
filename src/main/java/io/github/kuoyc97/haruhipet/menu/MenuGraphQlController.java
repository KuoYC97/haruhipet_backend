package io.github.kuoyc97.haruhipet.menu;

import io.github.kuoyc97.haruhipet.core.graphql.ListArgs;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.graphql.data.method.annotation.Arguments;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * 選單的 GraphQL 查詢，schema 見 resources/graphql/menu.graphqls；可搜尋、篩選、排序的欄位見 MenuQry／MenuBase 的標註。
 * 上層節點以 @BatchMapping 對整頁一次查詢。
 */
@Controller
public class MenuGraphQlController {

    /** menu.md D-1：依上層節點（第一層在前）、再依排序值 */
    private static final ListSort DEFAULT_SORT = new ListSort("parentSortKey", SortDirection.ASC);

    private static final ListSort THEN_BY_SEQ = new ListSort("seq", SortDirection.ASC);

    private final ListQuerySvc listQuery;
    private final MenuQryRepository repository;

    public MenuGraphQlController(ListQuerySvc listQuery, MenuQryRepository repository) {
        this.listQuery = listQuery;
        this.repository = repository;
    }

    @QueryMapping
    public ListPage<MenuQry> menus(@Arguments ListArgs args) {
        return listQuery.query(MenuQry.class, args, DEFAULT_SORT, THEN_BY_SEQ);
    }

    /** 全部節點（含停用，不分頁），供側邊選單與選單編輯頁；依排序值遞增。 */
    @QueryMapping
    public List<MenuQry> menuOptions() {
        return repository.findAllByOrderBySeqAscNodeIdAsc();
    }

    @BatchMapping(typeName = "Menu")
    public Map<MenuQry, MenuQry> parent(List<MenuQry> menus) {
        List<String> parentIds =
                menus.stream().map(m -> m.parentId).filter(Objects::nonNull).distinct().toList();
        Map<String, MenuQry> parents =
                parentIds.isEmpty()
                        ? Map.of()
                        : repository.findByNodeIdIn(parentIds).stream()
                                .collect(Collectors.toMap(m -> m.nodeId, Function.identity()));
        Map<MenuQry, MenuQry> result = new LinkedHashMap<>();
        for (MenuQry m : menus) {
            MenuQry parent = m.parentId == null ? null : parents.get(m.parentId);
            if (parent != null) {
                result.put(m, parent);
            }
        }
        return result;
    }
}
