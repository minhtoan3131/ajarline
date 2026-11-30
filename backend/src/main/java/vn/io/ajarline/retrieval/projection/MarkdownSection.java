package vn.io.ajarline.retrieval.projection;

import java.util.List;

/**
 * The blocks under one heading, in reading order and without Markdown syntax.
 *
 * @param headingPath the heading texts from the top level down to this section; empty
 *         for the text before the first heading
 */
public record MarkdownSection(List<String> headingPath, List<Block> blocks) {

    public MarkdownSection {
        headingPath = List.copyOf(headingPath);
        blocks = List.copyOf(blocks);
    }

    public sealed interface Block {
    }

    public record Prose(String text) implements Block {
    }

    public record ListItem(String text) implements Block {
    }

    /**
     * @param headers the header cells of the table; empty when the table has no body row
     * @param cells the cells of one row, in column order; a cell may be empty
     */
    public record TableRow(List<String> headers, List<String> cells) implements Block {

        public TableRow {
            headers = List.copyOf(headers);
            cells = List.copyOf(cells);
        }
    }

    /**
     * @param language the language tag, or null when the block has none
     */
    public record CodeBlock(String language, String code) implements Block {
    }
}
