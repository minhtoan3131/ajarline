package vn.io.ajarline.retrieval.projection;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.ProjectionSource;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class LexicalDocumentBuilderTest {

    private static final Instant SOURCE_TIME = Instant.parse("2026-11-01T08:00:00Z");
    private static final Instant PUBLISH_TIME = Instant.parse("2026-11-02T08:00:00Z");

    private final MarkdownStructureParser parser = new MarkdownStructureParser();
    private final LexicalDocumentBuilder builder =
            new LexicalDocumentBuilder(new TechnicalExpressionExtractor());

    @Test
    void build_ShouldPutEachPartInItsField_WhenArticleIsComplete() {
        String body = """
                ## Giới thiệu

                Gọi `save()` trong service.

                ```java
                // HiddenComment
                OrderRepository repository = null; String name = "HiddenText";
                ```
                """;
        ProjectionSource source = article(
                "Dùng @Transactional đúng cách",
                "Tóm tắt về CompletableFuture",
                List.of("Spring Boot"),
                body);

        LexicalDocument document = build(source);

        assertThat(document.textA()).isEqualTo("Dùng @Transactional đúng cách");
        assertThat(document.textB()).isEqualTo("Giới thiệu\nSpring Boot\nsave()");
        assertThat(document.textC()).isEqualTo("Tóm tắt về CompletableFuture");
        assertThat(document.textD()).isEqualTo("Gọi save() trong service.");
        assertThat(document.textCode()).isEqualTo("OrderRepository\nString");
        assertThat(document.expressions())
                .extracting(entry -> entry.expression().surface(), EntityExpression::sourceKind)
                .containsExactly(
                        tuple("@Transactional", ExpressionSourceKind.TITLE),
                        tuple("save()", ExpressionSourceKind.INLINE_CODE),
                        tuple("CompletableFuture", ExpressionSourceKind.BODY),
                        tuple("save()", ExpressionSourceKind.BODY),
                        tuple("OrderRepository", ExpressionSourceKind.CODE_BLOCK),
                        tuple("String", ExpressionSourceKind.CODE_BLOCK));
        assertThat(document.expressions())
                .extracting(EntityExpression::ordinal)
                .containsExactly(0, 1, 2, 3, 4, 5);
    }

    @Test
    void build_ShouldUseEmptyTexts_WhenDraftHasOnlyTitle() {
        ProjectionSource source = article("Bản nháp", null, List.of(), null);

        LexicalDocument document = build(source);

        assertThat(document.summarySnapshot()).isEmpty();
        assertThat(document.textB()).isEmpty();
        assertThat(document.textC()).isEmpty();
        assertThat(document.textD()).isEmpty();
        assertThat(document.textCode()).isEmpty();
        assertThat(document.freshnessAt()).isNull();
        assertThat(document.expressions()).isEmpty();
    }

    @Test
    void build_ShouldAddSourceNameWithoutExpression_WhenTypeIsNews() {
        ProjectionSource source = news(SOURCE_TIME, PUBLISH_TIME);

        LexicalDocument document = build(source);

        assertThat(document.textC()).isEqualTo("Tóm tắt\nInfoQ");
        assertThat(document.expressions()).isEmpty();
    }

    @Test
    void build_ShouldUseSourceTime_WhenNewsHasBothTimes() {
        LexicalDocument document = build(news(SOURCE_TIME, PUBLISH_TIME));

        assertThat(document.freshnessAt()).isEqualTo(SOURCE_TIME);
    }

    @Test
    void build_ShouldUsePublishTime_WhenNewsHasNoSourceTime() {
        LexicalDocument document = build(news(null, PUBLISH_TIME));

        assertThat(document.freshnessAt()).isEqualTo(PUBLISH_TIME);
    }

    @ParameterizedTest(name = "[{index}] no freshness for {0}")
    @EnumSource(value = ContentType.class, names = {"ARTICLE", "SERIES", "MODULE"})
    void build_ShouldHaveNoFreshness_WhenTypeIsNotNews(ContentType type) {
        ProjectionSource source = new ProjectionSource(
                UUID.randomUUID(), type, "Tiêu đề", null, List.of(), null, null, null,
                PUBLISH_TIME);

        assertThat(build(source).freshnessAt()).isNull();
    }

    @Test
    void build_ShouldKeepOneEntryForEachKind_WhenExpressionRepeats() {
        ProjectionSource source = article(
                "Dùng foo_bar", null, List.of(), "foo_bar và foo_bar");

        LexicalDocument document = build(source);

        assertThat(document.expressions())
                .extracting(EntityExpression::sourceKind)
                .containsExactly(ExpressionSourceKind.TITLE, ExpressionSourceKind.BODY);
    }

    @Test
    void build_ShouldDropLeastImportantExpressions_WhenThereAreTooMany() {
        String body = IntStream.range(0, 250)
                .mapToObj(number -> "value_" + number)
                .collect(Collectors.joining(" "));
        ProjectionSource source = article("Dùng title_word", null, List.of(), body);

        LexicalDocument document = build(source);

        assertThat(document.expressions())
                .extracting(entry -> entry.expression().surface())
                .hasSize(200)
                .startsWith("title_word", "value_0")
                .endsWith("value_198");
    }

    @Test
    void build_ShouldAddNamePartsToSameField_WhenNameIsCompound() {
        String body = """
                Gói java.util.concurrent và java.util.

                ```java
                repository.save(order);
                ```
                """;
        ProjectionSource source = article(
                "Dùng Thread.sleep()", "Về HTTP/2", List.of(), body);

        LexicalDocument document = build(source);

        assertThat(document.textA()).isEqualTo("Dùng Thread.sleep()\nThread\nsleep");
        assertThat(document.textB()).isEmpty();
        assertThat(document.textC()).isEqualTo("Về HTTP/2\nHTTP\n2");
        assertThat(document.textD()).isEqualTo(
                "Gói java.util.concurrent và java.util.\njava\nutil\nconcurrent");
        assertThat(document.textCode()).isEqualTo("repository.save\nrepository\nsave");
    }

    @Test
    void build_ShouldNotSplitValue_WhenItHasNoLetter() {
        ProjectionSource source = article(
                "PostgreSQL 18.6", null, List.of(), "Ngày 29/11");

        LexicalDocument document = build(source);

        assertThat(document.textA()).isEqualTo("PostgreSQL 18.6");
        assertThat(document.textD()).isEqualTo("Ngày 29/11");
    }

    @Test
    void build_ShouldGiveSameDocument_WhenInputIsTheSame() {
        ProjectionSource source = article(
                "Dùng foo_bar", "Về HTTP/2", List.of("Java"), "`save()` và OrderService");

        assertThat(build(source)).isEqualTo(build(source));
    }

    private LexicalDocument build(ProjectionSource source) {
        return builder.build(source, parser.parse(source.bodyMarkdown()));
    }

    private static ProjectionSource article(
            String title, String summary, List<String> topicNames, String body) {
        return new ProjectionSource(
                UUID.randomUUID(), ContentType.ARTICLE, title, summary, topicNames, body,
                null, null, null);
    }

    private static ProjectionSource news(Instant sourcePublishedAt, Instant publishedAt) {
        return new ProjectionSource(
                UUID.randomUUID(), ContentType.NEWS, "Tin mới", "Tóm tắt", List.of(), null,
                "InfoQ", sourcePublishedAt, publishedAt);
    }
}
