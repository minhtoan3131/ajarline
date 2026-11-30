package vn.io.ajarline.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class FakeEmbeddingTestConfiguration {

    @Bean
    @Primary
    FakeEmbeddingService fakeEmbeddingService() {
        return new FakeEmbeddingService();
    }
}
