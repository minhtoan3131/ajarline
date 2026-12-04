package vn.io.ajarline.media.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import vn.io.ajarline.media.contract.MediaKind;
import vn.io.ajarline.media.contract.MediaLicense;

@Entity
@Table(name = "media_asset")
public class MediaAssetEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "sha256", nullable = false, updatable = false, length = 64)
    private String sha256;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, updatable = false, length = 16)
    private MediaKind kind;

    @Column(name = "original_mime", nullable = false, updatable = false, length = 40)
    private String originalMime;

    @Column(name = "width", nullable = false, updatable = false)
    private int width;

    @Column(name = "height", nullable = false, updatable = false)
    private int height;

    @Column(name = "bytes", nullable = false, updatable = false)
    private long bytes;

    @Column(name = "variant_policy", nullable = false, updatable = false, length = 16)
    private String variantPolicy;

    @Column(name = "alt_default", length = 300)
    private String altDefault;

    @Column(name = "credit", length = 300)
    private String credit;

    @Column(name = "source_url", columnDefinition = "text")
    private String sourceUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "license", nullable = false, length = 24)
    private MediaLicense license;

    @Column(name = "note", columnDefinition = "text")
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * Required by JPA
     */
    protected MediaAssetEntity() {
    }

    @SuppressWarnings("java:S107")
    private MediaAssetEntity(UUID id, String sha256, MediaKind kind, String originalMime,
                             int width, int height, long bytes, String variantPolicy,
                             MediaLicense license, String altDefault, String credit,
                             String sourceUrl, String note, Instant now) {
        this.id = id;
        this.sha256 = sha256;
        this.kind = kind;
        this.originalMime = originalMime;
        this.width = width;
        this.height = height;
        this.bytes = bytes;
        this.variantPolicy = variantPolicy;
        this.license = license;
        this.altDefault = altDefault;
        this.credit = credit;
        this.sourceUrl = sourceUrl;
        this.note = note;
        this.createdAt = now;
        this.updatedAt = now;
    }

    @SuppressWarnings("java:S107")
    public static MediaAssetEntity create(UUID id, String sha256, MediaKind kind, String originalMime,
                                          int width, int height, long bytes, String variantPolicy,
                                          MediaLicense license, String altDefault, String credit,
                                          String sourceUrl, String note, Instant now) {
        return new MediaAssetEntity(id, sha256, kind, originalMime, width, height, bytes,
                variantPolicy, license, altDefault, credit, sourceUrl, note, now);
    }

    public boolean hasSameEditableState(MediaLicense license, String altDefault, String credit,
                                        String sourceUrl, String note) {
        return this.license == license
                && Objects.equals(this.altDefault, altDefault)
                && Objects.equals(this.credit, credit)
                && Objects.equals(this.sourceUrl, sourceUrl)
                && Objects.equals(this.note, note);
    }

    public void replaceEditableState(MediaLicense license, String altDefault, String credit,
                                     String sourceUrl, String note, Instant now) {
        this.license = license;
        this.altDefault = altDefault;
        this.credit = credit;
        this.sourceUrl = sourceUrl;
        this.note = note;
        this.updatedAt = now;
    }

    public UUID getId() {
        return id;
    }

    public String getSha256() {
        return sha256;
    }

    public MediaKind getKind() {
        return kind;
    }

    public String getOriginalMime() {
        return originalMime;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public long getBytes() {
        return bytes;
    }

    public String getVariantPolicy() {
        return variantPolicy;
    }

    public String getAltDefault() {
        return altDefault;
    }

    public String getCredit() {
        return credit;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public MediaLicense getLicense() {
        return license;
    }

    public String getNote() {
        return note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
