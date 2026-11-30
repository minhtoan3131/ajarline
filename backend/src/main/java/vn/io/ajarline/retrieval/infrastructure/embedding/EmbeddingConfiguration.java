package vn.io.ajarline.retrieval.infrastructure.embedding;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

/**
 * Loads the embedding model once when the app starts.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(EmbeddingProperties.class)
class EmbeddingConfiguration {

    // The build copies this file from the model folder of the repository.
    private static final String MANIFEST = "model/multilingual-e5-small.json";

    @Bean
    OnnxEmbeddingAdapter onnxEmbeddingAdapter(EmbeddingProperties properties) {
        return new OnnxEmbeddingAdapter(new ModelManifestReader(),
                new ClassPathResource(MANIFEST), properties.modelPath());
    }
}
