package com.dreamoria.repo;

import com.dreamoria.model.RoleplayTrail;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RoleplayTrailRepository extends JpaRepository<RoleplayTrail, Long> {
    List<RoleplayTrail> findBySessionIdOrderByCreatedAtDesc(Long sessionId);
    void deleteBySessionId(Long sessionId);
}