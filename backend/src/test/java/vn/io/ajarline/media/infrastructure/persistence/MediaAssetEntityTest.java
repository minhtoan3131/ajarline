package vn.io.ajarline.media.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.io.ajarline.media.contract.MediaKind;
import vn.io.ajarline.media.contract.MediaLicense;

class MediaAssetEntityTest {

    private static final Instant CREATED = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-02T00:00:00Z");

    private MediaAssetEntity asset() {
        return MediaAssetEntity.create(UUID.randomUUID(), "a".repeat(64), MediaKind.RASTER, "image/jpeg",
                800, 600, 1234, "v1", MediaLicense.CC_BY, "A lamp", "Photo by Lan",
                "https://example.com/lamp", "Asked by email", CREATED);
    }

    @Test
    void hasSameEditableState_ShouldBeTrue_WhenAllFiveValuesAreEqual() {
        assertThat(asset().hasSameEditableState(
                MediaLicense.CC_BY, "A lamp", "Photo by Lan", "https://example.com/lamp", "Asked by email"))
                .isTrue();
    }

    @Test
    void hasSameEditableState_ShouldBeFalse_WhenOneValueDiffers() {
        assertThat(asset().hasSameEditableState(
                MediaLicense.CC_BY, "A lamp", "Photo by Lan", "https://example.com/lamp", null))
                .isFalse();
    }

    @Test
    void replaceEditableState_ShouldChangeValuesAndUpdatedAtOnly_WhenAdminEdits() {
        MediaAssetEntity asset = asset();

        asset.replaceEditableState(MediaLicense.OWN, null, null, null, null, LATER);

        assertThat(asset.getLicense()).isEqualTo(MediaLicense.OWN);
        assertThat(asset.getCredit()).isNull();
        assertThat(asset.getUpdatedAt()).isEqualTo(LATER);
        assertThat(asset.getCreatedAt()).isEqualTo(CREATED);
        assertThat(asset.getSha256()).isEqualTo("a".repeat(64));
        assertThat(asset.getWidth()).isEqualTo(800);
        assertThat(asset.getVariantPolicy()).isEqualTo("v1");
    }
}
