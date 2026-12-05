package vn.io.ajarline.media.application;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.time.Clock;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;
import vn.io.ajarline.media.contract.MediaEditor;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaKind;
import vn.io.ajarline.media.contract.MediaLicense;
import vn.io.ajarline.media.contract.MediaListQuery;
import vn.io.ajarline.media.contract.MediaMetadataInput;
import vn.io.ajarline.media.contract.MediaOperationException;
import vn.io.ajarline.media.contract.MediaPage;
import vn.io.ajarline.media.contract.MediaReader;
import vn.io.ajarline.media.contract.MediaRemover;
import vn.io.ajarline.media.contract.MediaUploadInput;
import vn.io.ajarline.media.contract.MediaUploadResult;
import vn.io.ajarline.media.contract.MediaUploader;
import vn.io.ajarline.media.contract.MediaUsage;
import vn.io.ajarline.media.contract.MediaUsageSource;
import vn.io.ajarline.media.contract.MediaView;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetEntity;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetJpaRepository;
import vn.io.ajarline.media.infrastructure.persistence.MediaDeletionEntity;
import vn.io.ajarline.media.infrastructure.persistence.MediaDeletionJpaRepository;

/**
 * Runs the media library use cases.
 *
 * <p>An upload is not one transaction. Making files can take seconds and a rollback cannot undo
 * files, so only the insert of the row is a short transaction. Files are stored before the row,
 * so a row never points to a missing file. An upload never deletes a file in the store: a
 * leftover file is removed later by the cleanup job.</p>
 *
 * <p>Reading, editing and deleting are one transaction each. Deleting removes only the row and
 * marks the time of the deletion; the files stay until the cleanup job removes them.</p>
 */
@Service
public class MediaService implements MediaUploader, MediaReader, MediaEditor, MediaRemover {
    private static final String SHA256_CONSTRAINT = "uk_media_asset_sha256";

    private final MediaAssetJpaRepository assets;
    private final MediaMetadataPolicy metadataPolicy;
    private final MediaTempFiles tempFiles;
    private final MediaTypeSniffer sniffer;
    private final MediaImagePolicy imagePolicy;
    private final SvgAllowlistPolicy svgPolicy;
    private final MediaVariantPolicy variantPolicy;
    private final MediaImageProcessor processor;
    private final MediaStorage storage;
    private final MediaFileNaming naming;
    private final Clock clock;
    private final TransactionOperations transactions;
    private final MediaDeletionJpaRepository deletions;
    private final List<MediaUsageSource> usageSources;
    private final MediaRefFactory refFactory;

    @SuppressWarnings("java:S107")
    public MediaService(MediaAssetJpaRepository assets, MediaMetadataPolicy metadataPolicy,
                        MediaTempFiles tempFiles, MediaTypeSniffer sniffer, MediaImagePolicy imagePolicy,
                        SvgAllowlistPolicy svgPolicy, MediaVariantPolicy variantPolicy,
                        MediaImageProcessor processor, MediaStorage storage, MediaFileNaming naming,
                        Clock clock, TransactionOperations transactions,
                        MediaDeletionJpaRepository deletions, List<MediaUsageSource> usageSources,
                        MediaRefFactory refFactory) {
        this.assets = assets;
        this.metadataPolicy = metadataPolicy;
        this.tempFiles = tempFiles;
        this.sniffer = sniffer;
        this.imagePolicy = imagePolicy;
        this.svgPolicy = svgPolicy;
        this.variantPolicy = variantPolicy;
        this.processor = processor;
        this.storage = storage;
        this.naming = naming;
        this.clock = clock;
        this.transactions = transactions;
        this.deletions = deletions;
        this.usageSources = List.copyOf(usageSources);
        this.refFactory = refFactory;
    }

