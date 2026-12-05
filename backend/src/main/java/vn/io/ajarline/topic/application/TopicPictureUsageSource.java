package vn.io.ajarline.topic.application;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.media.contract.MediaUsage;
import vn.io.ajarline.media.contract.MediaUsageKind;
import vn.io.ajarline.media.contract.MediaUsageSource;
import vn.io.ajarline.topic.infrastructure.persistence.PictureUsageRow;
import vn.io.ajarline.topic.infrastructure.persistence.TopicJpaRepository;

/**
 * Tells which Topics use an image as their picture. An inactive Topic counts too.
 */
@Component
public class TopicPictureUsageSource implements MediaUsageSource {

    private final TopicJpaRepository topics;

    public TopicPictureUsageSource(TopicJpaRepository topics) {
        this.topics = topics;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, List<MediaUsage>> usagesOf(Collection<UUID> mediaIds) {
        if (mediaIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, List<MediaUsage>> usages = new HashMap<>();
        for (PictureUsageRow row : topics.findPictureUsages(mediaIds)) {
            usages.computeIfAbsent(row.getMediaId(), key -> new ArrayList<>())
                    .add(new MediaUsage(MediaUsageKind.TOPIC_PICTURE, null, row.getTopicId(), row.getName()));
        }
        return usages;
    }
}
