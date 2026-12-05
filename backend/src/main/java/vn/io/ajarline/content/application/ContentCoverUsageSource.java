package vn.io.ajarline.content.application;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.infrastructure.persistence.ContentItemJpaRepository;
import vn.io.ajarline.content.infrastructure.persistence.CoverUsageRow;
import vn.io.ajarline.media.contract.MediaUsage;
import vn.io.ajarline.media.contract.MediaUsageKind;
import vn.io.ajarline.media.contract.MediaUsageSource;

/**
 * Tells which content items use an image as their cover. A Draft and an unpublished item count too.
 */
@Component
public class ContentCoverUsageSource implements MediaUsageSource {

    private final ContentItemJpaRepository contents;

    public ContentCoverUsageSource(ContentItemJpaRepository contents) {
        this.contents = contents;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, List<MediaUsage>> usagesOf(Collection<UUID> mediaIds) {
        if (mediaIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, List<MediaUsage>> usages = new HashMap<>();
        for (CoverUsageRow row : contents.findCoverUsages(mediaIds)) {
            usages.computeIfAbsent(row.getMediaId(), key -> new ArrayList<>())
                    .add(new MediaUsage(MediaUsageKind.COVER, row.getContentId(), null, row.getTitle()));
        }
        return usages;
    }
}
