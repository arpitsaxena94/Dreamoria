package com.dreamoria.repo;
import com.dreamoria.model.RoleplayWorldState;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface RoleplayWorldStateRepository extends JpaRepository<RoleplayWorldState,Long>{
 Optional<RoleplayWorldState> findBySessionId(Long sessionId);
 void deleteBySessionId(Long sessionId);
}
