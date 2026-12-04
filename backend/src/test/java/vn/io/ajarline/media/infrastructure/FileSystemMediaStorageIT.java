package vn.io.ajarline.media.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vn.io.ajarline.media.application.MediaFileToStore;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaOperationException;
import vn.io.ajarline.support.MediaTestData;

class FileSystemMediaStorageIT {

    @TempDir
    Path directory;

    private Path root() {
        return directory.resolve("store");
    }

    private FileSystemMediaStorage storage() {
        return new FileSystemMediaStorage(MediaTestData.properties(root(), directory.resolve("tmp")));
    }

    @Test
    void store_ShouldWriteEveryFileUnderItsPath_WhenFilesAreComplete() throws IOException {
        Path source = Files.writeString(directory.resolve("source.bin"), "content");

        storage().store(List.of(
                new MediaFileToStore("originals/ab/x.jpg", source),
                new MediaFileToStore("public/ab/x-w480.webp", source)));

        assertThat(root().resolve("originals/ab/x.jpg")).hasContent("content");
        assertThat(root().resolve("public/ab/x-w480.webp")).hasContent("content");
    }

    @Test
    void store_ShouldReplaceFile_WhenSamePathIsStoredAgain() throws IOException {
        Path source = Files.writeString(directory.resolve("source.bin"), "content");
        storage().store(List.of(new MediaFileToStore("public/ab/x.svg", source)));

        storage().store(List.of(new MediaFileToStore("public/ab/x.svg", source)));

        assertThat(root().resolve("public/ab/x.svg")).hasContent("content");
    }

    @Test
    void store_ShouldLeaveNoFileAtTarget_WhenSourceCannotBeRead() throws IOException {
        Path missing = directory.resolve("missing.bin");

        assertThatThrownBy(() -> storage().store(List.of(new MediaFileToStore("public/ab/x.svg", missing))))
                .isInstanceOfSatisfying(MediaOperationException.class,
                        failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.STORAGE_FAILURE));

        assertThat(root().resolve("public/ab/x.svg")).doesNotExist();
        try (Stream<Path> files = Files.list(root().resolve("public/ab"))) {
            assertThat(files).isEmpty();
        }
    }

    @Test
    void store_ShouldRefuseFile_WhenPathLeavesTheRoot() throws IOException {
        Path source = Files.writeString(directory.resolve("source.bin"), "content");

        assertThatThrownBy(() -> storage().store(List.of(new MediaFileToStore("../escape.txt", source))))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(directory.resolve("escape.txt")).doesNotExist();
    }
}
