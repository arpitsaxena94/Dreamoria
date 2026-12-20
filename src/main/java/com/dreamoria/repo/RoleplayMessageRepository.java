package com.dreamoria.repo;

import com.dreamoria.model.RoleplayMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RoleplayMessageRepository extends JpaRepository<RoleplayMessage, Long> {
    List<RoleplayMessage> findBySessionIdOrderByCreatedAtAsc(Long sessionId);
    void deleteBySessionId(Long sessionId);
}