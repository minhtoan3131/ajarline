package vn.io.ajarline.media.application;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;

/**
 * Finds the type of an image from the first bytes of the file.
 *
 * <p>The file name and the Content-Type sent by the client are never used.</p>
 */
@Component
public class MediaTypeSniffer {
    /** The number of bytes the caller must read from the start of the file. */
    public static final int HEAD_SIZE = 4096;

    private static final Pattern SVG_START = Pattern.compile(
            "\\A(?:\\s|<\\?xml[^>]*\\?>|<!--.*?-->|<!DOCTYPE[^\\[>]*(?:\\[.*?])?\\s*>)*<svg[\\s>/]",
            Pattern.DOTALL);

    /**
     * Returns the type of the image.
     *
     * @throws MediaOperationException with UNSUPPORTED_IMAGE_TYPE when the bytes are not JPEG, PNG, WebP or SVG
     */
    public DetectedMediaType sniff(byte[] head) {
        if (isJpeg(head)) {
            return DetectedMediaType.JPEG;
        }
        if (isPng(head)) {
            return DetectedMediaType.PNG;
        }
        if (isWebp(head)) {
            return DetectedMediaType.WEBP;
        }
        if (isSvg(head)) {
            return DetectedMediaType.SVG;
        }
        throw new MediaOperationException(
                MediaFailureCode.UNSUPPORTED_IMAGE_TYPE,
                "The file is not a JPEG, PNG, WebP or SVG image.");
    }

    private boolean isJpeg(byte[] head) {
        return startsWith(head, 0, 0xFF, 0xD8, 0xFF);
    }

    private boolean isPng(byte[] head) {
        return startsWith(head, 0, 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A);
    }

    private boolean isWebp(byte[] head) {
        return startsWith(head, 0, 'R', 'I', 'F', 'F') && startsWith(head, 8, 'W', 'E', 'B', 'P');
    }

    private boolean isSvg(byte[] head) {
        int offset = startsWith(head, 0, 0xEF, 0xBB, 0xBF) ? 3 : 0;
        String text = new String(head, offset, head.length - offset, StandardCharsets.UTF_8);
        return SVG_START.matcher(text).find();
    }

    private boolean startsWith(byte[] head, int offset, int... expected) {
        if (head.length < offset + expected.length) {
            return false;
        }
        for (int i = 0; i < expected.length; i++) {
            if ((head[offset + i] & 0xFF) != expected[i]) {
                return false;
            }
        }
        return true;
    }
}
