package vn.io.ajarline.retrieval.gate;

import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.GateDecision;
import vn.io.ajarline.retrieval.model.LexicalEvidence;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.model.SemanticEvidence;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Decides which candidates have enough evidence to be shown.
 *
 * <p>The routes are {@code STRONG_EXACT}, {@code LEXICAL}, {@code SEMANTIC} and
 * {@code COMBINED}. A route is checked only when the candidate has its kind of evidence.
 * {@code COMBINED} needs both kinds. Rank, fusion score, content type and matched field
 * never make a candidate pass.</p>
 */
public final class RelevanceGate {

    private static final Set<ExpressionSourceKind> STRONG_SOURCES = EnumSet.of(
            ExpressionSourceKind.TITLE,
            ExpressionSourceKind.HEADING,
            ExpressionSourceKind.TOPIC,
            ExpressionSourceKind.INLINE_CODE);

    // The tenth best similarity marks the end of the group that the spread looks at.
    private static final int SPREAD_RANK = 10;

    private final double lexicalQualityThreshold;
    private final double semanticSimilarityThreshold;
    private final double combinedLexicalFloor;
    private final double combinedSemanticFloor;
    private final double combinedThreshold;
    private final double semanticMinSpread;
    private final Set<String> genericTechnicalExpressions;

    public RelevanceGate(RetrievalConfig config) {
        this.lexicalQualityThreshold = config.lexicalQualityThreshold();
        this.semanticSimilarityThreshold = config.semanticSimilarityThreshold();
        this.combinedLexicalFloor = config.combinedLexicalFloor();
        this.combinedSemanticFloor = config.combinedSemanticFloor();
        this.combinedThreshold = config.combinedThreshold();
        this.semanticMinSpread = config.semanticMinSpread();
        this.genericTechnicalExpressions = config.genericTechnicalExpressions();
    }

    /**
     * Returns one decision for each candidate, in the same order.
     */
    public List<GateDecision> evaluate(List<RetrievalCandidate> candidates) {
        boolean flat = isFlat(candidates);
        return candidates.stream().map(candidate -> decide(candidate, flat)).toList();
    }

    /**
     * A query that has no real answer gets nearly the same similarity from many passages.
     * The gap between the best and the tenth similarity is then small, and no semantic
     * route may pass for any candidate of the query. With fewer than ten, there is not
     * enough data to tell, so the rule does not apply.
     */
    private boolean isFlat(List<RetrievalCandidate> candidates) {
        if (semanticMinSpread <= 0) {
            return false;
        }
        List<Double> similarities = candidates.stream()
                .map(RetrievalCandidate::semantic)
                .filter(semantic -> semantic != null)
                .map(SemanticEvidence::similarity)
                .sorted(Comparator.reverseOrder())
                .toList();
        if (similarities.size() < SPREAD_RANK) {
            return false;
        }
        return similarities.getFirst() - similarities.get(SPREAD_RANK - 1) < semanticMinSpread;
    }

    private GateDecision decide(RetrievalCandidate candidate, boolean flat) {
        Set<GateDecision.Route> routes = EnumSet.noneOf(GateDecision.Route.class);
        LexicalEvidence lexical = candidate.lexical();
        if (lexical != null) {
            addLexicalRoutes(lexical, routes);
        }
        SemanticEvidence semantic = candidate.semantic();
        if (!flat && semantic != null
                && semantic.similarity() >= semanticSimilarityThreshold) {
            routes.add(GateDecision.Route.SEMANTIC);
        }
        // The strength is kept for a failed candidate too, so a trace can show it.
        Double strength = null;
        if (lexical != null && semantic != null) {
            strength = combinedStrength(lexical.quality(), semantic.similarity());
            if (!flat && isCombined(lexical.quality(), semantic.similarity(), strength)) {
                routes.add(GateDecision.Route.COMBINED);
            }
        }
        return new GateDecision(
                candidate, routes, reasonOf(routes, lexical, semantic, flat), strength);
    }

    private void addLexicalRoutes(LexicalEvidence evidence, Set<GateDecision.Route> routes) {
        if (evidence.exactHits().stream().anyMatch(this::isStrong)) {
            routes.add(GateDecision.Route.STRONG_EXACT);
        }
        if (evidence.totalUnits() > 0 && evidence.quality() >= lexicalQualityThreshold) {
            routes.add(GateDecision.Route.LEXICAL);
        }
    }

    /**
     * All four rules must hold: typed text, same letter case, an important source, and
     * a term that is not generic.
     */
    private boolean isStrong(ExactHit hit) {
        return !hit.lookup().fromAlias()
                && hit.isSameCase()
                && STRONG_SOURCES.contains(hit.sourceKind())
                && !genericTechnicalExpressions.contains(hit.caseFolded());
    }

    /**
     * Each value shows how far one kind of evidence is on the way from its floor to its
     * threshold. The strength is the mean of the two values. Change the config version
     * when this formula changes.
     */
    private double combinedStrength(double quality, double similarity) {
        double lexical =
                progress(quality, combinedLexicalFloor, lexicalQualityThreshold);
        double semantic =
                progress(similarity, combinedSemanticFloor, semanticSimilarityThreshold);
        return (lexical + semantic) / 2;
    }

    // The config makes sure that the threshold is above the floor.
    private static double progress(double value, double floor, double threshold) {
        return Math.clamp((value - floor) / (threshold - floor), 0.0, 1.0);
    }

    // A high strength is not enough. Each kind of evidence must reach its floor.
    private boolean isCombined(double quality, double similarity, double strength) {
        return quality >= combinedLexicalFloor
                && similarity >= combinedSemanticFloor
                && strength >= combinedThreshold;
    }

    private boolean lexicalHasRoute(LexicalEvidence lexical) {
        if (lexical == null) {
            return false;
        }
        Set<GateDecision.Route> own = EnumSet.noneOf(GateDecision.Route.class);
        addLexicalRoutes(lexical, own);
        return !own.isEmpty();
    }

    private GateDecision.Reason reasonOf(
            Set<GateDecision.Route> routes,
            LexicalEvidence lexical,
            SemanticEvidence semantic,
            boolean flat) {
        if (!routes.isEmpty()) {
            return GateDecision.Reason.PASSED;
        }
        // A candidate that fails only because the spread is flat shows that reason.
        if (flat && semantic != null && !lexicalHasRoute(lexical)) {
            return GateDecision.Reason.LOW_SEMANTIC_SPREAD;
        }
        if (lexical != null && semantic != null) {
            return GateDecision.Reason.LOW_COMBINED_EVIDENCE;
        }
        if (lexical == null) {
            return GateDecision.Reason.LOW_SEMANTIC_SIMILARITY;
        }
        return lexical.totalUnits() == 0
                ? GateDecision.Reason.NO_MEANINGFUL_UNIT
                : GateDecision.Reason.LOW_LEXICAL_QUALITY;
    }
}
