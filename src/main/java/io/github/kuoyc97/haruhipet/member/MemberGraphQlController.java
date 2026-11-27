package io.github.kuoyc97.haruhipet.member;

import io.github.kuoyc97.haruhipet.core.graphql.ListArgs;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import org.springframework.graphql.data.method.annotation.Arguments;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/** 會員的 GraphQL 查詢，schema 見 resources/graphql/member.graphqls；可搜尋、篩選、排序的欄位見 MemberBase 的標註。 */
@Controller
public class MemberGraphQlController {

    private static final ListSort DEFAULT_SORT = new ListSort("memberId", SortDirection.ASC);

    private final ListQuerySvc listQuery;

    public MemberGraphQlController(ListQuerySvc listQuery) {
        this.listQuery = listQuery;
    }

    @QueryMapping
    public ListPage<MemberQry> members(@Arguments ListArgs args) {
        return listQuery.query(MemberQry.class, args, DEFAULT_SORT);
    }
}
