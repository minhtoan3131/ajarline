package vn.io.ajarline.retrieval.application;

import vn.io.ajarline.content.contract.PublicContentSummary;
import vn.io.ajarline.content.contract.TopicLabel;

import java.util.List;

/**
 * One page of search results. There is no total count.
 *
 * @param hasMore whether a next page exists
 * @param noRelevantResult true only when no result exists on any page
 */
public record SearchResultPage(
        List<Entry> items,
        boolean hasMore,
        boolean noRelevantResult
) {

    public SearchResultPage {
        items = List.copyOf(items);
    }

    static SearchResultPage noResult() {
        return new SearchResultPage(List.of(), false, true);
    }

    /**
     * One public item and its Topics, ordered by name and then by id.
     */
    public record Entry(PublicContentSummary content, List<TopicLabel> topics) {

        public Entry {
            topics = List.copyOf(topics);
        }
    }
}
