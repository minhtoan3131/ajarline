package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;

class MediaTypeSnifferTest {

    private final MediaTypeSniffer sniffer = new MediaTypeSniffer();

    @Test
    void sniff_ShouldReturnJpeg_WhenBytesStartWithJpegMarker() {
        assertThat(sniffer.sniff(bytes(0xFF, 0xD8, 0xFF, 0xE0, 0x00))).isEqualTo(DetectedMediaType.JPEG);
    }

    @Test
    void sniff_ShouldReturnPng_WhenBytesStartWithPngSignature() {
        byte[] png = bytes(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0x00);

        assertThat(sniffer.sniff(png)).isEqualTo(DetectedMediaType.PNG);
    }

    @Test
    void sniff_ShouldReturnWebp_WhenBytesAreRiffWithWebpTag() {
        byte[] webp = bytes('R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'E', 'B', 'P');

        assertThat(sniffer.sniff(webp)).isEqualTo(DetectedMediaType.WEBP);
    }

    @ParameterizedTest(name = "[{index}] svg start {0}")
    @ValueSource(strings = {
            "<svg xmlns=\"http://www.w3.org/2000/svg\"/>",
            "  \n<svg viewBox=\"0 0 1 1\">",
            "<?xml version=\"1.0\"?><svg>",
            "<!-- a comment --><svg>",
            "<!DOCTYPE svg [<!ENTITY x \"y\">]><svg>"})
    void sniff_ShouldReturnSvg_WhenTextStartsWithSvgElement(String text) {
        assertThat(sniffer.sniff(text.getBytes(StandardCharsets.UTF_8))).isEqualTo(DetectedMediaType.SVG);
    }

    @Test
    void sniff_ShouldReturnSvg_WhenFileStartsWithByteOrderMark() {
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] text = "<svg>".getBytes(StandardCharsets.UTF_8);
        byte[] all = new byte[bom.length + text.length];
        System.arraycopy(bom, 0, all, 0, bom.length);
        System.arraycopy(text, 0, all, bom.length, text.length);

        assertThat(sniffer.sniff(all)).isEqualTo(DetectedMediaType.SVG);
    }

    @Test
    void sniff_ShouldIgnoreFileName_WhenBytesAreNotWhatTheNameSays() {
        // A PNG sent as photo.jpg is still a PNG: the sniffer sees bytes only.
        assertThat(sniffer.sniff(bytes(0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)).extension())
                .isEqualTo("png");
    }

    @ParameterizedTest(name = "[{index}] rejects {0}")
    @ValueSource(strings = {"hello world", "<html><svg></html>", "GIF89a....", "", "<svgx>"})
    void sniff_ShouldRejectFile_WhenTypeIsUnknown(String text) {
        assertUnsupported(text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void sniff_ShouldRejectAvifAndHeic_WhenBytesAreIsoMediaFiles() {
        assertUnsupported(bytes(0, 0, 0, 0x1C, 'f', 't', 'y', 'p', 'a', 'v', 'i', 'f'));
        assertUnsupported(bytes(0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'h', 'e', 'i', 'c'));
    }

    private void assertUnsupported(byte[] head) {
        assertThatThrownBy(() -> sniffer.sniff(head))
                .isInstanceOfSatisfying(MediaOperationException.class,
                        failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.UNSUPPORTED_IMAGE_TYPE));
    }

    private byte[] bytes(int... values) {
        byte[] result = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (byte) values[i];
        }
        return result;
    }
}
