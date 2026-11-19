package com.example.haruhi.homevisit;

import com.example.haruhi.core.graphql.ListArgs;
import com.example.haruhi.core.graphql.ListPage;
import com.example.haruhi.core.graphql.ListQuerySvc;
import com.example.haruhi.core.graphql.ListSort;
import com.example.haruhi.core.graphql.SortDirection;
import org.springframework.graphql.data.method.annotation.Arguments;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/** 到府費率的 GraphQL 查詢，schema 見 resources/graphql/homevisit.graphqls；可篩選、排序的欄位見 HomevisitBase 的標註。 */
@Controller
public class HomevisitGraphQlController {

    private static final ListSort DEFAULT_SORT = new ListSort("kmMin", SortDirection.ASC);

    private final ListQuerySvc listQuery;

    public HomevisitGraphQlController(ListQuerySvc listQuery) {
        this.listQuery = listQuery;
    }

    @QueryMapping
    public ListPage<HomevisitQry> homevisits(@Arguments ListArgs args) {
        return listQuery.query(HomevisitQry.class, args, DEFAULT_SORT);
    }
}
