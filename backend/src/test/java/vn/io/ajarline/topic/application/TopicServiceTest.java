package vn.io.ajarline.topic.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.io.ajarline.content.contract.ContentRevisionCommands;
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.topic.contract.TopicFailureCode;
import vn.io.ajarline.topic.contract.TopicOperationException;
import vn.io.ajarline.topic.contract.TopicUpdateInput;
import vn.io.ajarline.topic.contract.TopicView;
import vn.io.ajarline.topic.infrastructure.persistence.TopicEntity;
import vn.io.ajarline.topic.infrastructure.persistence.TopicJpaRepository;

class TopicServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");

    private final TopicJpaRepository topics = mock(TopicJpaRepository.class);
    private final ContentRevisionCommands revisions = mock(ContentRevisionCommands.class);
    private final MediaLookup media = mock(MediaLookup.class);
    private final TopicService service = new TopicService(
            topics, new TopicPolicy(), Clock.fixed(NOW, ZoneOffset.UTC), revisions, media);

    private final UUID topicId = UUID.randomUUID();
    private final UUID imageId = UUID.randomUUID();

    @Test
    void replace_ShouldNotAdvanceRevisions_WhenOnlyThePictureChanges() {
        TopicEntity topic = topicWithPicture(null);
        when(topics.findByIdForUpdate(topicId)).thenReturn(Optional.of(topic));
        when(media.exists(imageId)).thenReturn(true);

        TopicView view = service.replace(topicId, new TopicUpdateInput("Java", null, true, imageId));

        assertThat(view.pictureMediaId()).isEqualTo(imageId);
        verify(topics).flush();
        verify(revisions, never()).advanceRevisions(any(), any());
    }

    @Test
    void replace_ShouldAdvanceRevisions_WhenTheNameChangesWithThePicture() {
        TopicEntity topic = topicWithPicture(null);
        when(topics.findByIdForUpdate(topicId)).thenReturn(Optional.of(topic));
        when(media.exists(imageId)).thenReturn(true);

        service.replace(topicId, new TopicUpdateInput("Java platform", null, true, imageId));

        verify(revisions).advanceRevisions(any(), any());
    }

    @Test
    void replace_ShouldWriteNothingAndSkipTheLibrary_WhenNothingChanges() {
        TopicEntity topic = topicWithPicture(imageId);
        when(topics.findByIdForUpdate(topicId)).thenReturn(Optional.of(topic));

        service.replace(topicId, new TopicUpdateInput("Java", null, true, imageId));

        verify(media, never()).exists(any());
        verify(topics, never()).flush();
        verify(revisions, never()).advanceRevisions(any(), any());
    }

    @Test
    void replace_ShouldRemovePictureWithoutAskingTheLibrary_WhenPictureIsNull() {
        TopicEntity topic = topicWithPicture(imageId);
        when(topics.findByIdForUpdate(topicId)).thenReturn(Optional.of(topic));

        TopicView view = service.replace(topicId, new TopicUpdateInput("Java", null, true, null));

        assertThat(view.pictureMediaId()).isNull();
        verify(media, never()).exists(any());
    }

    @Test
    void replace_ShouldFailAndWriteNothing_WhenTheImageIsNotInTheLibrary() {
        TopicEntity topic = topicWithPicture(null);
        when(topics.findByIdForUpdate(topicId)).thenReturn(Optional.of(topic));
        when(media.exists(imageId)).thenReturn(false);

        assertThatThrownBy(() -> service.replace(
                topicId, new TopicUpdateInput("Java platform", null, true, imageId)))
                .isInstanceOfSatisfying(TopicOperationException.class, failure ->
                        assertThat(failure.code()).isEqualTo(TopicFailureCode.PICTURE_MEDIA_NOT_FOUND));

        assertThat(topic.getName()).isEqualTo("Java");
        verify(topics, never()).flush();
    }

    private TopicEntity topicWithPicture(UUID pictureMediaId) {
        return TopicEntity.create(topicId, "java", "Java", null, true, pictureMediaId, NOW);
    }
}
