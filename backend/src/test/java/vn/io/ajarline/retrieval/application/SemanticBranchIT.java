package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.content.contract.ContentRecordInput;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.NewsContentInput;
import vn.io.ajarline.content.contract.NewsCreator;
import vn.io.ajarline.content.contract.NewsSource;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.retrieval.infrastructure.postgres.SemanticSearchStore;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.retrieval.query.QueryAnalysis;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.FakeEmbeddingService;
import vn.io.ajarline.support.FakeEmbeddingTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionRunner;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static vn.io.ajarline.support.PassageTestData.MODEL;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        FakeEmbeddingTestConfiguration.class})
class SemanticBranchIT {

    @Autowired private SemanticBranch branch;
    @Autowired private QueryAnalyzer analyzer;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private NewsCreator newsCreator;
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
    void run_ShouldEmbedOutsideTransaction_WhenModelIsAvailable() {
        UUID id = publishedArticle("an-article");
        index();
        QueryAnalysis analysis = analyzer.analyze("giao   dịch là gì?");

        SemanticBranch.Result result = run(analysis);

        assertThat(embeddings.wasCalledInTransaction()).isFalse();
        assertThat(embeddings.lastQuery()).isEqualTo(analysis.normalized());
        assertThat(result.embeddingModel()).isEqualTo(MODEL);
        assertThat(result.candidates()).extracting(RetrievalCandidate::contentId)
                .containsExactly(id);
    }

    @Test
    void run_ShouldReturnOnlyPublicItemsOfAskedTypes_WhenOtherItemsAreReady() {
        UUID published = publishedArticle("published");
        draftArticle("a-draft");
        publishedNews("a-news");
        index();

        SemanticBranch.Result result = run(analyzer.analyze("giao dịch"));

        assertThat(result.candidates()).extracting(RetrievalCandidate::contentId)
                .containsExactly(published);
    }

    @Test
    void run_ShouldNotEmbed_WhenModelIsUnavailable() {
        embeddings.makeUnavailable();

        assertThatThrownBy(() -> run(analyzer.analyze("giao dịch")))
                .isInstanceOfSatisfying(BranchUnavailableException.class,
                        failure -> assertThat(failure.reason())
                                .isEqualTo(BranchUnavailableException.MODEL_UNAVAILABLE));
        assertThat(embeddings.lastQuery()).isNull();
    }

    @Test
    void run_ShouldReportBranchUnavailable_WhenEmbeddingFails() {
        embeddings.failOnCall(1);

        assertThatThrownBy(() -> run(analyzer.analyze("giao dịch")))
                .isInstanceOf(BranchUnavailableException.class)
                .hasCauseInstanceOf(IllegalStateException.class);
    }

    @Test
    void run_ShouldReportBranchUnavailable_WhenPassagesCannotBeRead() {
        publishedArticle("an-article");
        DataAccessResourceFailureException failure =
                new DataAccessResourceFailureException("no database");
        doThrow(failure).when(store).findBest(any(), any(), any(), anyInt());

        assertThatThrownBy(() -> run(analyzer.analyze("giao dịch")))
                .isInstanceOf(BranchUnavailableException.class)
                .hasCause(failure);
    }

    private SemanticBranch.Result run(QueryAnalysis analysis) {
        return branch.run(
                new SearchRequest("a-request", analysis.raw(),
                        Set.of(ContentType.ARTICLE), 0, 10),
                analysis);
    }

    // The worker embeds passages with the same fake, so its calls are forgotten.
    private void index() {
        ProjectionRunner.runAll(worker, jdbc);
        embeddings.reset();
    }

    private UUID draftArticle(String slug) {
        return articleCreator.create(new ArticleContentInput(
                "A title", slug, "A summary", "A body", List.of())).id();
    }

    private UUID publishedArticle(String slug) {
        UUID id = draftArticle(slug);
        publisher.publish(id, 1);
        return id;
    }

    private void publishedNews(String slug) {
        UUID id = newsCreator.create(new NewsContentInput(
                new ContentRecordInput("A news title", slug, "A summary", List.of(), vn.io.ajarline.content.contract.CoverSelection.keep()),
                "A body",
                new NewsSource("Fixture source", "https://example.com/story",
                        Instant.parse("2026-10-01T00:00:00Z"))))
                .record().id();
        publisher.publish(id, 1);
    }
}
