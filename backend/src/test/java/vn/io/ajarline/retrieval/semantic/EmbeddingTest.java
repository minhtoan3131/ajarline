package vn.io.ajarline.retrieval.semantic;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EmbeddingTest {

    @Test
    void new_ShouldKeepValues_WhenVectorIsNormalized() {
        float[] values = unitVector();

        Embedding embedding = new Embedding(values);
        values[0] = 5;

        assertThat(embedding.values()).hasSize(Embedding.DIMENSION).startsWith(1.0f);
    }

    @Test
    void new_ShouldReject_WhenDimensionIsWrong() {
        assertThatThrownBy(() -> new Embedding(new float[]{1}))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("384");
    }

    @Test
    void new_ShouldReject_WhenNumberIsNotFinite() {
        float[] values = unitVector();
        values[1] = Float.NaN;

        assertThatThrownBy(() -> new Embedding(values))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("finite");
    }

    @Test
    void new_ShouldReject_WhenVectorIsNotNormalized() {
        float[] values = unitVector();
        values[1] = 1;

        assertThatThrownBy(() -> new Embedding(values))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("length 1");
    }

    private static float[] unitVector() {
        float[] values = new float[Embedding.DIMENSION];
        values[0] = 1;
        return values;
    }
}
