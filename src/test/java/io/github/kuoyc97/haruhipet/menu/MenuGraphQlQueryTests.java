package io.github.kuoyc97.haruhipet.menu;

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
 * 連本機 DB 驗證 menus／menuOptions：上層節點以 @BatchMapping 整批取回；預設排序第一層節點在前、組內依排序值。
 *
 * <p>與 HaruhiApplicationTests 相同，CI 沒有 DB 而排除（.github/workflows/ci.yml），執行方式見 CLAUDE.md「指令」。
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureGraphQlTester
class MenuGraphQlQueryTests {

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
    void 查詢頁一頁固定三條SQL_第一層在前_上層節點帶出名稱() {
        List<Map<String, Object>> menus =
                tester.document(
                                "{ menus(includeInactive: true, page: 0, size: 100) { items { nodeId"
                                        + " parentId seq parent { nodeId label } } } }")
                        .execute()
                        .path("menus.items")
                        .entity(List.class)
                        .get();
        assumeTrue(menus.stream().anyMatch(m -> m.get("parentId") != null), "本機 DB 要有子節點");

        int firstChild = 0;
        while (menus.get(firstChild).get("parentId") == null) {
            firstChild++;
        }
        assertThat(firstChild).as("第一層節點排在最前").isPositive();
        assertThat(menus.subList(firstChild, menus.size()))
                .allMatch(m -> m.get("parentId") != null)
                .allMatch(
                        m ->
                                m.get("parentId")
                                        .equals(
                                                ((Map<String, Object>) m.get("parent"))
                                                        .get("nodeId")));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(3);
    }

    @Test
    @SuppressWarnings("unchecked")
    void 全部節點_一條SQL() {
        List<Map<String, Object>> menus =
                tester.document("{ menuOptions { nodeId label parentId path icon seq status } }")
                        .execute()
                        .path("menuOptions")
                        .entity(List.class)
                        .get();

        assertThat(menus).isNotEmpty();
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }
}
