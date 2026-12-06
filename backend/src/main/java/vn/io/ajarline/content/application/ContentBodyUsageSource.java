package vn.io.ajarline.content.application;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.infrastructure.persistence.BodyUsageRow;
import vn.io.ajarline.content.infrastructure.persistence.MediaUsageJpaRepository;
import vn.io.ajarline.media.contract.MediaUsage;
import vn.io.ajarline.media.contract.MediaUsageKind;
import vn.io.ajarline.media.contract.MediaUsageSource;

/**
 * Tells which content items have an image in their Markdown. A Draft and an unpublished item count too.
 */
@Component
public class ContentBodyUsageSource implements MediaUsageSource {

    private final MediaUsageJpaRepository usages;

    public ContentBodyUsageSource(MediaUsageJpaRepository usages) {
        this.usages = usages;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, List<MediaUsage>> usagesOf(Collection<UUID> mediaIds) {
        if (mediaIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, List<MediaUsage>> result = new HashMap<>();
        for (BodyUsageRow row : usages.findBodyUsages(mediaIds)) {
            result.computeIfAbsent(row.getMediaId(), key -> new ArrayList<>())
                    .add(new MediaUsage(MediaUsageKind.BODY, row.getContentId(), null, row.getTitle()));
        }
        return result;
    }
}
