package vn.io.ajarline.retrieval.ranking;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.io.ajarline.retrieval.model.Adjustment;
import vn.io.ajarline.retrieval.model.RankingRuleName;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.model.SemanticEvidence;
import vn.io.ajarline.retrieval.query.QuerySignal;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class FreshnessRuleTest {

    private static final Instant NOW = Instant.parse("2026-11-30T00:00:00Z");
    private static final UUID ID = new UUID(0, 1);
    private static final RetrievalCandidate CANDIDATE =
            RetrievalCandidate.semantic(ID, new SemanticEvidence(0, 1, 0.9));
    private static final List<QuerySignal> TIME =
            List.of(new QuerySignal(QuerySignal.Type.TIME, "mới"));

    private final FreshnessRule rule = new FreshnessRule(RetrievalConfig.current());

    // 360 hours are 15 days, half of one half-life.
    @ParameterizedTest
    @CsvSource({
            "0,    0.15",
            "360,  0.10606601717798213",
            "720,  0.075",
            "1440, 0.0375",
            "-240, 0.15"
    })
    void adjust_ShouldHalveWithEachHalfLife_WhenItemGetsOlder(long ageHours, double value) {
        Optional<Adjustment> adjustment =
                rule.adjust(CANDIDATE, aged(TIME, Duration.ofHours(ageHours)));

        assertThat(adjustment).hasValueSatisfying(found -> {
            assertThat(found.rule()).isEqualTo(RankingRuleName.FRESHNESS);
            assertThat(found.value()).isCloseTo(value, within(1e-12));
        });
    }

    @Test
    void adjust_ShouldDescribeTheAge_WhenItAddsAValue() {
        assertThat(rule.adjust(CANDIDATE, aged(TIME, Duration.ofDays(12))))
                .map(Adjustment::evidence)
                .contains("age 12d");
    }

    @Test
    void adjust_ShouldAddNothing_WhenItemIsExtremelyOld() {
        assertThat(rule.adjust(CANDIDATE, aged(TIME, Duration.ofDays(100_000))))
                .isEmpty();
    }

    @Test
    void adjust_ShouldAddNothing_WhenItemHasNoTime() {
        RankingContext context = RankingContext.forS5(TIME, Map.of(), Map.of(), NOW);

        assertThat(rule.adjust(CANDIDATE, context)).isEmpty();
    }

    @Test
    void adjust_ShouldAddNothing_WhenQueryDoesNotAskForNews() {
        assertThat(rule.adjust(CANDIDATE, aged(List.of(), Duration.ZERO))).isEmpty();
    }

    @Test
    void context_ShouldReject_WhenAnAgeHasNoStartingTime() {
        assertThatThrownBy(() -> RankingContext.forS5(
                TIME, Map.of(), Map.of(ID, NOW), null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static RankingContext aged(List<QuerySignal> signals, Duration age) {
        return RankingContext.forS5(signals, Map.of(), Map.of(ID, NOW.minus(age)), NOW);
    }
}
