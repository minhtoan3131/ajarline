package vn.io.ajarline.retrieval.projection;

import java.util.List;

/**
 * One piece of a content item that gets its own vector.
 *
 * @param ordinal the position among the passages of the item, from 0 without gaps
 * @param headingPath empty for the opening passage
 * @param text the title, the heading path and the content, without any model prefix
 * @param tokenCount the number of tokens of the text
 */
public record Passage(int ordinal, List<String> headingPath, String text, int tokenCount) {

    public Passage {
        headingPath = List.copyOf(headingPath);
    }
}
