package vn.io.ajarline.content.infrastructure.persistence;

import java.util.UUID;

/**
 * Receives one row of the body usage query. Spring Data fills it from the column aliases.
 */
public interface BodyUsageRow {

    UUID getMediaId();

    UUID getContentId();

    String getTitle();
}
