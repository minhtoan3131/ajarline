package vn.io.ajarline.retrieval.lexical;

import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.LexicalEvidence;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;

import java.util.Comparator;
import java.util.List;

/**
 * Orders lexical candidates and keeps the first ones.
 *
 * <p>Each key matters only when all keys before it are equal. Dates, content type and
 * position in a hierarchy are never used.</p>
 */
public final class LexicalRankingPolicy {

    private static final int NO_EXACT = Integer.MAX_VALUE;

    private static final Comparator<RetrievalCandidate> ORDER = Comparator
            .comparingDouble((RetrievalCandidate candidate) -> candidate.evidence().quality())
            .reversed()
            .thenComparing(
                    candidate -> candidate.evidence().originalUnits().size(),
                    Comparator.reverseOrder())
            .thenComparingInt(candidate -> bestExactTier(candidate.evidence()))
            .thenComparing(
                    candidate -> candidate.evidence().phraseMatched(),
                    Comparator.reverseOrder())
            .thenComparing(
                    candidate -> candidate.evidence().bestField(),
                    Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(
                    candidate -> candidate.evidence().ftsRank(),
                    Comparator.reverseOrder())
            // The last key makes the order the same for the same data.
            .thenComparing(RetrievalCandidate::contentId);

    private final int limit;

    public LexicalRankingPolicy(RetrievalConfig config) {
        this.limit = config.lexicalCandidateLimit();
    }

    public List<RetrievalCandidate> rankAndCut(List<RetrievalCandidate> candidates) {
        return candidates.stream().sorted(ORDER).limit(limit).toList();
    }

    private static int bestExactTier(LexicalEvidence evidence) {
        return evidence.exactHits().stream()
                .mapToInt(LexicalRankingPolicy::exactTier)
                .min()
                .orElse(NO_EXACT);
    }

    /**
     * A smaller number is stronger. Same case counts most, then typed text, then the
     * source.
     */
    private static int exactTier(ExactHit hit) {
        int caseStep = hit.isSameCase() ? 0 : 6;
        int originStep = hit.lookup().fromAlias() ? 3 : 0;
        int sourceStep = switch (hit.sourceKind()) {
            case TITLE -> 0;
            case HEADING, TOPIC, INLINE_CODE -> 1;
            case BODY, CODE_BLOCK -> 2;
        };
        return caseStep + originStep + sourceStep;
    }
}
