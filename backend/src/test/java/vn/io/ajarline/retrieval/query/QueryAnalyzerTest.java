package vn.io.ajarline.retrieval.query;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import vn.io.ajarline.support.QueryAnalyzerFixture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class QueryAnalyzerTest {

    private final QueryAnalyzer analyzer = QueryAnalyzerFixture.current();

    @ParameterizedTest
    @ValueSource(strings = {
            "C++", "C#", ".NET", "@Transactional", "HTTP/2", "foo_bar", "Thread.sleep()",
            "java.util.concurrent", "CompletableFuture<T>", "foo-bar"
    })
    void analyze_ShouldKeepWholeExpression_WhenQueryIsTechnical(String query) {
        QueryAnalysis analysis = analyzer.analyze(query);

        assertThat(analysis.units())
                .extracting(QueryUnit::text, QueryUnit::kind)
                .containsExactly(tuple(query, QueryUnit.Kind.TECHNICAL));
    }

    @Test
    void analyze_ShouldComposeTextAndJoinSpaces_WhenInputIsDecomposed() {
        String query = "  lỗi    khóa ";

        QueryAnalysis analysis = analyzer.analyze(query);

        assertThat(analysis.normalized()).isEqualTo("lỗi khóa");
        assertThat(analysis.raw()).isEqualTo(query);
    }

    @Test
    void analyze_ShouldSkipUnit_WhenWordHasLittleInformation() {
        QueryAnalysis analysis = analyzer.analyze("Transaction là gì?");

        assertThat(analysis.units()).extracting(QueryUnit::text)
                .containsExactly("Transaction");
        assertThat(analysis.words()).extracting(QueryWord::text)
                .containsExactly("Transaction", "là", "gì");
    }

    @Test
    void analyze_ShouldHaveWordsButNoUnit_WhenEveryWordHasLittleInformation() {
        QueryAnalysis analysis = analyzer.analyze("là gì");

        assertThat(analysis.hasWords()).isTrue();
        assertThat(analysis.units()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"?!", "...", "\"\"", "++"})
    void analyze_ShouldHaveNoWord_WhenQueryIsPunctuationOnly(String query) {
        QueryAnalysis analysis = analyzer.analyze(query);

        assertThat(analysis.hasWords()).isFalse();
        assertThat(analysis.units()).isEmpty();
        assertThat(analysis.quotedPhrases()).isEmpty();
    }

    @Test
    void analyze_ShouldKeepOneUnit_WhenWordRepeats() {
        QueryAnalysis analysis = analyzer.analyze("HTTP http HTTP");

        assertThat(analysis.units()).extracting(QueryUnit::text).containsExactly("HTTP");
        assertThat(analysis.words()).hasSize(3);
        assertThat(analysis.technicalExpressions())
                .extracting(TechnicalExpression::surface)
                .containsExactly("HTTP");
    }

    @Test
    void analyze_ShouldReturnPhrasesWithTheirUnits_WhenQuotesArePaired() {
        QueryAnalysis analysis =
                analyzer.analyze("cách dùng \"Spring Boot 4\" và “HTTP 409”");

        assertThat(analysis.quotedPhrases())
                .containsExactly(
                        new QuotedPhrase("Spring Boot 4", Set.of(2, 3, 4)),
                        new QuotedPhrase("HTTP 409", Set.of(5, 6)));
    }

    @Test
    void analyze_ShouldTreatQuoteAsPunctuation_WhenQuoteHasNoPair() {
        QueryAnalysis analysis = analyzer.analyze("\"Spring Boot");

        assertThat(analysis.quotedPhrases()).isEmpty();
        assertThat(analysis.units()).extracting(QueryUnit::text)
                .containsExactly("Spring", "Boot");
    }

    @Test
    void analyze_ShouldKeepMeaningfulMarks_WhenWordIsNotTechnical() {
        QueryAnalysis analysis = analyzer.analyze(".net client/server 18.6 Java,C++");

        assertThat(analysis.units()).extracting(QueryUnit::text)
                .containsExactly(".net", "client", "server", "18.6", "Java", "C++");
    }

    @Test
    void analyze_ShouldKeepEveryUnit_WhenQueryHasSignals() {
        QueryAnalysis analysis = analyzer.analyze("học Java từ đầu");

        assertThat(analysis.units()).extracting(QueryUnit::text)
                .containsExactly("học", "Java", "từ", "đầu");
        assertThat(analysis.signals()).hasSize(2);
        assertThat(analysis.hasSignal(QuerySignal.Type.LEARNING)).isTrue();
        assertThat(analysis.hasSignal(QuerySignal.Type.TIME)).isFalse();
    }
}
