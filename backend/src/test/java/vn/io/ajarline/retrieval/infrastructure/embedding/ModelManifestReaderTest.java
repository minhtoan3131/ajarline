package vn.io.ajarline.retrieval.infrastructure.embedding;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModelManifestReaderTest {

    private static final String SHA = "a".repeat(64);
    private static final String VALID = """
            {
              "modelId": "test/model",
              "revision": "abc123",
              "dimension": 384,
              "maxTokens": 512,
              "pooling": "mean",
              "files": [
                {"path": "model.onnx", "sha256": "%s"},
                {"path": "tokenizer.json", "sha256": "%s"}
              ]
            }
            """.formatted(SHA, SHA);

    private final ModelManifestReader reader = new ModelManifestReader();

    @Test
    void read_ShouldReturnPinnedModel_WhenProjectManifestIsRead() throws IOException {
        try (InputStream json = getClass()
                .getResourceAsStream("/model/multilingual-e5-small.json")) {
            ModelManifest manifest = reader.read(json);

            assertThat(manifest.modelId()).isEqualTo("intfloat/multilingual-e5-small");
            assertThat(manifest.revision()).hasSize(40);
            assertThat(manifest.onnxFile().path()).isEqualTo("model.onnx");
            assertThat(manifest.tokenizerFile().path()).isEqualTo("tokenizer.json");
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            "revision": "abc123" | "revision": ""          | revision
            "dimension": 384     | "dimension": 768        | dimension
            "maxTokens": 512     | "maxTokens": 1024       | maxTokens
            "pooling": "mean"    | "pooling": "cls"        | pooling
            "model.onnx"         | "model.bin"             | .onnx
            "tokenizer.json"     | "vocab.txt"             | tokenizer.json
            "model.onnx"         | "../model.onnx"         | inside
            """)
    void read_ShouldReject_WhenValueIsWrong(String original, String wrong, String problem) {
        String json = VALID.replace(original, wrong);

        assertThatThrownBy(() -> reader.read(stream(json)))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining(problem);
    }

    @Test
    void read_ShouldReject_WhenChecksumIsTooShort() {
        String json = VALID.replaceFirst(SHA, "abc");

        assertThatThrownBy(() -> reader.read(stream(json)))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("sha256");
    }

    @Test
    void read_ShouldReject_WhenJsonIsBroken() {
        assertThatThrownBy(() -> reader.read(stream("{ not json")))
                .isInstanceOf(RuntimeException.class);
    }

    private static InputStream stream(String json) {
        return new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8));
    }
}
