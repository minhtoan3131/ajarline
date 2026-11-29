package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.support.ContentTestData;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

import javax.sql.DataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.support.TopicTestData.uuid;

class ProjectionBackfillMigrationIT {

    private static final UUID DRAFT_ARTICLE = uuid(1);
    private static final UUID PUBLISHED_ARTICLE = uuid(2);
    private static final UUID UNPUBLISHED_ARTICLE = uuid(3);
    private static final UUID NEWS = uuid(4);
    private static final UUID SERIES = uuid(5);
    private static final UUID MODULE = uuid(6);

    @Test
    void migrate_ShouldCreateOnePendingJobPerContent_WhenContentAlreadyExists() {
        try (PostgreSQLContainer postgres = PostgreSqlTestConfiguration.newContainer()) {
            postgres.start();
            DataSource dataSource = new DriverManagerDataSource(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            migrateTo(dataSource, "8");
            insertContentOfEveryType(jdbc);

            migrateTo(dataSource, "9");

            assertThat(count(jdbc, "SELECT count(*) FROM retrieval_projection_job")).isEqualTo(6);
            assertThat(count(jdbc, """
                    SELECT count(*)
                      FROM content_item item
                      JOIN retrieval_projection_job job
                        ON job.content_id = item.id
                       AND job.target_revision = item.revision
                     WHERE job.state = 'PENDING'
                       AND job.attempt_count = 0
                       AND job.available_at <= now()
                    """)).isEqualTo(6);
            assertThat(count(jdbc, """
                    SELECT count(*) FROM retrieval_projection_job WHERE target_revision = 5
                    """)).isEqualTo(1);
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

    private static void insertContentOfEveryType(JdbcTemplate jdbc) {
        ContentTestData.insertArticle(
                jdbc, DRAFT_ARTICLE, "draft", "Draft", PublicationStatus.DRAFT);
        ContentTestData.insertArticle(
                jdbc, PUBLISHED_ARTICLE, "published", "Published", PublicationStatus.PUBLISHED);
        ContentTestData.insertArticle(
                jdbc, UNPUBLISHED_ARTICLE, "unpublished", "Unpublished",
                PublicationStatus.UNPUBLISHED);
        NewsTestData.insertCompleteDraft(jdbc, NEWS, "a-news");
        LearningTestData.insertSeries(jdbc, SERIES, "a-series");
        LearningTestData.insertModule(jdbc, MODULE, "a-module", SERIES, 1);
        jdbc.update("UPDATE content_item SET revision = 5 WHERE id = ?", PUBLISHED_ARTICLE);
    }

    private static long count(JdbcTemplate jdbc, String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }
}
