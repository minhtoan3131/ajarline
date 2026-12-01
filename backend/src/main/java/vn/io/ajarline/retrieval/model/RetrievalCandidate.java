package vn.io.ajarline.retrieval.model;

import java.util.UUID;

/**
 * One content item that the search found, before the Gate decides.
 *
 * @param lexical null when the item was not found by its words
 * @param semantic null when the item was not found by its meaning
 * @param fusion null when the search did not merge two ranked lists
 * @param rerank null when the merged list was not ranked again
 */
public record RetrievalCandidate(
        UUID contentId,
        LexicalEvidence lexical,
        SemanticEvidence semantic,
        FusionRank fusion,
        RerankScore rerank
) {

    public RetrievalCandidate {
        if (lexical == null && semantic == null) {
            throw new IllegalArgumentException("A candidate needs evidence.");
        }
        if (fusion != null
                && ((fusion.lexicalRank() == null) != (lexical == null)
                || (fusion.semanticRank() == null) != (semantic == null))) {
            throw new IllegalArgumentException(
                    "A candidate has a rank exactly when it has that evidence.");
        }
        if (rerank != null && fusion == null) {
            throw new IllegalArgumentException(
                    "Only a merged candidate can be ranked again.");
        }
    }

    public RetrievalCandidate(
            UUID contentId,
            LexicalEvidence lexical,
            SemanticEvidence semantic,
            FusionRank fusion) {
        this(contentId, lexical, semantic, fusion, null);
    }

    public static RetrievalCandidate lexical(UUID contentId, LexicalEvidence evidence) {
        return new RetrievalCandidate(contentId, evidence, null, null);
    }

    public static RetrievalCandidate semantic(UUID contentId, SemanticEvidence evidence) {
        return new RetrievalCandidate(contentId, null, evidence, null);
    }

    public RetrievalCandidate withRerank(RerankScore score) {
        return new RetrievalCandidate(contentId, lexical, semantic, fusion, score);
    }
}
