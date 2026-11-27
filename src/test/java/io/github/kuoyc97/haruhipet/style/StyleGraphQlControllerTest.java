package io.github.kuoyc97.haruhipet.style;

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
import io.github.kuoyc97.haruhipet.style.quote.StyleItemQry;
import io.github.kuoyc97.haruhipet.web.GraphQlExceptionResolver;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 造型部位 GraphQL 查詢：列表交給共用引擎；選項對整批部位一次查詢。SQL 次數見 StyleGraphQlQueryTests。 */
@GraphQlTest(StyleGraphQlController.class)
@Import(GraphQlExceptionResolver.class)
class StyleGraphQlControllerTest {

    @Autowired private GraphQlTester tester;

    @MockitoBean private ListQuerySvc listQuery;
    @MockitoBean private StyleQryRepository repository;

    private static StyleQry style(String pk) {
        StyleQry s = new StyleQry();
        s.pk = pk;
        s.speciesUid = "dog";
        s.name = "部位" + pk;
        s.isMulti = "N";
        s.seq = 1;
        s.status = ActiveStatus.ACTIVE;
        return s;
    }

    @Test
    void 造型選項_選項一次查詢並分到所屬部位() {
        when(repository.findAllWithSpecies()).thenReturn(List.of(style("s1"), style("s2")));
        StyleItemQry item = new StyleItemQry();
        item.pk = "i1";
        item.styleUid = "s2";
        item.name = "圓臉";
        item.seq = 1;
        item.status = ActiveStatus.ACTIVE;
        when(repository.findItems(anyCollection())).thenReturn(List.of(item));

        tester.document("{ styleOptions { pk isMulti items { name } } }")
                .execute()
                .path("styleOptions[0].items")
                .entityList(Object.class)
                .hasSize(0)
                .path("styleOptions[1].items[0].name")
                .entity(String.class)
                .isEqualTo("圓臉");

        verify(repository, times(1)).findItems(anyCollection());
    }

    @Test
    void 列表預設依種類_排序值_名稱排序() {
        when(listQuery.query(eq(StyleQry.class), any(), any(), any(), any()))
                .thenReturn(new ListPage<>(List.of(), 0));

        tester.document("{ styles(page: 0, size: 20) { total } }").executeAndVerify();

        verify(listQuery)
                .query(
                        eq(StyleQry.class),
                        any(),
                        eq(new ListSort("species.name", SortDirection.ASC)),
                        eq(new ListSort("seq", SortDirection.ASC)),
                        eq(new ListSort("name", SortDirection.ASC)));
    }
}
