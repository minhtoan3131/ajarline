package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetJpaRepository;

class MediaFileServiceTest {

    private static final String SHA = "ab" + "c".repeat(62);
    private static final String WEBP = SHA + "-w480.webp";

    private final MediaStorage storage = mock(MediaStorage.class);
    private final MediaAssetJpaRepository assets = mock(MediaAssetJpaRepository.class);
    private final MediaFileService service = new MediaFileService(new MediaFileNaming(), storage, assets);
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
    private final Logger logger = (Logger) LoggerFactory.getLogger(MediaFileService.class);

    @BeforeEach
    void captureLogs() {
        logs.start();
        logger.addAppender(logs);
    }

    @AfterEach
    void releaseLogs() {
        logger.detachAppender(logs);
    }

    @Test
    void find_ShouldReturnFileWithContentType_WhenPublicFileExists() {
        Resource content = new ByteArrayResource(new byte[]{1});
        when(storage.read("public/ab/" + WEBP)).thenReturn(Optional.of(content));

        Optional<MediaFile> file = service.find("ab", WEBP);

        assertThat(file).isPresent();
        assertThat(file.get().content()).isSameAs(content);
        assertThat(file.get().contentType()).isEqualTo("image/webp");
        assertThat(logs.list).isEmpty();
    }

    @Test
    void find_ShouldAnswerSvgWithSvgContentType_WhenFileIsAnSvg() {
        when(storage.read("public/ab/" + SHA + ".svg")).thenReturn(Optional.of(new ByteArrayResource(new byte[]{1})));

        assertThat(service.find("ab", SHA + ".svg")).get()
                .extracting(MediaFile::contentType).isEqualTo("image/svg+xml");
    }

    @Test
    void find_ShouldNotTouchTheStore_WhenNameIsNotAServedName() {
        assertThat(service.find("ab", "notes.txt")).isEmpty();
        assertThat(service.find("..", WEBP)).isEmpty();
        assertThat(service.find("zz", WEBP)).isEmpty();
        assertThat(service.find("ab", SHA + ".jpg")).isEmpty();

        verify(storage, never()).read(anyString());
    }

    @Test
    void find_ShouldReturnEmptyWithoutLog_WhenFileAndRowDoNotExist() {
        when(storage.read("public/ab/" + WEBP)).thenReturn(Optional.empty());
        when(assets.existsBySha256(SHA)).thenReturn(false);

        assertThat(service.find("ab", WEBP)).isEmpty();
        assertThat(logs.list).isEmpty();
    }

    @Test
    void find_ShouldReturnEmptyAndLogError_WhenRowExistsButFileIsMissing() {
        when(storage.read("public/ab/" + WEBP)).thenReturn(Optional.empty());
        when(assets.existsBySha256(SHA)).thenReturn(true);

        assertThat(service.find("ab", WEBP)).isEmpty();
        assertThat(logs.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getFormattedMessage()).contains("public/ab/" + WEBP);
        });
    }
}
