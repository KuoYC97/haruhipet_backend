package io.github.kuoyc97.haruhipet.basicsvc;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BasicsvcRepository extends JpaRepository<BasicsvcEntity, String> {

    Optional<BasicsvcEntity> findBySpeciesUidAndName(String speciesUid, String name);
}
