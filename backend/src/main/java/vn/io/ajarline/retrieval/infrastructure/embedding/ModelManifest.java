package vn.io.ajarline.retrieval.infrastructure.embedding;

import vn.io.ajarline.retrieval.semantic.Embedding;

import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The pinned model that this build accepts. An instance is always complete and matches
 * the fixed limits of the retrieval code.
 */
public record ModelManifest(
        String modelId,
        String revision,
        int dimension,
        int maxTokens,
        String pooling,
        List<ModelFile> files
) {

    static final int MAX_TOKENS = 512;
    private static final String MEAN_POOLING = "mean";

    public ModelManifest {
        requireText(modelId, "modelId");
        requireText(revision, "revision");
        require(dimension == Embedding.DIMENSION, "dimension must be " + Embedding.DIMENSION);
        require(maxTokens == MAX_TOKENS, "maxTokens must be " + MAX_TOKENS);
        require(MEAN_POOLING.equals(pooling), "pooling must be " + MEAN_POOLING);
        require(files != null, "files is missing");
        files = List.copyOf(files);
        require(count(files, ".onnx") == 1, "files must have one .onnx file");
        require(count(files, "tokenizer.json") == 1, "files must have one tokenizer.json");
    }

    ModelFile onnxFile() {
        return fileEndingWith(".onnx");
    }

    ModelFile tokenizerFile() {
        return fileEndingWith("tokenizer.json");
    }

    private ModelFile fileEndingWith(String ending) {
        return files.stream()
                .filter(file -> file.path().endsWith(ending))
                .findFirst()
                .orElseThrow();
    }

    private static long count(List<ModelFile> files, String ending) {
        return files.stream().filter(file -> file.path().endsWith(ending)).count();
    }

    private static void requireText(String value, String field) {
        require(value != null && !value.isBlank(), field + " is missing");
    }

    private static void require(boolean condition, String problem) {
        if (!condition) {
            throw new IllegalArgumentException("Invalid model manifest: " + problem);
        }
    }

    /**
     * @param path relative to the model directory
     * @param sha256 64 lowercase hex characters
     */
    public record ModelFile(String path, String sha256) {

        private static final Pattern SHA_256 = Pattern.compile("[0-9a-f]{64}");

        public ModelFile {
            requireText(path, "path");
            Path relative = Path.of(path);
            require(!relative.isAbsolute() && !relative.normalize().startsWith(".."),
                    "path must stay inside the model directory: " + path);
            require(sha256 != null && SHA_256.matcher(sha256).matches(),
                    "sha256 of " + path + " must be 64 lowercase hex characters");
        }
    }
}
