package vn.io.ajarline.retrieval.semantic;

/**
 * Turns text into vectors with the local model.
 *
 * <p>The state is decided once at startup and never changes while the app runs.</p>
 */
public interface EmbeddingService {

    boolean isAvailable();

    /**
     * @throws IllegalStateException when the model is not available
     */
    EmbeddingModel model();

    /**
     * Embeds the text of one passage. The text must not have a model prefix.
     *
     * @throws IllegalStateException when the model is not available, when the input is
     *         over the token limit of the model, or when the model fails to run
     * @throws IllegalArgumentException when the model returns an invalid vector
     */
    Embedding embedDocument(String text);

    /**
     * Embeds the text of one search query. The text must not have a model prefix.
     *
     * @throws IllegalStateException when the model is not available, when the input is
     *         over the token limit of the model, or when the model fails to run
     * @throws IllegalArgumentException when the model returns an invalid vector
     */
    Embedding embedQuery(String text);
}
