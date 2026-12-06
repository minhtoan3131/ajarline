package vn.io.ajarline.learning.application;

import vn.io.ajarline.content.contract.PublicContentSummary;
import vn.io.ajarline.content.contract.PublicSeriesRef;
import vn.io.ajarline.content.contract.TopicLabel;
import vn.io.ajarline.media.contract.MediaRef;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Holds a public Module with its overview, its Topics and its public Articles in order.
 * The Series is null when readers cannot see it. The list of Articles is never empty.
 */
public record PublicModuleView(
        PublicContentSummary module,
        String overviewMarkdown,
        Map<UUID, MediaRef> media,
        List<TopicLabel> topics,
        PublicSeriesRef series,
        List<ArticleEntry> articles
) {

    public PublicModuleView {
        media = Map.copyOf(media);
        topics = List.copyOf(topics);
        articles = List.copyOf(articles);
    }
}
