package com.dreamoria.repo;
import com.dreamoria.model.RoleplayStoryBranch;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface RoleplayStoryBranchRepository extends JpaRepository<RoleplayStoryBranch,Long>{
 List<RoleplayStoryBranch> findBySessionIdOrderByCreatedAtDesc(Long sessionId);
 Optional<RoleplayStoryBranch> findByIdAndSessionId(Long id,Long sessionId);
 void deleteBySessionId(Long sessionId);
}
