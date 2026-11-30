package vn.io.ajarline.retrieval.projection;

import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TableHead;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.CustomBlock;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.Heading;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.ListItem;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.parser.Parser;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits Markdown into sections, one for each heading. A section without any block
 * is left out.
 */
public final class MarkdownSectionParser {

    private final Parser parser = MarkdownSyntax.newParser();

    /**
     * @param markdown may be null; the result is then empty
     */
    public List<MarkdownSection> parse(String markdown) {
        Collector collector = new Collector();
        if (markdown != null) {
            parser.parse(markdown).accept(collector);
        }
        return collector.finish();
    }

    private static final class Collector extends AbstractVisitor {

        private final List<MarkdownSection> sections = new ArrayList<>();
        private final List<OpenHeading> openHeadings = new ArrayList<>();
        private final List<MarkdownSection.Block> blocks = new ArrayList<>();
        private int listDepth;

        @Override
        public void visit(Heading heading) {
            closeSection();
            openHeadings.removeIf(open -> open.level() >= heading.getLevel());
            openHeadings.add(new OpenHeading(heading.getLevel(), textOf(heading)));
        }

        @Override
        public void visit(Paragraph paragraph) {
            String text = textOf(paragraph);
            if (text.isEmpty()) {
                return;
            }
            blocks.add(listDepth > 0
                    ? new MarkdownSection.ListItem(text)
                    : new MarkdownSection.Prose(text));
        }

        @Override
        public void visit(ListItem item) {
            listDepth++;
            visitChildren(item);
            listDepth--;
        }

        @Override
        public void visit(CustomBlock block) {
            if (block instanceof TableBlock table) {
                addRows(table);
            } else {
                visitChildren(block);
            }
        }

        @Override
        public void visit(FencedCodeBlock block) {
            blocks.add(new MarkdownSection.CodeBlock(
                    MarkdownSyntax.languageOf(block.getInfo()), block.getLiteral()));
        }

        @Override
        public void visit(IndentedCodeBlock block) {
            blocks.add(new MarkdownSection.CodeBlock(null, block.getLiteral()));
        }

        private List<MarkdownSection> finish() {
            closeSection();
            return List.copyOf(sections);
        }

        private void closeSection() {
            if (blocks.isEmpty()) {
                return;
            }
            List<String> headingPath = openHeadings.stream()
                    .map(OpenHeading::text)
                    .filter(text -> !text.isEmpty())
                    .toList();
            sections.add(new MarkdownSection(headingPath, blocks));
            blocks.clear();
        }

        // A table has a head part and a body part. Each part holds rows of cells.
        private void addRows(TableBlock table) {
            List<String> headers = List.of();
            boolean hasBodyRow = false;
            for (Node part = table.getFirstChild(); part != null; part = part.getNext()) {
                for (Node row = part.getFirstChild(); row != null; row = row.getNext()) {
                    if (part instanceof TableHead) {
                        headers = cellsOf(row);
                    } else {
                        blocks.add(new MarkdownSection.TableRow(headers, cellsOf(row)));
                        hasBodyRow = true;
                    }
                }
            }
            if (!hasBodyRow) {
                blocks.add(new MarkdownSection.TableRow(List.of(), headers));
            }
        }

        private static List<String> cellsOf(Node row) {
            List<String> cells = new ArrayList<>();
            for (Node cell = row.getFirstChild(); cell != null; cell = cell.getNext()) {
                cells.add(textOf(cell));
            }
            return cells;
        }

        private static String textOf(Node block) {
            return MarkdownSyntax.inlineText(block, code -> {
            });
        }

        private record OpenHeading(int level, String text) {
        }
    }
}
