package vn.io.ajarline.retrieval.infrastructure.embedding;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import vn.io.ajarline.retrieval.semantic.EmbeddingService;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "ajarline.embedding.model-dir=target/no-model")
@Import(PostgreSqlTestConfiguration.class)
class EmbeddingUnavailableStartupIT {

    @Autowired
    private EmbeddingService embeddings;

    @Test
    void context_ShouldStart_WhenModelFilesAreMissing() {
        assertThat(embeddings.isAvailable()).isFalse();
    }
}
