package vn.io.ajarline.topic.infrastructure.persistence;

import java.util.UUID;

/**
 * Receives one row of the picture usage query. Spring Data fills it from the column aliases.
 */
public interface PictureUsageRow {

    UUID getMediaId();

    UUID getTopicId();

    String getName();
}
