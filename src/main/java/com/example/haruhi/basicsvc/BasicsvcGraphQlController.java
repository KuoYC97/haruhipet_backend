package com.example.haruhi.basicsvc;

import com.example.haruhi.core.graphql.ListArgs;
import com.example.haruhi.core.graphql.ListPage;
import com.example.haruhi.core.graphql.ListQuerySvc;
import com.example.haruhi.core.graphql.ListSort;
import com.example.haruhi.core.graphql.SortDirection;
import org.springframework.graphql.data.method.annotation.Arguments;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * 基本服務的 GraphQL 查詢，schema 見 resources/graphql/basicsvc.graphqls；可搜尋、篩選、排序的欄位見
 * BasicsvcQry／BasicsvcBase 的標註。
 */
@Controller
public class BasicsvcGraphQlController {

    private static final ListSort DEFAULT_SORT = new ListSort("basicsvcId", SortDirection.ASC);

    private final ListQuerySvc listQuery;

    public BasicsvcGraphQlController(ListQuerySvc listQuery) {
        this.listQuery = listQuery;
    }

    @QueryMapping
    public ListPage<BasicsvcQry> basicsvcs(@Arguments ListArgs args) {
        return listQuery.query(BasicsvcQry.class, args, DEFAULT_SORT);
    }
}
