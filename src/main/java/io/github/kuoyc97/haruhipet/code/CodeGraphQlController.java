package io.github.kuoyc97.haruhipet.code;

import io.github.kuoyc97.haruhipet.code.quote.CodeItemQry;
import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.graphql.FilterOp;
import io.github.kuoyc97.haruhipet.core.graphql.ListArgs;
import io.github.kuoyc97.haruhipet.core.graphql.ListFilter;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import java.util.List;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.Arguments;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * 共用代碼的 GraphQL 查詢，schema 見 resources/graphql/code.graphqls；可搜尋、篩選、排序的欄位見 CodeBase／CodeItemBase
 * 的標註。
 */
@Controller
public class CodeGraphQlController {

    private static final ListSort DEFAULT_SORT = new ListSort("codeId", SortDirection.ASC);

    /** code.md C-4：明細依 seq、再依 name 排序 */
    private static final ListSort ITEM_SORT = new ListSort("seq", SortDirection.ASC);

    private static final ListSort ITEM_THEN_BY = new ListSort("name", SortDirection.ASC);

    private final ListQuerySvc listQuery;
    private final CodeRepository repository;

    public CodeGraphQlController(ListQuerySvc listQuery, CodeRepository repository) {
        this.listQuery = listQuery;
        this.repository = repository;
    }

    @QueryMapping
    public ListPage<CodeQry> codes(@Arguments ListArgs args) {
        return listQuery.query(CodeQry.class, args, DEFAULT_SORT);
    }

    /** 只列啟用的明細；類別不存在或停用時回空列表。 */
    @QueryMapping
    public ListPage<CodeItemQry> codeItems(
            @Argument String codeId,
            @Argument String keyword,
            @Argument ListSort sort,
            @Argument int page,
            @Argument int size) {
        return repository
                .findByCodeId(codeId)
                .filter(code -> code.status == ActiveStatus.ACTIVE)
                .map(
                        code ->
                                listQuery.query(
                                        CodeItemQry.class,
                                        new ListArgs(
                                                keyword,
                                                false,
                                                List.of(
                                                        new ListFilter(
                                                                "codeUid",
                                                                FilterOp.EQ,
                                                                code.pk,
                                                                null)),
                                                sort,
                                                page,
                                                size),
                                        ITEM_SORT,
                                        ITEM_THEN_BY))
                .orElseGet(() -> new ListPage<>(List.of(), 0));
    }
}
