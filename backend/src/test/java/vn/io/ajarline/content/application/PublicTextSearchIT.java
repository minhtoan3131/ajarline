package vn.io.ajarline.content.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicSearchPage;
import vn.io.ajarline.content.contract.PublicTextSearch;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.content.contract.TopicLabel;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.NewsTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static vn.io.ajarline.content.contract.PublicationStatus.DRAFT;
import static vn.io.ajarline.content.contract.PublicationStatus.PUBLISHED;
import static vn.io.ajarline.content.contract.PublicationStatus.UNPUBLISHED;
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
import static vn.io.ajarline.support.TopicTestData.insertAssignment;
import static vn.io.ajarline.support.TopicTestData.insertTopic;
import static vn.io.ajarline.support.TopicTestData.uuid;

@SpringBootTest
@Import(PostgreSqlTestConfiguration.class)
class PublicTextSearchIT {

    private static final Set<ContentType> ALL_TYPES = EnumSet.allOf(ContentType.class);
    private static final OffsetDateTime BASE_TIME = OffsetDateTime.parse("2026-11-10T00:00:00Z");

    @Autowired
    private PublicTextSearch search;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void resetDatabase() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM topic");
    }

    @Test
    void search_ShouldReturnOnlyPublicItems_WhenHiddenItemsMatchToo() {
        LearningTestData.insertStandardScenarios(jdbc);
        addNews(901, "draft-news", DRAFT);
        addNews(902, "unpublished-news", UNPUBLISHED);
        addNews(903, "public-news", PUBLISHED);

        // Every item of the standard scenarios has "fixture" in its summary or title.
        PublicSearchPage page = search.search("fixture", ALL_TYPES, 0, 50);

        assertThat(ids(page)).containsExactlyInAnyOrder(
                SERIES_A, MODULE_A1, MODULE_A2, MODULE_C1,
                ARTICLE_A1, ARTICLE_A3, ARTICLE_A4, ARTICLE_C1, ARTICLE_A5, ARTICLE_B1, ARTICLE_E,
                uuid(903));
        assertThat(page.anyRelevant()).isTrue();
    }

    @Test
    void search_ShouldHideAParentThatIsNotPublic_WhenTheItemItselfIsPublic() {
        LearningTestData.insertStandardScenarios(jdbc);

        // Article C1 is in Module C1, and Series C is a draft.
        PublicSearchPage page = search.search("c1", ALL_TYPES, 0, 10);

        PublicSearchPage.Entry article = entryOf(page, ARTICLE_C1);
        assertThat(article.content().context().series()).isNull();
        assertThat(article.content().context().module().id()).isEqualTo(MODULE_C1);
    }

    @Test
    void search_ShouldReturnOnlyTheGivenTypes_WhenSeveralTypesMatch() {
        addArticle(1, "Zebra care", "A summary", "A body", PUBLISHED, BASE_TIME);
        addNews(2, "zebra-news", PUBLISHED);

        assertThat(ids(search.search("zebra", EnumSet.of(ContentType.NEWS), 0, 10)))
                .containsExactly(uuid(2));
        assertThat(ids(search.search("zebra", EnumSet.of(ContentType.ARTICLE), 0, 10)))
                .containsExactly(uuid(1));
    }

    @Test
    void search_ShouldFillEveryPage_WhenAHiddenItemRanksBetweenPublicOnes() {
        // The Module matches first (it is newer) but it is not public: it has no public Article.
        LearningTestData.insertSeries(jdbc, uuid(10), "kotlin-series");
        LearningTestData.insertModule(jdbc, uuid(11), "kotlin-module", uuid(10), 1,
                PUBLISHED, "# Overview");
        addArticle(1, "Kotlin one", "A summary", "A body", PUBLISHED, BASE_TIME.plusDays(1));
        addArticle(2, "Kotlin two", "A summary", "A body", PUBLISHED, BASE_TIME.plusDays(2));
        addArticle(3, "Kotlin three", "A summary", "A body", PUBLISHED, BASE_TIME.plusDays(3));

        PublicSearchPage first = search.search("kotlin", ALL_TYPES, 0, 2);
        PublicSearchPage second = search.search("kotlin", ALL_TYPES, 1, 2);

        assertThat(ids(first)).containsExactly(uuid(3), uuid(2));
        assertThat(first.hasMore()).isTrue();
        assertThat(ids(second)).containsExactly(uuid(1));
        assertThat(second.hasMore()).isFalse();
    }

    @Test
    void search_ShouldKeepTheFlagsRight_WhenThePageIsAfterTheLastOrNothingMatches() {
        addArticle(1, "Rust basics", "A summary", "A body", PUBLISHED, BASE_TIME);

        PublicSearchPage afterLast = search.search("rust", ALL_TYPES, 5, 10);
        PublicSearchPage noMatch = search.search("python", ALL_TYPES, 0, 10);

        assertThat(afterLast.items()).isEmpty();
        assertThat(afterLast.hasMore()).isFalse();
        assertThat(afterLast.anyRelevant()).isTrue();
        assertThat(noMatch.items()).isEmpty();
        assertThat(noMatch.anyRelevant()).isFalse();
    }

    @ParameterizedTest(name = "[{index}] title=\"{0}\", query=\"{1}\"")
    @CsvSource({
            "Lập trình Java, lap trinh",
            "Lập trình Java, LẬP TRÌNH",
            "Đường đi, duong di"
    })
    void search_ShouldMatchWithOrWithoutAccents_WhenTheWordsAreTheSame(String title, String query) {
        addArticle(1, title, "A summary", "A body", PUBLISHED, BASE_TIME);

        assertThat(ids(search.search(query, ALL_TYPES, 0, 10))).containsExactly(uuid(1));
    }

    @Test
    void search_ShouldMatchWholeWordsOnly_WhenAWordIsPartOfALongerWord() {
        addArticle(1, "Cách học", "A summary", "A body", PUBLISHED, BASE_TIME);

        assertThat(search.search("ca", ALL_TYPES, 0, 10).items()).isEmpty();
        assertThat(ids(search.search("cach", ALL_TYPES, 0, 10))).containsExactly(uuid(1));
    }

    @ParameterizedTest(name = "[{index}] query=\"{0}\" -> found={1}")
    @CsvSource({
            "alpha, true",
            "alpha beta gamma delta, true",
            "alpha gamma delta epsilon, false",
            "alpha beta gamma, true",
            "alpha gamma delta, false"
    })
    void search_ShouldNeedHalfOfTheDifferentWords_WhenTheQueryHasSeveralWords(
            String query, boolean found) {
        addArticle(1, "alpha beta", "A summary", "A body", PUBLISHED, BASE_TIME);

        assertThat(search.search(query, ALL_TYPES, 0, 10).items()).hasSize(found ? 1 : 0);
    }

    @Test
    void search_ShouldOrderByWhereTheWordIsFoundThenNewestFirst_WhenScoresDiffer() {
        addArticle(1, "Other one", "A summary", "gamma in the body", PUBLISHED, BASE_TIME.plusDays(9));
        addArticle(2, "Other two", "gamma in the summary", "A body", PUBLISHED, BASE_TIME.plusDays(5));
        addArticle(3, "gamma in the title", "A summary", "A body", PUBLISHED, BASE_TIME.plusDays(1));
        addArticle(4, "gamma again", "A summary", "A body", PUBLISHED, BASE_TIME.plusDays(2));

        PublicSearchPage page = search.search("gamma", ALL_TYPES, 0, 10);

        assertThat(ids(page)).containsExactly(uuid(4), uuid(3), uuid(2), uuid(1));
    }

    @ParameterizedTest(name = "[{index}] query=\"{0}\"")
    @ValueSource(strings = {"?!", "a", " - "})
    void search_ShouldReturnNothingWithoutAnError_WhenTheQueryHasNoWord(String query) {
        addArticle(1, "Anything", "A summary", "A body", PUBLISHED, BASE_TIME);

        PublicSearchPage page = search.search(query, ALL_TYPES, 0, 10);

        assertThat(page.items()).isEmpty();
        assertThat(page.anyRelevant()).isFalse();
    }

    @Test
    void search_ShouldRunTheQueryAsText_WhenItHasQuotesAndRegexCharacters() {
        addArticle(1, "Anything", "A summary", "A body", PUBLISHED, BASE_TIME);

        assertThatCode(() -> search.search(
                "it's 100% \\ ) ( [ ] $1 ; DROP TABLE content_item", ALL_TYPES, 0, 10))
                .doesNotThrowAnyException();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM content_item", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void search_ShouldRejectTheCall_WhenAnArgumentIsOutOfRange() {
        assertThatThrownBy(() -> search.search(" ", ALL_TYPES, 0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> search.search("java", Set.of(), 0, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> search.search("java", ALL_TYPES, -1, 10))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> search.search("java", ALL_TYPES, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void search_ShouldReadTopicsOfThePage_WhenAnItemHasTopics() {
        addArticle(1, "Zebra care", "A summary", "A body", PUBLISHED, BASE_TIME);
        insertTopic(jdbc, uuid(50), "animals", "Animals", true);
        insertAssignment(jdbc, uuid(1), uuid(50));

        PublicSearchPage.Entry entry = search.search("zebra", ALL_TYPES, 0, 10).items().getFirst();

        assertThat(entry.topics()).extracting(TopicLabel::slug).containsExactly("animals");
    }

    private void addArticle(
            int number, String title, String summary, String body,
            PublicationStatus status, OffsetDateTime publishedAt) {
        UUID id = uuid(number);
        jdbc.update("""
                INSERT INTO content_item(id, type, slug, title, summary, status, revision,
                    published_at, created_at, updated_at)
                VALUES (?, 'ARTICLE', ?, ?, ?, ?, 1, ?, ?, ?)
                """, id, "article-" + number, title, summary, status.name(),
                status == DRAFT ? null : publishedAt, BASE_TIME, BASE_TIME);
        jdbc.update("INSERT INTO article(content_id, body_markdown) VALUES (?, ?)", id, body);
    }

    private void addNews(int number, String slug, PublicationStatus status) {
        NewsTestData.insertNews(jdbc, uuid(number), slug, status,
                "Fixture summary", "# Body", "Source", "https://example.com/story");
    }

    private static List<UUID> ids(PublicSearchPage page) {
        return page.items().stream().map(entry -> entry.content().id()).toList();
    }

    private static PublicSearchPage.Entry entryOf(PublicSearchPage page, UUID id) {
        return page.items().stream()
                .filter(entry -> entry.content().id().equals(id))
                .findFirst()
                .orElseThrow();
    }
}
