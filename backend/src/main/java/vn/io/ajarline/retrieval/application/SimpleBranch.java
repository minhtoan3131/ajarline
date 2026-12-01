package vn.io.ajarline.retrieval.application;

import org.springframework.stereotype.Component;
import vn.io.ajarline.content.contract.PublicContentQuery;
import vn.io.ajarline.retrieval.infrastructure.postgres.SimpleSearchStore;
import vn.io.ajarline.retrieval.model.LexicalEvidence;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.SearchRequest;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Finds the candidates of policy S0: the items whose text holds every word of the query.
 * It has no transaction, so each read runs on its own.
 */
@Component
class SimpleBranch {

    private static final Pattern NOT_A_WORD_CHARACTER = Pattern.compile("[^\\p{L}\\p{M}\\p{N}]+");

    private final PublicContentQuery publicContent;
    private final SimpleSearchStore store;

    SimpleBranch(PublicContentQuery publicContent, SimpleSearchStore store) {
        this.publicContent = publicContent;
        this.store = store;
    }

    List<RetrievalCandidate> run(SearchRequest request) {
        List<String> words = wordsOf(request.query());
        if (words.isEmpty()) {
            return List.of();
        }
        Set<UUID> publicIds = publicContent.findAllPublicIds(request.types());
        return store.findMatches(words, publicIds).stream()
                .map(contentId -> candidateOf(contentId, words.size()))
                .toList();
    }

    private static List<String> wordsOf(String query) {
        String normalized = Normalizer.normalize(query, Normalizer.Form.NFC)
                .toLowerCase(Locale.ROOT);
        return NOT_A_WORD_CHARACTER.splitAsStream(normalized)
                .filter(word -> !word.isEmpty())
                .distinct()
                .toList();
    }

    // The search needs evidence for every candidate. Every word matched, and this
    // policy has no other evidence.
    private static RetrievalCandidate candidateOf(UUID contentId, int wordCount) {
        Set<Integer> units = IntStream.range(0, wordCount)
                .boxed()
                .collect(Collectors.toUnmodifiableSet());
        return RetrievalCandidate.lexical(contentId,
                new LexicalEvidence(units, units, wordCount, List.of(), false, null, 0));
    }
}
