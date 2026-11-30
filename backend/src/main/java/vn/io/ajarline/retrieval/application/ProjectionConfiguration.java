package vn.io.ajarline.retrieval.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import vn.io.ajarline.retrieval.projection.LexicalDocumentBuilder;
import vn.io.ajarline.retrieval.projection.MarkdownSectionParser;
import vn.io.ajarline.retrieval.projection.MarkdownStructureParser;
import vn.io.ajarline.retrieval.projection.PassageBuilder;
import vn.io.ajarline.retrieval.projection.TokenCounter;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;

/**
 * Wires the parts of the projection worker.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ProjectionWorkerProperties.class)
class ProjectionConfiguration {

    @Bean
    MarkdownStructureParser markdownStructureParser() {
        return new MarkdownStructureParser();
    }

    @Bean
    TechnicalExpressionExtractor technicalExpressionExtractor() {
        return new TechnicalExpressionExtractor();
    }

    @Bean
    LexicalDocumentBuilder lexicalDocumentBuilder(TechnicalExpressionExtractor extractor) {
        return new LexicalDocumentBuilder(extractor);
    }

    @Bean
    MarkdownSectionParser markdownSectionParser() {
        return new MarkdownSectionParser();
    }

    @Bean
    PassageBuilder passageBuilder(TechnicalExpressionExtractor extractor, TokenCounter tokens) {
        return new PassageBuilder(extractor, tokens);
    }

    // Without this class, Spring ignores every @Scheduled method.
    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    @ConditionalOnBooleanProperty("ajarline.projection.worker.enabled")
    static class Schedule {
    }
}
