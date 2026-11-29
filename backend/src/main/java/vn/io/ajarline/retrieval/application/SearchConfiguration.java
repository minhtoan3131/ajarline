package vn.io.ajarline.retrieval.application;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.io.ajarline.retrieval.model.RetrievalConfig;

/**
 * Wires the parts of public search.
 */
@Configuration(proxyBeanMethods = false)
class SearchConfiguration {

    @Bean
    RetrievalConfig retrievalConfig() {
        return RetrievalConfig.current();
    }
}
