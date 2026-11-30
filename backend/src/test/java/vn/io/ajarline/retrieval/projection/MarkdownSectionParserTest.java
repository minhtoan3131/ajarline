package vn.io.ajarline.retrieval.projection;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MarkdownSectionParserTest {

    private final MarkdownSectionParser parser = new MarkdownSectionParser();

    @Test
    void parse_ShouldBuildHeadingPaths_WhenHeadingsAreNested() {
        String markdown = """
                Mở đầu

                ## A

                Dưới A

                ### A1

                Dưới A1

                ## B

                Dưới B
                """;

        List<MarkdownSection> sections = parser.parse(markdown);

        assertThat(sections).containsExactly(
                section(List.of(), prose("Mở đầu")),
                section(List.of("A"), prose("Dưới A")),
                section(List.of("A", "A1"), prose("Dưới A1")),
                section(List.of("B"), prose("Dưới B")));
    }

    @Test
    void parse_ShouldSkipSection_WhenHeadingHasNoContent() {
        String markdown = """
                ## Rỗng

                ---

                ## Có chữ

                Nội dung
                """;

        List<MarkdownSection> sections = parser.parse(markdown);

        assertThat(sections).containsExactly(section(List.of("Có chữ"), prose("Nội dung")));
    }

    @Test
    void parse_ShouldKeepOrder_WhenListsAreNested() {
        String markdown = """
                1. một
                   - hai
                2. ba
                """;

        List<MarkdownSection> sections = parser.parse(markdown);

        assertThat(sections.getFirst().blocks()).containsExactly(
                new MarkdownSection.ListItem("một"),
                new MarkdownSection.ListItem("hai"),
                new MarkdownSection.ListItem("ba"));
    }

    @Test
    void parse_ShouldKeepCellsWithHeaders_WhenTextHasTable() {
        String markdown = """
                | Tên | Giá trị |
                |---|---|
                | timeout | `30s` |
                | retry | |
                """;

        List<MarkdownSection> sections = parser.parse(markdown);

        List<String> headers = List.of("Tên", "Giá trị");
        assertThat(sections.getFirst().blocks()).containsExactly(
                new MarkdownSection.TableRow(headers, List.of("timeout", "30s")),
                new MarkdownSection.TableRow(headers, List.of("retry", "")));
    }

    @Test
    void parse_ShouldKeepHeaderText_WhenTableHasNoBodyRow() {
        List<MarkdownSection> sections = parser.parse("| Tên | Giá trị |\n|---|---|");

        assertThat(sections.getFirst().blocks()).containsExactly(
                new MarkdownSection.TableRow(List.of(), List.of("Tên", "Giá trị")));
    }

    @Test
    void parse_ShouldKeepBlocksInOrder_WhenSectionMixesQuoteLinkAndCode() {
        String markdown = """
                > Xem [tài liệu](https://example.com/docs)

                ```java
                int total;
                ```

                Sau code
                """;

        List<MarkdownSection> sections = parser.parse(markdown);

        assertThat(sections.getFirst().blocks()).containsExactly(
                prose("Xem tài liệu"),
                new MarkdownSection.CodeBlock("java", "int total;\n"),
                prose("Sau code"));
    }

    @Test
    void parse_ShouldKeepCodeApart_WhenFenceIsNotClosed() {
        List<MarkdownSection> sections = parser.parse("Trước\n\n```java\nString secret;");

        assertThat(sections.getFirst().blocks()).hasSize(2);
        assertThat(sections.getFirst().blocks().getLast())
                .isInstanceOf(MarkdownSection.CodeBlock.class);
    }

    @Test
    void parse_ShouldReturnNoSection_WhenMarkdownIsNull() {
        assertThat(parser.parse(null)).isEmpty();
    }

    private static MarkdownSection section(List<String> path, MarkdownSection.Block block) {
        return new MarkdownSection(path, List.of(block));
    }

    private static MarkdownSection.Block prose(String text) {
        return new MarkdownSection.Prose(text);
    }
}
