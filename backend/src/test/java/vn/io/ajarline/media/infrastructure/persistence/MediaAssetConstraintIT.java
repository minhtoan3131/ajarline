package vn.io.ajarline.media.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import(PostgreSqlTestConfiguration.class)
class MediaAssetConstraintIT {

    private static final String SHA_A = "a".repeat(64);
    private static final String SHA_B = "b".repeat(64);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void removeRows() {
        jdbcTemplate.update("DELETE FROM media_asset");
    }

    private void insert(String sha, String kind, String license, int width, String credit, String sourceUrl) {
        jdbcTemplate.update("""
                        INSERT INTO media_asset(id, sha256, kind, original_mime, width, height, bytes,
                                                variant_policy, license, credit, source_url, created_at, updated_at)
                        VALUES (?, ?, ?, 'image/jpeg', ?, 10, 100, 'v1', ?, ?, ?, now(), now())
                        """,
                UUID.randomUUID(), sha, kind, width, license, credit, sourceUrl);
    }

    @Test
    void insert_ShouldAcceptRow_WhenLicenseIsOwnWithoutCredit() {
        insert(SHA_A, "RASTER", "OWN", 10, null, null);

        assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM media_asset", Integer.class)).isEqualTo(1);
    }

    @Test
    void insert_ShouldRejectRow_WhenSha256AlreadyExists() {
        insert(SHA_A, "RASTER", "OWN", 10, null, null);

        assertThatThrownBy(() -> insert(SHA_A, "RASTER", "OWN", 10, null, null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_media_asset_sha256");
    }

    @Test
    void insert_ShouldRejectRow_WhenLicenseIsNotOwnAndCreditIsMissing() {
        assertThatThrownBy(() -> insert(SHA_A, "RASTER", "CC0", 10, null, "https://example.com/a"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_media_asset_attribution");
        assertThatThrownBy(() -> insert(SHA_B, "RASTER", "CC0", 10, "Lan", null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_media_asset_attribution");
    }

    @Test
    void insert_ShouldRejectRow_WhenSourceUrlIsNotHttps() {
        assertThatThrownBy(() -> insert(SHA_A, "RASTER", "OWN", 10, null, "http://example.com/a"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_media_asset_source_url_https");
    }

    @Test
    void insert_ShouldRejectRow_WhenKindLicenseSizeOrHashIsWrong() {
        assertThatThrownBy(() -> insert(SHA_A, "GIF", "OWN", 10, null, null))
                .hasMessageContaining("ck_media_asset_kind");
        // Credit and source are given so that only the license check can fail.
        assertThatThrownBy(() -> insert(SHA_A, "RASTER", "GPL", 10, "Lan", "https://example.com/a"))
                .hasMessageContaining("ck_media_asset_license");
        assertThatThrownBy(() -> insert(SHA_A, "RASTER", "OWN", 0, null, null))
                .hasMessageContaining("ck_media_asset_size_positive");
        assertThatThrownBy(() -> insert("XYZ", "RASTER", "OWN", 10, null, null))
                .hasMessageContaining("ck_media_asset_sha256_format");
    }
}
