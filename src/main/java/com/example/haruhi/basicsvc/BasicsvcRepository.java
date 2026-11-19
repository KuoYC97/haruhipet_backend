package com.example.haruhi.basicsvc;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BasicsvcRepository extends JpaRepository<BasicsvcEntity, String> {

    Optional<BasicsvcEntity> findBySpeciesUidAndName(String speciesUid, String name);
}
