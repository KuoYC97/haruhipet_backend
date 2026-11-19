package com.example.haruhi.extrasvc;

import com.example.haruhi.core.graphql.ListArgs;
import com.example.haruhi.core.graphql.ListPage;
import com.example.haruhi.core.graphql.ListQuerySvc;
import com.example.haruhi.core.graphql.ListSort;
import com.example.haruhi.core.graphql.SortDirection;
import org.springframework.graphql.data.method.annotation.Arguments;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * 加價服務的 GraphQL 查詢，schema 見 resources/graphql/extrasvc.graphqls；可搜尋、篩選、排序的欄位見
 * ExtrasvcQry／ExtrasvcBase 的標註。
 */
@Controller
public class ExtrasvcGraphQlController {

    private static final ListSort DEFAULT_SORT = new ListSort("extrasvcId", SortDirection.ASC);

    private final ListQuerySvc listQuery;

    public ExtrasvcGraphQlController(ListQuerySvc listQuery) {
        this.listQuery = listQuery;
    }

    @QueryMapping
    public ListPage<ExtrasvcQry> extrasvcs(@Arguments ListArgs args) {
        return listQuery.query(ExtrasvcQry.class, args, DEFAULT_SORT);
    }
}
