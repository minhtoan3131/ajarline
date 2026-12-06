package vn.io.ajarline.content.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class MarkdownImagesTest {

    private static final String ID = "media:11111111-1111-1111-1111-111111111111";

    @Test
    void of_ShouldReadSourceAltAndTitle_WhenImageHasACaption() {
        List<MarkdownImage> images = MarkdownImages.of("![A diagram](" + ID + " \"Figure 1\")");

        assertThat(images).containsExactly(new MarkdownImage(ID, "A diagram", "Figure 1"));
    }

    @Test
    void of_ShouldGiveNullTitleAndEmptyAlt_WhenImageHasNeither() {
        assertThat(MarkdownImages.of("![](" + ID + ")"))
                .containsExactly(new MarkdownImage(ID, "", null));
    }

    @Test
    void of_ShouldFindTheImage_WhenItUsesAReferenceDefinition() {
        String markdown = "Text ![a][r]\n\n[r]: " + ID;

        assertThat(MarkdownImages.of(markdown)).extracting(MarkdownImage::source).containsExactly(ID);
    }

    @Test
    void of_ShouldFindNothing_WhenTheReferenceIsNotDefined() {
        assertThat(MarkdownImages.of("![a][missing]")).isEmpty();
    }

    @Test
    void of_ShouldFindTheImage_WhenItIsInATableCell() {
        String markdown = "| a |\n|---|\n| ![t](" + ID + ") |";

        assertThat(MarkdownImages.of(markdown)).extracting(MarkdownImage::alt).containsExactly("t");
    }

    @Test
    void of_ShouldFindTheImage_WhenItIsInAFootnote() {
        String markdown = "Text[^1]\n\n[^1]: ![note](" + ID + ")";

        assertThat(MarkdownImages.of(markdown)).extracting(MarkdownImage::alt).containsExactly("note");
    }

    @Test
    void of_ShouldFindNothing_WhenTheImageIsInInlineCode() {
        assertThat(MarkdownImages.of("Use `![a](" + ID + ")` here")).isEmpty();
    }

    @Test
    void of_ShouldFindNothing_WhenTheImageIsInAFencedCodeBlock() {
        assertThat(MarkdownImages.of("```md\n![a](" + ID + ")\n```")).isEmpty();
    }

    @Test
    void of_ShouldFindNothing_WhenTheImageIsInAnIndentedCodeBlock() {
        assertThat(MarkdownImages.of("Text\n\n    ![a](" + ID + ")\n")).isEmpty();
    }

    @Test
    void of_ShouldFindNothing_WhenTheImageIsRawHtml() {
        assertThat(MarkdownImages.of("<img src=\"" + ID + "\" alt=\"a\">")).isEmpty();
    }

    @Test
    void of_ShouldFindNothing_WhenTheAddressIsALinkAndNotAnImage() {
        assertThat(MarkdownImages.of("[x](" + ID + ")")).isEmpty();
    }

    @Test
    void of_ShouldReadPlainTextAsAlt_WhenAltHasEmphasisAndCode() {
        assertThat(MarkdownImages.of("![a *b* `c`](" + ID + ")"))
                .extracting(MarkdownImage::alt).containsExactly("a b c");
    }

    @Test
    void of_ShouldKeepOrderAndRepeats_WhenTheSameImageAppearsTwice() {
        String markdown = "![a](" + ID + ")\n\n![b](https://example.com/x.png)\n\n![c](" + ID + ")";

        assertThat(MarkdownImages.of(markdown)).extracting(MarkdownImage::alt).containsExactly("a", "b", "c");
    }

    @Test
    void of_ShouldGiveEmptyList_WhenMarkdownIsNullOrEmpty() {
        assertThat(MarkdownImages.of(null)).isEmpty();
        assertThat(MarkdownImages.of("")).isEmpty();
    }
}
