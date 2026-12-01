package vn.io.ajarline.retrieval.query;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import vn.io.ajarline.support.QueryAnalyzerFixture;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static vn.io.ajarline.retrieval.query.QuerySignal.Type.EXACT_LOOKUP;
import static vn.io.ajarline.retrieval.query.QuerySignal.Type.LEARNING;
import static vn.io.ajarline.retrieval.query.QuerySignal.Type.TIME;

class QuerySignalDetectorTest {

    private final QueryAnalyzer analyzer = QueryAnalyzerFixture.current();

    @Test
    void detect_ShouldKeepEveryPhrase_WhenQueryAsksToLearnTwoWays() {
        assertThat(signalsOf("học Java từ đầu"))
                .containsExactly(
                        new QuerySignal(LEARNING, "từ đầu"),
                        new QuerySignal(LEARNING, "học"));
    }

    @Test
    void detect_ShouldTakeTheLongestPhrase_WhenNewMeansABeginner() {
        assertThat(signalsOf("người mới bắt đầu"))
                .containsExactly(new QuerySignal(LEARNING, "mới bắt đầu"));
    }

    @Test
    void detect_ShouldKeepBothKinds_WhenQueryAsksToLearnAndForNews() {
        assertThat(signalsOf("Kafka release mới cho người mới"))
                .extracting(QuerySignal::type, QuerySignal::phrase)
                .containsExactlyInAnyOrder(
                        tuple(LEARNING, "người mới"),
                        tuple(TIME, "release"),
                        tuple(TIME, "mới"));
    }

    @ParameterizedTest
    @CsvSource({
            "Kafka mới nhất,        TIME,     mới nhất",
            "Getting Started Kafka, LEARNING, Getting Started"
    })
    void detect_ShouldKeepTheTypedPhrase_WhenOnePhraseMatches(
            String query, QuerySignal.Type type, String phrase) {
        assertThat(signalsOf(query)).containsExactly(new QuerySignal(type, phrase));
    }

    @Test
    void detect_ShouldFindNothing_WhenAccentsAreMissing() {
        assertThat(signalsOf("hoc tu dau")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "tryLock(),           tryLock()",
            "cách dùng tryLock(), tryLock()",
            "JVM là gì,           JVM",
            "HTTP @Async,         @Async"
    })
    void detect_ShouldMarkAnExactLookup_WhenAShortQueryNamesAnExpression(
            String query, String expression) {
        assertThat(signalsOf(query))
                .containsExactly(new QuerySignal(EXACT_LOOKUP, expression));
    }

    @ParameterizedTest
    @ValueSource(strings = {"HTTP 409", "Java", "cách dùng tryLock() trong java"})
    void detect_ShouldNotMarkAnExactLookup_WhenTheQueryIsLongOrGeneric(String query) {
        assertThat(signalsOf(query)).isEmpty();
    }

    private List<QuerySignal> signalsOf(String query) {
        return analyzer.analyze(query).signals();
    }
}
