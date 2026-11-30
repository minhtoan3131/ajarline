package vn.io.ajarline.retrieval.infrastructure.embedding;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import vn.io.ajarline.retrieval.semantic.Embedding;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

class OnnxEmbeddingModelSmokeTest {

    private static final String TEXT = "Giao dịch trong Spring với @Transactional";

    private static OnnxEmbeddingAdapter adapter;

    @BeforeAll
    static void loadModel() {
        adapter = new OnnxEmbeddingAdapter(
                new ModelManifestReader(),
                new ClassPathResource("model/multilingual-e5-small.json"),
                Path.of("../model/downloads/multilingual-e5-small"));
    }

    @AfterAll
    static void closeModel() {
        adapter.close();
    }

    @Test
    void new_ShouldBeAvailable_WhenFilesMatchManifest() {
        assertThat(adapter.isAvailable()).isTrue();
        assertThat(adapter.model().modelId()).isEqualTo("intfloat/multilingual-e5-small");
        assertThat(adapter.model().revision())
                .isEqualTo("614241f622f53c4eeff9890bdc4f31cfecc418b3");
    }

    @Test
    void embedDocument_ShouldReturnSameVector_WhenTextIsRepeated() {
        Embedding first = adapter.embedDocument(TEXT);
        Embedding second = adapter.embedDocument(TEXT);

        assertThat(first.values())
                .hasSize(Embedding.DIMENSION)
                .containsExactly(second.values());
    }

    @Test
    void embedDocument_ShouldAddPassagePrefix_WhenTextIsGiven() {
        Embedding document = adapter.embedDocument(TEXT);

        assertThat(document.values())
                .containsExactly(adapter.embed("passage: " + TEXT).values())
                .isNotEqualTo(adapter.embed(TEXT).values());
    }

    @Test
    void embedDocument_ShouldReject_WhenInputIsOverTokenLimit() {
        String longText = "xin chào ".repeat(600);

        assertThatThrownBy(() -> adapter.embedDocument(longText))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("512");
        assertThat(adapter.count(longText)).isGreaterThan(512);
    }

    @Test
    void meanPoolAndNormalize_ShouldUseRealTokensOnly_WhenMaskHasZero() {
        float[][] tokens = {{3, 0}, {0, 4}, {100, 100}};
        long[] mask = {1, 1, 0};

        float[] result = OnnxEmbeddingAdapter.meanPoolAndNormalize(tokens, mask);

        assertThat(result).containsExactly(new float[]{0.6f, 0.8f}, within(1e-6f));
    }
}
