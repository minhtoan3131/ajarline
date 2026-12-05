package vn.io.ajarline.content.contract;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class CoverSelectionTest {

    private final UUID current = UUID.randomUUID();

    @Test
    void keep_ShouldKeepTheCurrentCoverAndChangeNothing_WhenItemHasACover() {
        CoverSelection selection = CoverSelection.keep();

        assertThat(selection.valueOver(current)).isEqualTo(current);
        assertThat(selection.changes(current)).isFalse();
    }

    @Test
    void keep_ShouldKeepNull_WhenItemHasNoCover() {
        CoverSelection selection = CoverSelection.keep();

        assertThat(selection.valueOver(null)).isNull();
        assertThat(selection.changes(null)).isFalse();
    }

    @Test
    void of_ShouldRemoveTheCover_WhenIdIsNullAndItemHasACover() {
        CoverSelection selection = CoverSelection.of(null);

        assertThat(selection.valueOver(current)).isNull();
        assertThat(selection.changes(current)).isTrue();
    }

    @Test
    void of_ShouldChangeNothing_WhenIdIsNullAndItemHasNoCover() {
        assertThat(CoverSelection.of(null).changes(null)).isFalse();
    }

    @Test
    void of_ShouldSetTheCover_WhenIdIsDifferent() {
        UUID other = UUID.randomUUID();
        CoverSelection selection = CoverSelection.of(other);

        assertThat(selection.valueOver(current)).isEqualTo(other);
        assertThat(selection.changes(current)).isTrue();
        assertThat(selection.changes(other)).isFalse();
    }
}
