package vn.io.ajarline.content.contract;

import java.util.Objects;
import java.util.UUID;

/**
 * What a caller wants for the cover image of an item: keep the cover as it is, or set it.
 * Setting it to null removes the cover.
 */
public sealed interface CoverSelection {

    /**
     * Returns the cover that the item must have after the save, when it has {@code current} now.
     */
    UUID valueOver(UUID current);

    /**
     * Tells whether the save changes the cover of an item that has {@code current} now.
     */
    boolean changes(UUID current);

    static CoverSelection keep() {
        return new Keep();
    }

    static CoverSelection of(UUID mediaId) {
        return new Replace(mediaId);
    }

    record Keep() implements CoverSelection {

        @Override
        public UUID valueOver(UUID current) {
            return current;
        }

        @Override
        public boolean changes(UUID current) {
            return false;
        }
    }

    record Replace(UUID mediaId) implements CoverSelection {

        @Override
        public UUID valueOver(UUID current) {
            return mediaId;
        }

        @Override
        public boolean changes(UUID current) {
            return !Objects.equals(mediaId, current);
        }
    }
}
