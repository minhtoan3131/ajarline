package vn.io.ajarline.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import vn.io.ajarline.content.contract.ContentFailureCode;
import vn.io.ajarline.content.contract.ContentOperationException;
import vn.io.ajarline.content.contract.ContentRecordInput;
import vn.io.ajarline.content.contract.CoverSelection;
import vn.io.ajarline.content.contract.NewsContentInput;
import vn.io.ajarline.content.contract.NewsCreator;
import vn.io.ajarline.content.contract.NewsEditor;
import vn.io.ajarline.content.contract.NewsSource;
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class,
        MediaStorageTestConfiguration.class})
class ContentCoverForeignKeyIT {

    @Autowired private NewsCreator newsCreator;
    @Autowired private NewsEditor newsEditor;
    @Autowired private JdbcTemplate jdbc;

    @MockitoBean private MediaLookup mediaLookup;

    @BeforeEach
    @AfterEach
    void clean() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    void replace_ShouldReportCoverNotFoundAndRollBack_WhenTheForeignKeyRejectsTheCover() {
        UUID missing = UUID.randomUUID();
        when(mediaLookup.exists(missing)).thenReturn(true);
        UUID id = newsCreator.create(news("Title", CoverSelection.of(null))).record().id();

        assertThatThrownBy(() -> newsEditor.replace(id, 1, news("New title", CoverSelection.of(missing))))
                .isInstanceOfSatisfying(ContentOperationException.class,
                        failure -> assertThat(failure.code()).isEqualTo(ContentFailureCode.COVER_MEDIA_NOT_FOUND));

        assertThat(jdbc.queryForObject("SELECT revision FROM content_item WHERE id = ?", Long.class, id))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT title FROM content_item WHERE id = ?", String.class, id))
                .isEqualTo("Title");
    }

    private static NewsContentInput news(String title, CoverSelection cover) {
        return new NewsContentInput(
                new ContentRecordInput(title, "a-news", "Summary", List.of(), cover),
                "# Body",
                new NewsSource("A source", "https://example.com/story", null));
    }
}
