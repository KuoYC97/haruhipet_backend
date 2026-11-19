package com.example.haruhi.pet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.haruhi.core.ActiveStatus;
import com.example.haruhi.core.graphql.FilterOp;
import com.example.haruhi.core.graphql.ListArgs;
import com.example.haruhi.core.graphql.ListFilter;
import com.example.haruhi.core.graphql.ListPage;
import com.example.haruhi.core.graphql.ListQuerySvc;
import com.example.haruhi.core.graphql.ListSort;
import com.example.haruhi.core.graphql.SortDirection;
import com.example.haruhi.pet.quote.MemberDependEntity;
import com.example.haruhi.pet.quote.SpeciesDependEntity;
import com.example.haruhi.pet.quote.VarietyDependEntity;
import com.example.haruhi.web.GraphQlExceptionResolver;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.GraphQlTest;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 毛孩 GraphQL 查詢：參數交給共用列表引擎、回傳欄位對應 schema。篩選、排序、分頁的實際行為見 PetGraphQlQueryCountTests。 */
@GraphQlTest(PetGraphQlController.class)
@Import(GraphQlExceptionResolver.class)
class PetGraphQlControllerTest {

    @Autowired private GraphQlTester tester;

    @MockitoBean private ListQuerySvc listQuery;

    static PetQry pet(String pk, String name, String memberName, String varietyName) {
        PetQry p = new PetQry();
        p.pk = pk;
        p.petId = "P" + pk;
        p.name = name;
        p.sex = "M";
        p.status = ActiveStatus.ACTIVE;
        p.speciesUid = "s1";
        MemberDependEntity m = new MemberDependEntity();
        m.pk = "m-" + memberName;
        m.memberId = "M001";
        m.name = memberName;
        p.member = m;
        p.memberUid = m.pk;
        SpeciesDependEntity sp = new SpeciesDependEntity();
        sp.pk = "s1";
        sp.speciesId = "D";
        sp.name = "狗";
        p.species = sp;
        if (varietyName != null) {
            VarietyDependEntity v = new VarietyDependEntity();
            v.pk = "v-" + varietyName;
            v.name = varietyName;
            v.fee = new BigDecimal("200");
            p.variety = v;
            p.varietyUid = v.pk;
        }
        return p;
    }

    @Test
    void pets回傳毛孩欄位與關聯() {
        when(listQuery.query(eq(PetQry.class), any(), any()))
                .thenReturn(
                        new ListPage<>(
                                List.of(pet("p1", "小白", "王小明", "貴賓"), pet("p2", "小黑", "李大華", null)),
                                2));

        tester.document(
                        """
                        { pets(page: 0, size: 20) {
                            total
                            items { pk petId name sex status speciesUid varietyUid
                                    member { pk memberId name } species { name } variety { name fee } } } }
                        """)
                .execute()
                .path("pets.total")
                .entity(Integer.class)
                .isEqualTo(2)
                .path("pets.items[*].name")
                .entityList(String.class)
                .containsExactly("小白", "小黑")
                .path("pets.items[0].status")
                .entity(String.class)
                .isEqualTo("ACTIVE")
                .path("pets.items[*].member.name")
                .entityList(String.class)
                .containsExactly("王小明", "李大華")
                .path("pets.items[0].species.name")
                .entity(String.class)
                .isEqualTo("狗")
                .path("pets.items[0].variety.fee")
                .entity(Double.class)
                .isEqualTo(200.0)
                .path("pets.items[0].varietyUid")
                .entity(String.class)
                .isEqualTo("v-貴賓")
                .path("pets.items[1].variety")
                .valueIsNull();
    }

    @Test
    void 參數完整交給共用引擎_預設依毛孩編號排序() {
        when(listQuery.query(eq(PetQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(), 0));

        tester.document(
                        """
                        { pets(keyword: "小白", includeInactive: true,
                               filters: [{ field: "memberUid", op: EQ, value: "m1" },
                                         { field: "petId", op: IN, values: ["P00001", "P00002"] }],
                               sort: { field: "member.name", direction: DESC }, page: 2, size: 50) {
                            total } }
                        """)
                .executeAndVerify();

        ArgumentCaptor<ListArgs> args = ArgumentCaptor.forClass(ListArgs.class);
        verify(listQuery)
                .query(
                        eq(PetQry.class),
                        args.capture(),
                        eq(new ListSort("petId", SortDirection.ASC)));
        assertThat(args.getValue())
                .isEqualTo(
                        new ListArgs(
                                "小白",
                                true,
                                List.of(
                                        new ListFilter("memberUid", FilterOp.EQ, "m1", null),
                                        new ListFilter(
                                                "petId",
                                                FilterOp.IN,
                                                null,
                                                List.of("P00001", "P00002"))),
                                new ListSort("member.name", SortDirection.DESC),
                                2,
                                50));
    }

    @Test
    void includeInactive預設為false() {
        when(listQuery.query(eq(PetQry.class), any(), any()))
                .thenReturn(new ListPage<>(List.of(), 0));

        tester.document("{ pets(page: 0, size: 10) { total } }").executeAndVerify();

        ArgumentCaptor<ListArgs> args = ArgumentCaptor.forClass(ListArgs.class);
        verify(listQuery).query(eq(PetQry.class), args.capture(), any());
        assertThat(args.getValue()).isEqualTo(new ListArgs(null, false, null, null, 0, 10));
    }
}
