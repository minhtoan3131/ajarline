package vn.io.ajarline.content.contract;

import vn.io.ajarline.media.contract.MediaRef;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Holds a public Article together with the Topics shown with it and what readers can see
 * around it in the learning hierarchy.
 */
public record PublicArticleView(
        ArticleView article,
        Map<UUID, MediaRef> media,
        List<TopicLabel> topics,
        PublicArticleContext learning
) {

    public PublicArticleView {
        media = Map.copyOf(media);
        topics = List.copyOf(topics);
        Objects.requireNonNull(learning, "learning");
    }
}
