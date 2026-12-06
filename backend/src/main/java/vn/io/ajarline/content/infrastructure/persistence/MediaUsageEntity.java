package vn.io.ajarline.content.infrastructure.persistence;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * One image that a content item has in its Markdown. It has no other field.
 */
@Entity
@Table(name = "media_usage")
public class MediaUsageEntity {

    @EmbeddedId
    private MediaUsageId id;

    /**
     * Required by JPA
     */
    protected MediaUsageEntity() {
    }

    public MediaUsageEntity(UUID mediaId, UUID contentId) {
        this.id = new MediaUsageId(mediaId, contentId);
    }

    public MediaUsageId getId() {
        return id;
    }
}
