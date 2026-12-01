package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.publication.contract.ContentUnpublisher;
import vn.io.ajarline.retrieval.contract.SearchPolicy;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.FakeEmbeddingService;
import vn.io.ajarline.support.FakeEmbeddingTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionRunner;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "ajarline.projection.worker.enabled=false")
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        FakeEmbeddingTestConfiguration.class})
class SimpleBranchIT {

    @Autowired private SearchService searchService;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ContentPublisher publisher;
    @Autowired private ContentUnpublisher unpublisher;
    @Autowired private ProjectionWorker worker;
    @Autowired private FakeEmbeddingService embeddings;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void resetDatabase() {
        deleteRows();
        embeddings.reset();
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void search_ShouldReturnItemsWithEveryWord_WhenPolicyIsS0() {
        UUID inTitle = publishedArticle("in-title", "Kafka retention", "A summary", "A body");
        UUID inBody = publishedArticle("in-body", "Broker notes", "A summary",
                "Kafka keeps data. The retention is set by time.");
        publishedArticle("one-word", "Kafka basics", "A summary", "A quiet body");
        ProjectionRunner.runAll(worker, jdbc);

        SearchOutcome outcome = search("kafka retention", EnumSet.allOf(ContentType.class));

        assertThat(outcome.degraded()).isFalse();
        assertThat(outcome.trace().policy()).isEqualTo("S0");
        assertThat(outcome.trace().decisions()).isEmpty();
        assertThat(ids(outcome)).containsExactlyInAnyOrder(inTitle, inBody);
    }

    @Test
    void search_ShouldMatchPartOfAWord_WhenPolicyIsS0() {
        UUID id = publishedArticle("long-word", "Kafka retention", "A summary", "A body");
        ProjectionRunner.runAll(worker, jdbc);

        SearchOutcome outcome = search("RETEN", EnumSet.allOf(ContentType.class));

        assertThat(ids(outcome)).containsExactly(id);
    }

    @Test
    void search_ShouldReturnNothing_WhenOneWordIsMissing() {
        publishedArticle("an-article", "Kafka retention", "A summary", "A body");
        ProjectionRunner.runAll(worker, jdbc);

        SearchOutcome outcome = search("kafka unknownword", EnumSet.allOf(ContentType.class));

        assertThat(outcome.page().noRelevantResult()).isTrue();
        assertThat(ids(outcome)).isEmpty();
    }

    @Test
    void search_ShouldNotReturnHiddenItems_WhenAnItemWasUnpublished() {
        UUID shown = publishedArticle("shown", "Kafka retention", "A summary", "A body");
        UUID hidden = publishedArticle("hidden", "Kafka retention", "A summary", "A body");
        ProjectionRunner.runAll(worker, jdbc);
        // The worker does not run again, so the search data of this item stays.
        unpublisher.unpublish(hidden, 2);

        SearchOutcome outcome = search("kafka retention", EnumSet.allOf(ContentType.class));

        assertThat(ids(outcome)).containsExactly(shown);
    }

    @Test
    void search_ShouldReturnNothing_WhenTheItemHasAnotherType() {
        publishedArticle("an-article", "Kafka retention", "A summary", "A body");
        ProjectionRunner.runAll(worker, jdbc);

        SearchOutcome outcome = search("kafka retention", EnumSet.of(ContentType.NEWS));

        assertThat(ids(outcome)).isEmpty();
    }

    @Test
    void search_ShouldReturnTheSameIdsInTheSameOrder_WhenRunTwice() {
        publishedArticle("first", "Kafka retention one", "A summary", "A body");
        publishedArticle("second", "Kafka retention two", "A summary", "A body");
        publishedArticle("third", "Kafka retention three", "A summary", "A body");
        ProjectionRunner.runAll(worker, jdbc);

        List<UUID> firstRun = ids(search("kafka retention", EnumSet.allOf(ContentType.class)));
        List<UUID> secondRun = ids(search("kafka retention", EnumSet.allOf(ContentType.class)));

        assertThat(firstRun).hasSize(3);
        assertThat(secondRun).containsExactlyElementsOf(firstRun);
    }

    private SearchOutcome search(String query, Set<ContentType> types) {
        return searchService.search(
                new SearchRequest("a-request", query, types, 0, 10), SearchPolicy.S0);
    }

    private UUID publishedArticle(String slug, String title, String summary, String body) {
        UUID id = articleCreator.create(new ArticleContentInput(
                title, slug, summary, body, List.of())).id();
        publisher.publish(id, 1);
        return id;
    }

    private static List<UUID> ids(SearchOutcome outcome) {
        return outcome.page().items().stream()
                .map(entry -> entry.content().id())
                .toList();
    }
}
