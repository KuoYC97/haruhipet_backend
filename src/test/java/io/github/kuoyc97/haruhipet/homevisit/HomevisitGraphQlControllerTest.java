package io.github.kuoyc97.haruhipet.homevisit;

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
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 到府費率 GraphQL 查詢：參數交給共用列表引擎、回傳欄位對應 schema。 */
@GraphQlTest(HomevisitGraphQlController.class)
@Import(GraphQlExceptionResolver.class)
class HomevisitGraphQlControllerTest {

    @Autowired private GraphQlTester tester;

    @MockitoBean private ListQuerySvc listQuery;

    @Test
    void homevisits回傳費率欄位() {
        HomevisitQry h = new HomevisitQry();
        h.pk = "h1";
        h.kmMin = new BigDecimal("0.0");
        h.kmMax = new BigDecimal("5.5");
        h.fee = new BigDecimal("300.00");
        h.status = ActiveStatus.ACTIVE;
        when(listQuery.query(eq(HomevisitQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(h), 1));

        tester.document(
                        "{ homevisits(page: 0, size: 20) { total items { pk kmMin kmMax fee status }"
                                + " } }")
                .execute()
                .path("homevisits.total")
                .entity(Integer.class)
                .isEqualTo(1)
                .path("homevisits.items[0].kmMax")
                .entity(Double.class)
                .isEqualTo(5.5)
                .path("homevisits.items[0].fee")
                .entity(Double.class)
                .isEqualTo(300.0)
                .path("homevisits.items[0].status")
                .entity(String.class)
                .isEqualTo("ACTIVE");
    }

    @Test
    void 參數完整交給共用引擎_預設依距離下限排序() {
        when(listQuery.query(eq(HomevisitQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(), 0));

        tester.document(
                        "{ homevisits(includeInactive: true, sort: { field: \"fee\", direction: DESC },"
                                + " page: 1, size: 50) { total } }")
                .executeAndVerify();

        ArgumentCaptor<ListArgs> args = ArgumentCaptor.forClass(ListArgs.class);
        verify(listQuery)
                .query(
                        eq(HomevisitQry.class),
                        args.capture(),
                        eq(new ListSort("kmMin", SortDirection.ASC)));
        assertThat(args.getValue())
                .isEqualTo(
                        new ListArgs(
                                null, true, null, new ListSort("fee", SortDirection.DESC), 1, 50));
    }
}
