package vn.io.ajarline.media.contract;

import java.util.List;

/**
 * One page of the media library, with the number of images that match the query.
 */
public record MediaPage(List<MediaView> items, int page, int pageSize, long totalItems) {

    public MediaPage {
        items = List.copyOf(items);
    }

    public int totalPages() {
        return (int) ((totalItems + pageSize - 1) / pageSize);
    }
}
