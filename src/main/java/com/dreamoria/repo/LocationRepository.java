package com.dreamoria.repo;
import com.dreamoria.model.Location; import org.springframework.data.jpa.repository.JpaRepository;
public interface LocationRepository extends JpaRepository<Location,Long> {}