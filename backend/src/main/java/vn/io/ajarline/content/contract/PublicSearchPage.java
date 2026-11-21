package vn.io.ajarline.content.contract;

import java.util.List;

/**
 * Holds one page of the result of a text search.
 *
 * <p>{@code hasMore} tells whether a next page exists. {@code anyRelevant} tells whether any
 * public item matched at all, on any page. There is no total count on purpose.</p>
 */
public record PublicSearchPage(
        List<Entry> items,
        boolean hasMore,
        boolean anyRelevant
) {

    public PublicSearchPage {
        items = List.copyOf(items);
    }

    public static PublicSearchPage empty() {
        return new PublicSearchPage(List.of(), false, false);
    }

    /**
     * Holds one public item and its Topics, ordered by name and then by id.
     */
    public record Entry(
            PublicContentSummary content,
            List<TopicLabel> topics
    ) {

        public Entry {
            topics = List.copyOf(topics);
        }
    }
}
