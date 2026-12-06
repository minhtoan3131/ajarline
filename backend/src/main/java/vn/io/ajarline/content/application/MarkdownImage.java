package vn.io.ajarline.content.application;

/**
 * One image found in a Markdown text.
 *
 * @param source the address after the parser resolved references; empty when the image has none
 * @param alt the plain text of the alt, without Markdown marks, trimmed
 * @param title the caption, or null
 */
record MarkdownImage(String source, String alt, String title) {
}
