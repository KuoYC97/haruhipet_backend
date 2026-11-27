package io.github.kuoyc97.haruhipet.svcorder;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SvcorderRepository extends JpaRepository<SvcorderEntity, String> {

    Optional<SvcorderEntity> findFirstByPetUidAndStatusOrderByOrderDateDescCreateTimeDesc(
            String petUid, SvcorderStatus status);

    boolean existsByMemberUidAndStatus(String memberUid, SvcorderStatus status);

    boolean existsByAppointmentUid(String appointmentUid);
}
