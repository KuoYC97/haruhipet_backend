package io.github.kuoyc97.haruhipet.member;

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

/** 會員 GraphQL 查詢：參數交給共用列表引擎、回傳欄位對應 schema。 */
@GraphQlTest(MemberGraphQlController.class)
@Import(GraphQlExceptionResolver.class)
class MemberGraphQlControllerTest {

    @Autowired private GraphQlTester tester;

    @MockitoBean private ListQuerySvc listQuery;

    @Test
    void members回傳會員欄位() {
        MemberQry m = new MemberQry();
        m.pk = "m1";
        m.memberId = "M00001";
        m.name = "王小明";
        m.mobilePhone = "0912345678";
        m.phone = "0227001234";
        m.status = ActiveStatus.INACTIVE;
        when(listQuery.query(eq(MemberQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(m), 1));

        tester.document(
                        "{ members(page: 0, size: 20) { total items { pk memberId name mobilePhone"
                                + " phone status } } }")
                .execute()
                .path("members.total")
                .entity(Integer.class)
                .isEqualTo(1)
                .path("members.items[0].name")
                .entity(String.class)
                .isEqualTo("王小明")
                .path("members.items[0].mobilePhone")
                .entity(String.class)
                .isEqualTo("0912345678")
                .path("members.items[0].phone")
                .entity(String.class)
                .isEqualTo("0227001234")
                .path("members.items[0].status")
                .entity(String.class)
                .isEqualTo("INACTIVE");
    }

    @Test
    void 參數完整交給共用引擎_預設依會員編號排序() {
        when(listQuery.query(eq(MemberQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(), 0));

        tester.document(
                        "{ members(keyword: \"0912\", includeInactive: true,"
                                + " sort: { field: \"name\", direction: DESC }, page: 1, size: 50)"
                                + " { total } }")
                .executeAndVerify();

        ArgumentCaptor<ListArgs> args = ArgumentCaptor.forClass(ListArgs.class);
        verify(listQuery)
                .query(
                        eq(MemberQry.class),
                        args.capture(),
                        eq(new ListSort("memberId", SortDirection.ASC)));
        assertThat(args.getValue())
                .isEqualTo(
                        new ListArgs(
                                "0912",
                                true,
                                null,
                                new ListSort("name", SortDirection.DESC),
                                1,
                                50));
    }
}
