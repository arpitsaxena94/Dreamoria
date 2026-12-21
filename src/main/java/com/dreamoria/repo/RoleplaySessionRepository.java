package com.dreamoria.repo;

import com.dreamoria.model.RoleplaySession;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RoleplaySessionRepository extends JpaRepository<RoleplaySession, Long> {
    List<RoleplaySession> findAllByOrderByUpdatedAtDesc();
}