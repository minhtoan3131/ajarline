package vn.io.ajarline.retrieval.infrastructure.embedding;

import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;

/**
 * Reads a model manifest from JSON.
 */
public final class ModelManifestReader {

    private final JsonMapper mapper = JsonMapper.builder().build();

    /**
     * @throws RuntimeException when the JSON is broken, or a value is missing or wrong
     */
    public ModelManifest read(InputStream json) {
        return mapper.readValue(json, ModelManifest.class);
    }
}
