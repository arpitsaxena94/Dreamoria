package com.dreamoria.repo;
import com.dreamoria.model.Dreamer;
import org.springframework.data.jpa.repository.JpaRepository;
public interface DreamerRepository extends JpaRepository<Dreamer,Long> {}