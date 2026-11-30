package vn.io.ajarline.retrieval.semantic;

/**
 * The model that made an embedding. Vectors of different revisions must never be
 * compared.
 */
public record EmbeddingModel(String modelId, String revision) {
}
