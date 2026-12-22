package com.dreamoria.repo;
import com.dreamoria.model.PilluRoleplayNotification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface PilluRoleplayNotificationRepository extends JpaRepository<PilluRoleplayNotification,Long>{
 List<PilluRoleplayNotification> findTop30ByIdGreaterThanOrderByIdAsc(Long afterId);
 java.util.Optional<PilluRoleplayNotification> findTop1ByOrderByIdDesc();
}
