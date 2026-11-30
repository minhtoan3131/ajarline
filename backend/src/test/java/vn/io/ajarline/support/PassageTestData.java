package vn.io.ajarline.support;

import vn.io.ajarline.retrieval.projection.Passage;
import vn.io.ajarline.retrieval.semantic.Embedding;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;

import java.util.List;

/**
 * Passages and vectors for tests that save semantic data without a real model.
 */
public final class PassageTestData {

    public static final EmbeddingModel MODEL =
            new EmbeddingModel("test-model", "test-revision");

    private PassageTestData() {
    }

    public static Passage passage(int ordinal, String text) {
        return new Passage(ordinal, List.of(), text, 3);
    }

    /**
     * Returns a vector with 1 at the given position and 0 everywhere else.
     */
    public static Embedding unitEmbedding(int position) {
        float[] values = new float[Embedding.DIMENSION];
        values[position] = 1;
        return new Embedding(values);
    }
}
