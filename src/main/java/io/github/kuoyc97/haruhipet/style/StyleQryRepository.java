package io.github.kuoyc97.haruhipet.style;

import io.github.kuoyc97.haruhipet.style.quote.StyleItemQry;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** GraphQL 造型選項的唯讀查詢；選項依整批部位一次取回，避免逐筆查詢。 */
public interface StyleQryRepository extends JpaRepository<StyleQry, String> {

    @Query("select s from StyleQry s left join fetch s.species order by s.seq, s.name")
    List<StyleQry> findAllWithSpecies();

    @Query("select i from StyleItemQry i where i.styleUid in :styleUids order by i.seq, i.name")
    List<StyleItemQry> findItems(@Param("styleUids") Collection<String> styleUids);
}
