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
import vn.io.ajarline.content.contract.ContentRecordInput;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.NewsContentInput;
import vn.io.ajarline.content.contract.NewsCreator;
import vn.io.ajarline.content.contract.NewsSource;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.retrieval.lexical.LexicalEvidenceAggregator;
import vn.io.ajarline.retrieval.lexical.LexicalRankingPolicy;
import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.FtsHit;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.query.AliasExpander;
import vn.io.ajarline.retrieval.query.AliasVocabulary;
import vn.io.ajarline.retrieval.query.QueryAnalysis;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.retrieval.query.SearchProbes;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionRunner;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class LexicalCandidateServiceIT {

    private static final AliasVocabulary NO_ALIAS = new AliasVocabulary(1, List.of());

    @Autowired private LexicalCandidateService candidates;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private NewsCreator newsCreator;
    @Autowired private ContentPublisher publisher;
    @Autowired private ProjectionWorker worker;
    @Autowired private JdbcTemplate jdbc;

    private final QueryAnalyzer analyzer = new QueryAnalyzer(
            new TechnicalExpressionExtractor(),
            RetrievalConfig.current().lowInformationWords());

    @BeforeEach
    void resetDatabase() {
        deleteRows();
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void find_ShouldSearchOnlyPublicItemsOfAskedTypes_WhenAliasAndExactMatch() {
        UUID article = publishedArticle("an-article", "Dùng @Async", "Nội dung.");
        UUID news = publishedNews("a-news", "Tin về @Async");
        draftArticle("a-draft", "Nháp @Async", "Nội dung.");
        ProjectionRunner.runAll(worker, jdbc);
        AliasVocabulary vocabulary = new AliasVocabulary(1, List.of(new AliasVocabulary.Concept(
                UUID.randomUUID(),
                List.of(
                        new AliasVocabulary.Expression("đa luồng", "đa luồng", true),
                        new AliasVocabulary.Expression("@Async", "@async", true)))));
        SearchProbes probes = probesOf("đa luồng", vocabulary);

        LexicalCandidateService.Hits articles =
                candidates.find(probes, Set.of(ContentType.ARTICLE));
        LexicalCandidateService.Hits newsOnly =
                candidates.find(probes, Set.of(ContentType.NEWS));

        assertThat(articles.ftsHits()).extracting(FtsHit::contentId).containsOnly(article);
        assertThat(articles.exactHits()).extracting(ExactHit::contentId).containsOnly(article);
        assertThat(newsOnly.ftsHits()).extracting(FtsHit::contentId).containsOnly(news);
        assertThat(newsOnly.exactHits()).extracting(ExactHit::contentId).containsOnly(news);
    }

    @Test
    void find_ShouldKeepPublicItemAfterTheCut_WhenDraftsMatchBetter() {
        draftArticle("first-draft", "Kafka streams", "Nội dung.");
        draftArticle("second-draft", "Kafka streams", "Nội dung.");
        UUID published = publishedArticle("published", "Kafka guide", "Nội dung.");
        ProjectionRunner.runAll(worker, jdbc);

        List<UUID> kept = bestCandidates("kafka streams", 1);

        assertThat(kept).containsExactly(published);
    }

    @Test
    void find_ShouldRankExactAndFullTextTogether_WhenOnlyOneCandidateIsKept() {
        UUID oneUnit = publishedArticle("first", "Bài một", "Phần này nói về học tập.");
        UUID bothUnits = publishedArticle("second", "Bài hai", "Cùng học C++ nhé.");
        publishedArticle("third", "Bài ba", "Xem mục c) ở trên.");
        ProjectionRunner.runAll(worker, jdbc);

        LexicalCandidateService.Hits hits =
                candidates.find(probesOf("học C++", NO_ALIAS), Set.of(ContentType.ARTICLE));

        assertThat(hits.ftsHits()).extracting(FtsHit::contentId)
                .containsOnly(oneUnit, bothUnits);
        assertThat(hits.exactHits()).extracting(ExactHit::contentId)
                .containsOnly(bothUnits);
        assertThat(bestCandidates("học C++", 1)).containsExactly(bothUnits);
    }

    @Test
    void find_ShouldReturnNoHit_WhenNoItemOfTheTypeIsPublic() {
        publishedArticle("an-article", "Kafka guide", "Nội dung.");
        ProjectionRunner.runAll(worker, jdbc);

        LexicalCandidateService.Hits hits =
                candidates.find(probesOf("kafka", NO_ALIAS), Set.of(ContentType.SERIES));

        assertThat(hits.ftsHits()).isEmpty();
        assertThat(hits.exactHits()).isEmpty();
    }

    /** Runs the real aggregation and ranking on the hits, with a small candidate limit. */
    private List<UUID> bestCandidates(String query, int limit) {
        QueryAnalysis analysis = analyzer.analyze(query);
        LexicalCandidateService.Hits hits = candidates.find(
                probesOf(query, NO_ALIAS), Set.of(ContentType.ARTICLE));
        RetrievalConfig current = RetrievalConfig.current();
        LexicalRankingPolicy ranking = new LexicalRankingPolicy(new RetrievalConfig(
                current.version(), limit, current.lexicalQualityThreshold(),
                current.semanticCandidateLimit(), current.semanticSimilarityThreshold(),
                current.rrfK(), current.lexicalRrfWeight(), current.semanticRrfWeight(),
                current.combinedLexicalFloor(), current.combinedSemanticFloor(),
                current.combinedThreshold(),
                current.lowInformationWords(), current.genericTechnicalExpressions(),
                current.ranking()));
        return ranking
                .rankAndCut(new LexicalEvidenceAggregator().aggregate(
                        analysis.units().size(), hits.ftsHits(), hits.exactHits()))
                .stream()
                .map(RetrievalCandidate::contentId)
                .toList();
    }

    private SearchProbes probesOf(String query, AliasVocabulary vocabulary) {
        QueryAnalysis analysis = analyzer.analyze(query);
        return SearchProbes.from(analysis, new AliasExpander().expand(analysis, vocabulary));
    }

    private UUID draftArticle(String slug, String title, String body) {
        return articleCreator.create(
                new ArticleContentInput(title, slug, "A summary", body, List.of())).id();
    }

    private UUID publishedArticle(String slug, String title, String body) {
        UUID id = draftArticle(slug, title, body);
        publisher.publish(id, 1);
        return id;
    }

    private UUID publishedNews(String slug, String title) {
        UUID id = newsCreator.create(new NewsContentInput(
                new ContentRecordInput(title, slug, "A summary", List.of()),
                "Nội dung.",
                new NewsSource("Fixture source", "https://example.com/story",
                        Instant.parse("2026-10-01T00:00:00Z"))))
                .record().id();
        publisher.publish(id, 1);
        return id;
    }
}
