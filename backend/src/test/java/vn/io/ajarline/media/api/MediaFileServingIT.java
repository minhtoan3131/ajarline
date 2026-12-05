package vn.io.ajarline.media.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import vn.io.ajarline.administration.api.AbstractAdminAuthenticationIT;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class})
class MediaFileServingIT extends AbstractAdminAuthenticationIT {

    private static final String SHA = "ab" + "c".repeat(62);
    private static final String SECRET = "secret-outside-the-public-folder";

    private Path root;

    @BeforeEach
    void writeFilesIntoTheStore() throws Exception {
        root = MediaStorageTestConfiguration.storageRoot();
        write("public/ab/" + SHA + "-w480.webp", "webp-bytes");
        write("public/ab/" + SHA + ".svg", "<svg xmlns=\"http://www.w3.org/2000/svg\"/>");
        write("originals/ab/" + SHA + ".jpg", "original-bytes");
        Files.writeString(root.getParent().resolve("secret.txt"), SECRET);
    }

    private void write(String relativePath, String content) throws Exception {
        Path file = root.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private HttpResponse<String> get(String path) throws Exception {
        return new Browser().get(path);
    }

    private static String header(HttpResponse<?> response, String name) {
        return response.headers().firstValue(name).orElse("");
    }

    @Test
    void get_ShouldSendTheWebpWithAllHeaders_WhenVariantExists() throws Exception {
        HttpResponse<String> response = get("/media/ab/" + SHA + "-w480.webp");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).isEqualTo("webp-bytes");
        assertThat(header(response, "Content-Type")).isEqualTo("image/webp");
        assertThat(header(response, "Cache-Control")).isEqualTo("public, max-age=31536000, immutable");
        assertThat(header(response, "X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(header(response, "Content-Security-Policy"))
                .isEqualTo("default-src 'none'; style-src 'unsafe-inline'; sandbox");
    }

    @Test
    void get_ShouldSendTheSvgAsSvg_WhenSvgExists() throws Exception {
        HttpResponse<String> response = get("/media/ab/" + SHA + ".svg");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(header(response, "Content-Type")).startsWith("image/svg+xml");
        assertThat(header(response, "Content-Security-Policy")).contains("sandbox");
    }

    @Test
    void get_ShouldNotServeTheOriginal_WhenOnlyTheOriginalExists() throws Exception {
        HttpResponse<String> response = get("/media/ab/" + SHA + ".jpg");

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).doesNotContain("original-bytes");
    }

    // A method source, not @ValueSource: the names are built from SHA, which is not a compile-time constant.
    static Stream<String> attackPaths() {
        return Stream.of(
                "/media/ab/../../secret.txt",
                "/media/ab/%2e%2e/%2e%2e/secret.txt",
                "/media/%2e%2e/secret.txt",
                "/media/ab/..%2f..%2fsecret.txt",
                "/media/ab//" + SHA + ".svg",
                "/media//ab/" + SHA + ".svg",
                "/media/ab/" + SHA + ".svg/",
                "/media/ab/notes.txt",
                "/media/ab/" + SHA + "-w480.webp.bak",
                "/media/cd/" + SHA + "-w480.webp",
                "/media/ab/" + "c".repeat(64) + ".svg",
                "/media/originals/ab/" + SHA + ".jpg",
                "/media/public/ab/" + SHA + ".svg");
    }

    @ParameterizedTest(name = "[{index}] {0} is refused")
    @MethodSource("attackPaths")
    void get_ShouldRefuseWithoutLeaking_WhenPathIsAnAttackOrUnknown(String path) throws Exception {
        HttpResponse<String> response = get(path);

        // The firewall of Spring Security may answer 400 for an encoded dot or slash; 404 is the contract.
        assertThat(response.statusCode()).isIn(400, 404);
        assertThat(response.body()).doesNotContain(SECRET).doesNotContain("original-bytes");
    }

    @Test
    void get_ShouldAnswerEmpty404WithNoStore_WhenFileDoesNotExist() throws Exception {
        HttpResponse<String> response = get("/media/ab/" + SHA + "-w960.webp");

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(response.body()).isEmpty();
        assertNoStore(response);
        assertThat(header(response, "Content-Security-Policy")).isEmpty();
    }

    @Test
    void get_ShouldNotNeedLogin_WhenRouteIsPublic() throws Exception {
        assertThat(get("/media/ab/" + SHA + "-w480.webp").statusCode()).isEqualTo(200);
    }

    @Test
    void mediaHeaders_ShouldNotLeakToOtherRoutes_WhenTheyAreRequested() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> publicApi = get("/api/v1/topics");
        HttpResponse<String> adminApi = browser.get("/api/admin/v1/media");

        for (HttpResponse<String> response : List.of(publicApi, adminApi)) {
            assertThat(header(response, "Content-Security-Policy")).isEmpty();
            assertThat(header(response, "Cache-Control")).doesNotContain("immutable");
        }
        assertNoStore(adminApi);
    }
}
