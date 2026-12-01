package vn.io.ajarline.retrieval.application;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vn.io.ajarline.retrieval.fusion.ReciprocalRankFusion;
import vn.io.ajarline.retrieval.gate.RelevanceGate;
import vn.io.ajarline.retrieval.lexical.LexicalEvidenceAggregator;
import vn.io.ajarline.retrieval.lexical.LexicalRankingPolicy;
import vn.io.ajarline.retrieval.model.RankingConfig;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.query.AliasExpander;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.retrieval.query.QuerySignalDetector;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;
import vn.io.ajarline.retrieval.ranking.BoundedReranker;
import vn.io.ajarline.retrieval.ranking.ExactEvidenceRule;
import vn.io.ajarline.retrieval.ranking.ExactLookupRule;
import vn.io.ajarline.retrieval.ranking.FreshnessRule;
import vn.io.ajarline.retrieval.ranking.LearningRule;

/**
 * Wires the parts of public search.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({SearchProperties.class, CandidateProperties.class})
class SearchConfiguration {

    @Bean
    RetrievalConfig retrievalConfig(CandidateConfigLoader loader) {
        return loader.override().config();
    }

    @Bean
    QuerySignalDetector querySignalDetector(RetrievalConfig config) {
        RankingConfig ranking = config.ranking();
        return new QuerySignalDetector(
                ranking.learningPhrases(),
                ranking.timePhrases(),
                ranking.exactLookupMaxUnits(),
                config.genericTechnicalExpressions());
    }

    // The extractor bean is the one that builds the search data, so query and index
    // find expressions in the same way.
    @Bean
    QueryAnalyzer queryAnalyzer(
            TechnicalExpressionExtractor extractor,
            RetrievalConfig config,
            QuerySignalDetector signalDetector) {
        return new QueryAnalyzer(extractor, config.lowInformationWords(), signalDetector);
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
    LearningRule learningRule(RetrievalConfig config) {
        return new LearningRule(config);
    }

    @Bean
    FreshnessRule freshnessRule(RetrievalConfig config) {
        return new FreshnessRule(config);
    }

    @Bean
    ExactLookupRule exactLookupRule(ExactEvidenceRule exactEvidenceRule) {
        return new ExactLookupRule(exactEvidenceRule);
    }

    @Bean
    RelevanceGate relevanceGate(RetrievalConfig config) {
        return new RelevanceGate(config);
    }
}
