package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.learning.contract.LearningPosition;
import vn.io.ajarline.learning.contract.LearningPositionReader;
import vn.io.ajarline.retrieval.infrastructure.postgres.RankingFactStore;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/**
 * Reads the facts that the ranking rules need. Each read has its own transaction.
 */
@Service
public class RankingFactService {

    private final LearningPositionReader positionReader;
    private final RankingFactStore store;

    public RankingFactService(
            LearningPositionReader positionReader, RankingFactStore store) {
        this.positionReader = positionReader;
        this.store = store;
    }

    // The hierarchy is read with several queries. One snapshot keeps them consistent.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<UUID, LearningPosition> positionsOf(Collection<UUID> contentIds) {
        return positionReader.publicPositionsOf(contentIds);
    }

    @Transactional(readOnly = true)
    public Map<UUID, Instant> freshnessOf(Collection<UUID> contentIds) {
        return store.findFreshness(contentIds);
    }
}
