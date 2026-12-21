package com.dreamoria.repo;
import com.dreamoria.model.World; import org.springframework.data.jpa.repository.JpaRepository;
public interface WorldRepository extends JpaRepository<World,Long> {}