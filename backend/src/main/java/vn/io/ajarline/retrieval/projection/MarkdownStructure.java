package vn.io.ajarline.retrieval.projection;

import java.util.List;

/**
 * The readable parts of one Markdown text, without Markdown syntax.
 *
 * @param headings the heading texts
 * @param textBlocks paragraphs, list items and table cells; inline code stays in them
 * @param inlineCodes the inline code spans, also those inside headings
 * @param codeBlocks the raw code blocks
 */
public record MarkdownStructure(
        List<String> headings,
        List<String> textBlocks,
        List<String> inlineCodes,
        List<CodeBlock> codeBlocks
) {

    public MarkdownStructure {
        headings = List.copyOf(headings);
        textBlocks = List.copyOf(textBlocks);
        inlineCodes = List.copyOf(inlineCodes);
        codeBlocks = List.copyOf(codeBlocks);
    }

    /**
     * @param language the language tag, or null when the block has none
     */
    public record CodeBlock(String language, String code) {
    }
}
