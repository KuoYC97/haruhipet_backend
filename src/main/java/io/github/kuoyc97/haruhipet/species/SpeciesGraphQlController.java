package io.github.kuoyc97.haruhipet.species;

import io.github.kuoyc97.haruhipet.core.graphql.ListArgs;
import io.github.kuoyc97.haruhipet.core.graphql.ListPage;
import io.github.kuoyc97.haruhipet.core.graphql.ListQuerySvc;
import io.github.kuoyc97.haruhipet.core.graphql.ListSort;
import io.github.kuoyc97.haruhipet.core.graphql.SortDirection;
import io.github.kuoyc97.haruhipet.species.quote.SpeciesCoatQry;
import io.github.kuoyc97.haruhipet.species.quote.SpeciesSizeQry;
import io.github.kuoyc97.haruhipet.species.quote.SpeciesVarietyQry;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.graphql.data.method.annotation.Arguments;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.stereotype.Controller;

/**
 * 種類的 GraphQL 查詢，schema 見 resources/graphql/species.graphqls；可搜尋、篩選、排序的欄位見 SpeciesBase 的標註。
 * 體型、品種、毛質以 @BatchMapping 對整批種類各一次查詢。
 */
@Controller
public class SpeciesGraphQlController {

    private static final ListSort DEFAULT_SORT = new ListSort("speciesId", SortDirection.ASC);

    private final ListQuerySvc listQuery;
    private final SpeciesQryRepository repository;

    public SpeciesGraphQlController(ListQuerySvc listQuery, SpeciesQryRepository repository) {
        this.listQuery = listQuery;
        this.repository = repository;
    }

    @QueryMapping
    public ListPage<SpeciesQry> speciesPage(@Arguments ListArgs args) {
        return listQuery.query(SpeciesQry.class, args, DEFAULT_SORT);
    }

    /** 全部種類（含停用，不分頁）與其體型、品種、毛質，供各編輯頁的下拉選單；停用的過濾由呼叫端依情境處理。 */
    @QueryMapping
    public List<SpeciesQry> speciesOptions() {
        return repository.findAllByOrderBySpeciesIdAsc();
    }

    @BatchMapping(typeName = "Species")
    public Map<SpeciesQry, List<SpeciesSizeQry>> sizes(List<SpeciesQry> species) {
        return group(species, repository.findSizes(pks(species)), s -> s.speciesUid);
    }

    @BatchMapping(typeName = "Species")
    public Map<SpeciesQry, List<SpeciesVarietyQry>> varieties(List<SpeciesQry> species) {
        return group(species, repository.findVarieties(pks(species)), v -> v.speciesUid);
    }

    @BatchMapping(typeName = "Species")
    public Map<SpeciesQry, List<SpeciesCoatQry>> coats(List<SpeciesQry> species) {
        return group(species, repository.findCoats(pks(species)), c -> c.speciesUid);
    }

    private static Collection<String> pks(List<SpeciesQry> species) {
        return species.stream().map(s -> s.pk).toList();
    }

    private static <C> Map<SpeciesQry, List<C>> group(
            List<SpeciesQry> species, List<C> children, Function<C, String> speciesUid) {
        Map<String, List<C>> bySpecies =
                children.stream().collect(Collectors.groupingBy(speciesUid));
        Map<SpeciesQry, List<C>> result = new LinkedHashMap<>();
        for (SpeciesQry s : species) {
            result.put(s, bySpecies.getOrDefault(s.pk, List.of()));
        }
        return result;
    }
}
