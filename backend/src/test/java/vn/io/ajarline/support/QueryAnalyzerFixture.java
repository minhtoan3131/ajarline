package vn.io.ajarline.support;

import vn.io.ajarline.retrieval.model.RankingConfig;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.retrieval.query.QuerySignalDetector;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;

/**
 * Builds the query analyzer with the same values as the application.
 */
public final class QueryAnalyzerFixture {

    private QueryAnalyzerFixture() {
    }

    public static QueryAnalyzer current() {
        RetrievalConfig config = RetrievalConfig.current();
        RankingConfig ranking = config.ranking();
        return new QueryAnalyzer(
                new TechnicalExpressionExtractor(),
                config.lowInformationWords(),
                new QuerySignalDetector(
                        ranking.learningPhrases(),
                        ranking.timePhrases(),
                        ranking.exactLookupMaxUnits(),
                        config.genericTechnicalExpressions()));
    }
}
