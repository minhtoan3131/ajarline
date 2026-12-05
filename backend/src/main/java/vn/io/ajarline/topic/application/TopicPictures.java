package vn.io.ajarline.topic.application;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import vn.io.ajarline.content.contract.TopicLabel;
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.media.contract.MediaRef;
import vn.io.ajarline.topic.infrastructure.persistence.TopicEntity;
import vn.io.ajarline.topic.infrastructure.persistence.TopicLabelRow;

/**
 * Adds the picture to the public label of a Topic. Every method reads the pictures of all its
 * input with one call to the media library.
 */
@Component
public class TopicPictures {

    private final MediaLookup media;

    public TopicPictures(MediaLookup media) {
        this.media = media;
    }

    /**
     * Groups the label rows by content item. The rows keep their order inside each group.
     */
    public Map<UUID, List<TopicLabel>> labelsByContent(List<TopicLabelRow> rows) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        Map<UUID, MediaRef> pictures = picturesOf(
                rows.stream().map(TopicLabelRow::getPictureMediaId).toList());
        return rows.stream().collect(Collectors.groupingBy(
                TopicLabelRow::getContentId,
                Collectors.mapping(
                        row -> new TopicLabel(
                                row.getId(), row.getSlug(), row.getName(),
                                pictureOf(row.getPictureMediaId(), pictures)),
                        Collectors.toList())));
    }

    public List<TopicLabel> labelsOf(List<TopicEntity> topics) {
        Map<UUID, MediaRef> pictures = picturesOf(
                topics.stream().map(TopicEntity::getPictureMediaId).toList());
        return topics.stream()
                .map(topic -> new TopicLabel(
                        topic.getId(), topic.getSlug(), topic.getName(),
                        pictureOf(topic.getPictureMediaId(), pictures)))
                .toList();
    }

    public MediaRef pictureOf(TopicEntity topic) {
        UUID mediaId = topic.getPictureMediaId();
        return mediaId == null ? null : media.refsOf(List.of(mediaId)).get(mediaId);
    }

    private Map<UUID, MediaRef> picturesOf(Collection<UUID> mediaIds) {
        return media.refsOf(mediaIds.stream().filter(Objects::nonNull).collect(Collectors.toSet()));
    }

    private static MediaRef pictureOf(UUID mediaId, Map<UUID, MediaRef> pictures) {
        return mediaId == null ? null : pictures.get(mediaId);
    }
}
