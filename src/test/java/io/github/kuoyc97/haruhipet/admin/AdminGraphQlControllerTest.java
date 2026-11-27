package io.github.kuoyc97.haruhipet.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.graphql.ListArgs;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import io.github.kuoyc97.haruhipet.web.GraphQlExceptionResolver;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 管理員 GraphQL 查詢：參數交給共用列表引擎、回傳欄位對應 schema、不提供密碼。 */
@GraphQlTest(AdminGraphQlController.class)
@Import(GraphQlExceptionResolver.class)
class AdminGraphQlControllerTest {

    @Autowired private GraphQlTester tester;

    @MockitoBean private ListQuerySvc listQuery;

    @Test
    void admins回傳管理員欄位() {
        AdminQry a = new AdminQry();
        a.pk = "a1";
        a.account = "haruhi";
        a.name = "春日";
        a.status = ActiveStatus.ACTIVE;
        when(listQuery.query(eq(AdminQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(a), 1));

        tester.document("{ admins(page: 0, size: 20) { total items { pk account name status } } }")
                .execute()
                .path("admins.total")
                .entity(Integer.class)
                .isEqualTo(1)
                .path("admins.items[0].account")
                .entity(String.class)
                .isEqualTo("haruhi")
                .path("admins.items[0].name")
                .entity(String.class)
                .isEqualTo("春日")
                .path("admins.items[0].status")
                .entity(String.class)
                .isEqualTo("ACTIVE");
    }

    @Test
    void 不提供密碼欄位() {
        tester.document("{ admins(page: 0, size: 20) { items { pwd } } }")
                .execute()
                .errors()
                .satisfy(errors -> assertThat(errors).isNotEmpty());
    }

    @Test
    void 參數完整交給共用引擎_預設依帳號排序() {
        when(listQuery.query(eq(AdminQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(), 0));

        tester.document(
                        "{ admins(keyword: \"春\", includeInactive: true,"
                                + " sort: { field: \"name\", direction: DESC }, page: 1, size: 50)"
                                + " { total } }")
                .executeAndVerify();

        ArgumentCaptor<ListArgs> args = ArgumentCaptor.forClass(ListArgs.class);
        verify(listQuery)
                .query(
                        eq(AdminQry.class),
                        args.capture(),
                        eq(new ListSort("account", SortDirection.ASC)));
        assertThat(args.getValue())
                .isEqualTo(
                        new ListArgs(
                                "春", true, null, new ListSort("name", SortDirection.DESC), 1, 50));
    }
}
