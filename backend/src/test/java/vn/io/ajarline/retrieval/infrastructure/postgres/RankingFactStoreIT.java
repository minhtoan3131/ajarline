package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.retrieval.projection.LexicalDocument;
import vn.io.ajarline.support.ContentTestData;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.TopicTestData;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

@SpringBootTest(properties = "ajarline.projection.worker.enabled=false")
@Import(PostgreSqlTestConfiguration.class)
class RankingFactStoreIT {

    private static final Instant NOW = Instant.parse("2026-11-30T00:00:00Z");
    private static final Instant PUBLISHED_AT = Instant.parse("2026-11-01T08:30:00Z");
    private static final UUID DATED = TopicTestData.uuid(5301);
    private static final UUID UNDATED = TopicTestData.uuid(5302);
    private static final UUID NOT_ASKED = TopicTestData.uuid(5303);
    private static final UUID UNKNOWN = TopicTestData.uuid(5399);

    @Autowired private RankingFactStore store;
    @Autowired private LexicalProjectionStore lexicalStore;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void resetDatabase() {
        deleteRows();
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void findFreshness_ShouldReturnOnlyAskedItemsThatHaveATime_WhenItemsDiffer() {
        NewsTestData.insertCompleteDraft(jdbc, DATED, "dated-news");
        activate(DATED, ContentType.NEWS, PUBLISHED_AT);
        NewsTestData.insertCompleteDraft(jdbc, NOT_ASKED, "other-news");
        activate(NOT_ASKED, ContentType.NEWS, PUBLISHED_AT);
        ContentTestData.insertArticle(
                jdbc, UNDATED, "an-article", "A title", PublicationStatus.DRAFT);
        activate(UNDATED, ContentType.ARTICLE, null);

        Map<UUID, Instant> freshness =
                store.findFreshness(List.of(DATED, UNDATED, UNKNOWN));

        assertThat(freshness).containsOnly(entry(DATED, PUBLISHED_AT));
    }

    @Test
    void findFreshness_ShouldReturnNothing_WhenNoIdIsGiven() {
        assertThat(store.findFreshness(List.of())).isEmpty();
    }

    private void activate(UUID id, ContentType type, Instant freshnessAt) {
        lexicalStore.upsertEntity(id, 1, 3,
                new LexicalDocument(type, "A title", "", "A title",
                        "", "", "", "", freshnessAt, List.of()),
                NOW);
    }
}
