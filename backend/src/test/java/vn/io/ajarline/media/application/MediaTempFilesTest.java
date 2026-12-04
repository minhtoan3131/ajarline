package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.io.ajarline.support.MediaTestData;

class MediaTempFilesTest {

    @TempDir
    Path directory;

    @Test
    void write_ShouldKeepContentAndCalculateSha256_WhenStreamIsCopied() throws IOException {
        MediaTempFiles tempFiles = new MediaTempFiles(MediaTestData.properties(directory.resolve("s"), directory.resolve("t")));

        try (TempMediaFile file = tempFiles.write(new ByteArrayInputStream("abc".getBytes(StandardCharsets.UTF_8)))) {
            assertThat(file.sha256()).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
            assertThat(file.bytes()).isEqualTo(3);
            assertThat(Files.readString(file.path())).isEqualTo("abc");
            assertThat(file.readHead(2)).containsExactly('a', 'b');
        }
    }

    @Test
    void close_ShouldDeleteFileAndSiblings_WhenFileIsClosed() throws IOException {
        Path tempDir = directory.resolve("t");
        MediaTempFiles tempFiles = new MediaTempFiles(MediaTestData.properties(directory.resolve("s"), tempDir));
        TempMediaFile file = tempFiles.write(new ByteArrayInputStream(new byte[]{1, 2, 3}));
        Files.write(file.sibling("w480.webp"), new byte[]{9});

        file.close();

        try (Stream<Path> remaining = Files.list(tempDir)) {
            assertThat(remaining).isEmpty();
        }
    }
}
