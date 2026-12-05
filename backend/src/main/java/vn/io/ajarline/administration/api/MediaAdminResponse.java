package vn.io.ajarline.administration.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import vn.io.ajarline.media.contract.MediaCredit;
import vn.io.ajarline.media.contract.MediaUsage;
import vn.io.ajarline.media.contract.MediaView;

/**
 * Represents one image returned by the Admin API.
 */
@Schema(requiredProperties = {
        "id", "url", "srcset", "width", "height", "credit", "kind", "originalMime", "bytes", "sha256",
        "license", "sourceUrl", "altDefault", "note", "variantPolicy", "usages", "createdAt", "updatedAt"
})
public record MediaAdminResponse(
        UUID id,
        String url,
        String srcset,
        int width,
        int height,
        Credit credit,
        String kind,
        String originalMime,
        long bytes,
        String sha256,
        String license,
        String sourceUrl,
        String altDefault,
        String note,
        String variantPolicy,
        List<Usage> usages,
        Instant createdAt,
        Instant updatedAt
) {

    @Schema(name = "MediaCredit", requiredProperties = {"text", "url"})
    public record Credit(String text, String url) {
    }

    @Schema(name = "MediaUsage", requiredProperties = {"kind", "contentId", "topicId", "title"})
    public record Usage(String kind, UUID contentId, UUID topicId, String title) {
    }

    static MediaAdminResponse from(MediaView view) {
        MediaCredit credit = view.ref().credit();
        return new MediaAdminResponse(
                view.ref().id(),
                view.ref().url(),
                view.ref().srcset(),
                view.ref().width(),
                view.ref().height(),
                credit == null ? null : new Credit(credit.text(), credit.url()),
                view.kind().name(),
                view.originalMime(),
                view.bytes(),
                view.sha256(),
                view.license().name(),
                view.sourceUrl(),
                view.altDefault(),
                view.note(),
                view.variantPolicy(),
                view.usages().stream().map(MediaAdminResponse::usage).toList(),
                view.createdAt(),
                view.updatedAt());
    }

    private static Usage usage(MediaUsage usage) {
        return new Usage(usage.kind().name(), usage.contentId(), usage.topicId(), usage.title());
    }
}
