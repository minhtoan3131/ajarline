package vn.io.ajarline.retrieval.lexical;

import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.FtsHit;
import vn.io.ajarline.retrieval.model.LexicalEvidence;
import vn.io.ajarline.retrieval.model.LexicalField;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;
import vn.io.ajarline.retrieval.query.SearchProbes;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Joins all hits of one content item into one candidate.
 *
 * <p>A query unit counts only when it matches outside code blocks. The result does not
 * depend on the order of the hits.</p>
 */
public final class LexicalEvidenceAggregator {

    private static final Comparator<ExactHit> STABLE_ORDER = Comparator
            .comparing((ExactHit hit) -> hit.lookup().expression().normalized())
            .thenComparing(ExactHit::normalized)
            .thenComparing(ExactHit::sourceKind)
            .thenComparing(hit -> hit.lookup().fromAlias());

    public List<RetrievalCandidate> aggregate(
            int totalUnits, List<FtsHit> ftsHits, List<ExactHit> exactHits) {
        Map<UUID, List<FtsHit>> ftsByContent = ftsHits.stream()
                .collect(Collectors.groupingBy(FtsHit::contentId));
        Map<UUID, List<ExactHit>> exactByContent = exactHits.stream()
                .collect(Collectors.groupingBy(ExactHit::contentId));
        return Stream.concat(
                        ftsByContent.keySet().stream(), exactByContent.keySet().stream())
                .distinct()
                .sorted()
                .map(contentId -> RetrievalCandidate.lexical(contentId, evidenceOf(
                        totalUnits,
                        ftsByContent.getOrDefault(contentId, List.of()),
                        exactByContent.getOrDefault(contentId, List.of()))))
                .toList();
    }

    private static LexicalEvidence evidenceOf(
            int totalUnits, List<FtsHit> ftsHits, List<ExactHit> exactHits) {
        Set<Integer> matched = new HashSet<>();
        Set<Integer> original = new HashSet<>();
        for (FtsHit hit : ftsHits) {
            if (hit.matchesOutsideCode()) {
                matched.addAll(hit.probe().coveredUnits());
                if (hit.probe().isTyped()) {
                    original.addAll(hit.probe().coveredUnits());
                }
            }
        }
        for (ExactHit hit : exactHits) {
            if (hit.sourceKind() != ExpressionSourceKind.CODE_BLOCK) {
                matched.addAll(hit.lookup().coveredUnits());
                if (!hit.lookup().fromAlias()) {
                    original.addAll(hit.lookup().coveredUnits());
                }
            }
        }
        boolean phraseMatched = ftsHits.stream().anyMatch(hit ->
                hit.probe().type() == SearchProbes.FtsProbe.Type.QUOTED_PHRASE
                        && hit.matchesOutsideCode());
        LexicalField bestField = ftsHits.stream()
                .flatMap(hit -> hit.fields().stream())
                .min(Comparator.naturalOrder())
                .orElse(null);
        // Sorted first, because the order of a sum can change its last digits.
        double ftsRank = ftsHits.stream().mapToDouble(FtsHit::rank).sorted().sum();
        return new LexicalEvidence(
                matched,
                original,
                totalUnits,
                exactHits.stream().sorted(STABLE_ORDER).toList(),
                phraseMatched,
                bestField,
                ftsRank);
    }
}
