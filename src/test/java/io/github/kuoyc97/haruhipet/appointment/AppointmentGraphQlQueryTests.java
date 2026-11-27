package io.github.kuoyc97.haruhipet.appointment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import java.util.Map;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.tester.AutoConfigureGraphQlTester;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.test.tester.GraphQlTester;

/**
 * 連本機 DB 驗證 appointments／appointmentsOfDay：毛孩（含飼主、物種、品種）與服務項目以 @BatchMapping 整批取回，SQL 次數不隨筆數增加。
 *
 * <p>與 HaruhiApplicationTests 相同，CI 沒有 DB 而排除（.github/workflows/ci.yml），執行方式見 CLAUDE.md「指令」。
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureGraphQlTester
class AppointmentGraphQlQueryTests {

    private static final String FIELDS =
            "pk appointmentId apptDate apptTime status estMin"
                    + " pet { name member { name } species { name } variety { name } }"
                    + " items { svcType basicsvc { name } extrasvc { name } }";

    @Autowired private GraphQlTester tester;
    @Autowired private EntityManagerFactory entityManagerFactory;

    private Statistics statistics;

    @BeforeEach
    void resetStatistics() {
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
    }

    @Test
    @SuppressWarnings("unchecked")
    void 一頁固定四條SQL_總數_預約_毛孩_服務項目() {
        List<Map<String, Object>> items =
                tester.document("{ appointments(page: 0, size: 100) { items { " + FIELDS + " } } }")
                        .execute()
                        .path("appointments.items")
                        .entity(List.class)
                        .get();
        assumeTrue(items.size() >= 2, "本機 DB 至少要有 2 筆預約");
        assertThat(items).allMatch(a -> a.get("pet") != null);
        assertThat(items).anyMatch(a -> !((List<?>) a.get("items")).isEmpty());

        assertThat(statistics.getPrepareStatementCount()).isEqualTo(4);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 某日全部預約依時間排序_固定三條SQL() {
        List<String> dates =
                tester.document("{ appointments(page: 0, size: 1) { items { apptDate } } }")
                        .execute()
                        .path("appointments.items[*].apptDate")
                        .entityList(String.class)
                        .get();
        assumeTrue(!dates.isEmpty(), "本機 DB 至少要有 1 筆預約");
        statistics.clear();

        List<Map<String, Object>> day =
                tester.document(
                                "{ appointmentsOfDay(apptDate: \""
                                        + dates.get(0)
                                        + "\") { "
                                        + FIELDS
                                        + " } }")
                        .execute()
                        .path("appointmentsOfDay")
                        .entity(List.class)
                        .get();

        assertThat(day).isNotEmpty().allMatch(a -> dates.get(0).equals(a.get("apptDate")));
        List<String> times = day.stream().map(a -> (String) a.get("apptTime")).toList();
        assertThat(times).isSorted();
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(3);
    }
}
