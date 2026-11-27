package io.github.kuoyc97.haruhipet.style;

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
 * 連本機 DB 驗證 styles／styleOptions：部位連同種類一次取回、選項以 @BatchMapping 整批取回，SQL 次數不隨部位數增加。
 *
 * <p>與 HaruhiApplicationTests 相同，CI 沒有 DB 而排除（.github/workflows/ci.yml），執行方式見 CLAUDE.md「指令」。
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureGraphQlTester
class StyleGraphQlQueryTests {

    private static final String FIELDS =
            "pk speciesUid name isMulti seq status species { name } items { name seq status }";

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
    void 全部部位與選項_固定兩條SQL() {
        List<Map<String, Object>> styles =
                tester.document("{ styleOptions { " + FIELDS + " } }")
                        .execute()
                        .path("styleOptions")
                        .entity(List.class)
                        .get();
        assumeTrue(styles.size() >= 2, "本機 DB 至少要有 2 個造型部位");
        assertThat(styles).anyMatch(s -> !((List<?>) s.get("items")).isEmpty());

        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 查詢頁一頁固定三條SQL_預設依種類再依排序值() {
        List<Map<String, Object>> styles =
                tester.document(
                                "{ styles(includeInactive: true, page: 0, size: 100) { items { "
                                        + FIELDS
                                        + " } } }")
                        .execute()
                        .path("styles.items")
                        .entity(List.class)
                        .get();
        assumeTrue(styles.size() >= 2, "本機 DB 至少要有 2 個造型部位");

        List<String> keys =
                styles.stream()
                        .map(
                                s ->
                                        ((Map<String, Object>) s.get("species")).get("name")
                                                + String.format("%05d", (Integer) s.get("seq")))
                        .toList();
        assertThat(keys).isSorted();
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(3);
    }
}
