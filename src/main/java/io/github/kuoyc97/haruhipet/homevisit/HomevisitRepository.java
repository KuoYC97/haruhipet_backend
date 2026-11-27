package io.github.kuoyc97.haruhipet.homevisit;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HomevisitRepository extends JpaRepository<HomevisitEntity, String> {

    List<HomevisitEntity> findByStatus(ActiveStatus status);
}
