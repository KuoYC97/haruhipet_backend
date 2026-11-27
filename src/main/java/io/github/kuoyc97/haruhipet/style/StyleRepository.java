package io.github.kuoyc97.haruhipet.style;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StyleRepository extends JpaRepository<StyleEntity, String> {

    Optional<StyleEntity> findBySpeciesUidAndName(String speciesUid, String name);
}
