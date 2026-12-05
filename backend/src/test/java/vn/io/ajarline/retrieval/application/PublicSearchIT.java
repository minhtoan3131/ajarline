package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.content.contract.ArticleEditor;
import vn.io.ajarline.content.contract.ContentRecordInput;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.NewsContentInput;
import vn.io.ajarline.content.contract.NewsCreator;
import vn.io.ajarline.content.contract.NewsSource;
import vn.io.ajarline.content.contract.TopicLabel;
import vn.io.ajarline.publication.contract.ContentPublisher;
import vn.io.ajarline.publication.contract.ContentUnpublisher;
import vn.io.ajarline.retrieval.contract.ConceptCreateInput;
import vn.io.ajarline.retrieval.contract.ConceptCreator;
import vn.io.ajarline.retrieval.contract.ConceptExpressionInput;
import vn.io.ajarline.retrieval.gate.RelevanceGate;
import vn.io.ajarline.retrieval.infrastructure.postgres.AliasVocabularyStore;
import vn.io.ajarline.retrieval.model.GateDecision;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionRunner;
import vn.io.ajarline.support.ProjectionTestData;
import vn.io.ajarline.support.RetrievalTestData;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static vn.io.ajarline.support.LearningTestData.ARTICLE_A1;
import static vn.io.ajarline.support.LearningTestData.ARTICLE_A3;
import static vn.io.ajarline.support.LearningTestData.ARTICLE_A4;
import static vn.io.ajarline.support.LearningTestData.ARTICLE_A5;
import static vn.io.ajarline.support.LearningTestData.ARTICLE_B1;
import static vn.io.ajarline.support.LearningTestData.ARTICLE_C1;
import static vn.io.ajarline.support.LearningTestData.ARTICLE_E;
import static vn.io.ajarline.support.LearningTestData.MODULE_A1;
import static vn.io.ajarline.support.LearningTestData.MODULE_A2;
import static vn.io.ajarline.support.LearningTestData.MODULE_C1;
import static vn.io.ajarline.support.LearningTestData.SERIES_A;
import static vn.io.ajarline.support.TopicTestData.insertTopic;
import static vn.io.ajarline.support.TopicTestData.uuid;

