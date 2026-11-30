package vn.io.ajarline.retrieval.projection;

import org.junit.jupiter.api.Test;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.ProjectionSource;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class PassageBuilderTest {

    private static final TokenCounter FAKE_WORD_COUNTER =
            text -> text.isBlank() ? 0 : text.strip().split("\\s+").length;

    private final MarkdownSectionParser parser = new MarkdownSectionParser();
    private final PassageBuilder builder =
            new PassageBuilder(new TechnicalExpressionExtractor(), FAKE_WORD_COUNTER);

    @Test
    void build_ShouldStartWithOpeningPassage_WhenArticleHasSummaryAndSections() {
        ProjectionSource source = source(ContentType.ARTICLE, "T", "Tóm tắt");

        List<Passage> passages = build(source, "Dẫn nhập\n\n## H\n\nNội dung");

        assertThat(passages).containsExactly(
                new Passage(0, List.of(), "T\nTóm tắt\nDẫn nhập", 5),
                new Passage(1, List.of("H"), "T\nH\nNội dung", 4));
    }

    @Test
    void build_ShouldUseTitleOnly_WhenDraftHasNoText() {
        ProjectionSource source = source(ContentType.ARTICLE, "Bản nháp", null);

        List<Passage> passages = build(source, null);

        assertThat(passages).containsExactly(new Passage(0, List.of(), "Bản nháp", 2));
    }

    @Test
    void build_ShouldLeaveOutSourceData_WhenContentIsNews() {
        ProjectionSource source = source(ContentType.NEWS, "Tin", "Tóm tắt");

        List<Passage> passages = build(source, "Nội dung tin");

        assertThat(passages).extracting(Passage::text)
                .containsExactly("Tin\nTóm tắt\nNội dung tin");
    }

    @Test
    void build_ShouldSplitBetweenBlocks_WhenSectionIsTooLong() {
        String first = words("a", 100);
        String second = words("b", 100);
        String third = words("c", 100);

        List<Passage> passages = build(title("T"),
                "## H\n\n" + first + "\n\n" + second + "\n\n" + third);

        assertThat(passages).extracting(Passage::text).containsExactly(
                "T",
                "T\nH\n" + first + "\n" + second,
                "T\nH\n" + third);
        assertThat(passages).extracting(Passage::ordinal).containsExactly(0, 1, 2);
    }

    @Test
    void build_ShouldSplitBetweenSentences_WhenParagraphIsTooLong() {
        String first = words("a", 100) + ".";
        String second = words("b", 100) + ".";
        String third = words("c", 100) + ".";

        List<Passage> passages = build(title("T"),
                "## H\n\n" + String.join(" ", first, second, third));

        assertThat(passages).extracting(Passage::text).containsExactly(
                "T",
                "T\nH\n" + first + " " + second,
                "T\nH\n" + third);
    }

    @Test
    void build_ShouldSplitBetweenWords_WhenSentenceIsTooLong() {
        String sentence = IntStream.range(0, 600)
                .mapToObj(number -> "w" + number)
                .collect(Collectors.joining(" "));

        List<Passage> passages = build(title("T"), "## H\n\n" + sentence);

        List<Passage> sectionPassages = passages.subList(1, passages.size());
        assertThat(sectionPassages)
                .allMatch(passage -> passage.tokenCount() <= PassageBuilder.MAX_PASSAGE_TOKENS)
                .allMatch(passage -> passage.text().startsWith("T\nH\n"));
        assertThat(sectionPassages.stream()
                .map(passage -> passage.text().substring("T\nH\n".length()))
                .collect(Collectors.joining(" ")))
                .isEqualTo(sentence);
    }

    @Test
    void build_ShouldDropWord_WhenWordAloneIsTooLong() {
        PassageBuilder byCharacters =
                new PassageBuilder(new TechnicalExpressionExtractor(), String::length);
        String markdown = "## H\n\nbefore " + "x".repeat(400) + " after";

        List<Passage> passages = byCharacters.build(title("T"), parser.parse(markdown));

        assertThat(passages).extracting(Passage::text)
                .containsExactly("T", "T\nH\nbefore after");
    }

    @Test
    void build_ShouldShortenHeader_WhenTitleIsTooLong() {
        List<Passage> passages = build(title(words("t", 200)), null);

        assertThat(passages).singleElement()
                .extracting(Passage::tokenCount)
                .isEqualTo(PassageBuilder.MAX_HEADER_TOKENS);
    }

    @Test
    void build_ShouldCutTitle_WhenOneWordIsLongerThanTheHeader() {
        PassageBuilder byCharacters =
                new PassageBuilder(new TechnicalExpressionExtractor(), String::length);

        List<Passage> passages = byCharacters.build(title("x".repeat(300)), List.of());

        assertThat(passages).singleElement()
                .satisfies(passage -> assertThat(passage.text())
                        .isNotEmpty()
                        .hasSizeLessThanOrEqualTo(PassageBuilder.MAX_HEADER_TOKENS));
    }

    @Test
    void build_ShouldNameEachCellWithItsColumn_WhenSectionHasTable() {
        String markdown = """
                ## H

                | Tiêu chí | Giá trị |
                |---|---|
                | timeout | 30s |
                | retry | |
                """;

        List<Passage> passages = build(title("T"), markdown);

        assertThat(passages.getLast().text()).isEqualTo(
                "T\nH\nTiêu chí: timeout / Giá trị: 30s\nTiêu chí: retry");
    }

    @Test
    void build_ShouldAddFirstIdentifiersOfOwnSection_WhenSectionsHaveCode() {
        String markdown = """
                ## A

                ```java
                AlphaType BetaType GammaType DeltaType EpsilonType
                ZetaType EtaType ThetaType IotaType AlphaType
                ```

                ## B

                ```java
                OtherType value = null; // HiddenComment
                ```
                """;

        List<Passage> passages = build(title("T"), markdown);

        assertThat(passages).extracting(Passage::text).containsExactly(
                "T",
                "T\nA\nAlphaType, BetaType, GammaType, DeltaType, "
                        + "EpsilonType, ZetaType, EtaType, ThetaType",
                "T\nB\nOtherType");
    }

    @Test
    void build_ShouldSkipSection_WhenCodeHasNoIdentifier() {
        List<Passage> passages = build(title("T"), "## H\n\n```java\nint total = 1;\n```");

        assertThat(passages).extracting(Passage::text).containsExactly("T");
    }

    @Test
    void build_ShouldGiveSameResult_WhenInputIsRepeated() {
        String markdown = "## A\n\n" + words("a", 300) + "\n\n```java\nAlphaType x;\n```";

        List<Passage> first = build(title("T"), markdown);
        List<Passage> second = build(title("T"), markdown);

        assertThat(second).isEqualTo(first);
    }

    private List<Passage> build(ProjectionSource source, String markdown) {
        return builder.build(source, parser.parse(markdown));
    }

    private static ProjectionSource title(String title) {
        return source(ContentType.ARTICLE, title, null);
    }

    private static ProjectionSource source(ContentType type, String title, String summary) {
        boolean isNews = type == ContentType.NEWS;
        return new ProjectionSource(UUID.randomUUID(), type, title, summary,
                List.of("Spring Boot"), null, isNews ? "Nguồn ngoài" : null, null, null);
    }

    private static String words(String word, int count) {
        return String.join(" ", Collections.nCopies(count, word));
    }
}
