package vn.io.ajarline.retrieval.projection;

import org.commonmark.Extension;
import org.commonmark.ext.autolink.AutolinkExtension;
import org.commonmark.ext.footnotes.FootnotesExtension;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.task.list.items.TaskListItemsExtension;
import org.commonmark.node.Code;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Image;
import org.commonmark.node.Link;
import org.commonmark.node.Node;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;

import java.util.List;
import java.util.function.Consumer;

/**
 * The Markdown rules that every reader of this package shares.
 *
 * <p>Link addresses and raw HTML are dropped. The extensions match the syntax that
 * the web reader shows, so keep both sides the same.</p>
 */
final class MarkdownSyntax {

    private static final List<Extension> EXTENSIONS = List.of(
            TablesExtension.create(),
            StrikethroughExtension.create(),
            TaskListItemsExtension.create(),
            FootnotesExtension.create(),
            AutolinkExtension.create());

    private MarkdownSyntax() {
    }

    static Parser newParser() {
        return Parser.builder().extensions(EXTENSIONS).build();
    }

    /**
     * Returns the readable text inside one block. Inline code stays in the text, and
     * each inline code span is also given to the consumer.
     */
    static String inlineText(Node block, Consumer<String> onInlineCode) {
        StringBuilder text = new StringBuilder();
        appendChildren(block, text, onInlineCode);
        return text.toString().strip();
    }

    /**
     * @param info the text after a code fence, or null
     * @return the language tag, or null when there is none
     */
    static String languageOf(String info) {
        if (info == null || info.isBlank()) {
            return null;
        }
        return info.strip().split("\\s+", 2)[0];
    }

    private static void appendChildren(
            Node parent, StringBuilder text, Consumer<String> onInlineCode) {
        for (Node child = parent.getFirstChild(); child != null; child = child.getNext()) {
            append(child, text, onInlineCode);
        }
    }

    private static void append(Node node, StringBuilder text, Consumer<String> onInlineCode) {
        switch (node) {
            case Text plain -> text.append(plain.getLiteral());
            case Code code -> {
                text.append(code.getLiteral());
                onInlineCode.accept(code.getLiteral());
            }
            case SoftLineBreak _, HardLineBreak _ -> text.append(' ');
            case HtmlInline _ -> {
            }
            case Link link when showsOwnAddress(link) -> {
            }
            case Image image -> appendImage(image, text, onInlineCode);
            default -> appendChildren(node, text, onInlineCode);
        }
    }

    private static void appendImage(
            Image image, StringBuilder text, Consumer<String> onInlineCode) {
        // The children are the alt text. The title is the caption.
        appendChildren(image, text, onInlineCode);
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
}
