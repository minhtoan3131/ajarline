package vn.io.ajarline.content.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Embeddable
public class MediaUsageId implements Serializable {

    @Column(name = "media_id", nullable = false, updatable = false)
    private UUID mediaId;

    @Column(name = "content_id", nullable = false, updatable = false)
    private UUID contentId;

    /**
     * Required by JPA
     */
    protected MediaUsageId() {
    }

    public MediaUsageId(UUID mediaId, UUID contentId) {
        this.mediaId = mediaId;
        this.contentId = contentId;
    }

    public UUID getMediaId() {
        return mediaId;
    }

    public UUID getContentId() {
        return contentId;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof MediaUsageId that
                && Objects.equals(mediaId, that.mediaId)
                && Objects.equals(contentId, that.contentId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(mediaId, contentId);
    }
}
