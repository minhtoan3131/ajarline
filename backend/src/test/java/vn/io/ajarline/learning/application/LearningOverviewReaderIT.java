package vn.io.ajarline.learning.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.learning.contract.LearningOverviewReader;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.TopicTestData;

import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class LearningOverviewReaderIT {

    @Autowired private LearningOverviewReader reader;
    @Autowired private TransactionTemplate transaction;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void resetDatabase() {
        deleteRows();
        LearningTestData.insertStandardScenarios(jdbc);
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void overviewOf_ShouldReturnOwnOverview_WhenSeriesOrModuleExists() {
        assertThat(inTransaction(
                () -> reader.seriesOverviewOf(LearningTestData.SERIES_A)))
                .isEqualTo("# Series A");
        assertThat(inTransaction(
                () -> reader.moduleOverviewOf(LearningTestData.MODULE_A1)))
                .isEqualTo("# Module A1");
    }

    @Test
    void seriesOverviewOf_ShouldReturnNull_WhenDraftHasNoOverview() {
        UUID id = TopicTestData.uuid(4001);
        LearningTestData.insertSeries(jdbc, id, "empty", PublicationStatus.DRAFT, null);

        assertThat(inTransaction(() -> reader.seriesOverviewOf(id))).isNull();
    }

    @Test
    void overviewOf_ShouldFail_WhenSubtypeRowIsMissing() {
        UUID unknown = TopicTestData.uuid(9999);

        assertThatThrownBy(() -> inTransaction(() -> reader.seriesOverviewOf(unknown)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> inTransaction(() -> reader.moduleOverviewOf(unknown)))
                .isInstanceOf(IllegalStateException.class);
    }

    private <T> T inTransaction(Supplier<T> work) {
        return transaction.execute(status -> work.get());
    }
}
