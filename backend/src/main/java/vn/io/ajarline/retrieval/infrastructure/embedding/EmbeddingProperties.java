package vn.io.ajarline.retrieval.infrastructure.embedding;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

/**
 * Where the model files are. The value may differ between environments.
 *
 * @param modelDir the directory with the files of the manifest; a missing file makes
 *         the model unavailable, but an empty value stops the startup
 */
@ConfigurationProperties("ajarline.embedding")
public record EmbeddingProperties(String modelDir) {

    public EmbeddingProperties {
        if (modelDir == null || modelDir.isBlank()) {
            throw new IllegalArgumentException(
                    "ajarline.embedding.model-dir must not be empty");
        }
    }

    Path modelPath() {
        return Path.of(modelDir);
    }
}
