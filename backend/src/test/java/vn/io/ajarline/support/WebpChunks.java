package vn.io.ajarline.support;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Lists the chunk names of a WebP file.
 */
public final class WebpChunks {

    private WebpChunks() {
    }

    public static List<String> names(byte[] webp) {
        ByteBuffer buffer = ByteBuffer.wrap(webp).order(ByteOrder.LITTLE_ENDIAN);
        List<String> names = new ArrayList<>();
        int position = 12;
        while (position + 8 <= webp.length) {
            names.add(new String(webp, position, 4, StandardCharsets.ISO_8859_1));
            int size = buffer.getInt(position + 4);
            position += 8 + size + (size % 2);
        }
        return names;
    }
}
