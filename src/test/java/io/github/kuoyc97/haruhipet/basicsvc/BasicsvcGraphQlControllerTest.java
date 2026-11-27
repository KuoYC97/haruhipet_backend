package io.github.kuoyc97.haruhipet.basicsvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.graphql.FilterOp;
import io.github.kuoyc97.haruhipet.core.graphql.ListArgs;
import io.github.kuoyc97.haruhipet.core.graphql.ListFilter;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import io.github.kuoyc97.haruhipet.pet.quote.SpeciesDependEntity;
import io.github.kuoyc97.haruhipet.web.GraphQlExceptionResolver;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 基本服務 GraphQL 查詢：參數交給共用列表引擎、回傳欄位對應 schema。 */
@GraphQlTest(BasicsvcGraphQlController.class)
@Import(GraphQlExceptionResolver.class)
class BasicsvcGraphQlControllerTest {

    @Autowired private GraphQlTester tester;

    @MockitoBean private ListQuerySvc listQuery;

    @Test
    void basicsvcs回傳服務欄位與種類() {
        BasicsvcQry b = new BasicsvcQry();
        b.pk = "b1";
        b.basicsvcId = "B001";
        b.name = "洗澡";
        b.speciesUid = "s1";
        b.status = ActiveStatus.ACTIVE;
        SpeciesDependEntity sp = new SpeciesDependEntity();
        sp.pk = "s1";
        sp.name = "狗";
        b.species = sp;
        when(listQuery.query(eq(BasicsvcQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(b), 1));

        tester.document(
                        "{ basicsvcs(page: 0, size: 20) { total items { pk basicsvcId name speciesUid"
                                + " status species { pk name } } } }")
                .execute()
                .path("basicsvcs.total")
                .entity(Integer.class)
                .isEqualTo(1)
                .path("basicsvcs.items[0].name")
                .entity(String.class)
                .isEqualTo("洗澡")
                .path("basicsvcs.items[0].speciesUid")
                .entity(String.class)
                .isEqualTo("s1")
                .path("basicsvcs.items[0].species.name")
                .entity(String.class)
                .isEqualTo("狗");
    }

    @Test
    void 參數完整交給共用引擎_預設依服務編號排序() {
        when(listQuery.query(eq(BasicsvcQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(), 0));

        tester.document(
                        "{ basicsvcs(keyword: \"洗\", filters: [{ field: \"speciesUid\", op: EQ,"
                                + " value: \"s1\" }], sort: { field: \"species.name\", direction: DESC },"
                                + " page: 0, size: 100) { total } }")
                .executeAndVerify();

        ArgumentCaptor<ListArgs> args = ArgumentCaptor.forClass(ListArgs.class);
        verify(listQuery)
                .query(
                        eq(BasicsvcQry.class),
                        args.capture(),
                        eq(new ListSort("basicsvcId", SortDirection.ASC)));
        assertThat(args.getValue())
                .isEqualTo(
                        new ListArgs(
                                "洗",
                                false,
                                List.of(new ListFilter("speciesUid", FilterOp.EQ, "s1", null)),
                                new ListSort("species.name", SortDirection.DESC),
                                0,
                                100));
    }
}
