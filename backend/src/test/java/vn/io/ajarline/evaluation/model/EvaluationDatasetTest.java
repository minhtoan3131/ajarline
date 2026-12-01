package vn.io.ajarline.evaluation.model;

import org.junit.jupiter.api.Test;
import vn.io.ajarline.content.contract.ContentType;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EvaluationDatasetTest {

    private static final String CHECKSUM = "f".repeat(64);
    private static final UUID CONTENT = new UUID(0, 1);

    private final EvaluationDataset dataset = new EvaluationDataset(3, CHECKSUM, List.of(
            exactCase("a-case", false),
            exactCase("b-case", true),
            noResultCase("c-case", true),
            exactCase("d-case", false)));

    @Test
    void select_ShouldKeepEveryCase_WhenTheSplitIsAll() {
        assertThat(ids(dataset.select(DatasetSplit.ALL)))
                .containsExactly("a-case", "b-case", "c-case", "d-case");
    }

    @Test
    void select_ShouldDropTheHeldOutCases_WhenTheSplitIsTune() {
        assertThat(ids(dataset.select(DatasetSplit.TUNE))).containsExactly("a-case", "d-case");
    }

    @Test
    void select_ShouldKeepOnlyTheHeldOutCases_WhenTheSplitIsHoldout() {
        assertThat(ids(dataset.select(DatasetSplit.HOLDOUT))).containsExactly("b-case", "c-case");
    }

    @Test
    void select_ShouldNotPutACaseInBothTuneAndHoldout() {
        List<String> tune = ids(dataset.select(DatasetSplit.TUNE));
        List<String> holdout = ids(dataset.select(DatasetSplit.HOLDOUT));

        assertThat(tune).doesNotContainAnyElementsOf(holdout);
        assertThat(tune.size() + holdout.size()).isEqualTo(dataset.cases().size());
    }

    @Test
    void select_ShouldKeepTheRevisionAndTheChecksum_WhenASplitIsChosen() {
        EvaluationDataset tune = dataset.select(DatasetSplit.TUNE);

        assertThat(tune.revision()).isEqualTo(3);
        assertThat(tune.corpusChecksum()).isEqualTo(CHECKSUM);
    }

    @Test
    void select_ShouldThrow_WhenNoCaseIsInTheSplit() {
        EvaluationDataset noHoldout = new EvaluationDataset(
                1, CHECKSUM, List.of(exactCase("a-case", false)));

        assertThatThrownBy(() -> noHoldout.select(DatasetSplit.HOLDOUT))
                .isInstanceOfSatisfying(DatasetException.class,
                        failure -> assertThat(failure.field()).isEqualTo("split"));
    }

    private static List<String> ids(EvaluationDataset selected) {
        return selected.cases().stream().map(EvaluationCase::id).toList();
    }

    private static EvaluationCase exactCase(String id, boolean holdout) {
        return new EvaluationCase(id, "a query", Set.of(ContentType.ARTICLE),
                QueryFamily.EXACT, List.of(new Judgment(CONTENT, Relevance.ACCEPTABLE)),
                List.of(), false, holdout);
    }

    private static EvaluationCase noResultCase(String id, boolean holdout) {
        return new EvaluationCase(id, "a query", Set.of(ContentType.ARTICLE),
                QueryFamily.NO_RESULT, List.of(), List.of(), true, holdout);
    }
}
