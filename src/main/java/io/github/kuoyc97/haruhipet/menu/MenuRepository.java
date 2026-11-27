package io.github.kuoyc97.haruhipet.menu;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MenuRepository extends JpaRepository<MenuEntity, String> {
    Optional<MenuEntity> findByNodeId(String nodeId);

    Optional<MenuEntity> findByPath(String path);

    boolean existsByParentId(String parentId);
}
