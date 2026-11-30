package vn.io.ajarline.retrieval.gate;

import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.GateDecision;
import vn.io.ajarline.retrieval.model.LexicalEvidence;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.model.SemanticEvidence;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Decides which candidates have enough evidence to be shown.
 *
 * <p>The routes are {@code STRONG_EXACT}, {@code LEXICAL} and {@code SEMANTIC}. A route
 * is checked only when the candidate has its kind of evidence. Rank, content type and
 * matched field never make a candidate pass.</p>
 */
public final class RelevanceGate {

    private static final Set<ExpressionSourceKind> STRONG_SOURCES = EnumSet.of(
            ExpressionSourceKind.TITLE,
            ExpressionSourceKind.HEADING,
            ExpressionSourceKind.TOPIC,
            ExpressionSourceKind.INLINE_CODE);

    private final double lexicalQualityThreshold;
    private final double semanticSimilarityThreshold;
    private final Set<String> genericTechnicalExpressions;

    public RelevanceGate(RetrievalConfig config) {
        this.lexicalQualityThreshold = config.lexicalQualityThreshold();
        this.semanticSimilarityThreshold = config.semanticSimilarityThreshold();
        this.genericTechnicalExpressions = config.genericTechnicalExpressions();
    }

    /**
     * Returns one decision for each candidate, in the same order.
     */
    public List<GateDecision> evaluate(List<RetrievalCandidate> candidates) {
        return candidates.stream().map(this::decide).toList();
    }

    private GateDecision decide(RetrievalCandidate candidate) {
        Set<GateDecision.Route> routes = EnumSet.noneOf(GateDecision.Route.class);
        LexicalEvidence lexical = candidate.lexical();
        if (lexical != null) {
            addLexicalRoutes(lexical, routes);
        }
        SemanticEvidence semantic = candidate.semantic();
        if (semantic != null && semantic.similarity() >= semanticSimilarityThreshold) {
            routes.add(GateDecision.Route.SEMANTIC);
        }
        return new GateDecision(candidate, routes, reasonOf(routes, lexical));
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

    private static GateDecision.Reason reasonOf(
            Set<GateDecision.Route> routes, LexicalEvidence lexical) {
        if (!routes.isEmpty()) {
            return GateDecision.Reason.PASSED;
        }
        if (lexical == null) {
            return GateDecision.Reason.LOW_SEMANTIC_SIMILARITY;
        }
        return lexical.totalUnits() == 0
                ? GateDecision.Reason.NO_MEANINGFUL_UNIT
                : GateDecision.Reason.LOW_LEXICAL_QUALITY;
    }
}
