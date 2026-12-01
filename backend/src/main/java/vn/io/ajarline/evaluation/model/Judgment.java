package vn.io.ajarline.evaluation.model;

import java.util.UUID;

public record Judgment(UUID contentId, Relevance relevance) {

    public Judgment {
        if (contentId == null || relevance == null) {
            throw new IllegalArgumentException("contentId and relevance are required.");
        }
    }
}
