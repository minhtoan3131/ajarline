package vn.io.ajarline.content.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.io.ajarline.content.contract.ContentType;

class ContentItemEntityTest {

    private static final Instant CREATED = Instant.parse("2026-12-01T00:00:00Z");
    private static final Instant LATER = Instant.parse("2026-12-02T00:00:00Z");

    @Test
    void hasSameEditableContent_ShouldBeFalse_WhenOnlyTheCoverIsDifferent() {
        UUID cover = UUID.randomUUID();
        ContentItemEntity item = news(cover);

        assertThat(item.hasSameEditableContent("Title", "slug", "Summary", cover)).isTrue();
        assertThat(item.hasSameEditableContent("Title", "slug", "Summary", UUID.randomUUID())).isFalse();
        assertThat(item.hasSameEditableContent("Title", "slug", "Summary", null)).isFalse();
    }

    @Test
    void hasSameEditableContent_ShouldBeTrue_WhenBothCoversAreNull() {
        assertThat(news(null).hasSameEditableContent("Title", "slug", "Summary", null)).isTrue();
    }

    @Test
    void replaceEditTableContent_ShouldRaiseTheRevisionOnce_WhenTextAndCoverChangeTogether() {
        ContentItemEntity item = news(null);
        UUID cover = UUID.randomUUID();

        item.replaceEditTableContent("New title", "slug", "Summary", cover, LATER);

        assertThat(item.getRevision()).isEqualTo(2);
        assertThat(item.getCoverMediaId()).isEqualTo(cover);
        assertThat(item.getUpdatedAt()).isEqualTo(LATER);
    }

    @Test
    void replaceEditTableContent_ShouldRemoveTheCover_WhenCoverIsNull() {
        ContentItemEntity item = news(UUID.randomUUID());

        item.replaceEditTableContent("Title", "slug", "Summary", null, LATER);

        assertThat(item.getCoverMediaId()).isNull();
        assertThat(item.getRevision()).isEqualTo(2);
    }

    @Test
    void publicCoverMediaId_ShouldReturnCoverOnlyForNewsAndSeries() {
        UUID cover = UUID.randomUUID();
        for (ContentType type : ContentType.values()) {
            ContentItemEntity item = ContentItemEntity.draft(
                    UUID.randomUUID(), type, "slug", "Title", "Summary", cover, CREATED);
            assertThat(item.publicCoverMediaId())
                    .isEqualTo(type == ContentType.NEWS || type == ContentType.SERIES ? cover : null);
        }
    }

    private static ContentItemEntity news(UUID cover) {
        return ContentItemEntity.draft(
                UUID.randomUUID(), ContentType.NEWS, "slug", "Title", "Summary", cover, CREATED);
    }
}
