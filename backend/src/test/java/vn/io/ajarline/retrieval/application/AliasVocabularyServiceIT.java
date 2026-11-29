package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import vn.io.ajarline.retrieval.contract.ConceptCreateInput;
import vn.io.ajarline.retrieval.contract.ConceptCreator;
import vn.io.ajarline.retrieval.contract.ConceptExpressionInput;
import vn.io.ajarline.retrieval.contract.ConceptView;
import vn.io.ajarline.retrieval.infrastructure.postgres.AliasVocabularyStore;
import vn.io.ajarline.retrieval.query.AliasVocabulary;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.RetrievalTestData;

import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class AliasVocabularyServiceIT {

    @Autowired private AliasVocabularyService vocabularies;
    @Autowired private ConceptCreator creator;
    @Autowired private JdbcTemplate jdbc;

    @MockitoSpyBean private AliasVocabularyStore store;

    @BeforeEach
    void resetDatabase() {
        deleteRows();
    }

    @AfterEach
    void deleteRows() {
        RetrievalTestData.deleteAllConcepts(jdbc);
    }

    @Test
    void read_ShouldReturnActiveConceptsOnly_WhenOneConceptIsInactive() {
        ConceptView active = creator.create(concept("multithreading", true,
                new ConceptExpressionInput("Đa Luồng", "vi", true),
                new ConceptExpressionInput("multithreading", "en", false)));
        creator.create(concept("hidden", false,
                new ConceptExpressionInput("hidden term", null, true)));

        AliasVocabulary vocabulary = vocabularies.read();

        assertThat(vocabulary.version()).isEqualTo(RetrievalTestData.currentVersion(jdbc));
        assertThat(vocabulary.concepts()).singleElement().satisfies(found -> {
            assertThat(found.id()).isEqualTo(active.id());
            assertThat(found.expressions()).containsExactlyInAnyOrder(
                    new AliasVocabulary.Expression("Đa Luồng", "đa luồng", true),
                    new AliasVocabulary.Expression("multithreading", "multithreading", false));
        });
    }

    @Test
    void read_ShouldReturnNoConcept_WhenVocabularyIsEmpty() {
        assertThat(vocabularies.read().concepts()).isEmpty();
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void read_ShouldUseOneSnapshot_WhenConceptIsAddedBetweenQueries() {
        long before = RetrievalTestData.currentVersion(jdbc);
        doAnswer(invocation -> {
            Object version = invocation.callRealMethod();
            // A new thread has no transaction, so this commits while the read is open.
            CompletableFuture.runAsync(() -> creator.create(concept("late", true,
                            new ConceptExpressionInput("late term", null, true))))
                    .get(10, TimeUnit.SECONDS);
            return version;
        }).doCallRealMethod().when(store).readVersion();

        AliasVocabulary during = vocabularies.read();
        AliasVocabulary after = vocabularies.read();

        assertThat(during.version()).isEqualTo(before);
        assertThat(during.concepts()).isEmpty();
        assertThat(after.version()).isEqualTo(before + 1);
        assertThat(after.concepts()).hasSize(1);
    }

    private static ConceptCreateInput concept(
            String key, boolean active, ConceptExpressionInput... expressions) {
        return new ConceptCreateInput(key, "A concept", null, active, Arrays.asList(expressions));
    }
}
