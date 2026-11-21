package vn.io.ajarline.content.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicContentContext;
import vn.io.ajarline.content.contract.PublicContentQuery;
import vn.io.ajarline.content.contract.PublicLearningContextPort;
import vn.io.ajarline.content.contract.PublicSearchPage;
import vn.io.ajarline.content.contract.PublicTextSearch;
import vn.io.ajarline.content.contract.TopicAssignmentPort;
import vn.io.ajarline.content.contract.TopicLabel;
import vn.io.ajarline.content.infrastructure.persistence.ContentItemEntity;
import vn.io.ajarline.content.infrastructure.persistence.ContentItemJpaRepository;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class PublicTextSearchService implements PublicTextSearch {

    /**
     * The most ranked ids one search reads. A search that matches more items keeps the best
     * ones, in the right order, and stops there.
     */
    static final int MAX_CANDIDATES = 500;

    private final ContentItemJpaRepository contentRepository;
    private final PublicContentQuery publicContent;
    private final PublicLearningContextPort learning;
    private final TopicAssignmentPort topicAssignments;

    public PublicTextSearchService(
            ContentItemJpaRepository contentRepository,
            PublicContentQuery publicContent,
            PublicLearningContextPort learning,
            TopicAssignmentPort topicAssignments) {
        this.contentRepository = contentRepository;
        this.publicContent = publicContent;
        this.learning = learning;
        this.topicAssignments = topicAssignments;
    }

    @Override
    @Transactional(readOnly = true)
    public PublicSearchPage search(String query, Set<ContentType> types, int page, int size) {
        requireValidArguments(query, types, page, size);

        List<String> typeNames = types.stream().map(Enum::name).toList();
        List<UUID> ranked = contentRepository.findRankedTextMatches(query, typeNames, MAX_CANDIDATES);
        if (ranked.isEmpty()) {
            return PublicSearchPage.empty();
        }

        // Keep the public items first and cut the page after. Then every page is full and
        // hasMore is right. A Module or a Series is public only as learning decides.
        Set<UUID> publicIds = publicContent.findPublicIds(ranked);
        List<UUID> publicRanked = ranked.stream().filter(publicIds::contains).toList();
        boolean anyRelevant = !publicRanked.isEmpty();

        long offset = (long) page * size;
        if (offset >= publicRanked.size()) {
            return new PublicSearchPage(List.of(), false, anyRelevant);
        }
        int from = (int) offset;
        // One extra id tells whether a next page exists, without a count.
        List<UUID> window = publicRanked.subList(from, Math.min(publicRanked.size(), from + size + 1));
        List<UUID> pageIds = window.stream().limit(size).toList();
        return new PublicSearchPage(entriesOf(pageIds), window.size() > size, anyRelevant);
    }

    private List<PublicSearchPage.Entry> entriesOf(List<UUID> pageIds) {
        Map<UUID, ContentItemEntity> byId = contentRepository.findAllById(pageIds).stream()
                .collect(Collectors.toMap(ContentItemEntity::getId, Function.identity()));
        // findAllById does not keep the order, so the page order is restored from pageIds.
        // An item deleted since the ranking has no entity and is skipped.
        List<ContentItemEntity> items = pageIds.stream()
                .map(byId::get)
                .filter(Objects::nonNull)
                .toList();

        Map<UUID, PublicContentContext> contexts = contextsOf(items);
        Map<UUID, List<TopicLabel>> topics = topicAssignments.topicLabelsOf(
                items.stream().map(ContentItemEntity::getId).toList());
        return items.stream()
                .map(item -> new PublicSearchPage.Entry(
                        PublicContentService.toSummary(item).withContext(
                                contexts.getOrDefault(item.getId(), PublicContentContext.EMPTY)),
                        topics.getOrDefault(item.getId(), List.of())))
                .toList();
    }

    /** Reads the public parents of the Articles and Modules with one call. A Series has none. */
    private Map<UUID, PublicContentContext> contextsOf(List<ContentItemEntity> items) {
        List<UUID> ids = items.stream()
                .filter(item -> item.getType() == ContentType.ARTICLE || item.getType() == ContentType.MODULE)
                .map(ContentItemEntity::getId)
                .toList();
        return ids.isEmpty() ? Map.of() : learning.contextsOf(ids);
    }

    private static void requireValidArguments(String query, Set<ContentType> types, int page, int size) {
        if (query == null || query.isBlank() || types.isEmpty() || page < 0 || size < 1) {
            throw new IllegalArgumentException(
                    "query must not be blank, types must not be empty, page must be at least 0 and size at least 1.");
        }
    }
}
