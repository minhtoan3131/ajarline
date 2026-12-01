package vn.io.ajarline.retrieval.query;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class PhraseMatcherTest {

    private static final String QUERY = "Spring Boot starter";
    private static final List<QueryWord> WORDS = List.of(
            new QueryWord("Spring", 0, 6, Set.of()),
            new QueryWord("Boot", 7, 11, Set.of()),
            new QueryWord("starter", 12, 19, Set.of()));

    @Test
    void longestMatches_ShouldNotShareAWord_WhenPhrasesOverlap() {
        List<PhraseMatch<Integer>> matches = PhraseMatcher.longestMatches(
                QUERY, WORDS,
                Map.of("spring boot", 1, "boot starter", 2, "boot", 3, "starter", 4));

        assertThat(matches)
                .extracting(PhraseMatch::phrase, PhraseMatch::value)
                .containsExactly(tuple("Spring Boot", 1), tuple("starter", 4));
    }

    @Test
    void longestMatches_ShouldPreferTheLongerPhrase_WhenAShortOneComesFirst() {
        List<PhraseMatch<Integer>> matches = PhraseMatcher.longestMatches(
                QUERY, WORDS, Map.of("spring", 1, "spring boot starter", 2));

        assertThat(matches)
                .extracting(PhraseMatch::value)
                .containsExactly(2);
    }

    @Test
    void longestMatches_ShouldReturnNothing_WhenNoPhraseIsAKey() {
        assertThat(PhraseMatcher.longestMatches(QUERY, WORDS, Map.of("kafka", 1)))
                .isEmpty();
    }
}
