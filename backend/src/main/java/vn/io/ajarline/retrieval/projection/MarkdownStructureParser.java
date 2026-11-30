package vn.io.ajarline.retrieval.projection;

import org.commonmark.ext.gfm.tables.TableCell;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.CustomNode;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.Heading;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.parser.Parser;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits Markdown into headings, text blocks and code.
 */
public final class MarkdownStructureParser {

    private final Parser parser = MarkdownSyntax.newParser();

    /**
     * @param markdown may be null; the result is then empty
     */
    public MarkdownStructure parse(String markdown) {
        Collector collector = new Collector();
        if (markdown != null) {
            parser.parse(markdown).accept(collector);
        }
        return collector.toStructure();
    }

    private static final class Collector extends AbstractVisitor {

        private final List<String> headings = new ArrayList<>();
        private final List<String> textBlocks = new ArrayList<>();
        private final List<String> inlineCodes = new ArrayList<>();
        private final List<MarkdownStructure.CodeBlock> codeBlocks = new ArrayList<>();

        @Override
        public void visit(Heading heading) {
            addInlineText(heading, headings);
        }

        @Override
        public void visit(Paragraph paragraph) {
            addInlineText(paragraph, textBlocks);
        }

        @Override
        public void visit(CustomNode node) {
            if (node instanceof TableCell) {
                addInlineText(node, textBlocks);
            } else {
                visitChildren(node);
            }
        }

        @Override
        public void visit(FencedCodeBlock block) {
            codeBlocks.add(new MarkdownStructure.CodeBlock(
                    MarkdownSyntax.languageOf(block.getInfo()), block.getLiteral()));
        }

        @Override
        public void visit(IndentedCodeBlock block) {
            codeBlocks.add(new MarkdownStructure.CodeBlock(null, block.getLiteral()));
        }

        private MarkdownStructure toStructure() {
            return new MarkdownStructure(headings, textBlocks, inlineCodes, codeBlocks);
        }

        private void addInlineText(Node block, List<String> target) {
            String text = MarkdownSyntax.inlineText(block, inlineCodes::add);
            if (!text.isEmpty()) {
                target.add(text);
            }
        }
    }
}
