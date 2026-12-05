package vn.io.ajarline.administration.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class})
class AdminMediaLibraryIT extends AbstractAdminAuthenticationIT {

    private static final String MEDIA = "/api/admin/v1/media";
    private static final Instant BASE = Instant.parse("2026-12-01T00:00:00Z");
    private static final UUID ID_4 = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID ID_5 = UUID.fromString("00000000-0000-0000-0000-000000000005");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID r1;
    private UUID r2;
    private UUID r3;

    @BeforeEach
    void clearTablesAndInsertFiveImages() {
        jdbcTemplate.update("DELETE FROM media_deletion");
        jdbcTemplate.update("DELETE FROM media_asset");
        r1 = MediaAssetRows.insert(jdbcTemplate, MediaAssetRows.sha('a'), "OWN",
                BASE.plusSeconds(3600), "Warm Lamp", null, null);
        r2 = MediaAssetRows.insert(jdbcTemplate, MediaAssetRows.sha('b'), "CC0",
                BASE.plusSeconds(7200), null, "Photo by Mai", null);
        r3 = MediaAssetRows.insert(jdbcTemplate, MediaAssetRows.sha('c'), "CC_BY",
                BASE.plusSeconds(10800), null, "Lin", "Study of a lamp");
        // Same creation time: only the id decides which one comes first.
        MediaAssetRows.insert(jdbcTemplate, ID_4, MediaAssetRows.sha('d'), "OWN",
                BASE.plusSeconds(14400), "Chair", null, null);
        MediaAssetRows.insert(jdbcTemplate, ID_5, MediaAssetRows.sha('e'), "OWN",
                BASE.plusSeconds(14400), "Desk", null, null);
    }

    private JsonNode list(String query) throws Exception {
        Browser browser = authenticatedBrowser();
        HttpResponse<String> response = browser.get(MEDIA + query);
        assertThat(response.statusCode()).isEqualTo(200);
        assertNoStore(response);
        return JSON.readTree(response.body());
    }

    private static List<String> ids(JsonNode page) {
        return StreamSupport.stream(page.get("items").spliterator(), false)
                .map(item -> item.get("id").asString())
                .toList();
    }

    private static String encoded(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    @Test
    void list_ShouldReturnNewestFirstAndBreakTiesById_WhenNoFilterIsGiven() throws Exception {
        JsonNode page = list("");

        assertThat(ids(page)).containsExactly(
                ID_5.toString(), ID_4.toString(), r3.toString(), r2.toString(), r1.toString());
        assertThat(page.propertyNames()).containsExactlyInAnyOrder(
                "items", "page", "pageSize", "totalItems", "totalPages");
        assertThat(page.get("page").asInt()).isZero();
        assertThat(page.get("pageSize").asInt()).isEqualTo(24);
        assertThat(page.get("totalItems").asLong()).isEqualTo(5);
        assertThat(page.get("totalPages").asInt()).isEqualTo(1);
    }

    @Test
    void list_ShouldFilterByLicense_WhenOneOrManyLicensesAreGiven() throws Exception {
        assertThat(ids(list("?licenses=OWN"))).containsExactly(ID_5.toString(), ID_4.toString(), r1.toString());
        assertThat(ids(list("?licenses=CC0,CC_BY"))).containsExactly(r3.toString(), r2.toString());
        assertThat(ids(list("?licenses=PERMISSION"))).isEmpty();
    }

    @Test
    void list_ShouldSearchAltCreditAndNoteIgnoringCase_WhenTextIsGiven() throws Exception {
        assertThat(ids(list("?q=LAMP"))).containsExactly(r3.toString(), r1.toString());
        assertThat(ids(list("?q=mai"))).containsExactly(r2.toString());
        assertThat(ids(list("?q=" + encoded(" warm lamp ")))).containsExactly(r1.toString());
        assertThat(ids(list("?licenses=OWN&q=lamp"))).containsExactly(r1.toString());
    }

    @Test
    void list_ShouldSearchLiterally_WhenTextHasWildcardCharacters() throws Exception {
        assertThat(ids(list("?q=" + encoded("%")))).isEmpty();
        assertThat(ids(list("?q=" + encoded("_")))).isEmpty();
    }

    @Test
    void list_ShouldReturnWindowAndTotals_WhenPagingIsGiven() throws Exception {
        JsonNode first = list("?pageSize=2");
        JsonNode third = list("?pageSize=2&page=2");
        JsonNode beyond = list("?pageSize=2&page=3");

        assertThat(ids(first)).containsExactly(ID_5.toString(), ID_4.toString());
        assertThat(first.get("totalItems").asLong()).isEqualTo(5);
        assertThat(first.get("totalPages").asInt()).isEqualTo(3);
        assertThat(ids(third)).containsExactly(r1.toString());
        assertThat(ids(beyond)).isEmpty();
        assertThat(beyond.get("totalPages").asInt()).isEqualTo(3);
    }

    @Test
    void list_ShouldReturnEmptyPage_WhenLibraryIsEmpty() throws Exception {
        jdbcTemplate.update("DELETE FROM media_asset");

        JsonNode page = list("");

        assertThat(page.get("items")).isEmpty();
        assertThat(page.get("totalItems").asLong()).isZero();
        assertThat(page.get("totalPages").asInt()).isZero();
    }

    @ParameterizedTest(name = "[{index}] ?{0} gives {1}")
    @CsvSource(delimiter = '|', value = {
            "licenses=own|INVALID_REQUEST",
            "licenses=OWN,OWN|INVALID_REQUEST",
            "licenses=|INVALID_REQUEST",
            "q=|INVALID_REQUEST",
            "page=-1|INVALID_PAGE",
            "page=abc|INVALID_PAGE",
            "pageSize=0|INVALID_PAGE_SIZE",
            "pageSize=101|INVALID_PAGE_SIZE"})
    void list_ShouldReturn400_WhenQueryIsInvalid(String query, String code) throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.get(MEDIA + "?" + query);

        assertProblem(response, 400, code);
    }

    @Test
    void get_ShouldReturnTheFullImageWithEmptyUsages_WhenIdExists() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.get(MEDIA + "/" + r3);

        assertThat(response.statusCode()).isEqualTo(200);
        assertNoStore(response);
        JsonNode body = JSON.readTree(response.body());
        assertThat(body.propertyNames()).containsExactlyInAnyOrder(
                "id", "url", "srcset", "width", "height", "credit", "kind", "originalMime", "bytes",
                "sha256", "license", "sourceUrl", "altDefault", "note", "variantPolicy", "usages", "createdAt",
                "updatedAt");
        assertThat(body.get("id").asString()).isEqualTo(r3.toString());
        assertThat(body.get("license").asString()).isEqualTo("CC_BY");
        assertThat(body.get("credit").get("text").asString()).isEqualTo("Lin");
        assertThat(body.get("url").asString()).isEqualTo("/media/cc/" + MediaAssetRows.sha('c') + "-w800.webp");
        assertThat(body.get("usages").isArray()).isTrue();
        assertThat(body.get("usages")).isEmpty();
    }

    @Test
    void get_ShouldReturn404_WhenNoImageHasTheId() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.get(MEDIA + "/" + UUID.randomUUID());

        assertProblem(response, 404, "MEDIA_NOT_FOUND");
    }

    @Test
    void get_ShouldReturn400_WhenIdIsNotAUuid() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.get(MEDIA + "/not-a-uuid");

        assertProblem(response, 400, "INVALID_UUID");
    }
}
