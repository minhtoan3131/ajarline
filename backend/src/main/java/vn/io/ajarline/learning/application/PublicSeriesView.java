package vn.io.ajarline.learning.application;

import vn.io.ajarline.content.contract.PublicContentSummary;
import vn.io.ajarline.content.contract.TopicLabel;

import vn.io.ajarline.media.contract.MediaRef;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Holds a public Series with its overview, its Topics and its public Modules in order.
 * The list of Modules is never empty, and so is the list of Articles of each Module.
 */
public record PublicSeriesView(
        PublicContentSummary series,
        String overviewMarkdown,
        Map<UUID, MediaRef> media,
        List<TopicLabel> topics,
        List<ModuleEntry> modules
) {

    public PublicSeriesView {
        media = Map.copyOf(media);
        topics = List.copyOf(topics);
        modules = List.copyOf(modules);
    }
}
