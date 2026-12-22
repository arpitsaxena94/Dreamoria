package com.dreamoria.repo;

import com.dreamoria.model.RoleplayFeatureState;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface RoleplayFeatureStateRepository extends JpaRepository<RoleplayFeatureState, Long> {
    Optional<RoleplayFeatureState> findBySessionId(Long sessionId);
}