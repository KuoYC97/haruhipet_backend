package io.github.kuoyc97.haruhipet.idnum;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface IdNumRepository extends JpaRepository<IdNumEntity, String> {
    // 悲觀鎖：同一 type 的取號在交易內排隊，避免併發取到同號
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select I from IdNumEntity I where type = :type")
    public IdNumEntity getNumEntity(@Param("type") String type);
}
