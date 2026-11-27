package io.github.kuoyc97.haruhipet.species;

import io.github.kuoyc97.haruhipet.species.quote.SpeciesCoatQry;
import io.github.kuoyc97.haruhipet.species.quote.SpeciesSizeQry;
import io.github.kuoyc97.haruhipet.species.quote.SpeciesVarietyQry;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** GraphQL 種類選項的唯讀查詢；體型、品種、毛質依整批種類各一次取回，避免逐筆查詢。 */
public interface SpeciesQryRepository extends JpaRepository<SpeciesQry, String> {

    List<SpeciesQry> findAllByOrderBySpeciesIdAsc();

    @Query("select s from SpeciesSizeQry s where s.speciesUid in :uids order by s.createTime")
    List<SpeciesSizeQry> findSizes(@Param("uids") Collection<String> speciesUids);

    @Query("select v from SpeciesVarietyQry v where v.speciesUid in :uids order by v.createTime")
    List<SpeciesVarietyQry> findVarieties(@Param("uids") Collection<String> speciesUids);

    @Query("select c from SpeciesCoatQry c where c.speciesUid in :uids order by c.createTime")
    List<SpeciesCoatQry> findCoats(@Param("uids") Collection<String> speciesUids);
}
