package com.example.haruhi.homevisit;

import com.example.haruhi.core.ActiveStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HomevisitRepository extends JpaRepository<HomevisitEntity, String> {

    List<HomevisitEntity> findByStatus(ActiveStatus status);
}
