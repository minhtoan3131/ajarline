package vn.io.ajarline.media.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MediaAssetJpaRepository extends JpaRepository<MediaAssetEntity, UUID> {

    Optional<MediaAssetEntity> findBySha256(String sha256);

    boolean existsBySha256(String sha256);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select asset from MediaAssetEntity asset where asset.id = :id")
    Optional<MediaAssetEntity> findByIdForUpdate(@Param("id") UUID id);

    /**
     * Returns one window of the library, newest first and then by id. The text filter is a
     * literal, case-insensitive search in the alt text, the credit or the note. An empty text
     * matches every image.
     */
    @Query(value = """
            SELECT * FROM media_asset asset
             WHERE asset.license IN (:licenses)
               AND (:q = ''
                    OR position(lower(:q) in lower(asset.alt_default)) > 0
                    OR position(lower(:q) in lower(asset.credit)) > 0
                    OR position(lower(:q) in lower(asset.note)) > 0)
             ORDER BY asset.created_at DESC, asset.id DESC
             LIMIT :limit OFFSET :offset
            """, nativeQuery = true)
    List<MediaAssetEntity> findLibraryWindow(
            @Param("licenses") Collection<String> licenses,
            @Param("q") String q,
            @Param("limit") int limit,
            @Param("offset") long offset);

    /**
     * Counts the images that {@link #findLibraryWindow} would return over all pages.
     */
    @Query(value = """
            SELECT count(*) FROM media_asset asset
             WHERE asset.license IN (:licenses)
               AND (:q = ''
                    OR position(lower(:q) in lower(asset.alt_default)) > 0
                    OR position(lower(:q) in lower(asset.credit)) > 0
                    OR position(lower(:q) in lower(asset.note)) > 0)
            """, nativeQuery = true)
    long countLibrary(
            @Param("licenses") Collection<String> licenses,
            @Param("q") String q);

    /**
     * Removes the mark of a deleted image. It returns the number of removed marks.
     */
    @Modifying
    @Query(value = "DELETE FROM media_deletion WHERE sha256 = :sha256", nativeQuery = true)
    int deleteDeletionMark(@Param("sha256") String sha256);
}
