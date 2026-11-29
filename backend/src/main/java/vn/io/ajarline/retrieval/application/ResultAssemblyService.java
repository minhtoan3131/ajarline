package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicContentQuery;
import vn.io.ajarline.content.contract.PublicContentSummary;
import vn.io.ajarline.content.contract.TopicAssignmentPort;
import vn.io.ajarline.content.contract.TopicLabel;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Turns the accepted ids into one page of public results.
 *
 * <p>The text comes from the current content, not from the search data. Items that are
 * not public now are removed before the page is cut.</p>
 */
@Service
public class ResultAssemblyService {

    private final PublicContentQuery publicContent;
    private final TopicAssignmentPort topicAssignments;

    public ResultAssemblyService(
            PublicContentQuery publicContent, TopicAssignmentPort topicAssignments) {
        this.publicContent = publicContent;
        this.topicAssignments = topicAssignments;
    }

    /**
     * Keeps the order of the given ids.
     *
     * @param page zero-based page number
     */
    // A new snapshot, taken after the Gate. It shows the newest public state, and the
    // items, their parents and their Topics agree with each other.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Assembly assemble(
            List<UUID> rankedIds, Set<ContentType> types, int page, int size) {
        Map<UUID, PublicContentSummary> found =
                publicContent.findPublicSummaries(rankedIds, types);
        List<PublicContentSummary> eligible = rankedIds.stream()
                .map(found::get)
                .filter(Objects::nonNull)
                .toList();
        List<UUID> droppedIds = rankedIds.stream()
                .filter(id -> !found.containsKey(id))
                .toList();

        // A long value, because a large page number would overflow an int.
        int from = (int) Math.min((long) page * size, eligible.size());
        int to = (int) Math.min((long) from + size, eligible.size());
        SearchResultPage result = new SearchResultPage(
                entriesOf(eligible.subList(from, to)),
                to < eligible.size(),
                eligible.isEmpty());
        return new Assembly(result, droppedIds);
    }

    /** Reads the Topics of the whole page with one call. */
    private List<SearchResultPage.Entry> entriesOf(List<PublicContentSummary> items) {
        Map<UUID, List<TopicLabel>> topics = topicAssignments.topicLabelsOf(
                items.stream().map(PublicContentSummary::id).toList());
        return items.stream()
                .map(item -> new SearchResultPage.Entry(
                        item, topics.getOrDefault(item.id(), List.of())))
                .toList();
    }

    /**
     * @param droppedIds ids that were removed because they are not public now
     */
    public record Assembly(SearchResultPage page, List<UUID> droppedIds) {

        static final Assembly NOTHING = new Assembly(SearchResultPage.noResult(), List.of());

        public Assembly {
            droppedIds = List.copyOf(droppedIds);
        }
    }
}
