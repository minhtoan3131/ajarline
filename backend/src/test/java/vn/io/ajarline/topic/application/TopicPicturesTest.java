package vn.io.ajarline.topic.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.io.ajarline.content.contract.TopicLabel;
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.media.contract.MediaRef;
import vn.io.ajarline.topic.infrastructure.persistence.TopicLabelRow;

class TopicPicturesTest {

    private final MediaLookup media = mock(MediaLookup.class);
    private final TopicPictures pictures = new TopicPictures(media);

    private final UUID imageA = UUID.randomUUID();
    private final UUID imageB = UUID.randomUUID();
    private final UUID firstContent = UUID.randomUUID();
    private final UUID secondContent = UUID.randomUUID();

    @Test
    void labelsByContent_ShouldAskTheLibraryOnce_WhenManyRowsHavePictures() {
        when(media.refsOf(any())).thenReturn(Map.of(imageA, ref(imageA), imageB, ref(imageB)));

        Map<UUID, List<TopicLabel>> labels = pictures.labelsByContent(List.of(
                row(firstContent, "java", imageA),
                row(firstContent, "spring", imageB),
                row(secondContent, "java", imageA)));

        verify(media, times(1)).refsOf(any());
        assertThat(labels.get(firstContent)).extracting(TopicLabel::slug).containsExactly("java", "spring");
        assertThat(labels.get(firstContent).get(1).picture().id()).isEqualTo(imageB);
        assertThat(labels.get(secondContent).get(0).picture().id()).isEqualTo(imageA);
    }

    @Test
    void labelsByContent_ShouldGiveNullPicture_WhenTopicHasNoPictureOrTheImageIsGone() {
        when(media.refsOf(any())).thenReturn(Map.of());

        Map<UUID, List<TopicLabel>> labels = pictures.labelsByContent(List.of(
                row(firstContent, "java", null),
                row(firstContent, "spring", imageA)));

        assertThat(labels.get(firstContent)).extracting(TopicLabel::picture).containsOnlyNulls();
    }

    @Test
    void labelsByContent_ShouldNotAskTheLibrary_WhenThereAreNoRows() {
        assertThat(pictures.labelsByContent(List.of())).isEmpty();

        verify(media, never()).refsOf(any());
    }

    @Test
    void labelsByContent_ShouldPropagateTheFailure_WhenTheLibraryFails() {
        when(media.refsOf(any())).thenThrow(new IllegalStateException("The library failed."));

        assertThatThrownBy(() -> pictures.labelsByContent(List.of(row(firstContent, "java", imageA))))
                .isInstanceOf(IllegalStateException.class);
    }

    private static TopicLabelRow row(UUID contentId, String slug, UUID pictureMediaId) {
        UUID topicId = UUID.nameUUIDFromBytes(slug.getBytes());
        return new TopicLabelRow() {
            @Override
            public UUID getContentId() {
                return contentId;
            }

            @Override
            public UUID getId() {
                return topicId;
            }

            @Override
            public String getSlug() {
                return slug;
            }

            @Override
            public String getName() {
                return slug;
            }

            @Override
            public UUID getPictureMediaId() {
                return pictureMediaId;
            }
        };
    }

    private static MediaRef ref(UUID id) {
        return new MediaRef(id, "/media/aa/" + id + "-w800.webp", null, 800, 600, null);
    }
}
