package io.github.kuoyc97.haruhipet.core.graphql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.pet.PetQry;
import io.github.kuoyc97.haruhipet.svcorder.SvcorderQry;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** 共用列表查詢的參數檢查、白名單、值轉換（不連 DB）；SQL 行為見 PetGraphQlQueryCountTests。 */
class ListQuerySvcTest {

    private final EntityManager entityManager = mock(EntityManager.class);
    private final ListQuerySvc svc = new ListQuerySvc(entityManager);
    private static final ListSort DEFAULT_SORT = new ListSort("petId", SortDirection.ASC);

    private static ListArgs args(List<ListFilter> filters, ListSort sort, int page, int size) {
        return new ListArgs(null, false, filters, sort, page, size);
    }

    private void assertBadRequest(ListArgs args, String message) {
        assertThatThrownBy(() -> svc.query(PetQry.class, args, DEFAULT_SORT))
                .isInstanceOfSatisfying(
                        ResponseStatusException.class,
                        e -> {
                            assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
                            assertThat(e.getReason()).isEqualTo(message);
                        });
        verifyNoInteractions(entityManager);
    }

    @Test
    void 每頁筆數上限符合前後端契約() {
        assertEquals(
                100,
                ListQuerySvc.MAX_PAGE_SIZE,
                "每頁筆數上限是前後端契約（docs/contracts/api-conventions.md §5）："
                        + "改動須同步前端 query-grid.ts 的 GRID_BLOCK_SIZE、PAGE_SIZE_OPTIONS 與 §5");
    }

    @Test
    void 頁碼與每頁筆數超出範圍回400且不查DB() {
        assertBadRequest(args(null, null, -1, 20), "頁碼不可小於 0");
        assertBadRequest(args(null, null, 0, 0), "每頁筆數須介於 1～100");
        assertBadRequest(args(null, null, 0, 101), "每頁筆數須介於 1～100");
    }

    @Test
    void 不在白名單的排序與篩選欄位回400() {
        assertBadRequest(args(null, new ListSort("rmk", SortDirection.ASC), 0, 20), "不支援的排序欄位：rmk");
        assertBadRequest(
                args(List.of(new ListFilter("rmk", FilterOp.EQ, "x", null)), null, 0, 20),
                "不支援的篩選欄位：rmk");
    }

    @Test
    void 篩選條件缺少值回400() {
        assertBadRequest(
                args(List.of(new ListFilter("name", FilterOp.EQ, null, null)), null, 0, 20),
                "篩選條件缺少值：name");
        assertBadRequest(
                args(List.of(new ListFilter("petId", FilterOp.IN, null, List.of())), null, 0, 20),
                "篩選條件缺少值：petId");
    }

    @Test
    void PetQry的白名單由標註掃描而來() {
        ListSpec spec = ListSpec.of(PetQry.class);

        assertThat(spec.keywordPaths()).containsExactlyInAnyOrder("petId", "name", "member.name");
        assertThat(spec.sortPaths())
                .containsExactlyInAnyOrder(
                        "status",
                        "petId",
                        "name",
                        "sex",
                        "member.name",
                        "species.name",
                        "variety.name",
                        "createTime");
        assertThat(spec.filterPaths())
                .containsExactlyInAnyOrder(
                        "petId", "name", "memberUid", "speciesUid", "varietyUid", "sex", "status");
        assertThat(spec.manyToOneFields())
                .containsExactlyInAnyOrder("member", "species", "variety");
        assertThat(spec.hasStatus()).isTrue();
    }

    @Test
    void 服務訂單的status不是ActiveStatus_不套用停用篩選() {
        ListSpec spec = ListSpec.of(SvcorderQry.class);

        assertThat(spec.hasStatus()).isFalse();
        assertThat(spec.filterPaths())
                .containsExactlyInAnyOrder("petUid", "memberUid", "orderDate", "status");
        assertThat(spec.sortPaths())
                .containsExactlyInAnyOrder(
                        "svcorderId",
                        "orderDate",
                        "status",
                        "totalAmount",
                        "appointment.appointmentId",
                        "pet.name",
                        "createTime");
        assertThat(spec.manyToOneFields())
                .containsExactlyInAnyOrder("appointment", "pet", "member");
    }

    @Test
    void 篩選值依欄位型別轉換() {
        assertThat(ListQuerySvc.convert(String.class, "小白", "name")).isEqualTo("小白");
        assertThat(ListQuerySvc.convert(ActiveStatus.class, "INACTIVE", "status"))
                .isEqualTo(ActiveStatus.INACTIVE);
        assertThat(ListQuerySvc.convert(LocalDate.class, "2020-01-02", "birthday"))
                .isEqualTo(LocalDate.of(2020, 1, 2));
        assertThat(ListQuerySvc.convert(BigDecimal.class, "4.5", "kilogram"))
                .isEqualTo(new BigDecimal("4.5"));
        assertThat(ListQuerySvc.convert(Integer.class, "3", "ver")).isEqualTo(3);
        assertThat(ListQuerySvc.convert(Boolean.class, "true", "flag")).isEqualTo(true);
    }

    @Test
    void 篩選值轉換失敗回400() {
        for (var c :
                List.of(
                        new Object[] {ActiveStatus.class, "DELETED"},
                        new Object[] {LocalDate.class, "2020/01/02"},
                        new Object[] {BigDecimal.class, "abc"},
                        new Object[] {Integer.class, "1.5"},
                        new Object[] {Boolean.class, "yes"})) {
            assertThatThrownBy(() -> ListQuerySvc.convert((Class<?>) c[0], (String) c[1], "f"))
                    .isInstanceOfSatisfying(
                            ResponseStatusException.class,
                            e -> assertThat(e.getReason()).isEqualTo("篩選值不正確：f"));
        }
    }
}
