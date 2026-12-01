package vn.io.ajarline.evaluation.model;

import java.util.Arrays;
import java.util.Optional;

/**
 * The kind of a query. Reports group scores by family, never by one query.
 * The id is the text that the dataset file uses.
 */
public enum QueryFamily {
    HARD_NEGATIVE("hard-negative"),
    EXACT("exact"),
    CODE_ONLY("code-only"),
    LEARNING("learning"),
    TIME_NEWS("time-news"),
    VIET_ENGLISH("viet-english"),
    DIACRITICS("diacritics"),
    NATURAL("natural"),
    FILTERED("filtered"),
    NO_RESULT("no-result"),
    DEEP_SECTION("deep-section"),
    BROAD_SERIES("broad-series"),
    MEDIUM_MODULE("medium-module"),
    SPECIFIC_ARTICLE("specific-article");

    private final String id;

    QueryFamily(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static Optional<QueryFamily> fromId(String id) {
        return Arrays.stream(values()).filter(family -> family.id.equals(id)).findFirst();
    }
}
