package vn.io.ajarline.retrieval.infrastructure.embedding;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(OutputCaptureExtension.class)
class OnnxEmbeddingAdapterStartupTest {

    private static final String FAKE_CONTENT = "not a model";

    @TempDir
    private Path modelDirectory;

    @Test
    void new_ShouldBeUnavailable_WhenFileIsMissing(CapturedOutput output) {
        OnnxEmbeddingAdapter adapter = adapter(manifest("a".repeat(64)));

        assertThat(adapter.isAvailable()).isFalse();
        assertThat(output).contains("Model file is missing: model.onnx");
        assertThatThrownBy(() -> adapter.embedDocument("text"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void new_ShouldBeUnavailable_WhenChecksumIsWrong(CapturedOutput output)
            throws IOException {
        writeFakeFiles();

        OnnxEmbeddingAdapter adapter = adapter(manifest("a".repeat(64)));

        assertThat(adapter.isAvailable()).isFalse();
        assertThat(output).contains("Wrong checksum for model file: model.onnx");
    }

    @Test
    void new_ShouldBeUnavailable_WhenManifestIsBroken(CapturedOutput output) {
        OnnxEmbeddingAdapter adapter = adapter(new ByteArrayResource(new byte[]{'{'}));

        assertThat(adapter.isAvailable()).isFalse();
        assertThat(output).contains("Cannot read the model manifest");
    }

    @Test
    void new_ShouldBeUnavailable_WhenFilesAreNotAModel(CapturedOutput output)
            throws IOException, NoSuchAlgorithmException {
        writeFakeFiles();
        String checksum = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(FAKE_CONTENT.getBytes(StandardCharsets.UTF_8)));

        OnnxEmbeddingAdapter adapter = adapter(manifest(checksum));

        assertThat(adapter.isAvailable()).isFalse();
        assertThat(output).contains("Cannot open the tokenizer and the model");
    }

    private OnnxEmbeddingAdapter adapter(Resource manifest) {
        return new OnnxEmbeddingAdapter(new ModelManifestReader(), manifest, modelDirectory);
    }

    private void writeFakeFiles() throws IOException {
        Files.writeString(modelDirectory.resolve("model.onnx"), FAKE_CONTENT);
        Files.writeString(modelDirectory.resolve("tokenizer.json"), FAKE_CONTENT);
    }

    private static Resource manifest(String checksum) {
        String json = """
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
                """.formatted(checksum, checksum);
        return new ByteArrayResource(json.getBytes(StandardCharsets.UTF_8));
    }
}
