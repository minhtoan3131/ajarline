package vn.io.ajarline.retrieval.projection;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MarkdownStructureParserTest {

    private final MarkdownStructureParser parser = new MarkdownStructureParser();

    @Test
    void parse_ShouldRemoveSyntaxAndAddresses_WhenTextHasInlineMarks() {
        String markdown = """
                ## Tiêu đề `Foo`

                Đây là **đậm** và ~~gạch~~ [liên kết](https://example.com/page).
                """;

        MarkdownStructure structure = parser.parse(markdown);

        assertThat(structure.headings()).containsExactly("Tiêu đề Foo");
        assertThat(structure.textBlocks()).containsExactly("Đây là đậm và gạch liên kết.");
        assertThat(structure.inlineCodes()).containsExactly("Foo");
    }

    @Test
    void parse_ShouldReadEachCell_WhenTextHasTable() {
        String markdown = """
                | Tên | Giá trị |
                |---|---|
                | timeout | `30s` |
                """;

        MarkdownStructure structure = parser.parse(markdown);

        assertThat(structure.textBlocks())
                .containsExactly("Tên", "Giá trị", "timeout", "30s");
        assertThat(structure.inlineCodes()).containsExactly("30s");
    }

    @Test
    void parse_ShouldRemoveMarkers_WhenTextHasListsQuotesAndFootnotes() {
        String markdown = """
                - [x] Việc một
                - Việc hai

                > Trích dẫn[^1]

                [^1]: ghi
                """;

        MarkdownStructure structure = parser.parse(markdown);

        assertThat(structure.textBlocks())
                .containsExactly("Việc một", "Việc hai", "Trích dẫn", "ghi");
    }

    @Test
    void parse_ShouldKeepCodeApartFromText_WhenTextHasFencedBlock() {
        String markdown = """
                Trước

                ```java title
                int total;
                ```
                """;

        MarkdownStructure structure = parser.parse(markdown);

        assertThat(structure.textBlocks()).containsExactly("Trước");
        assertThat(structure.codeBlocks())
                .containsExactly(new MarkdownStructure.CodeBlock("java", "int total;\n"));
    }

    @Test
    void parse_ShouldKeepCodeApartFromText_WhenFenceIsNotClosed() {
        MarkdownStructure structure = parser.parse("Trước\n\n```java\nString secret;");

        assertThat(structure.textBlocks()).containsExactly("Trước");
        assertThat(structure.codeBlocks()).hasSize(1);
    }

    @Test
    void parse_ShouldKeepAltAndCaption_WhenTextHasImage() {
        String markdown = "![Sơ đồ luồng](https://example.com/flow.png \"Hình 1\")";

        MarkdownStructure structure = parser.parse(markdown);

        assertThat(structure.textBlocks()).containsExactly("Sơ đồ luồng Hình 1");
    }

    @Test
    void parse_ShouldDropRawHtml_WhenTextHasHtml() {
        String markdown = """
                <div>ẩn</div>

                Chữ <span>trong</span> câu
                """;

        MarkdownStructure structure = parser.parse(markdown);

        assertThat(structure.textBlocks()).containsExactly("Chữ trong câu");
    }

    @Test
    void parse_ShouldDropBareAddresses_WhenTextShowsThemDirectly() {
        String markdown = "Xem https://example.com/docs và <https://example.org>";

        MarkdownStructure structure = parser.parse(markdown);

        assertThat(structure.textBlocks()).singleElement().asString()
                .startsWith("Xem")
                .endsWith("và")
                .doesNotContain("example");
    }

    @Test
    void parse_ShouldReturnEmptyParts_WhenMarkdownIsNull() {
        MarkdownStructure structure = parser.parse(null);

        assertThat(structure.headings()).isEmpty();
        assertThat(structure.textBlocks()).isEmpty();
        assertThat(structure.inlineCodes()).isEmpty();
        assertThat(structure.codeBlocks()).isEmpty();
    }
}
