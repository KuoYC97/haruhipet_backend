package io.github.kuoyc97.haruhipet.menu;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** GraphQL 選單的唯讀查詢。 */
public interface MenuQryRepository extends JpaRepository<MenuQry, String> {

    List<MenuQry> findAllByOrderBySeqAscNodeIdAsc();

    List<MenuQry> findByNodeIdIn(Collection<String> nodeIds);
}
