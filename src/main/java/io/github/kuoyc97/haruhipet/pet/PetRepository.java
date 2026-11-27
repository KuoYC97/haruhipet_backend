package io.github.kuoyc97.haruhipet.pet;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PetRepository extends JpaRepository<PetEntity, String> {

    Optional<PetEntity> findByMemberUidAndName(String memberUid, String name);
}
