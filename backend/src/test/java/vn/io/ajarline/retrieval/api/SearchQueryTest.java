package vn.io.ajarline.retrieval.api;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.platform.web.ApiQueryException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SearchQueryTest {

    @Test
    void parse_ShouldUseDefaults_WhenOnlyTheQueryIsGiven() {
        SearchQuery query = SearchQuery.parse("java", null, null, null);

        assertThat(query.query()).isEqualTo("java");
        assertThat(query.typeTokens()).isEmpty();
        assertThat(query.contentTypes()).containsExactlyInAnyOrder(ContentType.values());
        assertThat(query.page()).isZero();
        assertThat(query.size()).isEqualTo(10);
    }

    @Test
    void parse_ShouldTrimTheQuery_WhenItHasSpacesAround() {
        assertThat(SearchQuery.parse("  Lập trình  ", null, null, null).query())
                .isEqualTo("Lập trình");
    }

    @Test
    void parse_ShouldAcceptTheLongestQuery_WhenItHas300Characters() {
        assertThat(SearchQuery.parse("a".repeat(300), null, null, null).query()).hasSize(300);
    }

    @ParameterizedTest(name = "[{index}] q=\"{0}\"")
    @ValueSource(strings = {"", "   ", "\t"})
    void parse_ShouldRejectTheQuery_WhenItIsBlank(String query) {
        assertRejected(query, null, null, null, "INVALID_SEARCH_QUERY");
    }

    @Test
    void parse_ShouldRejectTheQuery_WhenItIsMissingOrTooLong() {
        assertRejected(null, null, null, null, "INVALID_SEARCH_QUERY");
        assertRejected("a".repeat(301), null, null, null, "INVALID_SEARCH_QUERY");
    }

    @Test
    void parse_ShouldKeepTheTypeOrderTheReaderSent_WhenTypesAreGiven() {
        SearchQuery query = SearchQuery.parse("java", " news , article ", null, null);

        assertThat(query.typeTokens()).containsExactly("news", "article");
        assertThat(query.contentTypes())
                .containsExactlyInAnyOrder(ContentType.NEWS, ContentType.ARTICLE);
    }

    @ParameterizedTest(name = "[{index}] types=\"{0}\"")
    @ValueSource(strings = {"", "  "})
    void parse_ShouldSelectEveryType_WhenTypesIsBlank(String types) {
        SearchQuery query = SearchQuery.parse("java", types, null, null);

        assertThat(query.typeTokens()).isEmpty();
        assertThat(query.contentTypes()).containsExactlyInAnyOrder(ContentType.values());
    }

    @ParameterizedTest(name = "[{index}] types=\"{0}\"")
    @ValueSource(strings = {"abc", "article,article", "article,", ",article", "Article", "article,abc"})
    void parse_ShouldRejectTypes_WhenATokenIsUnknownRepeatedOrEmpty(String types) {
        assertRejected("java", types, null, null, "INVALID_RESULT_TYPE");
    }

    @ParameterizedTest(name = "[{index}] page={0}, size={1}")
    @CsvSource({"-1, 10, INVALID_PAGE", "abc, 10, INVALID_PAGE", "0, 0, INVALID_PAGE_SIZE", "0, 51, INVALID_PAGE_SIZE"})
    void parse_ShouldRejectPaging_WhenPageOrSizeIsOutOfRange(String page, String size, String code) {
        assertRejected("java", null, page, size, code);
    }

    @Test
    void parse_ShouldReportTheQueryFirst_WhenSeveralValuesAreWrong() {
        assertRejected(" ", "abc", "-1", "0", "INVALID_SEARCH_QUERY");
    }

    @Test
    void parse_ShouldReportTheTypesBeforeThePaging_WhenBothAreWrong() {
        assertRejected("java", "abc", "-1", "0", "INVALID_RESULT_TYPE");
    }

    private static void assertRejected(
            String query, String types, String page, String size, String code) {
        assertThatThrownBy(() -> SearchQuery.parse(query, types, page, size))
                .isInstanceOfSatisfying(ApiQueryException.class,
                        exception -> assertThat(exception.code()).isEqualTo(code));
    }
}
