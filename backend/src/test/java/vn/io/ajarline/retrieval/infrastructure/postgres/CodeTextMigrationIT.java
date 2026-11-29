package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.support.ContentTestData;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

import javax.sql.DataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.support.TopicTestData.uuid;

class CodeTextMigrationIT {

    private static final UUID PUBLISHED_ARTICLE = uuid(1);
    private static final UUID DRAFT_ARTICLE = uuid(2);
    private static final UUID NEWS = uuid(3);

    @Test
    void migrate_ShouldCreateRebuildJobPerContent_WhenContentWasAlreadyIndexed() {
        try (PostgreSQLContainer postgres = PostgreSqlTestConfiguration.newContainer()) {
            postgres.start();
            DataSource dataSource = dataSourceOf(postgres);
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            migrateTo(dataSource, "9");
            insertContent(jdbc);
            insertCompletedJob(jdbc, PUBLISHED_ARTICLE);

            migrateTo(dataSource, "10");

            assertThat(count(jdbc, """
                    SELECT count(*)
                      FROM content_item item
                      JOIN retrieval_projection_job job
                        ON job.content_id = item.id
                       AND job.target_revision = item.revision
                     WHERE job.state = 'PENDING'
                       AND job.attempt_count = 0
                       AND job.available_at <= now()
                    """)).isEqualTo(3);
            assertThat(count(jdbc, "SELECT count(*) FROM retrieval_projection_job"))
                    .isEqualTo(4);
        }
    }

    @Test
    void migrate_ShouldKeepOldSearchDataWithEmptyCodeText_WhenRowAlreadyExists() {
        try (PostgreSQLContainer postgres = PostgreSqlTestConfiguration.newContainer()) {
            postgres.start();
            DataSource dataSource = dataSourceOf(postgres);
            JdbcTemplate jdbc = new JdbcTemplate(dataSource);
            migrateTo(dataSource, "9");
            insertContent(jdbc);
            insertOldSearchData(jdbc, PUBLISHED_ARTICLE);

            migrateTo(dataSource, "10");

            assertThat(count(jdbc, """
                    SELECT count(*) FROM retrieval_entity
                     WHERE lexical_text_d = 'OrderRepository'
                       AND lexical_text_code = ''
                       AND code_vector = ''::tsvector
                    """)).isEqualTo(1);
        }
    }

    private static DataSource dataSourceOf(PostgreSQLContainer postgres) {
        return new DriverManagerDataSource(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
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
                jdbc, PUBLISHED_ARTICLE, "published", "Published", PublicationStatus.PUBLISHED);
        ContentTestData.insertArticle(
                jdbc, DRAFT_ARTICLE, "draft", "Draft", PublicationStatus.DRAFT);
        NewsTestData.insertCompleteDraft(jdbc, NEWS, "a-news");
        jdbc.update("UPDATE content_item SET revision = 5 WHERE id = ?", PUBLISHED_ARTICLE);
    }

    private static void insertCompletedJob(JdbcTemplate jdbc, UUID contentId) {
        jdbc.update("""
                INSERT INTO retrieval_projection_job
                    (id, content_id, target_revision, state, attempt_count,
                     available_at, created_at, lexical_activated_at, finished_at)
                VALUES (gen_random_uuid(), ?, 5, 'COMPLETED', 1, now(), now(), now(), now())
                """, contentId);
    }

    private static void insertOldSearchData(JdbcTemplate jdbc, UUID contentId) {
        jdbc.update("""
                INSERT INTO retrieval_entity
                    (content_id, result_type, source_revision, projection_version,
                     title_snapshot, summary_snapshot,
                     lexical_text_a, lexical_text_b, lexical_text_c, lexical_text_d,
                     search_vector, semantic_state, activated_at, updated_at)
                VALUES (?, 'ARTICLE', 5, 1, 'Published', '',
                        'Published', '', '', 'OrderRepository',
                        to_tsvector('simple', 'Published OrderRepository'),
                        'PENDING', now(), now())
                """, contentId);
    }

    private static long count(JdbcTemplate jdbc, String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }
}
