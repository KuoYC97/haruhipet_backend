package io.github.kuoyc97.haruhipet.pet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.graphql.test.autoconfigure.tester.AutoConfigureGraphQlTester;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.test.tester.GraphQlTester;

/**
 * 連本機 DB 驗證共用列表引擎（以 pets 為代表）：SQL 次數固定（關聯以 join 一次取齊）、各排序欄位、各篩選運算子、分頁不重複不遺漏。
 *
 * <p>與 HaruhiApplicationTests 相同，CI 沒有 DB 而排除（.github/workflows/ci.yml），執行方式見 CLAUDE.md「指令」。
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureGraphQlTester
class PetGraphQlQueryCountTests {

    private static final String FIELDS =
            "pk status petId name sex varietyUid member { pk name } species { name } variety { name }";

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
        return tester.document("{ pets(" + args + ") { items { " + FIELDS + " } } }")
                .execute()
                .path("pets.items")
                .entity(List.class)
                .get();
    }

    private int total(String args) {
        return tester.document("{ pets(" + args + ") { total } }")
                .execute()
                .path("pets.total")
                .entity(Integer.class)
                .get();
    }

    private List<Map<String, Object>> all() {
        return items("includeInactive: true, page: 0, size: 100");
    }

    private List<Map<String, Object>> filtered(String filter) {
        return items("includeInactive: true, filters: [" + filter + "], page: 0, size: 100");
    }

    private static Object nested(Map<String, Object> pet, String path) {
        Object value = pet;
        for (String part : path.split("\\.")) {
            value = value instanceof Map<?, ?> map ? map.get(part) : null;
        }
        return value;
    }

    @Test
    void 一頁固定兩條SQL_總數與資料_關聯一次取齊() {
        List<Map<String, Object>> pets = all();
        assumeTrue(pets.size() >= 2, "本機 DB 至少要有 2 隻毛孩");
        assertThat(pets).anyMatch(p -> p.get("member") != null);

        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "status",
                "petId",
                "name",
                "sex",
                "member.name",
                "species.name",
                "variety.name"
            })
    void 每個排序欄位雙向都可執行且依序排列(String field) {
        for (String direction : List.of("ASC", "DESC")) {
            List<String> values = new ArrayList<>();
            for (Map<String, Object> pet :
                    items(
                            "includeInactive: true, sort: { field: \""
                                    + field
                                    + "\", direction: "
                                    + direction
                                    + " }, page: 0, size: 100")) {
                Object value = nested(pet, field);
                if (value != null) {
                    values.add(value.toString());
                }
            }
            List<String> sorted = new ArrayList<>(values);
            sorted.sort(direction.equals("ASC") ? null : Comparator.reverseOrder());
            assertThat(values).as("%s %s", field, direction).isEqualTo(sorted);
        }
    }

    @Test
    void 分頁逐頁取完不重複不遺漏_總數一致() {
        int total = total("includeInactive: true, page: 0, size: 1");
        assumeTrue(total >= 3, "本機 DB 至少要有 3 隻毛孩");

        Set<Object> seen = new HashSet<>();
        for (int page = 0; page * 2 < total; page++) {
            for (Map<String, Object> pet :
                    items(
                            "includeInactive: true, sort: { field: \"species.name\", direction: ASC },"
                                    + " page: "
                                    + page
                                    + ", size: 2")) {
                assertThat(seen.add(pet.get("pk"))).as("重複的毛孩 %s", pet.get("pk")).isTrue();
            }
        }
        assertThat(seen).hasSize(total);
    }

    @Test
    void 未勾選顯示停用時只列啟用() {
        List<Map<String, Object>> pets = items("page: 0, size: 100");

        assertThat(pets).allSatisfy(p -> assertThat(p.get("status")).isEqualTo("ACTIVE"));
        assertThat(total("page: 0, size: 1")).isEqualTo(pets.size());
    }

    @Test
    void 關鍵字比對飼主姓名() {
        String memberName =
                all().stream()
                        .map(p -> (String) nested(p, "member.name"))
                        .filter(Objects::nonNull)
                        .findFirst()
                        .orElse(null);
        assumeTrue(memberName != null, "本機 DB 至少要有 1 隻有飼主的毛孩");

        List<Map<String, Object>> found =
                items("keyword: \"" + memberName + "\", includeInactive: true, page: 0, size: 100");

        assertThat(found).isNotEmpty().allMatch(p -> memberName.equals(nested(p, "member.name")));
    }

    @Test
    void 篩選運算子() {
        List<Map<String, Object>> all = all();
        assumeTrue(all.size() >= 2, "本機 DB 至少要有 2 隻毛孩");
        Map<String, Object> first = all.get(0);
        String memberUid = (String) nested(first, "member.pk");
        String petId = (String) first.get("petId");
        String secondPetId = (String) all.get(1).get("petId");

        assertThat(filtered("{ field: \"memberUid\", op: EQ, value: \"" + memberUid + "\" }"))
                .isNotEmpty()
                .allMatch(p -> memberUid.equals(nested(p, "member.pk")));
        assertThat(filtered("{ field: \"sex\", op: NE, value: \"M\" }"))
                .allMatch(p -> !"M".equals(p.get("sex")));
        assertThat(filtered("{ field: \"name\", op: LIKE, value: \"" + first.get("name") + "\" }"))
                .anyMatch(p -> p.get("pk").equals(first.get("pk")));
        assertThat(
                        filtered(
                                "{ field: \"petId\", op: IN, values: [\""
                                        + petId
                                        + "\", \""
                                        + secondPetId
                                        + "\"] }"))
                .extracting(p -> p.get("petId"))
                .containsExactlyInAnyOrder(petId, secondPetId);
        assertThat(filtered("{ field: \"varietyUid\", op: IS_NULL }"))
                .isNotEmpty()
                .allMatch(p -> p.get("varietyUid") == null);
        assertThat(filtered("{ field: \"varietyUid\", op: IS_NOT_NULL }"))
                .isNotEmpty()
                .allMatch(p -> p.get("varietyUid") != null);
        assertThat(filtered("{ field: \"petId\", op: GT, value: \"" + petId + "\" }"))
                .allMatch(p -> ((String) p.get("petId")).compareTo(petId) > 0);
        assertThat(filtered("{ field: \"petId\", op: GTE, value: \"" + petId + "\" }"))
                .allMatch(p -> ((String) p.get("petId")).compareTo(petId) >= 0);
        assertThat(filtered("{ field: \"petId\", op: LT, value: \"" + petId + "\" }"))
                .allMatch(p -> ((String) p.get("petId")).compareTo(petId) < 0);
        assertThat(filtered("{ field: \"petId\", op: LTE, value: \"" + petId + "\" }"))
                .allMatch(p -> ((String) p.get("petId")).compareTo(petId) <= 0);
        assertThat(filtered("{ field: \"status\", op: EQ, value: \"INACTIVE\" }"))
                .allMatch(p -> "INACTIVE".equals(p.get("status")));
    }

    @Test
    void 篩選值型別不符回400() {
        tester.document(
                        "{ pets(filters: [{ field: \"status\", op: EQ, value: \"DELETED\" }],"
                                + " page: 0, size: 10) { total } }")
                .execute()
                .errors()
                .satisfy(
                        errors -> {
                            assertThat(errors).hasSize(1);
                            assertThat(errors.get(0).getExtensions())
                                    .containsEntry("status", 400)
                                    .containsEntry("detail", "篩選值不正確：status");
                        });
    }
}
