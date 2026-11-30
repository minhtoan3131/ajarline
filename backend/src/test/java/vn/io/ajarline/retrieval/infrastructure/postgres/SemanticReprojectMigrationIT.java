package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.support.ContentTestData;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionTestData;

import javax.sql.DataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.support.TopicTestData.uuid;

class SemanticReprojectMigrationIT {

    private static final UUID CHANGED_ARTICLE = uuid(1);
    private static final UUID SERIES = uuid(2);
    private static final UUID ARTICLE_WITHOUT_SEARCH_DATA = uuid(3);

    @Test
    void migrate_ShouldQueueCurrentRevision_WhenContentHasSearchData() {
        try (PostgreSQLContainer postgres = PostgreSqlTestConfiguration.newContainer()) {
            postgres.start();
            DataSource dataSource = new DriverManagerDataSource(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            migrateTo(dataSource, "10");
            insertContent(jdbc);

            migrateTo(dataSource, "12");

            assertThat(count(jdbc, "SELECT count(*) FROM retrieval_projection_job")).isEqualTo(2);
            assertThat(count(jdbc, """
                    SELECT count(*)
                      FROM content_item item
                      JOIN retrieval_projection_job job
                        ON job.content_id = item.id
                       AND job.target_revision = item.revision
                     WHERE job.state = 'PENDING'
                       AND job.attempt_count = 0
                       AND job.available_at <= now()
                    """)).isEqualTo(2);
            assertThat(jdbc.queryForObject("""
                    SELECT target_revision FROM retrieval_projection_job WHERE content_id = ?
                    """, Long.class, CHANGED_ARTICLE)).isEqualTo(5);
        }
    }

    private static void migrateTo(DataSource dataSource, String version) {
        Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .target(version)
                .load()
                .migrate();
    }

    private static void insertContent(JdbcTemplate jdbc) {
        ContentTestData.insertArticle(
                jdbc, CHANGED_ARTICLE, "changed", "Changed", PublicationStatus.PUBLISHED);
        jdbc.update("UPDATE content_item SET revision = 5 WHERE id = ?", CHANGED_ARTICLE);
        // The search data is older than the content.
        ProjectionTestData.insertSearchData(jdbc, CHANGED_ARTICLE, 4, "PENDING");
        LearningTestData.insertSeries(jdbc, SERIES, "a-series");
        ProjectionTestData.insertSearchData(jdbc, SERIES, 1, "PENDING");
        ContentTestData.insertArticle(jdbc, ARTICLE_WITHOUT_SEARCH_DATA, "new", "New",
                PublicationStatus.DRAFT);
    }

    private static long count(JdbcTemplate jdbc, String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }
}
