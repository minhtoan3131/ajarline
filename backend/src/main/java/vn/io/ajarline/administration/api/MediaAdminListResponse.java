package vn.io.ajarline.administration.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import vn.io.ajarline.media.contract.MediaPage;

/**
 * Represents one page of the media library returned by the Admin API.
 */
@Schema(requiredProperties = {"items", "page", "pageSize", "totalItems", "totalPages"})
public record MediaAdminListResponse(
        List<MediaAdminResponse> items,
        int page,
        int pageSize,
        long totalItems,
        int totalPages
) {

    public MediaAdminListResponse {
        items = List.copyOf(items);
    }

    static MediaAdminListResponse from(MediaPage page) {
        return new MediaAdminListResponse(
                page.items().stream().map(MediaAdminResponse::from).toList(),
                page.page(),
                page.pageSize(),
                page.totalItems(),
                page.totalPages());
    }
}
