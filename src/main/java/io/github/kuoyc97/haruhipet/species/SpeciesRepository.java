package io.github.kuoyc97.haruhipet.species;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpeciesRepository extends JpaRepository<SpeciesEntity, String> {

    Optional<SpeciesEntity> findBySpeciesId(String speciesId);
}