@SpringBootTest(properties = "ajarline.projection.worker.enabled=false")
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class PublicSearchIT {

    private static final Set<ContentType> ALL_TYPES = EnumSet.allOf(ContentType.class);

    @Autowired private SearchService searchService;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ArticleEditor articleEditor;
    @Autowired private NewsCreator newsCreator;
    @Autowired private ConceptCreator conceptCreator;
    @Autowired private ContentPublisher publisher;
    @Autowired private ContentUnpublisher unpublisher;
    @Autowired private ProjectionWorker worker;
    @Autowired private JdbcTemplate jdbc;

    @MockitoSpyBean private RelevanceGate gate;
    @MockitoSpyBean private AliasVocabularyStore vocabularyStore;

    @BeforeEach
    void resetDatabase() {
        deleteRows();
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM topic");
        RetrievalTestData.deleteAllConcepts(jdbc);
    }

    @Test
    void search_ShouldReturnOnlyPublicItems_WhenHiddenItemsMatchToo() {
        LearningTestData.insertStandardScenarios(jdbc);
        indexInsertedContent();

        // Every item of the standard scenarios has "fixture" in its summary.
        SearchOutcome outcome = search("fixture", ALL_TYPES, 0, 50);

        assertThat(ids(outcome)).containsExactlyInAnyOrder(
                SERIES_A, MODULE_A1, MODULE_A2, MODULE_C1,
                ARTICLE_A1, ARTICLE_A3, ARTICLE_A4, ARTICLE_A5,
                ARTICLE_B1, ARTICLE_C1, ARTICLE_E);
        assertThat(outcome.page().items())
                .filteredOn(entry -> entry.content().id().equals(ARTICLE_C1))
                .singleElement()
                .satisfies(entry -> {
                    assertThat(entry.content().context().series()).isNull();
                    assertThat(entry.content().context().module().id()).isEqualTo(MODULE_C1);
                });
    }

    @Test
    void search_ShouldReturnOnlyTheGivenTypes_WhenSeveralTypesMatch() {
        UUID article = publishedArticle("zebra-care", "Zebra care", "A body");
        UUID news = publishedNews("zebra-news", "Zebra news");
        index();

        assertThat(ids(search("zebra", Set.of(ContentType.NEWS), 0, 10)))
                .containsExactly(news);
        assertThat(ids(search("zebra", Set.of(ContentType.ARTICLE), 0, 10)))
                .containsExactly(article);
    }

    @Test
    void search_ShouldFillEveryPage_WhenADraftMatchesToo() {
        UUID first = publishedArticle("kotlin-one", "Kotlin one", "A body");
        UUID second = publishedArticle("kotlin-two", "Kotlin two", "A body");
        UUID third = publishedArticle("kotlin-three", "Kotlin three", "A body");
        draftArticle("kotlin-draft", "Kotlin draft", "A body");
        index();

        SearchOutcome firstPage = search("kotlin", ALL_TYPES, 0, 2);
        SearchOutcome secondPage = search("kotlin", ALL_TYPES, 1, 2);
        SearchOutcome afterLast = search("kotlin", ALL_TYPES, 5, 2);

        assertThat(firstPage.page().items()).hasSize(2);
        assertThat(firstPage.page().hasMore()).isTrue();
        assertThat(secondPage.page().items()).hasSize(1);
        assertThat(secondPage.page().hasMore()).isFalse();
        List<UUID> all = new ArrayList<>(ids(firstPage));
        all.addAll(ids(secondPage));
        assertThat(all).containsExactlyInAnyOrder(first, second, third);
        assertThat(afterLast.page().items()).isEmpty();
        assertThat(afterLast.page().noRelevantResult()).isFalse();
    }

    @Test
    void search_ShouldShowTheCurrentText_WhenTheSearchDataIsOld() {
        UUID id = publishedArticle("an-article", "Kafka guide", "A body");
        index();
        // Publishing raised the revision to 2. The worker does not run after this change.
        articleEditor.replace(id, 2, input("an-article", "Kafka handbook", "A body", List.of()));

        SearchOutcome outcome = search("guide");

        assertThat(ids(outcome)).containsExactly(id);
        assertThat(outcome.page().items().getFirst().content().title())
                .isEqualTo("Kafka handbook");
    }

    @Test
    void search_ShouldDropTheItem_WhenItIsUnpublishedAfterTheGate() {
        UUID id = publishedArticle("an-article", "Kafka guide", "A body");
        index();
        // The search has no open transaction here, so the change commits at once.
        doAnswer(invocation -> {
            Object decisions = invocation.callRealMethod();
            unpublisher.unpublish(id, 2);
            return decisions;
        }).when(gate).evaluate(any());

        SearchOutcome outcome = search("kafka");

        assertThat(outcome.page().items()).isEmpty();
        assertThat(outcome.page().noRelevantResult()).isTrue();
        assertThat(outcome.trace().droppedIds()).containsExactly(id);
    }

    @Test
    void search_ShouldNeverShowAWeakCandidate_WhenFewUnitsMatch() {
        UUID id = publishedArticle("alpha-beta", "alpha beta", "A body");
        index();

        SearchOutcome outcome = search("alpha gamma delta epsilon");

        assertThat(outcome.page().noRelevantResult()).isTrue();
        assertThat(outcome.trace().decisions()).singleElement().satisfies(decision -> {
            assertThat(decision.candidate().contentId()).isEqualTo(id);
            assertThat(decision.reason())
                    .isEqualTo(GateDecision.Reason.LOW_LEXICAL_QUALITY);
        });
    }

    @Test
    void search_ShouldFindTheItem_WhenTheQueryUsesAnAlias() {
        UUID id = publishedArticle("threads", "Bài một", "Nói về multithreading.");
        conceptCreator.create(new ConceptCreateInput(
                "multithreading", "Multithreading", null, true, List.of(
                new ConceptExpressionInput("đa luồng", "vi", true),
                new ConceptExpressionInput("multithreading", "en", true))));
        index();

        SearchOutcome outcome = search("đa luồng");

        assertThat(ids(outcome)).containsExactly(id);
        assertThat(outcome.trace().vocabularyVersion())
                .isEqualTo(RetrievalTestData.currentVersion(jdbc));
    }

    @Test
    void search_ShouldStillFindTypedWords_WhenTheVocabularyQueryFails() {
        UUID id = publishedArticle("an-article", "Kafka guide", "A body");
        index();
        // A real SQL error. It breaks the transaction of the vocabulary read only.
        doAnswer(invocation -> jdbc.queryForObject("SELECT 1 / 0", Long.class))
                .when(vocabularyStore).readVersion();

        SearchOutcome outcome = search("kafka");

        assertThat(ids(outcome)).containsExactly(id);
        assertThat(outcome.trace().aliasFailure()).isNotNull();
    }

    @ParameterizedTest(name = "[{index}] title=\"{0}\", query=\"{1}\"")
    @CsvSource({
            "Lập trình Java, lap trinh",
            "Lập trình Java, LẬP TRÌNH",
            "Đường đi, duong di"
    })
    void search_ShouldMatchWithOrWithoutAccents_WhenTheWordsAreTheSame(
            String title, String query) {
        UUID id = publishedArticle("an-article", title, "A body");
        index();

        assertThat(ids(search(query))).containsExactly(id);
    }

    @ParameterizedTest(name = "[{index}] query=\"{0}\"")
    @ValueSource(strings = {"?!", " - ", "a"})
    void search_ShouldReturnNoResult_WhenTheQueryHasNoMeaningfulWord(String query) {
        publishedArticle("an-article", "Anything", "A body");
        index();

        SearchOutcome outcome = search(query);

        assertThat(outcome.page().items()).isEmpty();
        assertThat(outcome.page().noRelevantResult()).isTrue();
    }

    @Test
    void search_ShouldReadTheQueryAsText_WhenItHasQueryOperators() {
        publishedArticle("an-article", "Anything", "A body");
        index();

        search("it's 100% \\ ) ( [ ] $1 & | ! : * ; DROP TABLE content_item");

        assertThat(jdbc.queryForObject("SELECT count(*) FROM content_item", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void search_ShouldAddTheTopics_WhenAnItemHasTopics() {
        insertTopic(jdbc, uuid(50), "animals", "Animals", true);
        UUID id = articleCreator.create(
                input("zebra-care", "Zebra care", "A body", List.of(uuid(50)))).id();
        publisher.publish(id, 1);
        index();

        assertThat(search("zebra").page().items().getFirst().topics())
                .extracting(TopicLabel::slug).containsExactly("animals");
    }

    private SearchOutcome search(String query) {
        return search(query, ALL_TYPES, 0, 10);
    }

    private SearchOutcome search(String query, Set<ContentType> types, int page, int size) {
        return searchService.search(
                new SearchRequest("test-request", query, types, page, size));
    }

    private void index() {
        ProjectionRunner.runAll(worker, jdbc);
    }

    /** Rows inserted with SQL have no job, so one is added for each of them. */
    private void indexInsertedContent() {
        jdbc.queryForList("SELECT id FROM content_item", UUID.class)
                .forEach(id -> ProjectionTestData.insertPendingJob(jdbc, id, Instant.EPOCH));
        index();
    }

    private UUID draftArticle(String slug, String title, String body) {
        return articleCreator.create(input(slug, title, body, List.of())).id();
    }

    private UUID publishedArticle(String slug, String title, String body) {
        UUID id = draftArticle(slug, title, body);
        publisher.publish(id, 1);
        return id;
    }

    private UUID publishedNews(String slug, String title) {
        UUID id = newsCreator.create(new NewsContentInput(
                new ContentRecordInput(title, slug, "A summary", List.of(), vn.io.ajarline.content.contract.CoverSelection.keep()),
                "A body",
                new NewsSource("Fixture source", "https://example.com/story",
                        Instant.parse("2026-10-01T00:00:00Z"))))
                .record().id();
        publisher.publish(id, 1);
        return id;
    }

    private static ArticleContentInput input(
            String slug, String title, String body, List<UUID> topicIds) {
        return new ArticleContentInput(title, slug, "A summary", body, topicIds);
    }

    private static List<UUID> ids(SearchOutcome outcome) {
        return outcome.page().items().stream().map(entry -> entry.content().id()).toList();
    }
}
