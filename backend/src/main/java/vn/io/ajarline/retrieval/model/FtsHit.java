package vn.io.ajarline.retrieval.model;

import vn.io.ajarline.retrieval.query.SearchProbes;

import java.util.Set;
import java.util.UUID;

/**
 * One content item that one full text probe matched.
 *
 * @param fields the parts that the probe matched
 * @param rank the {@code ts_rank_cd} value outside code; 0 for a match in code only
 */
public record FtsHit(
        UUID contentId,
        SearchProbes.FtsProbe probe,
        Set<LexicalField> fields,
        double rank
) {

    public FtsHit {
        fields = Set.copyOf(fields);
    }

    public boolean matchesOutsideCode() {
        return fields.stream().anyMatch(field -> field != LexicalField.CODE);
    }
}
