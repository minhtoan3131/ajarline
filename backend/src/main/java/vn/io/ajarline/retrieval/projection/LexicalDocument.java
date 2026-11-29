package vn.io.ajarline.retrieval.projection;

import vn.io.ajarline.content.contract.ContentType;

import java.time.Instant;
import java.util.List;

/**
 * Everything that the search index stores for one content item.
 *
 * <p>The text fields go from the highest search weight (A) to the lowest (D). An empty
 * field is an empty text, never null.</p>
 *
 * @param textCode the identifiers found in code blocks; they are searched apart from
 *         the fields A to D
 * @param freshnessAt how new a News item is; null for other types and for News
 *         without any publish time
 */
public record LexicalDocument(
        ContentType resultType,
        String titleSnapshot,
        String summarySnapshot,
        String textA,
        String textB,
        String textC,
        String textD,
        String textCode,
        Instant freshnessAt,
        List<EntityExpression> expressions
) {

    public LexicalDocument {
        expressions = List.copyOf(expressions);
    }
}
