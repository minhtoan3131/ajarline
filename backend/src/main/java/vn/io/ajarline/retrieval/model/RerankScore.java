package vn.io.ajarline.retrieval.model;

import java.util.List;

/**
 * How one candidate got its place after the merged list was ranked again. It orders
 * the results. It is not evidence, so the Gate does not read it.
 *
 * @param base the fusion score divided by the highest fusion score of the same list;
 *        it compares candidates of one search only
 * @param adjustments every adjustment, also when the factor hit a limit
 * @param factor one plus the sum of the adjustments, kept between the two limits
 * @param finalScore the base times the factor
 */
public record RerankScore(
        double base,
        List<Adjustment> adjustments,
        double factor,
        double finalScore
) {

    public RerankScore {
        // A NaN value fails the comparisons.
        if (!(base > 0 && base <= 1)) {
            throw new IllegalArgumentException("The base must be more than 0 and at most 1.");
        }
        if (!(factor > 0) || !Double.isFinite(factor)) {
            throw new IllegalArgumentException("The factor must be more than zero.");
        }
        if (Double.compare(finalScore, base * factor) != 0) {
            throw new IllegalArgumentException(
                    "The final score must be the base times the factor.");
        }
        adjustments = List.copyOf(adjustments);
    }
}
