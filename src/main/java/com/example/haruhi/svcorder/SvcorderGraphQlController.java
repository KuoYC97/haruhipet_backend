package com.example.haruhi.svcorder;

import com.example.haruhi.core.graphql.ListArgs;
import com.example.haruhi.core.graphql.ListPage;
import com.example.haruhi.core.graphql.ListQuerySvc;
import com.example.haruhi.core.graphql.ListSort;
import com.example.haruhi.core.graphql.SortDirection;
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
