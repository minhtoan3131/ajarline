package vn.io.ajarline.media.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MediaAssetJpaRepository extends JpaRepository<MediaAssetEntity, UUID> {

    Optional<MediaAssetEntity> findBySha256(String sha256);

    /**
     * Removes the mark of a deleted image. It returns the number of removed marks.
     */
    @Modifying
    @Query(value = "DELETE FROM media_deletion WHERE sha256 = :sha256", nativeQuery = true)
    int deleteDeletionMark(@Param("sha256") String sha256);
}
