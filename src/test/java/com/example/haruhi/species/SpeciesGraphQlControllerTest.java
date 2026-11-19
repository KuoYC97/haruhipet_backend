package com.example.haruhi.species;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.haruhi.core.ActiveStatus;
import com.example.haruhi.core.graphql.ListArgs;
import com.example.haruhi.core.graphql.ListPage;
import com.example.haruhi.core.graphql.ListQuerySvc;
import com.example.haruhi.core.graphql.ListSort;
import com.example.haruhi.core.graphql.SortDirection;
import com.example.haruhi.species.quote.SpeciesVarietyQry;
import com.example.haruhi.web.GraphQlExceptionResolver;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 種類 GraphQL 查詢：列表交給共用引擎；選項的子表對整批種類各查一次。SQL 次數見 SpeciesGraphQlQueryTests。 */
@GraphQlTest(SpeciesGraphQlController.class)
@Import(GraphQlExceptionResolver.class)
class SpeciesGraphQlControllerTest {

    @Autowired private GraphQlTester tester;

    @MockitoBean private ListQuerySvc listQuery;
    @MockitoBean private SpeciesQryRepository repository;

    private static SpeciesQry species(String pk, String id) {
        SpeciesQry s = new SpeciesQry();
        s.pk = pk;
        s.speciesId = id;
        s.name = id;
        s.status = ActiveStatus.ACTIVE;
        return s;
    }

    @Test
    void 種類選項_子表各查一次並分到所屬種類() {
        when(repository.findAllByOrderBySpeciesIdAsc())
                .thenReturn(List.of(species("s1", "D"), species("s2", "C")));
        SpeciesVarietyQry v = new SpeciesVarietyQry();
        v.pk = "v1";
        v.speciesUid = "s2";
        v.name = "波斯";
        v.status = ActiveStatus.ACTIVE;
        when(repository.findVarieties(anyCollection())).thenReturn(List.of(v));
        when(repository.findSizes(anyCollection())).thenReturn(List.of());
        when(repository.findCoats(anyCollection())).thenReturn(List.of());

        tester.document("{ speciesOptions { pk sizes { pk } varieties { name } coats { pk } } }")
                .execute()
                .path("speciesOptions[0].varieties")
                .entityList(Object.class)
                .hasSize(0)
                .path("speciesOptions[1].varieties[0].name")
                .entity(String.class)
                .isEqualTo("波斯");

        verify(repository, times(1)).findVarieties(anyCollection());
        verify(repository, times(1)).findSizes(anyCollection());
        verify(repository, times(1)).findCoats(anyCollection());
    }

    @Test
    void 列表參數交給共用引擎_預設依種類代碼排序() {
        when(listQuery.query(eq(SpeciesQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(), 0));

        tester.document("{ speciesPage(includeInactive: true, page: 0, size: 20) { total } }")
                .executeAndVerify();

        ArgumentCaptor<ListArgs> args = ArgumentCaptor.forClass(ListArgs.class);
        verify(listQuery)
                .query(
                        eq(SpeciesQry.class),
                        args.capture(),
                        eq(new ListSort("speciesId", SortDirection.ASC)));
        assertThat(args.getValue()).isEqualTo(new ListArgs(null, true, null, null, 0, 20));
    }
}
