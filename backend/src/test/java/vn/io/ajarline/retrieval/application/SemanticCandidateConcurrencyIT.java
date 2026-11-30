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
import vn.io.ajarline.retrieval.infrastructure.postgres.SemanticSearchStore;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.FakeEmbeddingService;
import vn.io.ajarline.support.FakeEmbeddingTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionRunner;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static vn.io.ajarline.support.PassageTestData.MODEL;
import static vn.io.ajarline.support.PassageTestData.unitEmbedding;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        FakeEmbeddingTestConfiguration.class})
class SemanticCandidateConcurrencyIT {

    @Autowired private SemanticCandidateService candidates;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ArticleEditor articleEditor;
    @Autowired private ContentPublisher publisher;
    @Autowired private ProjectionWorker worker;
    @Autowired private FakeEmbeddingService embeddings;
    @Autowired private JdbcTemplate jdbc;

    @MockitoSpyBean private SemanticSearchStore store;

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
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void find_ShouldReadOneState_WhenWorkerActivatesBetweenQueries() {
        UUID id = articleCreator.create(article("Old body")).id();
        publisher.publish(id, 1);
        ProjectionRunner.runAll(worker, jdbc);
        doAnswer(invocation -> {
            // The public ids are already read. A new thread has no transaction, so the
            // new passages commit while the search is still open.
            CompletableFuture.runAsync(() -> replaceAndIndex(id, "New body"))
                    .get(15, TimeUnit.SECONDS);
            return invocation.callRealMethod();
        }).doCallRealMethod().when(store).findBest(any(), any(), any(), anyInt());

        List<RetrievalCandidate> during = find();
        List<RetrievalCandidate> after = find();

        assertThat(during)
                .extracting(RetrievalCandidate::contentId,
                        candidate -> candidate.semantic().sourceRevision())
                .containsExactly(tuple(id, 2L));
        assertThat(after)
                .extracting(RetrievalCandidate::contentId,
                        candidate -> candidate.semantic().sourceRevision())
                .containsExactly(tuple(id, 3L));
    }

    private List<RetrievalCandidate> find() {
        return candidates.find(unitEmbedding(0), MODEL, Set.of(ContentType.ARTICLE));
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
