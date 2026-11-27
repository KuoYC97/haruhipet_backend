package io.github.kuoyc97.haruhipet.menu;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import io.github.kuoyc97.haruhipet.web.GraphQlExceptionResolver;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 選單 GraphQL 查詢：列表交給共用引擎；上層節點對整批節點一次查詢。SQL 次數見 MenuGraphQlQueryTests。 */
@GraphQlTest(MenuGraphQlController.class)
@Import(GraphQlExceptionResolver.class)
class MenuGraphQlControllerTest {

    @Autowired private GraphQlTester tester;

    @MockitoBean private ListQuerySvc listQuery;
    @MockitoBean private MenuQryRepository repository;

    private static MenuQry menu(String nodeId, String parentId, String label) {
        MenuQry m = new MenuQry();
        m.pk = "pk-" + nodeId;
        m.nodeId = nodeId;
        m.parentId = parentId;
        m.label = label;
        m.icon = "list";
        m.seq = 1;
        m.status = ActiveStatus.ACTIVE;
        return m;
    }

    @Test
    void 上層節點一次查詢_第一層為null() {
        when(repository.findAllByOrderBySeqAscNodeIdAsc())
                .thenReturn(
                        List.of(
                                menu("basic", null, "基本資料"),
                                menu("pet", "basic", "毛孩"),
                                menu("member", "basic", "會員")));
        when(repository.findByNodeIdIn(anyCollection()))
                .thenReturn(List.of(menu("basic", null, "基本資料")));

        tester.document("{ menuOptions { nodeId parent { label } } }")
                .execute()
                .path("menuOptions[0].parent")
                .valueIsNull()
                .path("menuOptions[1].parent.label")
                .entity(String.class)
                .isEqualTo("基本資料")
                .path("menuOptions[2].parent.label")
                .entity(String.class)
                .isEqualTo("基本資料");

        verify(repository, times(1)).findByNodeIdIn(anyCollection());
    }

    @Test
    void 列表預設依上層節點再依排序值() {
        when(listQuery.query(eq(MenuQry.class), any(), any(), any()))
                .thenReturn(new ListPage<>(List.of(), 0));

        tester.document("{ menus(page: 0, size: 20) { total } }").executeAndVerify();

        verify(listQuery)
                .query(
                        eq(MenuQry.class),
                        any(),
                        eq(new ListSort("parentSortKey", SortDirection.ASC)),
                        eq(new ListSort("seq", SortDirection.ASC)));
    }
}
