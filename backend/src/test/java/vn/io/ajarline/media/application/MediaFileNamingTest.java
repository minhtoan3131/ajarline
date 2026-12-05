package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class MediaFileNamingTest {

    // A literal, not a concatenation: annotation values must be compile-time constants.
    private static final String SHA = "abcccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc";

    private final MediaFileNaming naming = new MediaFileNaming();

    @Test
    void paths_ShouldFollowStoreLayout_WhenNamesAreBuilt() {
        assertThat(naming.originalPath(SHA, "jpg")).isEqualTo("originals/ab/" + SHA + ".jpg");
        assertThat(naming.variantPath(SHA, 480)).isEqualTo("public/ab/" + SHA + "-w480.webp");
        assertThat(naming.svgPath(SHA)).isEqualTo("public/ab/" + SHA + ".svg");
    }

    @Test
    void urls_ShouldPointToMediaRoute_WhenUrlsAreBuilt() {
        assertThat(naming.variantUrl(SHA, 960)).isEqualTo("/media/ab/" + SHA + "-w960.webp");
        assertThat(naming.svgUrl(SHA)).isEqualTo("/media/ab/" + SHA + ".svg");
        assertThat(naming.srcset(SHA, List.of(480, 960)))
                .isEqualTo("/media/ab/" + SHA + "-w480.webp 480w, /media/ab/" + SHA + "-w960.webp 960w");
    }

    @ParameterizedTest(name = "[{index}] hash \"{0}\" is refused")
    @ValueSource(strings = {"", "abc", "../etc/passwd", "ABCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCCC"})
    void originalPath_ShouldRejectHash_WhenItIsNotLowerCaseHex(String sha) {
        assertThatThrownBy(() -> naming.originalPath(sha, "jpg")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void publicFilePath_ShouldAcceptVariantAndSvg_WhenNamesMatchThePattern() {
        assertThat(naming.publicFilePath("ab", SHA + "-w480.webp")).contains("public/ab/" + SHA + "-w480.webp");
        assertThat(naming.publicFilePath("ab", SHA + ".svg")).contains("public/ab/" + SHA + ".svg");
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" / \"{1}\" is refused")
    @CsvSource(value = {
            "..,passwd",
            "ab,..",
            "ab,../ab/x.svg",
            "%2e%2e,x",
            "ab,%2e%2e%2f",
            "ab/cd,x.svg",
            "cd,ABCDEF.svg",
            "ab,ab.svg",
            "ab,x.webp",
            "ab,'abcccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc.jpg'",
            "ab,'abcccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc-w0.webp'",
            "ab,'abcccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc-w100000.webp'",
            "cd,'abcccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc.svg'",
            "AB,'abcccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc.svg'",
            "' ',' '"})
    void publicFilePath_ShouldReturnEmpty_WhenNameIsNotAServedFile(String shard, String fileName) {
        assertThat(naming.publicFilePath(shard, fileName)).isEmpty();
    }

    @Test
    void publicFilePath_ShouldReturnEmpty_WhenNameHasATrailingLineBreak() {
        assertThat(naming.publicFilePath("ab", SHA + ".svg\n")).isEmpty();
    }

    @ParameterizedTest(name = "[{index}] {0} belongs to the image")
    @ValueSource(strings = {
            "originals/ab/" + SHA + ".jpg",
            "originals/ab/" + SHA + ".png",
            "public/ab/" + SHA + "-w480.webp",
            "public/ab/" + SHA + ".svg"})
    void sha256Of_ShouldReturnTheHash_WhenPathIsAFileOfTheStore(String path) {
        assertThat(naming.sha256Of(path)).contains(SHA);
    }

    @ParameterizedTest(name = "[{index}] {0} is not a file of the store")
    @ValueSource(strings = {
            "notes.txt",
            "public/ab/notes.txt",
            "public/zz/" + SHA + "-w480.webp",
            "public/cd/" + SHA + "-w480.webp",
            "other/ab/" + SHA + ".svg",
            "public/ab/" + SHA + "-w0.webp",
            "public/ab/.tmp-0b9d3a1e-6f3a-4c8e-9a52-1f0f6c4d7e10"})
    void sha256Of_ShouldReturnEmpty_WhenPathIsNotTheNameOfAStoredFile(String path) {
        assertThat(naming.sha256Of(path)).isEmpty();
    }

    @Test
    void isStoreTempFile_ShouldRecognizeOnlyTheHiddenNameOfTheStore() {
        assertThat(naming.isStoreTempFile("public/ab/.tmp-0b9d3a1e-6f3a-4c8e-9a52-1f0f6c4d7e10")).isTrue();
        assertThat(naming.isStoreTempFile("originals/ab/.tmp-0b9d3a1e-6f3a-4c8e-9a52-1f0f6c4d7e10")).isTrue();
        assertThat(naming.isStoreTempFile("public/ab/.tmp-left-over")).isFalse();
        assertThat(naming.isStoreTempFile("public/ab/" + SHA + ".svg")).isFalse();
        assertThat(naming.isStoreTempFile("elsewhere/.tmp-0b9d3a1e-6f3a-4c8e-9a52-1f0f6c4d7e10")).isFalse();
    }

    @Test
    void contentType_ShouldFollowTheExtension_WhenFileIsServable() {
        assertThat(naming.contentType(SHA + "-w480.webp")).contains("image/webp");
        assertThat(naming.contentType(SHA + ".svg")).contains("image/svg+xml");
        assertThat(naming.contentType(SHA + ".jpg")).isEmpty();
    }
}
