package io.github.kuoyc97.haruhipet.admin;

import io.github.kuoyc97.haruhipet.core.graphql.ListArgs;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import org.springframework.graphql.data.method.annotation.Arguments;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/** 管理員的 GraphQL 查詢，schema 見 resources/graphql/admin.graphqls；可搜尋、篩選、排序的欄位見 AdminBase 的標註。 */
@Controller
public class AdminGraphQlController {

    private static final ListSort DEFAULT_SORT = new ListSort("account", SortDirection.ASC);

    private final ListQuerySvc listQuery;

    public AdminGraphQlController(ListQuerySvc listQuery) {
        this.listQuery = listQuery;
    }

    @QueryMapping
    public ListPage<AdminQry> admins(@Arguments ListArgs args) {
        return listQuery.query(AdminQry.class, args, DEFAULT_SORT);
    }
}
