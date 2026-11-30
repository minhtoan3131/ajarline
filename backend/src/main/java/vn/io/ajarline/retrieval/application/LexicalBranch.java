package vn.io.ajarline.retrieval.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.retrieval.lexical.LexicalEvidenceAggregator;
import vn.io.ajarline.retrieval.lexical.LexicalRankingPolicy;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.retrieval.query.AliasExpander;
import vn.io.ajarline.retrieval.query.AliasExpansion;
import vn.io.ajarline.retrieval.query.AliasVocabulary;
import vn.io.ajarline.retrieval.query.QueryAnalysis;
import vn.io.ajarline.retrieval.query.SearchProbes;

import java.util.List;
import java.util.Set;

/**
 * Finds the ranked candidates of one search by their words.
 *
 * <p>A failed alias step does not stop the branch. A failed read of the candidates
 * becomes {@link BranchUnavailableException}. Other failures are bugs and are not
 * changed.</p>
 */
@Component
class LexicalBranch {

    private static final Logger log = LoggerFactory.getLogger(LexicalBranch.class);

    private final AliasVocabularyService vocabularies;
    private final LexicalCandidateService candidates;
    private final AliasExpander expander;
    private final LexicalEvidenceAggregator aggregator;
    private final LexicalRankingPolicy ranking;

    LexicalBranch(
            AliasVocabularyService vocabularies,
            LexicalCandidateService candidates,
            AliasExpander expander,
            LexicalEvidenceAggregator aggregator,
            LexicalRankingPolicy ranking) {
        this.vocabularies = vocabularies;
        this.candidates = candidates;
        this.expander = expander;
        this.aggregator = aggregator;
        this.ranking = ranking;
    }

    Result run(SearchRequest request, QueryAnalysis analysis) {
        Aliases aliases = expandAliases(request, analysis);
        SearchProbes probes = SearchProbes.from(analysis, aliases.expansions());
        LexicalCandidateService.Hits hits = findHits(probes, request.types());
        List<RetrievalCandidate> ranked = ranking.rankAndCut(aggregator.aggregate(
                analysis.units().size(), hits.ftsHits(), hits.exactHits()));
        return new Result(
                ranked, aliases.vocabularyVersion(), aliases.failure(), aliases.expansions());
    }

    private LexicalCandidateService.Hits findHits(
            SearchProbes probes, Set<ContentType> types) {
        try {
            return candidates.find(probes, types);
        } catch (DataAccessException | TransactionException failure) {
            throw BranchUnavailableException.causedBy(failure);
        }
    }

    private Aliases expandAliases(SearchRequest request, QueryAnalysis analysis) {
        try {
            AliasVocabulary vocabulary = vocabularies.read();
            return new Aliases(
                    vocabulary.version(), expander.expand(analysis, vocabulary), null);
        } catch (RuntimeException failure) {
            // Aliases only add results. The typed words can still be searched.
            log.warn("Search runs without aliases. requestId={}",
                    request.requestId(), failure);
            return new Aliases(null, List.of(), failure.getClass().getSimpleName());
        }
    }

    /**
     * @param candidates in rank order
     * @param vocabularyVersion null when the vocabulary was not read or the read failed
     * @param aliasFailure the failure type of the alias step; null when it did not fail
     */
    record Result(
            List<RetrievalCandidate> candidates,
            Long vocabularyVersion,
            String aliasFailure,
            List<AliasExpansion> expansions) {

        static final Result NOT_RUN = new Result(List.of(), null, null, List.of());

        Result {
            candidates = List.copyOf(candidates);
            expansions = List.copyOf(expansions);
        }
    }

    private record Aliases(
            Long vocabularyVersion, List<AliasExpansion> expansions, String failure) {
    }
}
