package io.github.kuoyc97.haruhipet.species;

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
 * 連本機 DB 驗證 speciesOptions：體型、品種、毛質以 @BatchMapping 整批取回，SQL 次數不隨種類數增加。
 *
 * <p>與 HaruhiApplicationTests 相同，CI 沒有 DB 而排除（.github/workflows/ci.yml），執行方式見 CLAUDE.md「指令」。
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureGraphQlTester
class SpeciesGraphQlQueryTests {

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
    void 全部種類與子表_固定四條SQL_依種類代碼排序() {
        List<Map<String, Object>> species =
                tester.document(
                                "{ speciesOptions { speciesId name status sizes { name weightMin }"
                                        + " varieties { name fee coattypeUid } coats { name } } }")
                        .execute()
                        .path("speciesOptions")
                        .entity(List.class)
                        .get();
        assumeTrue(species.size() >= 2, "本機 DB 至少要有 2 個種類");
        assertThat(species).anyMatch(s -> !((List<?>) s.get("varieties")).isEmpty());
        assertThat(species.stream().map(s -> (String) s.get("speciesId")).toList()).isSorted();

        assertThat(statistics.getPrepareStatementCount()).isEqualTo(4);
    }
}
