package vn.io.ajarline.retrieval.api;

import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.platform.web.ApiQueryException;
import vn.io.ajarline.platform.web.PageQuery;

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Holds the checked query of a search request.
 *
 * <p>{@code query} is trimmed and has 1 to {@value #MAX_QUERY_LENGTH} characters.
 * {@code types} is an optional comma-separated list of known type tokens with no repeats.
 * {@code page} and {@code size} follow {@link PageQuery}, with a default size of
 * {@value #DEFAULT_SIZE}.</p>
 */
record SearchQuery(
        String query,
        List<String> typeTokens,
        Set<ContentType> contentTypes,
        int page,
        int size
) {
    static final int MAX_QUERY_LENGTH = 300;
    static final int DEFAULT_SIZE = 10;
    static final List<String> TYPE_TOKENS = List.of("article", "module", "series", "news");

    SearchQuery {
        typeTokens = List.copyOf(typeTokens);
        contentTypes = Set.copyOf(contentTypes);
    }

    /**
     * Checks the raw query values in this order: the query, the types, the page, the size.
     *
     * @throws ApiQueryException with the code of the first value that is wrong
     */
    static SearchQuery parse(String query, String types, String page, String size) {
        String text = parseQuery(query);
        List<String> tokens = parseTypes(types);
        PageQuery paging = PageQuery.parse(page, size, PageQuery.MAX_SIZE, DEFAULT_SIZE);
        return new SearchQuery(text, tokens, contentTypes(tokens), paging.page(), paging.size());
    }

    /** Returns the lowercase name used for a content type on the wire. */
    static String wireName(ContentType type) {
        return type.name().toLowerCase(Locale.ROOT);
    }

    private static String parseQuery(String raw) {
        String text = raw == null ? "" : raw.strip();
        if (text.isEmpty() || text.length() > MAX_QUERY_LENGTH) {
            throw new ApiQueryException(
                    "INVALID_SEARCH_QUERY",
                    "Invalid search query",
                    "q must have 1 to " + MAX_QUERY_LENGTH + " characters after trimming.");
        }
        return text;
    }

    private static List<String> parseTypes(String raw) {
        // An absent or blank value means no filter.
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        Set<String> tokens = new LinkedHashSet<>();
        // The limit -1 keeps empty parts, so "article," is rejected.
        for (String part : raw.split(",", -1)) {
            String token = part.strip();
            if (!TYPE_TOKENS.contains(token) || !tokens.add(token)) {
                throw new ApiQueryException(
                        "INVALID_RESULT_TYPE",
                        "Invalid result type",
                        "One or more search result types are invalid.");
            }
        }
        return List.copyOf(tokens);
    }

    /** Returns the content types the tokens select. No token means every type. */
    private static Set<ContentType> contentTypes(List<String> tokens) {
        Set<ContentType> selected = EnumSet.noneOf(ContentType.class);
        for (ContentType type : ContentType.values()) {
            if (tokens.isEmpty() || tokens.contains(wireName(type))) {
                selected.add(type);
            }
        }
        return selected;
    }
}
