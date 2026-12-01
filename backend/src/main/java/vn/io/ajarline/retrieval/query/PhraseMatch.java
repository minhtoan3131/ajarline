package vn.io.ajarline.retrieval.query;

import java.util.List;

/**
 * A run of query words that is a key of a vocabulary.
 *
 * @param phrase the text of those words in the normalized query
 * @param words the words, in query order
 * @param value what the vocabulary holds for this phrase
 */
record PhraseMatch<T>(String phrase, List<QueryWord> words, T value) {

    PhraseMatch {
        words = List.copyOf(words);
    }
}
