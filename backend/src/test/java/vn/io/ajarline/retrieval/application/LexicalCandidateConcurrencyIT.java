package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.content.contract.ArticleEditor;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.retrieval.infrastructure.postgres.LexicalSearchStore;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.retrieval.query.SearchProbes;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionRunner;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class LexicalCandidateConcurrencyIT {

    @Autowired private LexicalCandidateService candidates;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ArticleEditor articleEditor;
    @Autowired private ContentPublisher publisher;
    @Autowired private ProjectionWorker worker;
    @Autowired private JdbcTemplate jdbc;

    @MockitoSpyBean private LexicalSearchStore store;

    @BeforeEach
    void resetDatabase() {
        deleteRows();
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void find_ShouldReadOneIndexState_WhenWorkerActivatesBetweenQueries() {
        UUID id = articleCreator.create(article("Dùng `@Async` ở đây.")).id();
        publisher.publish(id, 1);
        ProjectionRunner.runAll(worker, jdbc);
        SearchProbes probes = SearchProbes.from(
                new QueryAnalyzer(
                        new TechnicalExpressionExtractor(),
                        RetrievalConfig.current().lowInformationWords())
                        .analyze("@Async"),
                List.of());
        doAnswer(invocation -> {
            Object hits = invocation.callRealMethod();
            // A new thread has no transaction, so the new data commits while the
            // search is still open.
            CompletableFuture.runAsync(() -> replaceAndIndex(id, "Không còn gì."))
                    .get(15, TimeUnit.SECONDS);
            return hits;
        }).doCallRealMethod().when(store).findFtsHits(any(), any());

        LexicalCandidateService.Hits during =
                candidates.find(probes, Set.of(ContentType.ARTICLE));
        LexicalCandidateService.Hits after =
                candidates.find(probes, Set.of(ContentType.ARTICLE));

        assertThat(during.ftsHits()).isNotEmpty();
        assertThat(during.exactHits()).isNotEmpty();
        assertThat(after.ftsHits()).isEmpty();
        assertThat(after.exactHits()).isEmpty();
    }

    private void replaceAndIndex(UUID id, String body) {
        // Publishing raised the revision to 2.
        articleEditor.replace(id, 2, article(body));
        ProjectionRunner.runAll(worker, jdbc);
    }

    private static ArticleContentInput article(String body) {
        return new ArticleContentInput("A title", "an-article", "A summary", body, List.of());
    }
}
