package io.github.kuoyc97.haruhipet.code;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CodeRepository extends JpaRepository<CodeEntity, String> {

    Optional<CodeEntity> findByCodeId(String codeId);
}
