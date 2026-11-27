package io.github.kuoyc97.haruhipet.svcorder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.tester.AutoConfigureGraphQlTester;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.test.tester.GraphQlTester;

/**
 * 連本機 DB 驗證 svcorders：依毛孩、會員、狀態篩選，預設依服務日期由新到舊，關聯一次取齊。
 *
 * <p>與 HaruhiApplicationTests 相同，CI 沒有 DB 而排除（.github/workflows/ci.yml），執行方式見 CLAUDE.md「指令」。
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureGraphQlTester
class SvcorderGraphQlQueryTests {

    private static final String FIELDS =
            "pk svcorderId orderDate status petUid memberUid totalAmount"
                    + " appointment { appointmentId } pet { name } member { name }";

    @Autowired private GraphQlTester tester;
    @Autowired private EntityManagerFactory entityManagerFactory;

    private Statistics statistics;

    @BeforeEach
    void resetStatistics() {
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> items(String args) {
        return tester.document("{ svcorders(" + args + ") { items { " + FIELDS + " } } }")
                .execute()
                .path("svcorders.items")
                .entity(List.class)
                .get();
    }

    private List<Map<String, Object>> all() {
        return items("page: 0, size: 100");
    }

    @Test
    void 預設依服務日期由新到舊_一頁兩條SQL() {
        List<Map<String, Object>> orders = all();
        assumeTrue(orders.size() >= 2, "本機 DB 至少要有 2 筆服務訂單");

        List<String> dates = orders.stream().map(o -> (String) o.get("orderDate")).toList();
        List<String> sorted = new ArrayList<>(dates);
        sorted.sort(Comparator.reverseOrder());
        assertThat(dates).isEqualTo(sorted);
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    @Test
    void 依毛孩與會員篩選_排除取消() {
        Map<String, Object> any =
                all().stream().filter(o -> o.get("petUid") != null).findFirst().orElse(null);
        assumeTrue(any != null, "本機 DB 至少要有 1 筆有毛孩的服務訂單");
        String petUid = (String) any.get("petUid");
        String memberUid = (String) any.get("memberUid");

        assertThat(
                        items(
                                "filters: [{ field: \"petUid\", op: EQ, value: \""
                                        + petUid
                                        + "\" }, { field: \"status\", op: NE, value: \"CANCELLED\" }],"
                                        + " page: 0, size: 100"))
                .allMatch(
                        o ->
                                petUid.equals(o.get("petUid"))
                                        && !"CANCELLED".equals(o.get("status")));
        assertThat(
                        items(
                                "filters: [{ field: \"memberUid\", op: EQ, value: \""
                                        + memberUid
                                        + "\" }], page: 0, size: 100"))
                .isNotEmpty()
                .allMatch(o -> Objects.equals(memberUid, o.get("memberUid")));
    }

    @Test
    void 可排序欄位都可執行() {
        for (String field :
                List.of(
                        "svcorderId",
                        "orderDate",
                        "createTime",
                        "status",
                        "totalAmount",
                        "appointment.appointmentId",
                        "pet.name")) {
            for (String direction : List.of("ASC", "DESC")) {
                tester.document(
                                "{ svcorders(sort: { field: \""
                                        + field
                                        + "\", direction: "
                                        + direction
                                        + " }, page: 0, size: 100) { total } }")
                        .executeAndVerify();
            }
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void 依服務日期篩選_依開單時間由早到晚() {
        List<String> dates =
                tester.document("{ svcorders(page: 0, size: 1) { items { orderDate } } }")
                        .execute()
                        .path("svcorders.items[*].orderDate")
                        .entityList(String.class)
                        .get();
        assumeTrue(!dates.isEmpty(), "本機 DB 至少要有 1 筆訂單");
        String date = dates.get(0);

        List<Map<String, Object>> items =
                tester.document(
                                "{ svcorders(filters: [{ field: \"orderDate\", op: EQ, value: \""
                                        + date
                                        + "\" }], sort: { field: \"createTime\", direction: ASC },"
                                        + " page: 0, size: 100) { items { orderDate createTime } } }")
                        .execute()
                        .path("svcorders.items")
                        .entity(List.class)
                        .get();

        assertThat(items).isNotEmpty().allMatch(i -> date.equals(i.get("orderDate")));
        List<String> times = items.stream().map(i -> (String) i.get("createTime")).toList();
        List<String> sorted = new ArrayList<>(times);
        sorted.sort(null);
        assertThat(times).isEqualTo(sorted);
    }
}
