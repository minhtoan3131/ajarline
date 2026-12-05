package vn.io.ajarline.retrieval.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicContentContext;
import vn.io.ajarline.content.contract.PublicContentSummary;
import vn.io.ajarline.content.contract.TopicLabel;
import vn.io.ajarline.media.contract.MediaRef;
import vn.io.ajarline.retrieval.application.SearchResultPage;

class SearchResultCoverTest {

    private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");

    @Test
    void from_ShouldCopyTheCoverAndTheTopicPicture_WhenTheyExist() {
        MediaRef cover = ref();
        MediaRef picture = ref();
        PublicContentSummary content = summary(ContentType.NEWS, cover);
        SearchResultPage.Entry entry = new SearchResultPage.Entry(
                content, List.of(new TopicLabel(UUID.randomUUID(), "java", "Java", picture)));

        SearchResponse.SearchResult result = SearchResponse.SearchResult.from(entry);

        assertThat(result.cover()).isSameAs(cover);
        assertThat(result.topics().get(0).picture()).isSameAs(picture);
    }

    @Test
    void from_ShouldKeepNull_WhenThereIsNoCoverOrPicture() {
        SearchResultPage.Entry entry = new SearchResultPage.Entry(
                summary(ContentType.ARTICLE, null),
                List.of(new TopicLabel(UUID.randomUUID(), "java", "Java", null)));

        SearchResponse.SearchResult result = SearchResponse.SearchResult.from(entry);

        assertThat(result.cover()).isNull();
        assertThat(result.topics().get(0).picture()).isNull();
    }

    private static PublicContentSummary summary(ContentType type, MediaRef cover) {
        return new PublicContentSummary(
                UUID.randomUUID(), type, "a-slug", "A title", "A summary", cover, NOW, NOW,
                PublicContentContext.EMPTY);
    }

    private static MediaRef ref() {
        UUID id = UUID.randomUUID();
        return new MediaRef(id, "/media/aa/" + id + "-w800.webp", null, 800, 600, null);
    }
}
