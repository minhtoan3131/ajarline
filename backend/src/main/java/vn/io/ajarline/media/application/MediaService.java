package vn.io.ajarline.media.application;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;
import vn.io.ajarline.media.contract.MediaCredit;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaKind;
import vn.io.ajarline.media.contract.MediaMetadataInput;
import vn.io.ajarline.media.contract.MediaOperationException;
import vn.io.ajarline.media.contract.MediaRef;
import vn.io.ajarline.media.contract.MediaUploadInput;
import vn.io.ajarline.media.contract.MediaUploadResult;
import vn.io.ajarline.media.contract.MediaUploader;
import vn.io.ajarline.media.contract.MediaView;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetEntity;
import vn.io.ajarline.media.infrastructure.persistence.MediaAssetJpaRepository;

/**
 * Runs the media library use cases.
 *
 * <p>An upload is not one transaction. Making files can take seconds and a rollback cannot undo
 * files, so only the insert of the row is a short transaction. Files are stored before the row,
 * so a row never points to a missing file. An upload never deletes a file in the store: a
 * leftover file is removed later by the cleanup job.</p>
 */
@Service
public class MediaService implements MediaUploader {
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

    @SuppressWarnings("java:S107")
    public MediaService(MediaAssetJpaRepository assets, MediaMetadataPolicy metadataPolicy,
                        MediaTempFiles tempFiles, MediaTypeSniffer sniffer, MediaImagePolicy imagePolicy,
                        SvgAllowlistPolicy svgPolicy, MediaVariantPolicy variantPolicy,
                        MediaImageProcessor processor, MediaStorage storage, MediaFileNaming naming,
                        Clock clock, TransactionOperations transactions) {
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
        String sha256 = asset.getSha256();
        VariantPlan plan = variantPolicy.plan(asset.getVariantPolicy(), asset.getKind(), asset.getWidth());
        String url;
        String srcset;
        if (asset.getKind() == MediaKind.SVG) {
            url = naming.svgUrl(sha256);
            srcset = null;
        } else {
            url = naming.variantUrl(sha256, plan.defaultWidth());
            srcset = naming.srcset(sha256, plan.widths());
        }
        MediaCredit credit = asset.getCredit() == null
                ? null
                : new MediaCredit(asset.getCredit(), asset.getSourceUrl());
        MediaRef ref = new MediaRef(asset.getId(), url, srcset, asset.getWidth(), asset.getHeight(), credit);
        return new MediaView(ref, asset.getKind(), asset.getOriginalMime(), asset.getBytes(), sha256,
                asset.getLicense(), asset.getAltDefault(), asset.getNote(), asset.getVariantPolicy(),
                List.of(), asset.getCreatedAt(), asset.getUpdatedAt());
    }

    private record Size(int width, int height) {
    }
}
