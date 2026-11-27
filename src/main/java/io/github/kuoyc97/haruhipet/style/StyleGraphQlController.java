package io.github.kuoyc97.haruhipet.style;

import io.github.kuoyc97.haruhipet.core.graphql.ListArgs;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import io.github.kuoyc97.haruhipet.style.quote.StyleItemQry;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.graphql.data.method.annotation.Arguments;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * 造型部位的 GraphQL 查詢，schema 見 resources/graphql/style.graphqls；可搜尋、篩選、排序的欄位見 StyleQry／StyleBase 的標註。
 * 選項以 @BatchMapping 對整批部位一次查詢。
 */
@Controller
public class StyleGraphQlController {

    /** style.md D-1：依適用種類、再依排序值、再依名稱 */
    private static final ListSort DEFAULT_SORT = new ListSort("species.name", SortDirection.ASC);

    private static final ListSort THEN_BY_SEQ = new ListSort("seq", SortDirection.ASC);

    private static final ListSort THEN_BY_NAME = new ListSort("name", SortDirection.ASC);

    private final ListQuerySvc listQuery;
    private final StyleQryRepository repository;

    public StyleGraphQlController(ListQuerySvc listQuery, StyleQryRepository repository) {
        this.listQuery = listQuery;
        this.repository = repository;
    }

    @QueryMapping
    public ListPage<StyleQry> styles(@Arguments ListArgs args) {
        return listQuery.query(StyleQry.class, args, DEFAULT_SORT, THEN_BY_SEQ, THEN_BY_NAME);
    }

    /** 全部部位（含停用，不分頁）與其選項，供訂單編輯頁的造型分頁；停用的過濾由呼叫端依情境處理。 */
    @QueryMapping
    public List<StyleQry> styleOptions() {
        return repository.findAllWithSpecies();
    }

    @BatchMapping(typeName = "Style")
    public Map<StyleQry, List<StyleItemQry>> items(List<StyleQry> styles) {
        Map<String, List<StyleItemQry>> byStyle =
                repository.findItems(styles.stream().map(s -> s.pk).toList()).stream()
                        .collect(Collectors.groupingBy(i -> i.styleUid));
        Map<StyleQry, List<StyleItemQry>> result = new LinkedHashMap<>();
        for (StyleQry s : styles) {
            result.put(s, byStyle.getOrDefault(s.pk, List.of()));
        }
        return result;
    }
}
