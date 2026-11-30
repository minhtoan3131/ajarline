package vn.io.ajarline.retrieval.infrastructure.postgres;

import vn.io.ajarline.retrieval.semantic.Embedding;

import java.util.StringJoiner;

final class PgVector {

    private PgVector() {
    }

    // pgvector reads a vector from text such as [0.1,0.2].
    static String literalOf(Embedding embedding) {
        StringJoiner numbers = new StringJoiner(",", "[", "]");
        for (float value : embedding.values()) {
            numbers.add(Float.toString(value));
        }
        return numbers.toString();
    }
}
