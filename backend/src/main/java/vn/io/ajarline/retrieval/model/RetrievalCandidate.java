package vn.io.ajarline.retrieval.model;

import java.util.UUID;

/**
 * One content item that the search found, before the Gate decides.
 */
public record RetrievalCandidate(UUID contentId, LexicalEvidence evidence) {
}
