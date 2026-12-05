package vn.io.ajarline.retrieval.api;

import vn.io.ajarline.media.contract.MediaRef;

import io.swagger.v3.oas.annotations.media.Schema;
import vn.io.ajarline.content.contract.PublicContentContext;
import vn.io.ajarline.content.contract.PublicContentSummary;
import vn.io.ajarline.content.contract.TopicLabel;
import vn.io.ajarline.retrieval.application.SearchOutcome;
import vn.io.ajarline.retrieval.application.SearchResultPage;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Represents one page of the result of a search. There is no total count and no score;
 * {@code hasMore} tells whether a next page exists.
 */
@Schema(requiredProperties = {
        "query", "filters", "page", "size", "hasMore", "noRelevantResult", "degraded", "results"
})
public record SearchResponse(
        String query,
        SearchFilters filters,
        int page,
        int size,
        boolean hasMore,
        boolean noRelevantResult,
        boolean degraded,
        List<SearchResult> results
) {

    public SearchResponse {
        results = List.copyOf(results);
    }

    static SearchResponse from(SearchQuery query, SearchOutcome outcome) {
        SearchResultPage found = outcome.page();
        return new SearchResponse(
                query.query(),
                new SearchFilters(query.typeTokens()),
                query.page(),
                query.size(),
                found.hasMore(),
                found.noRelevantResult(),
                outcome.degraded(),
                found.items().stream().map(SearchResult::from).toList());
    }

    /** An empty list means no type filter. */
    @Schema(requiredProperties = {"types"})
    public record SearchFilters(
            @Schema(allowableValues = {"article", "module", "series", "news"}) List<String> types
    ) {
        public SearchFilters {
            types = List.copyOf(types);
        }
    }

    @Schema(requiredProperties = {
            "id", "type", "slug", "title", "summary", "cover",
            "topics", "publishedAt", "updatedAt", "context"
    })
    public record SearchResult(
            UUID id,
            @Schema(allowableValues = {"article", "module", "series", "news"}) String type,
            String slug,
            String title,
            String summary,
            @Schema(nullable = true) MediaRef cover,
            List<SearchTopicRef> topics,
            Instant publishedAt,
            Instant updatedAt,
            SearchContext context
    ) {
        public SearchResult {
            topics = List.copyOf(topics);
        }

        static SearchResult from(SearchResultPage.Entry entry) {
            PublicContentSummary content = entry.content();
            return new SearchResult(
                    content.id(),
                    SearchQuery.wireName(content.type()),
                    content.slug(),
                    content.title(),
                    content.summary(),
                content.cover(),
                    entry.topics().stream().map(SearchTopicRef::from).toList(),
                    content.publishedAt(),
                    content.updatedAt(),
                    SearchContext.from(content.context()));
        }
    }

    /**
     * Holds the public parents of an item. A parent that is not public is always null.
     */
    @Schema(requiredProperties = {"series", "module"})
    public record SearchContext(
            @Schema(nullable = true) SearchSeriesRef series,
            @Schema(nullable = true) SearchModuleRef module
    ) {

        static SearchContext from(PublicContentContext context) {
            return new SearchContext(
                    context.series() == null ? null : new SearchSeriesRef(
                            context.series().id(),
                            context.series().slug(),
                            context.series().title()),
                    context.module() == null ? null : new SearchModuleRef(
                            context.module().id(),
                            context.module().slug(),
                            context.module().title(),
                            context.module().position()));
        }
    }

    @Schema(requiredProperties = {"id", "slug", "title"})
    public record SearchSeriesRef(
            UUID id,
            String slug,
            String title
    ) {
    }

    @Schema(requiredProperties = {"id", "slug", "title", "position"})
    public record SearchModuleRef(
            UUID id,
            String slug,
            String title,
            int position
    ) {
    }

    @Schema(requiredProperties = {"id", "slug", "name", "picture"})
    public record SearchTopicRef(
            UUID id,
            String slug,
            String name,
            @Schema(nullable = true) MediaRef picture
    ) {
        static SearchTopicRef from(TopicLabel label) {
            return new SearchTopicRef(label.id(), label.slug(), label.name(), label.picture());
        }
    }
}
