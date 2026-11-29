package vn.io.ajarline.retrieval.application;

import vn.io.ajarline.content.contract.ProjectionSource;

/**
 * What was read to build the search data of one content item.
 *
 * @param currentRevision the revision that was read before the text
 * @param ownMarkdown the body of an Article or News item, or the overview of a Series
 *         or Module; null when a draft has none
 */
public record ProjectionInput(
        long currentRevision,
        ProjectionSource source,
        String ownMarkdown
) {
}
