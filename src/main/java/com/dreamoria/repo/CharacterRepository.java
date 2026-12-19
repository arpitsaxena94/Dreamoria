
package com.dreamoria.repo;

import com.dreamoria.model.CharacterProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CharacterRepository
        extends JpaRepository<CharacterProfile, Long> {
    boolean existsByExternalSourceAndExternalId(String externalSource, String externalId);
}
