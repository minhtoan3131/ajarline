package vn.io.ajarline.retrieval.ranking;

import vn.io.ajarline.retrieval.model.Adjustment;
import vn.io.ajarline.retrieval.model.RerankScore;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Orders a merged list again, inside fixed limits.
 *
 * <p>All adjustments of one candidate are added one time and make one factor. The
 * final score is the base times that factor. No candidate is added or removed.</p>
 */
public final class BoundedReranker {

    // The content id makes the order the same for the same data.
    private static final Comparator<RetrievalCandidate> ORDER = Comparator
            .comparingDouble(
                    (RetrievalCandidate candidate) -> candidate.rerank().finalScore())
            .reversed()
            .thenComparing(
                    candidate -> candidate.rerank().base(), Comparator.reverseOrder())
            .thenComparing(RetrievalCandidate::contentId);

    private final double minFactor;
    private final double maxFactor;

    public BoundedReranker(RetrievalConfig config) {
        this.minFactor = config.ranking().minFactor();
        this.maxFactor = config.ranking().maxFactor();
    }

    /**
     * Returns the same candidates in their new order, each one with its score.
     *
     * @param pool merged candidates that are not ranked again yet
     * @param rules applied in the order of this list; the order of a sum can change
     *        its last digits, so one policy always passes the same order
     * @param context given to every rule
     * @throws IllegalArgumentException when a candidate is not merged or already has a
     *         score
     */
    public List<RetrievalCandidate> rerank(
            List<RetrievalCandidate> pool,
            List<RankingRule> rules,
            RankingContext context) {
        pool.forEach(BoundedReranker::requireMergedOnly);
        // An empty pool has no highest score. The value is then never used.
        double highest = pool.stream()
                .mapToDouble(candidate -> candidate.fusion().score())
                .max()
                .orElse(0);
        return pool.stream()
                .map(candidate -> candidate.withRerank(
                        scoreOf(candidate, highest, rules, context)))
                .sorted(ORDER)
                .toList();
    }

    // A wrong input is a bug of the caller. Skipping it would hide the bug.
    private static void requireMergedOnly(RetrievalCandidate candidate) {
        if (candidate.fusion() == null || candidate.rerank() != null) {
            throw new IllegalArgumentException(
                    "The candidate cannot be ranked again: " + candidate.contentId());
        }
    }

    private RerankScore scoreOf(
            RetrievalCandidate candidate,
            double highest,
            List<RankingRule> rules,
            RankingContext context) {
        double base = candidate.fusion().score() / highest;
        List<Adjustment> adjustments = rules.stream()
                .map(rule -> rule.adjust(candidate, context))
                .flatMap(Optional::stream)
                .toList();
        double sum = adjustments.stream().mapToDouble(Adjustment::value).sum();
        double factor = Math.clamp(1 + sum, minFactor, maxFactor);
        return new RerankScore(base, adjustments, factor, base * factor);
    }
}
