package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.support.TransactionOperations;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaKind;
import vn.io.ajarline.media.contract.MediaLicense;
import vn.io.ajarline.media.contract.MediaListQuery;
import vn.io.ajarline.media.contract.MediaMetadataInput;
import vn.io.ajarline.media.contract.MediaOperationException;
import vn.io.ajarline.media.contract.MediaPage;
import vn.io.ajarline.media.contract.MediaUploadInput;
import vn.io.ajarline.media.contract.MediaUploadResult;
import vn.io.ajarline.media.contract.MediaUsage;
import vn.io.ajarline.media.contract.MediaUsageKind;
import vn.io.ajarline.media.contract.MediaUsageSource;
import vn.io.ajarline.media.contract.MediaView;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetEntity;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetJpaRepository;
import vn.io.ajarline.media.infrastructure.persistence.MediaDeletionEntity;
import vn.io.ajarline.media.infrastructure.persistence.MediaDeletionJpaRepository;
import vn.io.ajarline.support.MediaTestData;

class MediaServiceTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16, 'J', 'F', 'I', 'F', 0};
    private static final MediaMetadataInput OWN = new MediaMetadataInput("OWN", null, null, null, null);

    @TempDir
    Path directory;

    private final MediaAssetJpaRepository assets = mock(MediaAssetJpaRepository.class);
    private final MediaDeletionJpaRepository deletions = mock(MediaDeletionJpaRepository.class);
    private final List<MediaUsageSource> usageSources = new ArrayList<>();
    private RecordingMediaStorage storage;
    private StubMediaImageProcessor processor;
    private MediaService service;

    @BeforeEach
    void setUp() {
        storage = new RecordingMediaStorage();
        processor = new StubMediaImageProcessor(new ImageHeader(1000, 600, 1));
        when(assets.findBySha256(any())).thenReturn(Optional.empty());
        when(assets.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        service = newService();
    }

    private MediaService newService() {
        MediaTempFiles tempFiles = new MediaTempFiles(
                MediaTestData.properties(directory.resolve("store"), directory.resolve("tmp")));
        return new MediaService(assets, new MediaMetadataPolicy(), tempFiles, new MediaTypeSniffer(),
                new MediaImagePolicy(), new SvgAllowlistPolicy(), new MediaVariantPolicy(), processor, storage,
                new MediaFileNaming(), Clock.fixed(Instant.parse("2026-12-04T00:00:00Z"), ZoneOffset.UTC),
                TransactionOperations.withoutTransaction(), deletions, usageSources,
                new MediaRefFactory(new MediaFileNaming(), new MediaVariantPolicy()));
    }

    @Test
    void upload_ShouldStoreOriginalAndVariantsThenSaveRow_WhenJpegIsValid() throws IOException {
        MediaUploadResult result = service.upload(new MediaUploadInput(new ByteArrayInputStream(JPEG), OWN));

        assertThat(result.created()).isTrue();
        assertThat(result.view().ref().width()).isEqualTo(1000);
        assertThat(result.view().ref().srcset()).contains("-w480.webp 480w").contains("-w1000.webp 1000w");
        assertThat(result.view().usages()).isEmpty();
        assertThat(storage.paths).hasSize(4);
        assertThat(storage.paths.getFirst()).startsWith("originals/").endsWith(".jpg");
        verify(assets, times(1)).saveAndFlush(any());
        assertTempDirectoryEmpty();
    }

    @Test
    void upload_ShouldNotSaveRow_WhenStorageFails() throws IOException {
        storage.failing = true;

        assertFailure(() -> service.upload(new MediaUploadInput(new ByteArrayInputStream(JPEG), OWN)),
                MediaFailureCode.STORAGE_FAILURE);

        verify(assets, never()).saveAndFlush(any());
        assertTempDirectoryEmpty();
    }

    @Test
    void upload_ShouldNotMakeVariants_WhenHeaderIsOverTheLimits() throws IOException {
        processor = new StubMediaImageProcessor(new ImageHeader(12001, 10, 1));
        service = newService();

        assertFailure(() -> service.upload(new MediaUploadInput(new ByteArrayInputStream(JPEG), OWN)),
                MediaFailureCode.IMAGE_TOO_LARGE_DIMENSIONS);

        assertThat(processor.generateCalls).isZero();
        assertThat(storage.paths).isEmpty();
        assertTempDirectoryEmpty();
    }

    @Test
    void upload_ShouldStoreSvgAsOriginalAndPublicFile_WhenSvgIsValid() throws IOException {
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 120 80\"><rect/></svg>".getBytes();

        MediaUploadResult result = service.upload(new MediaUploadInput(new ByteArrayInputStream(svg), OWN));

        assertThat(result.view().kind()).isEqualTo(MediaKind.SVG);
        assertThat(result.view().ref().srcset()).isNull();
        assertThat(result.view().ref().url()).endsWith(".svg");
        assertThat(storage.paths).hasSize(2);
        assertThat(processor.headerCalls).isZero();
        assertTempDirectoryEmpty();
    }

    @Test
    void upload_ShouldReturnExistingImageAndDoNothingElse_WhenHashAlreadyExists() throws IOException {
        MediaAssetEntity existing = existingAsset("existing credit");
        when(assets.findBySha256(any())).thenReturn(Optional.of(existing));
        MediaMetadataInput other = new MediaMetadataInput("CC0", "New credit", "https://example.com/x", null, null);

        MediaUploadResult result = service.upload(new MediaUploadInput(new ByteArrayInputStream(JPEG), other));

        assertThat(result.created()).isFalse();
        assertThat(result.view().ref().credit().text()).isEqualTo("existing credit");
        assertThat(processor.headerCalls).isZero();
        assertThat(storage.paths).isEmpty();
        verify(assets, never()).saveAndFlush(any());
        assertTempDirectoryEmpty();
    }

    @Test
    void upload_ShouldReturnWinnerRow_WhenAnotherUploadInsertedTheSameHashFirst() throws IOException {
        MediaAssetEntity winner = existingAsset("winner");
        when(assets.findBySha256(any())).thenReturn(Optional.empty(), Optional.of(winner));
        when(assets.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException(
                "duplicate key value violates unique constraint \"uk_media_asset_sha256\""));

        MediaUploadResult result = service.upload(new MediaUploadInput(new ByteArrayInputStream(JPEG), OWN));

        assertThat(result.created()).isFalse();
        assertThat(result.view().ref().credit().text()).isEqualTo("winner");
        assertTempDirectoryEmpty();
    }

    @Test
    void upload_ShouldRethrow_WhenAnotherIntegrityRuleIsBroken() {
        when(assets.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("ck_media_asset_kind"));

        assertThatThrownBy(() -> service.upload(new MediaUploadInput(new ByteArrayInputStream(JPEG), OWN)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void upload_ShouldRejectBeforeReadingFile_WhenMetadataIsInvalid() {
        InputStream mustNotBeRead = new InputStream() {
            @Override
            public int read() {
                throw new AssertionError("The file must not be read.");
            }
        };
        MediaMetadataInput invalid = new MediaMetadataInput("UNSPLASH", null, null, null, null);

        assertFailure(() -> service.upload(new MediaUploadInput(mustNotBeRead, invalid)),
                MediaFailureCode.VALIDATION_FAILED);

        assertThat(directory.resolve("tmp")).doesNotExist();
    }

    @Test
    void upload_ShouldLeaveTempDirectoryEmpty_WhenTypeIsNotSupported() throws IOException {
        assertFailure(() -> service.upload(new MediaUploadInput(new ByteArrayInputStream("text".getBytes()), OWN)),
                MediaFailureCode.UNSUPPORTED_IMAGE_TYPE);

        assertTempDirectoryEmpty();
    }

    @Test
    void delete_ShouldRemoveRowAndWriteDeletionMark_WhenImageIsNotUsed() {
        MediaAssetEntity asset = existingAsset("credit");
        when(assets.findByIdForUpdate(asset.getId())).thenReturn(Optional.of(asset));

        service.delete(asset.getId());

        InOrder order = inOrder(assets, deletions);
        order.verify(assets).delete(asset);
        order.verify(assets).flush();
        ArgumentCaptor<MediaDeletionEntity> mark = ArgumentCaptor.forClass(MediaDeletionEntity.class);
        order.verify(deletions).saveAndFlush(mark.capture());
        assertThat(mark.getValue().getSha256()).isEqualTo(asset.getSha256());
        assertThat(mark.getValue().getDeletedAt()).isEqualTo(Instant.parse("2026-12-04T00:00:00Z"));
    }

    @Test
    void delete_ShouldKeepRowAndWriteNoMark_WhenAnySourceReportsUse() {
        MediaAssetEntity asset = existingAsset("credit");
        when(assets.findByIdForUpdate(asset.getId())).thenReturn(Optional.of(asset));
        usageSources.add(ids -> Map.of());
        usageSources.add(ids -> Map.of(asset.getId(),
                List.of(new MediaUsage(MediaUsageKind.COVER, UUID.randomUUID(), null, "A cover"))));
        service = newService();

        assertFailure(() -> service.delete(asset.getId()), MediaFailureCode.MEDIA_IN_USE);

        verify(assets, never()).delete(any(MediaAssetEntity.class));
        verify(deletions, never()).saveAndFlush(any());
    }

    @Test
    void delete_ShouldFailWithNotFound_WhenNoImageHasTheId() {
        when(assets.findByIdForUpdate(any())).thenReturn(Optional.empty());

        assertFailure(() -> service.delete(UUID.randomUUID()), MediaFailureCode.MEDIA_NOT_FOUND);

        verify(deletions, never()).saveAndFlush(any());
    }

    @Test
    void replace_ShouldChangeValuesAndUpdatedAt_WhenValuesDiffer() {
        MediaAssetEntity asset = existingAsset("old credit");
        when(assets.findByIdForUpdate(asset.getId())).thenReturn(Optional.of(asset));
        MediaMetadataInput input = new MediaMetadataInput(
                "CC0", " New credit ", "https://example.com/b", "A lamp", null);

        MediaView view = service.replace(asset.getId(), input);

        assertThat(view.license()).isEqualTo(MediaLicense.CC0);
        assertThat(view.ref().credit().text()).isEqualTo("New credit");
        assertThat(view.altDefault()).isEqualTo("A lamp");
        assertThat(view.updatedAt()).isEqualTo(Instant.parse("2026-12-04T00:00:00Z"));
        assertThat(view.createdAt()).isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));
    }

    @Test
    void replace_ShouldKeepUpdatedAt_WhenValuesAreTheSame() {
        MediaAssetEntity asset = existingAsset("existing");
        when(assets.findByIdForUpdate(asset.getId())).thenReturn(Optional.of(asset));
        MediaMetadataInput same = new MediaMetadataInput("CC_BY", "existing", "https://example.com/a", null, null);

        MediaView view = service.replace(asset.getId(), same);

        assertThat(view.updatedAt()).isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));
    }

    @Test
    void replace_ShouldRejectBeforeLookup_WhenValuesAreInvalid() {
        MediaMetadataInput invalid = new MediaMetadataInput("UNSPLASH", null, null, null, null);

        assertFailure(() -> service.replace(UUID.randomUUID(), invalid), MediaFailureCode.VALIDATION_FAILED);

        verify(assets, never()).findByIdForUpdate(any());
    }

    @Test
    void get_ShouldListUsagesOfEverySource_WhenImageExists() {
        MediaAssetEntity asset = existingAsset("credit");
        when(assets.findById(asset.getId())).thenReturn(Optional.of(asset));
        usageSources.add(ids -> Map.of(asset.getId(),
                List.of(new MediaUsage(MediaUsageKind.COVER, UUID.randomUUID(), null, "A cover"))));
        usageSources.add(ids -> Map.of(asset.getId(),
                List.of(new MediaUsage(MediaUsageKind.TOPIC_PICTURE, null, UUID.randomUUID(), "A topic"))));
        service = newService();

        MediaView view = service.get(asset.getId());

        assertThat(view.usages()).extracting(MediaUsage::kind)
                .containsExactly(MediaUsageKind.COVER, MediaUsageKind.TOPIC_PICTURE);
    }

    @Test
    void get_ShouldKeepSourceUrl_WhenImageHasNoCredit() {
        MediaAssetEntity asset = MediaAssetEntity.create(UUID.randomUUID(), "c".repeat(64), MediaKind.RASTER,
                "image/jpeg", 800, 600, 1234, "v1", MediaLicense.OWN, null, null, "https://example.com/a", null,
                Instant.parse("2026-12-01T00:00:00Z"));
        when(assets.findById(asset.getId())).thenReturn(Optional.of(asset));

        MediaView view = service.get(asset.getId());

        assertThat(view.ref().credit()).isNull();
        assertThat(view.sourceUrl()).isEqualTo("https://example.com/a");
    }

    @Test
    void get_ShouldFailWithNotFound_WhenNoImageHasTheId() {
        when(assets.findById(any())).thenReturn(Optional.empty());

        assertFailure(() -> service.get(UUID.randomUUID()), MediaFailureCode.MEDIA_NOT_FOUND);
    }

    @Test
    void list_ShouldUseEveryLicenseAndComputeOffset_WhenQueryHasNoFilter() {
        when(assets.findLibraryWindow(any(), any(), anyInt(), anyLong())).thenReturn(List.of(existingAsset("credit")));
        when(assets.countLibrary(any(), any())).thenReturn(50L);

        MediaPage page = service.list(new MediaListQuery(Set.of(), null, 2, 24));

        verify(assets).findLibraryWindow(
                argThat(licenses -> licenses.size() == MediaLicense.values().length), eq(""), eq(24), eq(48L));
        assertThat(page.items()).hasSize(1);
        assertThat(page.totalItems()).isEqualTo(50);
        assertThat(page.totalPages()).isEqualTo(3);
    }

    @Test
    void list_ShouldPassTheChosenLicensesAndText_WhenQueryHasFilter() {
        service.list(new MediaListQuery(Set.of(MediaLicense.CC0), "lamp", 0, 10));

        verify(assets).findLibraryWindow(argThat(licenses -> licenses.equals(List.of("CC0"))), eq("lamp"), eq(10), eq(0L));
    }

    @Test
    void list_ShouldAskEverySourceOnceForTheWholePage_WhenPageHasManyImages() {
        List<MediaAssetEntity> window = List.of(existingAsset("a"), existingAsset("b"), existingAsset("c"));
        when(assets.findLibraryWindow(any(), any(), anyInt(), anyLong())).thenReturn(window);
        when(assets.countLibrary(any(), any())).thenReturn(3L);
        CountingSource source = new CountingSource();
        usageSources.add(source);
        service = newService();

        service.list(new MediaListQuery(Set.of(), null, 0, 24));

        assertThat(source.calls).isEqualTo(1);
    }

    @Test
    void list_ShouldPropagateTheFailure_WhenASourceFails() {
        when(assets.findLibraryWindow(any(), any(), anyInt(), anyLong())).thenReturn(List.of(existingAsset("a")));
        usageSources.add(ids -> {
            throw new IllegalStateException("source failed");
        });
        service = newService();

        assertThatThrownBy(() -> service.list(new MediaListQuery(Set.of(), null, 0, 24)))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void delete_ShouldReportInUse_WhenTheDatabaseRejectsTheDeleteWithAForeignKeyError() {
        MediaAssetEntity asset = existingAsset("credit");
        when(assets.findByIdForUpdate(asset.getId())).thenReturn(Optional.of(asset));
        doThrow(new DataIntegrityViolationException("fk", new SQLException("violates foreign key", "23503")))
                .when(assets).flush();

        assertFailure(() -> service.delete(asset.getId()), MediaFailureCode.MEDIA_IN_USE);

        verify(deletions, never()).saveAndFlush(any());
    }

    @Test
    void delete_ShouldReportInUse_WhenTheDatabaseRejectsTheDeleteWithARestrictError() {
        MediaAssetEntity asset = existingAsset("credit");
        when(assets.findByIdForUpdate(asset.getId())).thenReturn(Optional.of(asset));
        doThrow(new DataIntegrityViolationException("fk", new SQLException("violates foreign key", "23001")))
                .when(assets).flush();

        assertFailure(() -> service.delete(asset.getId()), MediaFailureCode.MEDIA_IN_USE);

        verify(deletions, never()).saveAndFlush(any());
    }

    @Test
    void delete_ShouldRethrow_WhenTheDatabaseRejectsTheDeleteForAnotherReason() {
        MediaAssetEntity asset = existingAsset("credit");
        when(assets.findByIdForUpdate(asset.getId())).thenReturn(Optional.of(asset));
        doThrow(new DataIntegrityViolationException("other", new SQLException("not null", "23502")))
                .when(assets).flush();

        assertThatThrownBy(() -> service.delete(asset.getId()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private static final class CountingSource implements MediaUsageSource {
        private int calls;

        @Override
        public Map<UUID, List<MediaUsage>> usagesOf(Collection<UUID> mediaIds) {
            calls++;
            return new HashMap<>();
        }
    }

    private void assertFailure(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, MediaFailureCode code) {
        assertThatThrownBy(call).isInstanceOfSatisfying(MediaOperationException.class,
                failure -> assertThat(failure.code()).isEqualTo(code));
    }

    private void assertTempDirectoryEmpty() throws IOException {
        try (Stream<Path> files = Files.list(directory.resolve("tmp"))) {
            assertThat(files).isEmpty();
        }
    }

    private MediaAssetEntity existingAsset(String credit) {
        return MediaAssetEntity.create(UUID.randomUUID(), "c".repeat(64), MediaKind.RASTER, "image/jpeg",
                800, 600, 1234, "v1", MediaLicense.CC_BY, null, credit, "https://example.com/a", null,
                Instant.parse("2026-12-01T00:00:00Z"));
    }

    private static final class RecordingMediaStorage implements MediaStorage {
        private final List<String> paths = new ArrayList<>();
        private boolean failing;

        @Override
        public void store(List<MediaFileToStore> files) {
            if (failing) {
                throw new MediaOperationException(MediaFailureCode.STORAGE_FAILURE, "The disk is full.");
            }
            files.forEach(file -> paths.add(file.relativePath()));
        }

        @Override
        public Optional<Resource> read(String relativePath) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<StoredFile> list() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void delete(String relativePath) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class StubMediaImageProcessor implements MediaImageProcessor {
        private final ImageHeader header;
        private int headerCalls;
        private int generateCalls;

        private StubMediaImageProcessor(ImageHeader header) {
            this.header = header;
        }

        @Override
        public ImageHeader readHeader(Path file) {
            headerCalls++;
            return header;
        }

        @Override
        public List<GeneratedVariant> generateVariants(TempMediaFile source, VariantPlan plan) {
            generateCalls++;
            List<GeneratedVariant> variants = new ArrayList<>();
            for (int width : plan.widths()) {
                try {
                    Path file = Files.write(source.sibling("w" + width + ".webp"), new byte[]{1});
                    variants.add(new GeneratedVariant(width, file));
                } catch (IOException exception) {
                    throw new IllegalStateException(exception);
                }
            }
            return variants;
        }
    }
}
