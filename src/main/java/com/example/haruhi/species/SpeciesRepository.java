package com.example.haruhi.species;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpeciesRepository extends JpaRepository<SpeciesEntity, String> {

    Optional<SpeciesEntity> findBySpeciesId(String speciesId);
}
