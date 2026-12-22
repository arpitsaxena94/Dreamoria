package com.dreamoria.repo;
import com.dreamoria.model.RoleplayRelationship;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface RoleplayRelationshipRepository extends JpaRepository<RoleplayRelationship,Long>{
 List<RoleplayRelationship> findBySessionIdOrderByCharacterNameAsc(Long sessionId);
 Optional<RoleplayRelationship> findBySessionIdAndCharacterId(Long sessionId,Long characterId);
 void deleteBySessionId(Long sessionId);
}
