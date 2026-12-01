package vn.io.ajarline.retrieval.application;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.io.ajarline.retrieval.fusion.ReciprocalRankFusion;
import vn.io.ajarline.retrieval.gate.RelevanceGate;
import vn.io.ajarline.retrieval.lexical.LexicalEvidenceAggregator;
import vn.io.ajarline.retrieval.lexical.LexicalRankingPolicy;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.query.AliasExpander;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;
import vn.io.ajarline.retrieval.ranking.BoundedReranker;
import vn.io.ajarline.retrieval.ranking.ExactEvidenceRule;

/**
 * Wires the parts of public search.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SearchProperties.class)
class SearchConfiguration {

    @Bean
    RetrievalConfig retrievalConfig() {
        return RetrievalConfig.current();
    }

    // The extractor bean is the one that builds the search data, so query and index
    // find expressions in the same way.
    @Bean
    QueryAnalyzer queryAnalyzer(
            TechnicalExpressionExtractor extractor, RetrievalConfig config) {
        return new QueryAnalyzer(extractor, config.lowInformationWords());
    }

    @Bean
    AliasExpander aliasExpander() {
        return new AliasExpander();
    }

    @Bean
    LexicalEvidenceAggregator lexicalEvidenceAggregator() {
        return new LexicalEvidenceAggregator();
    }

    @Bean
    LexicalRankingPolicy lexicalRankingPolicy(RetrievalConfig config) {
        return new LexicalRankingPolicy(config);
    }

    @Bean
    ReciprocalRankFusion reciprocalRankFusion(RetrievalConfig config) {
        return new ReciprocalRankFusion(config);
    }

    @Bean
    BoundedReranker boundedReranker(RetrievalConfig config) {
        return new BoundedReranker(config);
    }

    @Bean
    ExactEvidenceRule exactEvidenceRule(RetrievalConfig config) {
        return new ExactEvidenceRule(config);
    }

    @Bean
    RelevanceGate relevanceGate(RetrievalConfig config) {
        return new RelevanceGate(config);
    }
}
