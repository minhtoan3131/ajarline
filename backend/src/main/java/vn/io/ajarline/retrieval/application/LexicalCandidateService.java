package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicContentQuery;
import vn.io.ajarline.retrieval.infrastructure.postgres.LexicalSearchStore;
import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.FtsHit;
import vn.io.ajarline.retrieval.query.SearchProbes;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Finds the lexical hits of public content.
 *
 * <p>Only items that are public now and have one of the asked types are searched. So a
 * hidden item never takes the place of a public one when the candidates are cut.</p>
 */
@Service
public class LexicalCandidateService {

    private final PublicContentQuery publicContent;
    private final LexicalSearchStore store;

    public LexicalCandidateService(
            PublicContentQuery publicContent, LexicalSearchStore store) {
        this.publicContent = publicContent;
        this.store = store;
    }

    // One snapshot. The worker cannot change the search data between the two queries.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Hits find(SearchProbes probes, Set<ContentType> types) {
        Set<UUID> publicIds = publicContent.findAllPublicIds(types);
        if (publicIds.isEmpty()) {
            return Hits.NONE;
        }
        return new Hits(
                store.findFtsHits(probes.ftsProbes(), publicIds),
                store.findExactHits(probes.exactLookups(), publicIds));
    }

    /**
     * All matches of one search. One content item can have many hits.
     */
    public record Hits(List<FtsHit> ftsHits, List<ExactHit> exactHits) {

        static final Hits NONE = new Hits(List.of(), List.of());

        public Hits {
            ftsHits = List.copyOf(ftsHits);
            exactHits = List.copyOf(exactHits);
        }
    }
}
