package vn.io.ajarline.retrieval.infrastructure.embedding;

import ai.djl.huggingface.tokenizers.Encoding;
import ai.djl.huggingface.tokenizers.HuggingFaceTokenizer;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import vn.io.ajarline.retrieval.projection.TokenCounter;
import vn.io.ajarline.retrieval.semantic.Embedding;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;
import vn.io.ajarline.retrieval.semantic.EmbeddingService;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;

/**
 * Runs the pinned E5 model inside the app.
 *
 * <p>The model is checked and loaded once, in the constructor. Any failure makes the
 * adapter unavailable and is logged; it never stops the app. The app never downloads
 * model files.</p>
 */
public final class OnnxEmbeddingAdapter
        implements EmbeddingService, TokenCounter, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(OnnxEmbeddingAdapter.class);

    // E5 models need this prefix for stored text.
    private static final String DOCUMENT_PREFIX = "passage: ";
    // E5 models need this prefix for a search query.
    private static final String QUERY_PREFIX = "query: ";
    private static final String TOKEN_TYPE_INPUT = "token_type_ids";

    // Null when the model is unavailable.
    private final LoadedModel loaded;

    public OnnxEmbeddingAdapter(
            ModelManifestReader reader, Resource manifest, Path modelDirectory) {
        this.loaded = load(reader, manifest, modelDirectory);
    }

    @Override
    public boolean isAvailable() {
        return loaded != null;
    }

    @Override
    public EmbeddingModel model() {
        return requireLoaded().identity();
    }

    @Override
    public Embedding embedDocument(String text) {
        return embed(DOCUMENT_PREFIX + text);
    }

    @Override
    public Embedding embedQuery(String text) {
        return embed(QUERY_PREFIX + text);
    }

    @Override
    public int count(String text) {
        return requireLoaded().tokenizer().encode(text, false, false).getIds().length;
    }

    @Override
    public void close() {
        if (loaded != null) {
            loaded.close();
        }
    }

    Embedding embed(String modelInput) {
        return run(requireLoaded(), modelInput);
    }

    /**
     * Returns the average vector of the real tokens, scaled to length 1.
     */
    static float[] meanPoolAndNormalize(float[][] tokenVectors, long[] attentionMask) {
        double[] mean = new double[tokenVectors[0].length];
        long realTokens = 0;
        for (int token = 0; token < tokenVectors.length; token++) {
            if (attentionMask[token] == 1) {
                realTokens++;
                for (int index = 0; index < mean.length; index++) {
                    mean[index] += tokenVectors[token][index];
                }
            }
        }
        double squares = 0;
        for (int index = 0; index < mean.length; index++) {
            mean[index] /= realTokens;
            squares += mean[index] * mean[index];
        }
        double norm = Math.sqrt(squares);
        float[] result = new float[mean.length];
        for (int index = 0; index < mean.length; index++) {
            result[index] = (float) (mean[index] / norm);
        }
        return result;
    }

    private LoadedModel requireLoaded() {
        if (loaded == null) {
            throw new IllegalStateException("The embedding model is not available");
        }
        return loaded;
    }

    private static LoadedModel load(
            ModelManifestReader reader, Resource manifestSource, Path directory) {
        String step = "read the model manifest";
        LoadedModel candidate = null;
        try {
            ModelManifest manifest = readManifest(reader, manifestSource);
            step = "check the model files";
            checkFiles(manifest, directory);
            step = "open the tokenizer and the model";
            candidate = open(manifest, directory);
            step = "embed a test sentence";
            run(candidate, DOCUMENT_PREFIX + "Ajarline");
            log.info("The embedding model {} at revision {} is ready",
                    manifest.modelId(), manifest.revision());
            return candidate;
        } catch (Exception | LinkageError failure) {
            // A native library that cannot load throws a LinkageError.
            if (candidate != null) {
                candidate.close();
            }
            log.error("Semantic search is unavailable. Cannot {}. Model directory: {}. "
                            + "Reason: {}",
                    step, directory.toAbsolutePath(), failure.getMessage(), failure);
            return null;
        }
    }

    private static ModelManifest readManifest(ModelManifestReader reader, Resource source)
            throws IOException {
        try (InputStream json = source.getInputStream()) {
            return reader.read(json);
        }
    }

    private static void checkFiles(ModelManifest manifest, Path directory)
            throws IOException, NoSuchAlgorithmException {
        for (ModelManifest.ModelFile file : manifest.files()) {
            Path path = directory.resolve(file.path());
            if (!Files.isRegularFile(path)) {
                throw new IllegalStateException("Model file is missing: " + file.path());
            }
            String actual = sha256Of(path);
            if (!actual.equals(file.sha256())) {
                throw new IllegalStateException("Wrong checksum for model file: "
                        + file.path() + ". Expected " + file.sha256() + " but was " + actual);
            }
        }
    }

    private static String sha256Of(Path path) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        // The model file is large, so it is read in parts.
        byte[] part = new byte[64 * 1024];
        try (InputStream content = Files.newInputStream(path)) {
            for (int length = content.read(part); length >= 0; length = content.read(part)) {
                digest.update(part, 0, length);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static LoadedModel open(ModelManifest manifest, Path directory)
            throws IOException, OrtException {
        // Without offline mode, the tokenizer library sends usage data over the network.
        System.setProperty("ai.djl.offline", "true");
        // The app checks the token limit itself, so the library must not cut any text.
        HuggingFaceTokenizer tokenizer = HuggingFaceTokenizer.newInstance(
                directory.resolve(manifest.tokenizerFile().path()),
                Map.of("truncation", "false", "padding", "false"));
        try (OrtSession.SessionOptions options = new OrtSession.SessionOptions()) {
            OrtEnvironment environment = OrtEnvironment.getEnvironment();
            OrtSession session = environment.createSession(
                    directory.resolve(manifest.onnxFile().path()).toString(), options);
            return new LoadedModel(environment, tokenizer, session,
                    new EmbeddingModel(manifest.modelId(), manifest.revision()));
        } catch (OrtException | RuntimeException | LinkageError failure) {
            tokenizer.close();
            throw failure;
        }
    }

    private static Embedding run(LoadedModel model, String modelInput) {
        Encoding encoding = encode(model, modelInput);
        long[] ids = encoding.getIds();
        if (ids.length > ModelManifest.MAX_TOKENS) {
            throw new IllegalStateException("The input has " + ids.length
                    + " tokens. The model limit is " + ModelManifest.MAX_TOKENS);
        }
        long[] attentionMask = encoding.getAttentionMask();
        float[][] tokenVectors =
                tokenVectorsOf(model, ids, attentionMask, encoding.getTypeIds());
        return new Embedding(meanPoolAndNormalize(tokenVectors, attentionMask));
    }

    // The libraries can throw their own runtime errors. Callers expect one type only.
    private static Encoding encode(LoadedModel model, String modelInput) {
        try {
            return model.tokenizer().encode(modelInput, true, false);
        } catch (RuntimeException failure) {
            throw new IllegalStateException("The tokenizer failed to run", failure);
        }
    }

    private static float[][] tokenVectorsOf(
            LoadedModel model, long[] ids, long[] attentionMask, long[] typeIds) {
        // Each text goes to the model alone, so there is no padding.
        try (OnnxTensor idTensor = tensor(model, ids);
             OnnxTensor maskTensor = tensor(model, attentionMask);
             OnnxTensor typeTensor = tensor(model, typeIds)) {
            Map<String, OnnxTensor> inputs = new HashMap<>();
            inputs.put("input_ids", idTensor);
            inputs.put("attention_mask", maskTensor);
            if (model.session().getInputNames().contains(TOKEN_TYPE_INPUT)) {
                inputs.put(TOKEN_TYPE_INPUT, typeTensor);
            }
            try (OrtSession.Result result = model.session().run(inputs)) {
                // The first output has one vector for each token of each text.
                float[][][] output = (float[][][]) result.get(0).getValue();
                return output[0];
            }
        } catch (OrtException | RuntimeException failure) {
            throw new IllegalStateException("The embedding model failed to run", failure);
        }
    }

    private static OnnxTensor tensor(LoadedModel model, long[] values) throws OrtException {
        return OnnxTensor.createTensor(model.environment(), new long[][]{values});
    }

    private record LoadedModel(
            OrtEnvironment environment,
            HuggingFaceTokenizer tokenizer,
            OrtSession session,
            EmbeddingModel identity
    ) implements AutoCloseable {

        @Override
        public void close() {
            tokenizer.close();
            try {
                session.close();
            } catch (OrtException failure) {
                log.warn("Cannot close the embedding model", failure);
            }
        }
    }
}
