package vn.io.ajarline.content.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class MediaReferenceTest {

    private static final UUID ID = UUID.fromString("0a1b2c3d-1111-2222-3333-444455556666");

    @Test
    void parse_ShouldGiveTheId_WhenSourceIsMediaAndAUuid() {
        assertThat(MediaReference.parse("media:" + ID)).contains(ID);
    }

    @Test
    void parse_ShouldAcceptAnyLetterCase_WhenSchemeAndIdUseCapitals() {
        assertThat(MediaReference.parse("MEDIA:" + ID.toString().toUpperCase())).contains(ID);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {
            "",
            "media:",
            "media:1-1-1-1-1",
            "media:not-a-uuid",
            "media:0a1b2c3d-1111-2222-3333-44445555666",
            "media:0a1b2c3d-1111-2222-3333-444455556666 ",
            " media:0a1b2c3d-1111-2222-3333-444455556666",
            "https://example.com/a.png",
            "/images/a.png",
            "0a1b2c3d-1111-2222-3333-444455556666"})
    void parse_ShouldGiveNothing_WhenSourceIsNotMediaWithAFullUuid(String source) {
        assertThat(MediaReference.parse(source)).isEmpty();
    }

    @Test
    void sourceOf_ShouldWriteTheIdInLowerCase() {
        assertThat(MediaReference.sourceOf(ID)).isEqualTo("media:0a1b2c3d-1111-2222-3333-444455556666");
    }
}
