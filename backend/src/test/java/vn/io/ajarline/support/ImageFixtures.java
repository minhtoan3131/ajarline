package vn.io.ajarline.support;

import java.awt.Color;
import java.awt.color.ColorSpace;
import java.awt.color.ICC_Profile;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Builds small images for tests, so no binary fixture file is needed.
 */
public final class ImageFixtures {

    private ImageFixtures() {
    }

    public static byte[] jpeg(int width, int height) {
        return write(gradient(width, height, BufferedImage.TYPE_INT_RGB), "jpg");
    }

    /** A JPEG full of noise. It is large for its size, so a cut copy loses real image data. */
    public static byte[] noisyJpeg(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Random random = new Random(42);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, random.nextInt(0x1000000));
            }
        }
        return write(image, "jpg");
    }

    public static byte[] pngWithAlpha(int width, int height) {
        return write(gradient(width, height, BufferedImage.TYPE_INT_ARGB), "png");
    }

    /** Cuts a file in the middle. */
    public static byte[] truncated(byte[] data) {
        return Arrays.copyOf(data, data.length / 2);
    }

    /**
     * A JPEG with an EXIF block (Orientation and a GPS entry) and an ICC profile that is not sRGB.
     */
    public static byte[] jpegWithMetadata(int width, int height, int orientation) {
        byte[] plain = jpeg(width, height);
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        // A JPEG starts with the two bytes FF D8. The extra segments go right after them.
        result.write(plain, 0, 2);
        result.writeBytes(exifSegment(orientation));
        result.writeBytes(iccSegment());
        result.write(plain, 2, plain.length - 2);
        return result.toByteArray();
    }

    private static byte[] exifSegment(int orientation) {
        ByteBuffer tiff = ByteBuffer.allocate(64).order(ByteOrder.LITTLE_ENDIAN);
        tiff.put((byte) 'I').put((byte) 'I').putShort((short) 42).putInt(8);
        // IFD0: two entries, Orientation and a pointer to the GPS IFD at offset 38.
        tiff.putShort((short) 2);
        tiff.putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0);
        tiff.putShort((short) 0x8825).putShort((short) 4).putInt(1).putInt(38);
        tiff.putInt(0);
        // GPS IFD: one entry, GPSLatitudeRef = "N".
        tiff.putShort((short) 1);
        tiff.putShort((short) 1).putShort((short) 2).putInt(2).put((byte) 'N').put((byte) 0).put((byte) 0).put((byte) 0);
        tiff.putInt(0);
        byte[] tiffBytes = Arrays.copyOf(tiff.array(), tiff.position());
        return segment(0xE1, concat("Exif\0\0".getBytes(StandardCharsets.ISO_8859_1), tiffBytes));
    }

    private static byte[] iccSegment() {
        byte[] profile = ICC_Profile.getInstance(ColorSpace.CS_LINEAR_RGB).getData();
        byte[] header = "ICC_PROFILE\0".getBytes(StandardCharsets.ISO_8859_1);
        return segment(0xE2, concat(concat(header, new byte[]{1, 1}), profile));
    }

    private static byte[] segment(int marker, byte[] payload) {
        ByteBuffer buffer = ByteBuffer.allocate(4 + payload.length);
        buffer.put((byte) 0xFF).put((byte) marker).putShort((short) (payload.length + 2)).put(payload);
        return buffer.array();
    }

    private static byte[] concat(byte[] first, byte[] second) {
        byte[] result = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }

    private static BufferedImage gradient(int width, int height, int type) {
        BufferedImage image = new BufferedImage(width, height, type);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, new Color(x * 255 / width, y * 255 / height, 128, 200).getRGB());
            }
        }
        return image;
    }

    private static byte[] write(BufferedImage image, String format) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, format, output);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return output.toByteArray();
    }
}
