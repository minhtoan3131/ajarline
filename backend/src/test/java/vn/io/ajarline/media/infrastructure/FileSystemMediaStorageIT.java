package vn.io.ajarline.media.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.Resource;
import vn.io.ajarline.media.application.MediaFileToStore;
import vn.io.ajarline.media.application.StoredFile;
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

    @Test
    void read_ShouldReturnTheFile_WhenItExistsInTheStore() throws IOException {
        Path source = Files.writeString(directory.resolve("source.bin"), "content");
        storage().store(List.of(new MediaFileToStore("public/ab/x.svg", source)));

        Optional<Resource> resource = storage().read("public/ab/x.svg");

        assertThat(resource).isPresent();
        assertThat(resource.get().getContentAsString(StandardCharsets.UTF_8)).isEqualTo("content");
    }

    @Test
    void read_ShouldReturnEmpty_WhenFileOrFolderDoesNotExist() throws IOException {
        Files.createDirectories(root().resolve("public/ab"));

        assertThat(storage().read("public/ab/missing.svg")).isEmpty();
        assertThat(storage().read("public/ab")).isEmpty();
    }

    @ParameterizedTest(name = "[{index}] \"{0}\" is outside the store")
    @ValueSource(strings = {"../secret.txt", "public/../../secret.txt", "/etc/passwd", "", "."})
    void read_ShouldReturnEmpty_WhenPathIsOutsideTheStore(String path) throws IOException {
        Files.writeString(directory.resolve("secret.txt"), "secret");

        assertThat(storage().read(path)).isEmpty();
    }

    @Test
    void list_ShouldReturnEveryFileWithItsTime_WhenStoreHasFiles() throws IOException {
        Path source = Files.writeString(directory.resolve("source.bin"), "content");
        storage().store(List.of(
                new MediaFileToStore("originals/ab/x.jpg", source),
                new MediaFileToStore("public/ab/x-w480.webp", source)));
        Files.writeString(root().resolve("public/ab/.tmp-left-over"), "half");
        Instant time = Instant.now().minus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        Files.setLastModifiedTime(root().resolve("public/ab/x-w480.webp"), FileTime.from(time));

        List<StoredFile> files = storage().list();

        assertThat(files).extracting(StoredFile::relativePath).containsExactlyInAnyOrder(
                "originals/ab/x.jpg", "public/ab/x-w480.webp", "public/ab/.tmp-left-over");
        assertThat(files).filteredOn(file -> file.relativePath().equals("public/ab/x-w480.webp"))
                .singleElement()
                .satisfies(file -> assertThat(file.lastModified()).isEqualTo(time));
    }

    @Test
    void list_ShouldReturnEmpty_WhenStoreFolderDoesNotExist() {
        assertThat(storage().list()).isEmpty();
    }

    @Test
    void delete_ShouldRemoveOnlyThatFile_WhenFileExists() throws IOException {
        Path source = Files.writeString(directory.resolve("source.bin"), "content");
        storage().store(List.of(
                new MediaFileToStore("public/ab/x.svg", source),
                new MediaFileToStore("public/ab/y.svg", source)));

        storage().delete("public/ab/x.svg");

        assertThat(root().resolve("public/ab/x.svg")).doesNotExist();
        assertThat(root().resolve("public/ab/y.svg")).exists();
    }

    @Test
    void delete_ShouldDoNothing_WhenFileDoesNotExist() {
        storage().delete("public/ab/missing.svg");

        assertThat(storage().list()).isEmpty();
    }

    @Test
    void delete_ShouldRefuse_WhenPathIsOutsideTheStore() throws IOException {
        Path secret = Files.writeString(directory.resolve("secret.txt"), "secret");

        assertThatThrownBy(() -> storage().delete("../secret.txt"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(secret).exists();
    }
}