    @Override
    public MediaUploadResult upload(MediaUploadInput input) {
        // The information is checked first, so wrong information costs no file work.
        MediaMetadataInput metadata = metadataPolicy.normalize(input.metadata());

        try (TempMediaFile original = tempFiles.write(input.file())) {
            DetectedMediaType type = sniffer.sniff(original.readHead(MediaTypeSniffer.HEAD_SIZE));

            Optional<MediaAssetEntity> existing = assets.findBySha256(original.sha256());
            if (existing.isPresent()) {
                return new MediaUploadResult(toView(existing.get()), false);
            }

            Size size = type.kind() == MediaKind.RASTER ? inspectRaster(original) : inspectSvg(original);
            VariantPlan plan = variantPolicy.plan(type.kind(), size.width());
            List<GeneratedVariant> variants = type.kind() == MediaKind.RASTER
                    ? processor.generateVariants(original, plan)
                    : List.of();

            storage.store(filesToStore(original, type, variants));

            MediaAssetEntity entity = MediaAssetEntity.create(
                    UUID.randomUUID(), original.sha256(), type.kind(), type.mime(),
                    size.width(), size.height(), original.bytes(), plan.variantPolicy(),
                    metadata.licenseValue(), metadata.altDefault(), metadata.credit(),
                    metadata.sourceUrl(), metadata.note(), clock.instant());
            return insert(entity);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public MediaPage list(MediaListQuery query) {
        // An empty set means every license, and "IN ()" is not valid SQL.
        Set<MediaLicense> licenses = query.licenses().isEmpty()
                ? EnumSet.allOf(MediaLicense.class)
                : query.licenses();
        List<String> licenseNames = licenses.stream().map(Enum::name).toList();
        String text = query.q() == null ? "" : query.q();

        List<MediaAssetEntity> window = assets.findLibraryWindow(
                licenseNames, text, query.pageSize(), (long) query.page() * query.pageSize());
        // One call for the whole page, so the number of queries does not grow with the page size.
        Map<UUID, List<MediaUsage>> usages = usagesOf(
                window.stream().map(MediaAssetEntity::getId).toList());
        List<MediaView> items = window.stream()
                .map(asset -> toView(asset, usages.getOrDefault(asset.getId(), List.of())))
                .toList();
        long totalItems = assets.countLibrary(licenseNames, text);
        return new MediaPage(items, query.page(), query.pageSize(), totalItems);
    }

    @Override
    @Transactional(readOnly = true)
    public MediaView get(UUID id) {
        return toView(assets.findById(id).orElseThrow(() -> notFound(id)));
    }

    @Override
    @Transactional
    public MediaView replace(UUID id, MediaMetadataInput input) {
        MediaMetadataInput metadata = metadataPolicy.normalize(input);
        MediaAssetEntity asset = assets.findByIdForUpdate(id).orElseThrow(() -> notFound(id));

        boolean same = asset.hasSameEditableState(metadata.licenseValue(), metadata.altDefault(),
                metadata.credit(), metadata.sourceUrl(), metadata.note());
        if (!same) {
            asset.replaceEditableState(metadata.licenseValue(), metadata.altDefault(),
                    metadata.credit(), metadata.sourceUrl(), metadata.note(), clock.instant());
        }
        return toView(asset);
    }

    @Override
    @Transactional
    public void delete(UUID id) {
        MediaAssetEntity asset = assets.findByIdForUpdate(id).orElseThrow(() -> notFound(id));
        if (!usagesOfOne(id).isEmpty()) {
            throw inUse(id, null);
        }

        try {
            assets.delete(asset);
            assets.flush();
        } catch (DataIntegrityViolationException exception) {
            // Someone may have used the image since the check. A foreign key stops the delete.
            if (isForeignKeyViolation(exception)) {
                throw inUse(id, exception);
            }
            throw exception;
        }
        // Same transaction as the delete: the row and its mark exist together or not at all.
        deletions.saveAndFlush(new MediaDeletionEntity(asset.getSha256(), clock.instant()));
    }

    private Map<UUID, List<MediaUsage>> usagesOf(Collection<UUID> ids) {
        Map<UUID, List<MediaUsage>> merged = new HashMap<>();
        for (MediaUsageSource source : usageSources) {
            source.usagesOf(ids).forEach((id, usages) ->
                    merged.computeIfAbsent(id, key -> new ArrayList<>()).addAll(usages));
        }
        return merged;
    }

    private List<MediaUsage> usagesOfOne(UUID id) {
        return usagesOf(List.of(id)).getOrDefault(id, List.of());
    }

    private MediaOperationException inUse(UUID id, Throwable cause) {
        return new MediaOperationException(
                MediaFailureCode.MEDIA_IN_USE, "The image is still in use: " + id, cause);
    }

    /**
     * SQLState 23503 is a foreign key violation; 23001 is a RESTRICT violation. The key name is not checked: media does
     * not know the tables of other capabilities.
     */
    private boolean isForeignKeyViolation(Throwable failure) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof SQLException sql
                    && ("23503".equals(sql.getSQLState()) || "23001".equals(sql.getSQLState()))) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private MediaOperationException notFound(UUID id) {
        return new MediaOperationException(
                MediaFailureCode.MEDIA_NOT_FOUND, "Image was not found: " + id);
    }

    private Size inspectRaster(TempMediaFile original) {
        ImageHeader header = processor.readHeader(original.path());
        // Check the size from the header before any decode: libvips does not stop a huge image.
        imagePolicy.checkDimensions(header.width(), header.height());
        ImageHeader upright = header.upright();
        return new Size(upright.width(), upright.height());
    }

    private Size inspectSvg(TempMediaFile original) {
        try (InputStream stream = Files.newInputStream(original.path())) {
            SvgInfo info = svgPolicy.inspect(stream);
            return new Size(info.width(), info.height());
        } catch (IOException exception) {
            throw new MediaOperationException(
                    MediaFailureCode.STORAGE_FAILURE, "The temp file cannot be read.", exception);
        }
    }

    private List<MediaFileToStore> filesToStore(
            TempMediaFile original, DetectedMediaType type, List<GeneratedVariant> variants) {
        String sha256 = original.sha256();
        List<MediaFileToStore> files = new ArrayList<>();
        files.add(new MediaFileToStore(naming.originalPath(sha256, type.extension()), original.path()));
        if (type.kind() == MediaKind.SVG) {
            // The checked SVG is served as it is, so it is also a public file.
            files.add(new MediaFileToStore(naming.svgPath(sha256), original.path()));
        }
        for (GeneratedVariant variant : variants) {
            files.add(new MediaFileToStore(naming.variantPath(sha256, variant.width()), variant.path()));
        }
        return files;
    }

    private MediaUploadResult insert(MediaAssetEntity entity) {
        try {
            transactions.execute(status -> {
                assets.saveAndFlush(entity);
                // An image that was deleted and is uploaded again must lose its deletion mark,
                // or a later delete could remove the files too early.
                assets.deleteDeletionMark(entity.getSha256());
                return null;
            });
        } catch (DataIntegrityViolationException exception) {
            if (!containsConstraint(exception, SHA256_CONSTRAINT)) {
                throw exception;
            }
            // Another upload of the same file won. The database decided, so use its row.
            MediaAssetEntity winner = assets.findBySha256(entity.getSha256()).orElseThrow(() -> exception);
            return new MediaUploadResult(toView(winner), false);
        }
        return new MediaUploadResult(toView(entity), true);
    }

    private boolean containsConstraint(Throwable failure, String constraint) {
        Throwable current = failure;
        while (current != null) {
            if (current.getMessage() != null && current.getMessage().contains(constraint)) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private MediaView toView(MediaAssetEntity asset) {
        return toView(asset, usagesOfOne(asset.getId()));
    }

    private MediaView toView(MediaAssetEntity asset, List<MediaUsage> usages) {
        return new MediaView(refFactory.create(asset), asset.getKind(), asset.getOriginalMime(),
                asset.getBytes(), asset.getSha256(), asset.getLicense(), asset.getSourceUrl(),
                asset.getAltDefault(), asset.getNote(), asset.getVariantPolicy(), usages,
                asset.getCreatedAt(), asset.getUpdatedAt());
    }

    private record Size(int width, int height) {
    }
}
