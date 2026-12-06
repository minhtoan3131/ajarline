package vn.io.ajarline.content.application;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.contract.BodyImages;
import vn.io.ajarline.content.contract.ContentFailureCode;
import vn.io.ajarline.content.contract.ContentImageException;
import vn.io.ajarline.content.contract.ContentImages;
import vn.io.ajarline.content.contract.ContentOperationException;
import vn.io.ajarline.content.infrastructure.persistence.MediaUsageEntity;
import vn.io.ajarline.content.infrastructure.persistence.MediaUsageId;
import vn.io.ajarline.content.infrastructure.persistence.MediaUsageJpaRepository;
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.media.contract.MediaRef;

/**
 * Applies the image rules to the Markdown of content. It reads the images, asks the library once,
 * and keeps the table of places of use equal to the saved text.
 */
@Service
public class ContentImageService implements ContentImages {
    private static final String MEDIA_CONSTRAINT = "fk_media_usage_media";

    private final MediaLookup media;
    private final MediaUsageJpaRepository usages;

    public ContentImageService(MediaLookup media, MediaUsageJpaRepository usages) {
        this.media = media;
        this.usages = usages;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public BodyImages requireUsable(String markdown) {
        Set<String> notAllowed = new LinkedHashSet<>();
        Set<UUID> ids = new LinkedHashSet<>();
        for (MarkdownImage image : MarkdownImages.of(markdown)) {
            Optional<UUID> id = MediaReference.parse(image.source());
            if (id.isPresent()) {
                ids.add(id.get());
            } else {
                notAllowed.add(image.source());
            }
        }
        // The sources come first: a wrong source needs no question to the library.
        if (!notAllowed.isEmpty()) {
            throw new ContentImageException(
                    ContentFailureCode.IMAGE_SOURCE_NOT_ALLOWED,
                    "Some images do not use the media library.",
                    List.copyOf(notAllowed));
        }
        Map<UUID, MediaRef> found = media.refsOf(ids);
        List<String> missing = ids.stream()
                .filter(id -> !found.containsKey(id))
                .map(MediaReference::sourceOf)
                .toList();
        if (!missing.isEmpty()) {
            throw new ContentImageException(
                    ContentFailureCode.BODY_MEDIA_NOT_FOUND,
                    "Some images are not in the library.",
                    missing);
        }
        return new UsedImages(Set.copyOf(ids));
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void replaceUsages(UUID contentId, BodyImages images) {
        if (!(images instanceof UsedImages used)) {
            throw new IllegalArgumentException("The images must come from requireUsable.");
        }
        Set<UUID> current = Set.copyOf(usages.findMediaIdsByContentId(contentId));
        Set<UUID> toRemove = minus(current, used.mediaIds());
        Set<UUID> toAdd = minus(used.mediaIds(), current);
        if (toRemove.isEmpty() && toAdd.isEmpty()) {
            return;
        }
        usages.deleteAllById(toRemove.stream().map(id -> new MediaUsageId(id, contentId)).toList());
        usages.saveAll(toAdd.stream().map(id -> new MediaUsageEntity(id, contentId)).toList());
        flushUsages();
    }

    @Override
    public void requireDescribed(String markdown) {
        for (MarkdownImage image : MarkdownImages.of(markdown)) {
            if (image.alt().isBlank()) {
                throw new ContentOperationException(
                        ContentFailureCode.CONTENT_IMAGE_ALT_REQUIRED,
                        "An image has no alt text: " + image.source());
            }
        }
    }

    /**
     * Flushes here, so that a deleted image fails here as a content failure and not at commit.
     */
    private void flushUsages() {
        try {
            usages.flush();
        } catch (DataIntegrityViolationException exception) {
            if (containsConstraint(exception, MEDIA_CONSTRAINT)) {
                throw new ContentImageException(
                        ContentFailureCode.BODY_MEDIA_NOT_FOUND,
                        "An image was deleted while the content was saved.",
                        List.of(),
                        exception);
            }
            throw exception;
        }
    }

    private static Set<UUID> minus(Set<UUID> left, Set<UUID> right) {
        Set<UUID> result = new HashSet<>(left);
        result.removeAll(right);
        return result;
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

    private record UsedImages(Set<UUID> mediaIds) implements BodyImages {
    }
}
