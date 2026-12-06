package vn.io.ajarline.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import vn.io.ajarline.content.contract.BodyImages;
import vn.io.ajarline.content.contract.ContentFailureCode;
import vn.io.ajarline.content.contract.ContentImageException;
import vn.io.ajarline.content.contract.ContentOperationException;
import vn.io.ajarline.content.infrastructure.persistence.MediaUsageJpaRepository;
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.media.contract.MediaRef;

class ContentImageServiceTest {

    private static final UUID FIRST = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID SECOND = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private final MediaLookup media = mock(MediaLookup.class);
    private final MediaUsageJpaRepository usages = mock(MediaUsageJpaRepository.class);
    private final ContentImageService service = new ContentImageService(media, usages);

    @Test
    void requireUsable_ShouldReturnTheIdsOnce_WhenTheSameImageIsInsertedTwice() {
        when(media.refsOf(anyCollection())).thenReturn(Map.of(
                FIRST, mock(MediaRef.class), SECOND, mock(MediaRef.class)));

        BodyImages images = service.requireUsable("""
                ![a](media:11111111-1111-1111-1111-111111111111)

                ![b](media:22222222-2222-2222-2222-222222222222)

                ![c](media:11111111-1111-1111-1111-111111111111)
                """);

        assertThat(images.mediaIds()).containsExactlyInAnyOrder(FIRST, SECOND);
        verify(media, times(1)).refsOf(anyCollection());
    }

    @Test
    void requireUsable_ShouldRejectEverySourceAndSkipTheLibrary_WhenSourcesAreNotMedia() {
        String markdown = """
                ![a](https://example.com/a.png)

                ![b](/images/b.png)

                ![c](https://example.com/a.png)

                ![d](media:not-a-uuid)
                """;

        assertThatThrownBy(() -> service.requireUsable(markdown))
                .isInstanceOfSatisfying(ContentImageException.class, failure -> {
                    assertThat(failure.code()).isEqualTo(ContentFailureCode.IMAGE_SOURCE_NOT_ALLOWED);
                    assertThat(failure.rejected()).containsExactly(
                            "https://example.com/a.png", "/images/b.png", "media:not-a-uuid");
                });
        verify(media, never()).refsOf(anyCollection());
    }

    @Test
    void requireUsable_ShouldListTheMissingIds_WhenSomeImagesAreNotInTheLibrary() {
        when(media.refsOf(anyCollection())).thenReturn(Map.of(FIRST, mock(MediaRef.class)));

        assertThatThrownBy(() -> service.requireUsable("""
                ![a](media:11111111-1111-1111-1111-111111111111)

                ![b](media:22222222-2222-2222-2222-222222222222)
                """))
                .isInstanceOfSatisfying(ContentImageException.class, failure -> {
                    assertThat(failure.code()).isEqualTo(ContentFailureCode.BODY_MEDIA_NOT_FOUND);
                    assertThat(failure.rejected())
                            .containsExactly("media:22222222-2222-2222-2222-222222222222");
                });
    }

    @Test
    void requireUsable_ShouldGiveNoImages_WhenTheTextHasNone() {
        when(media.refsOf(anyCollection())).thenReturn(Map.of());

        assertThat(service.requireUsable("Just text").mediaIds()).isEmpty();
        assertThat(service.requireUsable(null).mediaIds()).isEmpty();
    }

    @Test
    void requireDescribed_ShouldPass_WhenEveryImageHasAnAlt() {
        service.requireDescribed("""
                ![First](media:11111111-1111-1111-1111-111111111111)

                ![Second](media:22222222-2222-2222-2222-222222222222)
                """);
    }

    @Test
    void requireDescribed_ShouldPass_WhenTheTextHasNoImage() {
        service.requireDescribed("Just text");
        service.requireDescribed(null);
    }

    @Test
    void requireDescribed_ShouldNameTheFirstImageWithoutAlt_WhenAnAltIsMissing() {
        assertThatThrownBy(() -> service.requireDescribed("""
                ![First](media:11111111-1111-1111-1111-111111111111)

                ![](media:22222222-2222-2222-2222-222222222222)
                """))
                .isInstanceOfSatisfying(ContentOperationException.class, failure -> {
                    assertThat(failure.code()).isEqualTo(ContentFailureCode.CONTENT_IMAGE_ALT_REQUIRED);
                    assertThat(failure.getMessage()).contains("22222222-2222-2222-2222-222222222222");
                });
    }

    @Test
    void requireDescribed_ShouldTreatBlankAltAsMissing_WhenAltHasOnlySpaces() {
        assertThatThrownBy(() -> service.requireDescribed("![ ](media:11111111-1111-1111-1111-111111111111)"))
                .isInstanceOf(ContentOperationException.class);
    }

    @Test
    void replaceUsages_ShouldRefuse_WhenTheImagesWereNotMadeByRequireUsable() {
        BodyImages foreign = () -> Set.of(FIRST);

        assertThatThrownBy(() -> service.replaceUsages(UUID.randomUUID(), foreign))
                .isInstanceOf(IllegalArgumentException.class);
        verify(usages, never()).saveAll(anyCollection());
    }
}
