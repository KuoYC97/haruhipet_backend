package io.github.kuoyc97.haruhipet.extrasvc;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExtrasvcRepository extends JpaRepository<ExtrasvcEntity, String> {

    Optional<ExtrasvcEntity> findBySpeciesUidAndName(String speciesUid, String name);
}
