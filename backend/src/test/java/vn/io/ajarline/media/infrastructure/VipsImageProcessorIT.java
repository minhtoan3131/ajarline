package vn.io.ajarline.media.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import vn.io.ajarline.media.application.GeneratedVariant;
import vn.io.ajarline.media.application.ImageHeader;
import vn.io.ajarline.media.application.MediaImagePolicy;
import vn.io.ajarline.media.application.MediaTempFiles;
import vn.io.ajarline.media.application.MediaVariantPolicy;
import vn.io.ajarline.media.application.TempMediaFile;
import vn.io.ajarline.media.application.VariantPlan;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaKind;
import vn.io.ajarline.media.contract.MediaOperationException;
import vn.io.ajarline.support.ImageFixtures;
import vn.io.ajarline.support.LibvipsRequirement;
import vn.io.ajarline.support.MediaTestData;
import vn.io.ajarline.support.WebpChunks;

class VipsImageProcessorIT {

    @TempDir
    Path directory;

    @BeforeAll
    static void requireLibvips() {
        LibvipsRequirement.check();
    }

    private MediaTempFiles tempFiles() {
        return new MediaTempFiles(MediaTestData.properties(directory.resolve("store"), directory.resolve("tmp")));
    }

    private VipsImageProcessor processor() {
        return new VipsImageProcessor(MediaTestData.properties(directory.resolve("store"), directory.resolve("tmp")));
    }

    private TempMediaFile temp(byte[] content) {
        return tempFiles().write(new ByteArrayInputStream(content));
    }

    @Test
    void readHeader_ShouldReturnSizeAndOrientation_WhenJpegHasExifOrientation() {
        try (TempMediaFile file = temp(ImageFixtures.jpegWithMetadata(300, 200, 6))) {
            ImageHeader header = processor().readHeader(file.path());

            assertThat(header).isEqualTo(new ImageHeader(300, 200, 6));
            assertThat(header.upright()).isEqualTo(new ImageHeader(200, 300, 1));
        }
    }

    @Test
    void readHeader_ShouldUseOrientationOne_WhenImageHasNoExif() {
        try (TempMediaFile file = temp(ImageFixtures.pngWithAlpha(40, 30))) {
            assertThat(processor().readHeader(file.path())).isEqualTo(new ImageHeader(40, 30, 1));
        }
    }

    @Test
    void generateVariants_ShouldRotateAndStripMetadata_WhenJpegHasExifGpsAndProfile() throws IOException {
        try (TempMediaFile file = temp(ImageFixtures.jpegWithMetadata(1000, 600, 6))) {
            VipsImageProcessor processor = processor();
            ImageHeader upright = processor.readHeader(file.path()).upright();
            VariantPlan plan = new MediaVariantPolicy().plan(MediaKind.RASTER, upright.width());

            List<GeneratedVariant> variants = processor.generateVariants(file, plan);

            assertThat(variants).extracting(GeneratedVariant::width).containsExactly(480, 600);
            for (GeneratedVariant variant : variants) {
                assertThat(WebpChunks.names(Files.readAllBytes(variant.path())))
                        .doesNotContain("EXIF", "XMP ", "ICCP");
                ImageHeader result = processor.readHeader(variant.path());
                assertThat(result.width()).isEqualTo(variant.width());
                assertThat(result.height()).isGreaterThan(result.width());
            }
        }
    }

    @Test
    void generateVariants_ShouldReportUnreadable_WhenJpegIsCut() {
        byte[] cut = ImageFixtures.truncated(ImageFixtures.noisyJpeg(600, 400));
        try (TempMediaFile file = temp(cut)) {
            VariantPlan plan = new MediaVariantPolicy().plan(MediaKind.RASTER, 600);

            assertThatThrownBy(() -> processor().generateVariants(file, plan))
                    .isInstanceOfSatisfying(MediaOperationException.class,
                            failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.IMAGE_UNREADABLE));
        }
    }

    @Test
    void readHeader_ShouldReportUnreadable_WhenFileIsNotAnImage() {
        try (TempMediaFile file = temp("this is text".getBytes())) {
            assertThatThrownBy(() -> processor().readHeader(file.path()))
                    .isInstanceOfSatisfying(MediaOperationException.class,
                            failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.IMAGE_UNREADABLE));
        }
    }

    @Test
    void readHeader_ShouldReadHugeSizeQuickly_WhenPngHasFourHundredMegapixels() throws Exception {
        Path huge = directory.resolve("huge.png");
        Process make = new ProcessBuilder("vips", "black", huge.toString(), "20000", "20000").start();
        assertThat(make.waitFor(60, TimeUnit.SECONDS)).isTrue();
        assertThat(make.exitValue()).isZero();

        long started = System.nanoTime();
        ImageHeader header = processor().readHeader(huge);
        Duration elapsed = Duration.ofNanos(System.nanoTime() - started);

        assertThat(header).isEqualTo(new ImageHeader(20000, 20000, 1));
        assertThat(elapsed).isLessThan(Duration.ofSeconds(5));
        assertThatThrownBy(() -> new MediaImagePolicy().checkDimensions(header.width(), header.height()))
                .isInstanceOfSatisfying(MediaOperationException.class,
                        failure -> assertThat(failure.code())
                                .isEqualTo(MediaFailureCode.IMAGE_TOO_LARGE_DIMENSIONS));
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void readHeader_ShouldKillTool_WhenItRunsLongerThanTheTimeout() throws Exception {
        Path pidFile = directory.resolve("tool.pid");
        Path script = directory.resolve("slow-tool.sh");
        Files.writeString(script, "#!/bin/sh\necho $$ > '" + pidFile + "'\nexec sleep 30\n");
        assertThat(script.toFile().setExecutable(true)).isTrue();
        VipsImageProcessor slow = new VipsImageProcessor(MediaTestData.properties(
                directory.resolve("store"), directory.resolve("tmp"), script.toString(), Duration.ofSeconds(1)));

        assertThatThrownBy(() -> slow.readHeader(directory.resolve("any.jpg")))
                .isInstanceOfSatisfying(MediaOperationException.class,
                        failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.IMAGE_PROCESSING_FAILED));

        long pid = Long.parseLong(Files.readString(pidFile).strip());
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false) && System.nanoTime() < deadline) {
            Thread.sleep(50);
        }
        assertThat(ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false)).isFalse();
    }

    @Test
    void readHeader_ShouldReportProcessingFailure_WhenToolDoesNotExist() {
        VipsImageProcessor missing = new VipsImageProcessor(MediaTestData.properties(
                directory.resolve("store"), directory.resolve("tmp"), "no-such-vips-tool", Duration.ofSeconds(5)));

        assertThatThrownBy(() -> missing.readHeader(directory.resolve("any.jpg")))
                .isInstanceOfSatisfying(MediaOperationException.class,
                        failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.IMAGE_PROCESSING_FAILED));
    }
}
