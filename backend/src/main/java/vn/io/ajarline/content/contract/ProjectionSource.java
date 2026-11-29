package vn.io.ajarline.content.contract;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The source data of one content item for the search index.
 *
 * <p>It has only the data of this item, never the text of a parent or a child. A field
 * is null when the type does not have it or when a draft has no value yet.</p>
 *
 * @param topicNames in a stable order
 * @param bodyMarkdown the body of an Article or News item; null for a Series or Module
 * @param sourceName the outside source of a News item
 * @param sourcePublishedAt when the outside source published the News item
 * @param publishedAt when Ajarline first published the item
 */
public record ProjectionSource(
        UUID contentId,
        ContentType type,
        String title,
        String summary,
        List<String> topicNames,
        String bodyMarkdown,
        String sourceName,
        Instant sourcePublishedAt,
        Instant publishedAt
) {

    public ProjectionSource {
        topicNames = List.copyOf(topicNames);
    }
}
