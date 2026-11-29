package vn.io.ajarline.retrieval.query;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TechnicalExpressionExtractorTest {

    private final TechnicalExpressionExtractor extractor = new TechnicalExpressionExtractor();

    @ParameterizedTest(name = "[{index}] keeps {0}")
    @ValueSource(strings = {
            "C++", "C#", ".NET", "@Transactional", "HTTP/2", "foo_bar", "Thread.sleep()",
            "java.util.concurrent", "CompletableFuture<T>", "foo-bar"
    })
    void fromText_ShouldKeepExpression_WhenItHasTechnicalShape(String expression) {
        List<TechnicalExpression> found = extractor.fromText("Dùng " + expression + " ở đây.");

        assertThat(surfaces(found)).containsExactly(expression);
    }

    @Test
    void fromText_ShouldRemoveSentencePunctuation_WhenExpressionIsInBrackets() {
        List<TechnicalExpression> found = extractor.fromText("(xem Thread.sleep()).");

        assertThat(surfaces(found)).containsExactly("Thread.sleep()");
    }

    @Test
    void fromText_ShouldFindNothing_WhenTextHasOnlyNormalWords() {
        String text = "Đây là bài viết về Java, v.v. and e.g. 3.14";

        assertThat(extractor.fromText(text)).isEmpty();
    }

    @Test
    void fromText_ShouldDropExpression_WhenItIsLongerThanTheLimit() {
        String longest = "a_" + "b".repeat(198);
        String tooLong = "a_" + "b".repeat(199);

        List<TechnicalExpression> found = extractor.fromText(longest + " " + tooLong);

        assertThat(surfaces(found)).containsExactly(longest);
    }

    @Test
    void fromText_ShouldGiveThreeForms_WhenExpressionIsFound() {
        List<TechnicalExpression> found = extractor.fromText("Thread.Sleep()");

        assertThat(found).containsExactly(new TechnicalExpression(
                "Thread.Sleep()", "Thread.Sleep()", "thread.sleep()"));
    }

    @Test
    void fromCodeBlock_ShouldIgnoreCommentsAndStrings_WhenCodeIsJava() {
        String code = """
                // OldService is gone
                /* LegacyRepository */
                String url = "http://ShopApi";
                Thread.currentThread().interrupt();
                int mask = 0x1F;
                """;

        List<TechnicalExpression> found = extractor.fromCodeBlock("java", code);

        assertThat(surfaces(found))
                .containsExactly("String", "Thread.currentThread().interrupt()");
    }

    @Test
    void fromCodeBlock_ShouldIgnoreHashComments_WhenCodeIsPython() {
        String code = """
                # OldService
                import os_path  # LegacyRepository
                text = 'HiddenValue'
                """;

        List<TechnicalExpression> found = extractor.fromCodeBlock("python", code);

        assertThat(surfaces(found)).containsExactly("os_path");
    }

    @Test
    void fromCodeBlock_ShouldIgnoreDashComments_WhenCodeIsSql() {
        String code = "SELECT order_id FROM orders -- hidden_note";

        List<TechnicalExpression> found = extractor.fromCodeBlock("sql", code);

        assertThat(surfaces(found)).containsExactly("order_id");
    }

    @Test
    void fromCodeBlock_ShouldKeepLaterCode_WhenStringHasCommentMark() {
        String code = "String mark = \"/*\"; OrderService service;";

        List<TechnicalExpression> found = extractor.fromCodeBlock("java", code);

        assertThat(surfaces(found)).containsExactly("String", "OrderService");
    }

    @Test
    void fromCodeBlock_ShouldIgnoreRestOfBlock_WhenBlockCommentIsNotClosed() {
        String code = "OrderService service; /* HiddenService";

        List<TechnicalExpression> found = extractor.fromCodeBlock(null, code);

        assertThat(surfaces(found)).containsExactly("OrderService");
    }

    @ParameterizedTest(name = "[{index}] keeps the whole span {0}")
    @ValueSource(strings = {"Map<String, Integer>", "docker compose up", "/api/**", "map"})
    void fromInlineCode_ShouldKeepWholeSpan_WhenSpanHasNoStringLiteral(String span) {
        List<TechnicalExpression> found = extractor.fromInlineCode(span);

        assertThat(surfaces(found)).containsExactly(span);
    }

    @ParameterizedTest(name = "[{index}] drops {0}")
    @ValueSource(strings = {"volatile", "\"HTTP 409\"", "42", "x"})
    void fromInlineCode_ShouldFindNothing_WhenSpanIsNoise(String span) {
        assertThat(extractor.fromInlineCode(span)).isEmpty();
    }

    private static List<String> surfaces(List<TechnicalExpression> expressions) {
        return expressions.stream().map(TechnicalExpression::surface).toList();
    }
}
