package vn.io.ajarline.administration.api;

import io.swagger.v3.oas.annotations.media.Schema;
import vn.io.ajarline.topic.contract.TopicView;
import vn.io.ajarline.media.contract.MediaRef;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Represents the Topic list returned by the Admin API. The list is not paged.
 */
@Schema(requiredProperties = {"topics"})
public record TopicAdminList(List<TopicAdminItem> topics) {

    static TopicAdminList from(List<TopicView> views, Map<UUID, MediaRef> pictures) {
        return new TopicAdminList(views.stream().map(view -> TopicAdminItem.from(view,
                view.pictureMediaId() == null ? null : pictures.get(view.pictureMediaId()))).toList());
    }
}
