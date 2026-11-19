package com.example.haruhi.extrasvc;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExtrasvcRepository extends JpaRepository<ExtrasvcEntity, String> {

    Optional<ExtrasvcEntity> findBySpeciesUidAndName(String speciesUid, String name);
}
