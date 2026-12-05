package vn.io.ajarline.support;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Inserts valid rows of the media library for tests that need data but not real files.
 */
public final class MediaAssetRows {

    private MediaAssetRows() {
    }

    /**
     * Returns a valid SHA-256 text made of one hex character repeated 64 times.
     */
    public static String sha(char hexDigit) {
        return String.valueOf(hexDigit).repeat(64);
    }

    public static UUID insert(JdbcTemplate jdbc, String sha256, String license, Instant createdAt,
                              String altDefault, String credit, String note) {
        return insert(jdbc, UUID.randomUUID(), sha256, license, createdAt, altDefault, credit, note);
    }

    /**
     * Inserts a raster image of 800 x 600. A license other than OWN gets a credit when none is given.
     * A row with a credit also gets a source URL.
     */
    public static UUID insert(JdbcTemplate jdbc, UUID id, String sha256, String license, Instant createdAt,
                              String altDefault, String credit, String note) {
        String effectiveCredit = credit;
        if (!"OWN".equals(license) && effectiveCredit == null) {
            effectiveCredit = "Someone";
        }
        String sourceUrl = effectiveCredit == null ? null : "https://example.com/source";
        OffsetDateTime time = OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC);
        jdbc.update("""
                INSERT INTO media_asset (id, sha256, kind, original_mime, width, height, bytes, variant_policy,
                                         alt_default, credit, source_url, license, note, created_at, updated_at)
                VALUES (?, ?, 'RASTER', 'image/jpeg', 800, 600, 1234, 'v1', ?, ?, ?, ?, ?, ?, ?)
                """, id, sha256, altDefault, effectiveCredit, sourceUrl, license, note, time, time);
        return id;
    }
}
