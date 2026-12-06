package vn.io.ajarline.content.contract;

import java.util.Set;
import java.util.UUID;

/**
 * The images of one Markdown text that passed the library check. Only {@link ContentImages} makes it.
 */
public interface BodyImages {

    Set<UUID> mediaIds();
}
