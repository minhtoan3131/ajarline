package vn.io.ajarline.retrieval.projection;

import org.commonmark.Extension;
import org.commonmark.ext.autolink.AutolinkExtension;
import org.commonmark.ext.footnotes.FootnotesExtension;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TableCell;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.task.list.items.TaskListItemsExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.CustomNode;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Link;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits Markdown into headings, text blocks and code.
 *
 * <p>Link addresses and raw HTML are dropped. The extensions match the syntax that
 * the web reader shows, so keep both sides the same.</p>
 */
public final class MarkdownStructureParser {

    private static final List<Extension> EXTENSIONS = List.of(
            TablesExtension.create(),
            StrikethroughExtension.create(),
            TaskListItemsExtension.create(),
            FootnotesExtension.create(),
            AutolinkExtension.create());

    private final Parser parser = Parser.builder().extensions(EXTENSIONS).build();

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
                    languageOf(block.getInfo()), block.getLiteral()));
        }

        @Override
        public void visit(IndentedCodeBlock block) {
            codeBlocks.add(new MarkdownStructure.CodeBlock(null, block.getLiteral()));
        }

        private MarkdownStructure toStructure() {
            return new MarkdownStructure(headings, textBlocks, inlineCodes, codeBlocks);
        }

        private void addInlineText(Node block, List<String> target) {
            StringBuilder text = new StringBuilder();
            appendChildren(block, text);
            String result = text.toString().strip();
            if (!result.isEmpty()) {
                target.add(result);
            }
        }

        private void appendChildren(Node parent, StringBuilder text) {
            for (Node child = parent.getFirstChild(); child != null; child = child.getNext()) {
                append(child, text);
            }
        }

        private void append(Node node, StringBuilder text) {
            switch (node) {
                case Text plain -> text.append(plain.getLiteral());
                case Code code -> {
                    text.append(code.getLiteral());
                    inlineCodes.add(code.getLiteral());
                }
                case SoftLineBreak _, HardLineBreak _ -> text.append(' ');
                case HtmlInline _ -> {
                }
                case Link link when showsOwnAddress(link) -> {
                }
                case Image image -> appendImage(image, text);
                default -> appendChildren(node, text);
            }
        }

        private void appendImage(Image image, StringBuilder text) {
            // The children are the alt text. The title is the caption.
            appendChildren(image, text);
            String caption = image.getTitle();
            if (caption != null && !caption.isBlank()) {
                text.append(' ').append(caption);
            }
        }

        private static boolean showsOwnAddress(Link link) {
            if (link.getFirstChild() instanceof Text label && label.getNext() == null) {
                String shown = label.getLiteral();
                String address = link.getDestination();
                return address.equals(shown) || address.equals("mailto:" + shown);
            }
            return false;
        }

        private static String languageOf(String info) {
            if (info == null || info.isBlank()) {
                return null;
            }
            return info.strip().split("\\s+", 2)[0];
        }
    }
}
