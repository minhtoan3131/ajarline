package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.io.ajarline.media.contract.MediaKind;
import vn.io.ajarline.media.contract.MediaLicense;
import vn.io.ajarline.media.contract.MediaRef;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetEntity;

class MediaRefFactoryTest {

    private static final String SHA = "c".repeat(64);
    private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");

    private final MediaRefFactory factory = new MediaRefFactory(new MediaFileNaming(), new MediaVariantPolicy());

    @Test
    void create_ShouldBuildUrlSrcsetAndCredit_WhenImageIsRaster() {
        MediaAssetEntity asset = MediaAssetEntity.create(UUID.randomUUID(), SHA, MediaKind.RASTER,
                "image/jpeg", 1000, 600, 1234, "v1", MediaLicense.CC_BY, null, "A credit",
                "https://example.com/a", null, NOW);

        MediaRef ref = factory.create(asset);

        assertThat(ref.id()).isEqualTo(asset.getId());
        assertThat(ref.url()).isEqualTo("/media/cc/" + SHA + "-w960.webp");
        assertThat(ref.srcset()).contains("-w480.webp 480w").contains("-w960.webp 960w").contains("-w1000.webp 1000w");
        assertThat(ref.width()).isEqualTo(1000);
        assertThat(ref.height()).isEqualTo(600);
        assertThat(ref.credit().text()).isEqualTo("A credit");
        assertThat(ref.credit().url()).isEqualTo("https://example.com/a");
    }

    @Test
    void create_ShouldHaveNoSrcsetAndNoCredit_WhenImageIsSvgWithoutCredit() {
        MediaAssetEntity asset = MediaAssetEntity.create(UUID.randomUUID(), SHA, MediaKind.SVG,
                "image/svg+xml", 120, 80, 300, "v1", MediaLicense.OWN, null, null, null, null, NOW);

        MediaRef ref = factory.create(asset);

        assertThat(ref.url()).isEqualTo("/media/cc/" + SHA + ".svg");
        assertThat(ref.srcset()).isNull();
        assertThat(ref.credit()).isNull();
    }
}
