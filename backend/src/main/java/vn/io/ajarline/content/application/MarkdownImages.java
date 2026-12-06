package vn.io.ajarline.content.application;

import java.util.ArrayList;
import java.util.List;
import org.commonmark.ext.autolink.AutolinkExtension;
import org.commonmark.ext.footnotes.FootnotesExtension;
import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.task.list.items.TaskListItemsExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Image;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.Text;
import org.commonmark.parser.Parser;

/**
 * Finds the images of a Markdown text, in the order they appear.
 *
 * <p>It reads the syntax tree, so an image in code, in raw HTML or a link without an image is not
 * found. A reference image such as {@code ![a][r]} is found. The extensions match the web reader.</p>
 */
final class MarkdownImages {

    private static final Parser PARSER = Parser.builder()
            .extensions(List.of(
                    TablesExtension.create(),
                    StrikethroughExtension.create(),
                    TaskListItemsExtension.create(),
                    FootnotesExtension.create(),
                    AutolinkExtension.create()))
            .build();

    private MarkdownImages() {
    }

    static List<MarkdownImage> of(String markdown) {
        if (markdown == null || markdown.isEmpty()) {
            return List.of();
        }
        List<MarkdownImage> images = new ArrayList<>();
        PARSER.parse(markdown).accept(new AbstractVisitor() {
            @Override
            public void visit(Image image) {
                // An image inside the alt of another image is only text, so no visitChildren here.
                images.add(new MarkdownImage(image.getDestination(), altOf(image), image.getTitle()));
            }
        });
        return List.copyOf(images);
    }

    private static String altOf(Image image) {
        StringBuilder alt = new StringBuilder();
        image.accept(new AbstractVisitor() {
            @Override
            public void visit(Text text) {
                alt.append(text.getLiteral());
            }

            @Override
            public void visit(Code code) {
                alt.append(code.getLiteral());
            }

            @Override
            public void visit(SoftLineBreak lineBreak) {
                alt.append(' ');
            }

            @Override
            public void visit(HardLineBreak lineBreak) {
                alt.append(' ');
            }
        });
        return alt.toString().strip();
    }
}
