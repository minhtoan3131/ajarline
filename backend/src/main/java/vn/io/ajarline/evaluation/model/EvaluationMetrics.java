package vn.io.ajarline.evaluation.model;

import vn.io.ajarline.retrieval.contract.EvaluationResult;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Computes the scores of case runs. It reads the first 10 results only.
 */
public final class EvaluationMetrics {

    public static final int CUTOFF = 10;
    private static final double LOG_2 = Math.log(2);

    private EvaluationMetrics() {
    }

    /**
     * Scores one run. A degraded search is excluded because it did not run the requested
     * policy.
     */
    public static CaseScore score(CaseRun run) {
        EvaluationCase evaluationCase = run.evaluationCase();
        EvaluationResult result = run.result();
        if (result.degraded() || result.policyRan() != run.policy()) {
            return new CaseScore.Excluded(
                    evaluationCase.id(),
                    evaluationCase.family(),
                    run.policy(),
                    "Degraded search. Requested " + run.policy()
                            + ", ran " + result.policyRan() + ".");
        }

        List<UUID> top = result.ids().stream().limit(CUTOFF).toList();
        Map<UUID, Relevance> judged = evaluationCase.relevanceById();
        boolean hasPositive = judged.values().stream().anyMatch(Relevance::isPositive);
        long highlyTotal = judged.values().stream()
                .filter(relevance -> relevance == Relevance.HIGHLY_RELEVANT)
                .count();
        long highlyFound = top.stream()
                .filter(id -> judged.get(id) == Relevance.HIGHLY_RELEVANT)
                .count();

        return new CaseScore.Scored(
                evaluationCase.id(),
                evaluationCase.family(),
                run.policy(),
                hasPositive ? ndcg(top, judged) : null,
                highlyTotal == 0 ? null : (double) highlyFound / highlyTotal,
                hasPositive ? reciprocalRank(top, judged) : null,
                orderingViolations(result.ids(), evaluationCase.ordering()),
                (int) top.stream().filter(id -> !judged.containsKey(id)).count(),
                evaluationCase.expectNoResult() ? !result.ids().isEmpty() : null);
    }

    /**
     * Averages the scored runs. A mean uses only the runs where the number applies.
     */
    public static ScoreSummary summarize(List<CaseScore> scores) {
        List<CaseScore.Scored> scored = scores.stream()
                .filter(CaseScore.Scored.class::isInstance)
                .map(CaseScore.Scored.class::cast)
                .toList();
        return new ScoreSummary(
                scores.size(),
                scores.size() - scored.size(),
                mean(scored.stream().map(CaseScore.Scored::ndcg)),
                mean(scored.stream().map(CaseScore.Scored::recall)),
                mean(scored.stream().map(CaseScore.Scored::reciprocalRank)),
                scored.stream().mapToInt(CaseScore.Scored::unjudged).sum(),
                scored.stream().mapToInt(item -> item.orderingViolations().size()).sum(),
                nonEmptyRate(scored));
    }

    /** Rounds to 4 digits, so two runs of the same input give the same text. */
    public static double round(double value) {
        return Math.round(value * 10_000d) / 10_000d;
    }

    private static double ndcg(List<UUID> top, Map<UUID, Relevance> judged) {
        double dcg = 0;
        for (int index = 0; index < top.size(); index++) {
            Relevance relevance = judged.get(top.get(index));
            if (relevance != null) {
                dcg += relevance.gain() / log2(index + 2);
            }
        }
        List<Integer> ideal = judged.values().stream()
                .map(Relevance::gain)
                .sorted(Comparator.reverseOrder())
                .limit(CUTOFF)
                .toList();
        double idealDcg = 0;
        for (int index = 0; index < ideal.size(); index++) {
            idealDcg += ideal.get(index) / log2(index + 2);
        }
        return dcg / idealDcg;
    }

    private static double reciprocalRank(List<UUID> top, Map<UUID, Relevance> judged) {
        for (int index = 0; index < top.size(); index++) {
            Relevance relevance = judged.get(top.get(index));
            if (relevance != null && relevance.isPositive()) {
                return 1.0 / (index + 1);
            }
        }
        return 0.0;
    }

    private static List<OrderingConstraint> orderingViolations(
            List<UUID> ids, List<OrderingConstraint> constraints) {
        List<OrderingConstraint> violations = new ArrayList<>();
        for (OrderingConstraint constraint : constraints) {
            int before = ids.indexOf(constraint.before());
            int after = ids.indexOf(constraint.after());
            // "after" may be missing. "before" must then not matter.
            boolean keptOrder = after < 0 || (before >= 0 && before < after);
            if (!keptOrder) {
                violations.add(constraint);
            }
        }
        return violations;
    }

    private static Double mean(Stream<Double> values) {
        DoubleSummaryStatistics statistics = values
                .filter(Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .summaryStatistics();
        return statistics.getCount() == 0 ? null : round(statistics.getAverage());
    }

    private static Double nonEmptyRate(List<CaseScore.Scored> scored) {
        List<Boolean> flags = scored.stream()
                .map(CaseScore.Scored::nonEmptyOnNoResult)
                .filter(Objects::nonNull)
                .toList();
        if (flags.isEmpty()) {
            return null;
        }
        return round((double) flags.stream().filter(Boolean::booleanValue).count() / flags.size());
    }

    // Position p (1-based) has the discount 1 / log2(p + 1). The loop index starts at 0.
    private static double log2(int value) {
        return Math.log(value) / LOG_2;
    }
}
