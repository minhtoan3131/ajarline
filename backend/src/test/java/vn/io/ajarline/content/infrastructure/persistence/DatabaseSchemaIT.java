package vn.io.ajarline.content.infrastructure.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(PostgreSqlTestConfiguration.class)
public class DatabaseSchemaIT {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void schema_ShouldContainOnlyCurrentTable_WhenMigrationCompletes() {
        List<String> tables = jdbcTemplate.queryForList("""
                SELECT table_name
                FROM information_schema.tables
                WHERE table_schema = 'public'
                AND table_type = 'BASE TABLE'
                ORDER BY table_name
                """, String.class);
        assertThat(tables).containsExactlyInAnyOrder(
                "flyway_schema_history",
                "content_item",
                "article",
                "topic",
                "content_topic",
                "series",
                "module",
                "module_article",
                "news",
                "retrieval_concept",
                "retrieval_concept_expression",
                "retrieval_vocabulary_state",
                "retrieval_entity",
                "retrieval_technical_expression",
                "retrieval_projection_job",
                "retrieval_passage",
                "media_asset",
                "media_deletion",
                "media_usage"
        );
    }

    @Test
    void schema_ShouldContainExpectedIndexes_WhenMigrationCompletes() {
        List<String> indexes = jdbcTemplate.queryForList("""
                SELECT indexname
                FROM pg_indexes
                WHERE schemaname = 'public'
                AND tablename IN ('content_item', 'article', 'topic', 'content_topic',
                                  'series', 'module', 'module_article', 'news')
                ORDER BY indexname
                """, String.class);
        assertThat(indexes).containsExactlyInAnyOrder(
                "ix_content_item_cover_media_id",
                "ix_topic_picture_media_id",
                "pk_content_item",
                "uk_content_item_type_slug",
                "pk_article",
                "pk_topic",
                "uk_topic_slug",
                "pk_content_topic",
                "ix_content_topic_topic_id_content_id",
                "pk_series",
                "pk_module",
                "uk_module_series_position",
                "pk_module_article",
                "uk_module_article_module_position",
                "pk_news"
        );
    }

    @Test
    void schema_ShouldContainProjectionIndexes_WhenMigrationCompletes() {
        List<String> indexes = jdbcTemplate.queryForList("""
                SELECT indexname
                FROM pg_indexes
                WHERE schemaname = 'public'
                AND tablename IN ('retrieval_entity', 'retrieval_technical_expression',
                                  'retrieval_projection_job', 'retrieval_passage')
                ORDER BY indexname
                """, String.class);
        assertThat(indexes).containsExactlyInAnyOrder(
                "pk_retrieval_entity",
                "ix_retrieval_entity_search_vector",
                "ix_retrieval_entity_code_vector",
                "ix_retrieval_entity_result_type",
                "pk_retrieval_technical_expression",
                "uk_retrieval_technical_expression_source",
                "ix_retrieval_technical_expression_normalized",
                "ix_retrieval_technical_expression_case_folded",
                "pk_retrieval_projection_job",
                "ix_retrieval_projection_job_pending",
                "ix_retrieval_projection_job_running",
                "ix_retrieval_projection_job_content_revision",
                "pk_retrieval_passage",
                "uk_retrieval_passage_revision_ordinal"
        );
    }

    @Test
    void bodyMarkdown_ShouldUsePostgreSqlText_WhenMigrationCompletes() {
        String dataType = jdbcTemplate.queryForObject("""
                SELECT data_type
                FROM information_schema.columns
                WHERE table_schema = 'public'
                AND table_name = 'article'
                AND column_name = 'body_markdown'
                """, String.class);
        assertThat(dataType).isEqualTo("text");
    }
}
