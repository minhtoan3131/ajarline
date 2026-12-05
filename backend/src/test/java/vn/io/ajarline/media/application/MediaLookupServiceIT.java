package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.media.contract.MediaLookup;
import vn.io.ajarline.media.contract.MediaReader;
import vn.io.ajarline.media.contract.MediaRef;
import vn.io.ajarline.support.MediaAssetRows;
import vn.io.ajarline.support.MediaStorageTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, MediaStorageTestConfiguration.class})
class MediaLookupServiceIT {

    @Autowired
    private MediaLookup lookup;

    @Autowired
    private MediaReader reader;

    @Autowired
    private JdbcTemplate jdbc;

    private UUID id;

    @BeforeEach
    void insertOneImage() {
        jdbc.update("DELETE FROM media_deletion");
        jdbc.update("DELETE FROM media_asset");
        id = MediaAssetRows.insert(
                jdbc, MediaAssetRows.sha('a'), "CC_BY", Instant.parse("2026-12-01T00:00:00Z"), null, "A credit", null);
    }

    @Test
    void exists_ShouldTellWhetherTheLibraryHasTheImage() {
        assertThat(lookup.exists(id)).isTrue();
        assertThat(lookup.exists(UUID.randomUUID())).isFalse();
    }

    @Test
    void refsOf_ShouldReturnOnlyTheKnownIds_WhenSomeIdsAreUnknown() {
        UUID unknown = UUID.randomUUID();

        Map<UUID, MediaRef> refs = lookup.refsOf(List.of(id, unknown));

        assertThat(refs).containsOnlyKeys(id);
    }

    @Test
    void refsOf_ShouldReturnAnEmptyMap_WhenNoIdIsGiven() {
        assertThat(lookup.refsOf(List.of())).isEmpty();
    }

    @Test
    void refsOf_ShouldGiveTheSameReferenceAsTheAdminView_WhenTheImageIsTheSame() {
        MediaRef fromLookup = lookup.refsOf(List.of(id)).get(id);

        assertThat(fromLookup).isEqualTo(reader.get(id).ref());
    }
}
