package vn.io.ajarline.retrieval.fusion;

import vn.io.ajarline.retrieval.model.FusionRank;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Merges the lexical list and the semantic list by reciprocal rank fusion.
 *
 * <p>Only the position in each list counts. The scores of the two branches have
 * different scales, so they are never added. An item in both lists gets the sum of
 * its two rank scores, with no bonus.</p>
 */
public final class ReciprocalRankFusion {

    // The content id makes the order the same for the same data.
    private static final Comparator<RetrievalCandidate> ORDER = Comparator
            .comparingDouble((RetrievalCandidate candidate) -> candidate.fusion().score())
            .reversed()
            .thenComparing(RetrievalCandidate::contentId);

    private final int k;
    private final double lexicalWeight;
    private final double semanticWeight;

    public ReciprocalRankFusion(RetrievalConfig config) {
        this.k = config.rrfK();
        this.lexicalWeight = config.lexicalRrfWeight();
        this.semanticWeight = config.semanticRrfWeight();
    }

    /**
     * Returns one candidate for each content item of both lists, the highest score
     * first. Each candidate keeps all evidence of the lists that found it.
     *
     * @param lexical candidates with lexical evidence only, in rank order
     * @param semantic candidates with semantic evidence only, in rank order
     * @throws IllegalArgumentException when a list repeats an item, or a candidate does
     *         not belong to its list
     */
    public List<RetrievalCandidate> fuse(
            List<RetrievalCandidate> lexical, List<RetrievalCandidate> semantic) {
        Map<UUID, Ranked> byWords =
                rank(lexical, candidate -> candidate.semantic() == null);
        Map<UUID, Ranked> byMeaning =
                rank(semantic, candidate -> candidate.lexical() == null);
        Set<UUID> contentIds = new LinkedHashSet<>(byWords.keySet());
        contentIds.addAll(byMeaning.keySet());
        return contentIds.stream()
                .map(id -> merge(id, byWords.get(id), byMeaning.get(id)))
                .sorted(ORDER)
                .toList();
    }

    // A wrong input is a bug in a branch. Skipping it would hide the bug.
    private static Map<UUID, Ranked> rank(
            List<RetrievalCandidate> list, Predicate<RetrievalCandidate> belongs) {
        Map<UUID, Ranked> ranked = new LinkedHashMap<>();
        for (RetrievalCandidate candidate : list) {
            if (candidate.fusion() != null || !belongs.test(candidate)) {
                throw new IllegalArgumentException(
                        "The candidate does not belong to this list: "
                                + candidate.contentId());
            }
            Ranked previous = ranked.put(
                    candidate.contentId(), new Ranked(ranked.size() + 1, candidate));
            if (previous != null) {
                throw new IllegalArgumentException(
                        "A list has the same item twice: " + candidate.contentId());
            }
        }
        return ranked;
    }

    private RetrievalCandidate merge(UUID contentId, Ranked words, Ranked meaning) {
        double score = 0;
        if (words != null) {
            score += lexicalWeight / (k + words.rank());
        }
        if (meaning != null) {
            score += semanticWeight / (k + meaning.rank());
        }
        FusionRank fusion = new FusionRank(
                words == null ? null : words.rank(),
                meaning == null ? null : meaning.rank(),
                score);
        return new RetrievalCandidate(
                contentId,
                words == null ? null : words.candidate().lexical(),
                meaning == null ? null : meaning.candidate().semantic(),
                fusion);
    }

    private record Ranked(int rank, RetrievalCandidate candidate) {
    }
}
