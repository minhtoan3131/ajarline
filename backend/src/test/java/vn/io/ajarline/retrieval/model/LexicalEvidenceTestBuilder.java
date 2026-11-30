package vn.io.ajarline.retrieval.model;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Builds a candidate. By default nothing matches a query of two units.
 */
public final class LexicalEvidenceTestBuilder {

    private int matched;
    private int original;
    private int total = 2;
    private List<ExactHit> exactHits = List.of();
    private boolean phraseMatched;
    private LexicalField bestField;
    private double ftsRank;

    private LexicalEvidenceTestBuilder() {
    }

    public static LexicalEvidenceTestBuilder evidence() {
        return new LexicalEvidenceTestBuilder();
    }

    /** Sets how many units match. All of them match with the typed text. */
    public LexicalEvidenceTestBuilder matched(int matchedUnits, int totalUnits) {
        this.matched = matchedUnits;
        this.original = matchedUnits;
        this.total = totalUnits;
        return this;
    }

    public LexicalEvidenceTestBuilder originalUnits(int originalUnits) {
        this.original = originalUnits;
        return this;
    }

    public LexicalEvidenceTestBuilder exact(ExactHit... hits) {
        this.exactHits = List.of(hits);
        return this;
    }

    public LexicalEvidenceTestBuilder phraseMatched() {
        this.phraseMatched = true;
        return this;
    }

    public LexicalEvidenceTestBuilder bestField(LexicalField field) {
        this.bestField = field;
        return this;
    }

    public LexicalEvidenceTestBuilder ftsRank(double rank) {
        this.ftsRank = rank;
        return this;
    }

    public RetrievalCandidate candidate(UUID contentId) {
        return RetrievalCandidate.lexical(contentId, new LexicalEvidence(
                firstUnits(matched),
                firstUnits(original),
                total,
                exactHits,
                phraseMatched,
                bestField,
                ftsRank));
    }

    private static Set<Integer> firstUnits(int count) {
        return IntStream.range(0, count).boxed().collect(Collectors.toSet());
    }
}
