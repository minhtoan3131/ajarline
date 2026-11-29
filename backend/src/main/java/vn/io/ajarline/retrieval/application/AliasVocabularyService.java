package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import vn.io.ajarline.retrieval.infrastructure.postgres.AliasVocabularyStore;
import vn.io.ajarline.retrieval.query.AliasVocabulary;

/**
 * Reads the vocabulary for one search, in its own transaction. A failed read then
 * cannot break the transaction of a later search step.
 */
@Service
public class AliasVocabularyService {

    private final AliasVocabularyStore store;

    public AliasVocabularyService(AliasVocabularyStore store) {
        this.store = store;
    }

    // One snapshot, so the version belongs to the expressions that are returned.
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AliasVocabulary read() {
        return new AliasVocabulary(store.readVersion(), store.findActiveConcepts());
    }
}
