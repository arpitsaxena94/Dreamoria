package com.dreamoria.repo;
import com.dreamoria.model.MangaLibraryItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface MangaLibraryRepository extends JpaRepository<MangaLibraryItem,Long> {
 Optional<MangaLibraryItem> findBySourceAndExternalId(String source,String externalId);
 Optional<MangaLibraryItem> findByAniListId(String aniListId);
 Optional<MangaLibraryItem> findByMangaDexId(String mangaDexId);
 boolean existsBySourceAndExternalId(String source,String externalId);
}
