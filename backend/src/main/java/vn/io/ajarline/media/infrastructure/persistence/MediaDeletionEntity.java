package vn.io.ajarline.media.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "media_deletion")
public class MediaDeletionEntity {

    @Id
    @Column(name = "sha256", nullable = false, updatable = false, length = 64)
    private String sha256;

    @Column(name = "deleted_at", nullable = false)
    private Instant deletedAt;

    /**
     * Required by JPA
     */
    protected MediaDeletionEntity() {
    }

    public MediaDeletionEntity(String sha256, Instant deletedAt) {
        this.sha256 = sha256;
        this.deletedAt = deletedAt;
    }

    public String getSha256() {
        return sha256;
    }

    public Instant getDeletedAt() {
        return deletedAt;
    }
}
