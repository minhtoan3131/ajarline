package vn.io.ajarline.retrieval.projection;

/**
 * Counts tokens with the tokenizer of the embedding model.
 */
public interface TokenCounter {

    /**
     * Returns the number of tokens of the text itself. The model prefix and the special
     * tokens are not counted.
     */
    int count(String text);
}
