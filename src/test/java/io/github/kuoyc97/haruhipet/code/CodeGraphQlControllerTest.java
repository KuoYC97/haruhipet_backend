package io.github.kuoyc97.haruhipet.code;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.code.quote.CodeItemQry;
import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.graphql.FilterOp;
import io.github.kuoyc97.haruhipet.core.graphql.ListArgs;
import io.github.kuoyc97.haruhipet.core.graphql.ListFilter;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import io.github.kuoyc97.haruhipet.web.GraphQlExceptionResolver;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 共用代碼 GraphQL 查詢：類別列表交給共用引擎；明細只查啟用類別底下的啟用明細。 */
@GraphQlTest(CodeGraphQlController.class)
@Import(GraphQlExceptionResolver.class)
class CodeGraphQlControllerTest {

    private static final ListSort SEQ = new ListSort("seq", SortDirection.ASC);
    private static final ListSort NAME = new ListSort("name", SortDirection.ASC);

    @Autowired private GraphQlTester tester;

    @MockitoBean private ListQuerySvc listQuery;
    @MockitoBean private CodeRepository repository;

    private static CodeEntity code(ActiveStatus status) {
        CodeEntity c = new CodeEntity();
        c.pk = "c1";
        c.codeId = "D001";
        c.status = status;
        return c;
    }

    @Test
    void codes回傳類別欄位_預設依類別代碼排序() {
        CodeQry c = new CodeQry();
        c.pk = "c1";
        c.codeId = "D001";
        c.name = "毛質";
        c.status = ActiveStatus.INACTIVE;
        when(listQuery.query(eq(CodeQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(c), 1));

        tester.document(
                        "{ codes(includeInactive: true, page: 0, size: 20) { total items { pk codeId"
                                + " name status } } }")
                .execute()
                .path("codes.items[0].codeId")
                .entity(String.class)
                .isEqualTo("D001")
                .path("codes.items[0].status")
                .entity(String.class)
                .isEqualTo("INACTIVE");

        ArgumentCaptor<ListArgs> args = ArgumentCaptor.forClass(ListArgs.class);
        verify(listQuery)
                .query(
                        eq(CodeQry.class),
                        args.capture(),
                        eq(new ListSort("codeId", SortDirection.ASC)));
        assertThat(args.getValue()).isEqualTo(new ListArgs(null, true, null, null, 0, 20));
    }

    @Test
    void codeItems_啟用類別_以類別pk篩選只列啟用明細_預設依seq再依名稱排序() {
        when(repository.findByCodeId("D001")).thenReturn(Optional.of(code(ActiveStatus.ACTIVE)));
        CodeItemQry item = new CodeItemQry();
        item.pk = "i1";
        item.codeItemId = "S";
        item.name = "短毛";
        item.seq = 1;
        item.status = ActiveStatus.ACTIVE;
        when(listQuery.query(eq(CodeItemQry.class), any(), any(), any()))
                .thenReturn(new ListPage<>(List.of(item), 1));

        tester.document(
                        "{ codeItems(codeId: \"D001\", keyword: \"短\", page: 0, size: 100) { total"
                                + " items { pk codeItemId name seq status } } }")
                .execute()
                .path("codeItems.items[0].name")
                .entity(String.class)
                .isEqualTo("短毛")
                .path("codeItems.items[0].seq")
                .entity(Integer.class)
                .isEqualTo(1);

        ArgumentCaptor<ListArgs> args = ArgumentCaptor.forClass(ListArgs.class);
        verify(listQuery).query(eq(CodeItemQry.class), args.capture(), eq(SEQ), eq(NAME));
        assertThat(args.getValue())
                .isEqualTo(
                        new ListArgs(
                                "短",
                                false,
                                List.of(new ListFilter("codeUid", FilterOp.EQ, "c1", null)),
                                null,
                                0,
                                100));
    }

    @Test
    void codeItems_類別停用或不存在時回空列表() {
        when(repository.findByCodeId("D001")).thenReturn(Optional.of(code(ActiveStatus.INACTIVE)));
        when(repository.findByCodeId("NONE")).thenReturn(Optional.empty());

        for (String codeId : List.of("D001", "NONE")) {
            tester.document(
                            "{ codeItems(codeId: \""
                                    + codeId
                                    + "\", page: 0, size: 100) { total items { pk } } }")
                    .execute()
                    .path("codeItems.total")
                    .entity(Integer.class)
                    .isEqualTo(0);
        }
        verifyNoInteractions(listQuery);
    }
}
