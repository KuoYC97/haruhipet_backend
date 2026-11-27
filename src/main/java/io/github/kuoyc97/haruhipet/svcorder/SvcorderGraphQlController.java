package io.github.kuoyc97.haruhipet.svcorder;

import io.github.kuoyc97.haruhipet.core.graphql.ListArgs;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import org.springframework.graphql.data.method.annotation.Arguments;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * 服務訂單的 GraphQL 查詢，schema 見 resources/graphql/svcorder.graphqls；可篩選、排序的欄位見 SvcorderQry／SvcorderBase
 * 的標註。
 */
@Controller
public class SvcorderGraphQlController {

    private static final ListSort DEFAULT_SORT = new ListSort("orderDate", SortDirection.DESC);

    private final ListQuerySvc listQuery;

    public SvcorderGraphQlController(ListQuerySvc listQuery) {
        this.listQuery = listQuery;
    }

    @QueryMapping
    public ListPage<SvcorderQry> svcorders(@Arguments ListArgs args) {
        return listQuery.query(SvcorderQry.class, args, DEFAULT_SORT);
    }
}
