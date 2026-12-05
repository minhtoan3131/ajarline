package vn.io.ajarline.administration.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import vn.io.ajarline.support.ImageFixtures;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class,
        AbstractAdminAuthenticationIT.ProbeConfiguration.class})
class AdminMediaSecurityIT extends AbstractAdminAuthenticationIT {

    private static final String MEDIA = "/api/admin/v1/media";

    private MultipartBody upload() {
        return new MultipartBody()
                .file("file", "a.jpg", "image/jpeg", ImageFixtures.jpeg(20, 20))
                .text("metadata", "application/json",
                        "{\"license\":\"OWN\",\"credit\":null,\"sourceUrl\":null,\"altDefault\":null,\"note\":null}");
    }

    @Test
    void upload_ShouldReturn401_WhenAdminIsNotAuthenticated() throws Exception {
        // A valid CSRF token is sent, so the check that fails is the login, not the CSRF proof.
        Browser anonymous = new Browser();

        HttpResponse<String> response = anonymous.postMultipart(MEDIA, upload(), csrf(anonymous));

        assertProblem(response, 401, "AUTHENTICATION_REQUIRED");
    }

    @Test
    void upload_ShouldReturn403_WhenCsrfTokenIsMissing() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.postMultipart(MEDIA, upload(), null);

        assertThat(response.statusCode()).isEqualTo(403);
        assertProblem(response, 403, "CSRF_INVALID");
    }

    private static final String ONE_IMAGE = MEDIA + "/" + UUID.randomUUID();
    private static final String METADATA =
            "{\"license\":\"OWN\",\"credit\":null,\"sourceUrl\":null,\"altDefault\":null,\"note\":null}";

    @Test
    void list_ShouldReturn401_WhenAdminIsNotAuthenticated() throws Exception {
        HttpResponse<String> response = new Browser().get(MEDIA);

        assertProblem(response, 401, "AUTHENTICATION_REQUIRED");
    }

    @Test
    void get_ShouldReturn401_WhenAdminIsNotAuthenticated() throws Exception {
        HttpResponse<String> response = new Browser().get(ONE_IMAGE);

        assertProblem(response, 401, "AUTHENTICATION_REQUIRED");
    }

    @Test
    void update_ShouldReturn401_WhenAdminIsNotAuthenticated() throws Exception {
        Browser anonymous = new Browser();

        HttpResponse<String> response = anonymous.put(ONE_IMAGE, METADATA, csrf(anonymous), null);

        assertProblem(response, 401, "AUTHENTICATION_REQUIRED");
    }

    @Test
    void update_ShouldReturn403_WhenCsrfTokenIsMissing() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.put(ONE_IMAGE, METADATA, null, null);

        assertProblem(response, 403, "CSRF_INVALID");
    }

    @Test
    void delete_ShouldReturn401_WhenAdminIsNotAuthenticated() throws Exception {
        Browser anonymous = new Browser();

        HttpResponse<String> response = anonymous.send("DELETE", ONE_IMAGE, null, csrf(anonymous), null);

        assertProblem(response, 401, "AUTHENTICATION_REQUIRED");
    }

    @Test
    void delete_ShouldReturn403_WhenCsrfTokenIsMissing() throws Exception {
        Browser browser = authenticatedBrowser();

        HttpResponse<String> response = browser.send("DELETE", ONE_IMAGE, null, null, null);

        assertProblem(response, 403, "CSRF_INVALID");
    }
}
