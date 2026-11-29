package vn.io.ajarline.retrieval.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import vn.io.ajarline.retrieval.gate.RelevanceGate;
import vn.io.ajarline.retrieval.lexical.LexicalEvidenceAggregator;
import vn.io.ajarline.retrieval.lexical.LexicalRankingPolicy;
import vn.io.ajarline.retrieval.model.GateDecision;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.retrieval.model.SearchTrace;
import vn.io.ajarline.retrieval.query.AliasExpander;
import vn.io.ajarline.retrieval.query.AliasExpansion;
import vn.io.ajarline.retrieval.query.AliasVocabulary;
import vn.io.ajarline.retrieval.query.QueryAnalysis;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.retrieval.query.SearchProbes;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Runs one search over the search data. This is the only entry point of search.
 *
 * <p>This class has no transaction. The vocabulary, the candidates and the final results
 * are each read in their own one. So a failed alias read does not stop the search, and
 * the last public check sees the newest state.</p>
 *
 * <p>A data failure or a Gate failure becomes {@link RetrievalUnavailableException}. It
 * is never reported as an empty result.</p>
 */
@Service
public class SearchService {

    /** Lexical search only. */
    static final String POLICY = "S1";

    private static final Logger log = LoggerFactory.getLogger(SearchService.class);

    private final AliasVocabularyService vocabularies;
    private final LexicalCandidateService candidates;
    private final ResultAssemblyService assemblyService;
    private final QueryAnalyzer analyzer;
    private final AliasExpander expander;
    private final LexicalEvidenceAggregator aggregator;
    private final LexicalRankingPolicy ranking;
    private final RelevanceGate gate;
    private final RetrievalConfig config;

    public SearchService(
            AliasVocabularyService vocabularies,
            LexicalCandidateService candidates,
            ResultAssemblyService assemblyService,
            QueryAnalyzer analyzer,
            AliasExpander expander,
            LexicalEvidenceAggregator aggregator,
            LexicalRankingPolicy ranking,
            RelevanceGate gate,
            RetrievalConfig config) {
        this.vocabularies = vocabularies;
        this.candidates = candidates;
        this.assemblyService = assemblyService;
        this.analyzer = analyzer;
        this.expander = expander;
        this.aggregator = aggregator;
        this.ranking = ranking;
        this.gate = gate;
        this.config = config;
    }

    /**
     * Returns one page of results and the trace of this run.
     *
     * @throws RetrievalUnavailableException when data cannot be read or the Gate fails
     */
    public SearchOutcome search(SearchRequest request) {
        long startedAt = System.nanoTime();
        QueryAnalysis analysis = analyzer.analyze(request.query());
        // Punctuation only: there is nothing to look up, so no data is read.
        if (!analysis.hasWords()) {
            return finish(request, analysis, Aliases.NONE, List.of(),
                    ResultAssemblyService.Assembly.NOTHING, startedAt);
        }

        Aliases aliases = expandAliases(request, analysis);
        SearchProbes probes = SearchProbes.from(analysis, aliases.expansions());
        LexicalCandidateService.Hits hits = readData(request, "candidates",
                () -> candidates.find(probes, request.types()));
        List<RetrievalCandidate> ranked = ranking.rankAndCut(aggregator.aggregate(
                analysis.units().size(), hits.ftsHits(), hits.exactHits()));
        // The Gate reads every ranked candidate before the page is cut.
        List<GateDecision> decisions = applyGate(request, ranked);

        List<UUID> acceptedIds = decisions.stream()
                .filter(GateDecision::passed)
                .map(decision -> decision.candidate().contentId())
                .toList();
        ResultAssemblyService.Assembly assembly = acceptedIds.isEmpty()
                ? ResultAssemblyService.Assembly.NOTHING
                : readData(request, "assembly", () -> assemblyService.assemble(
                        acceptedIds, request.types(), request.page(), request.size()));
        return finish(request, analysis, aliases, decisions, assembly, startedAt);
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

    // Other failures are bugs and must not look like a short outage.
    private <T> T readData(SearchRequest request, String step, Supplier<T> read) {
        try {
            return read.get();
        } catch (DataAccessException | TransactionException failure) {
            throw unavailable(request, step, failure);
        }
    }

    // Without a working Gate, no result is safe to show, so every failure counts.
    private List<GateDecision> applyGate(
            SearchRequest request, List<RetrievalCandidate> ranked) {
        try {
            return gate.evaluate(ranked);
        } catch (RuntimeException failure) {
            throw unavailable(request, "gate", failure);
        }
    }

    private static RetrievalUnavailableException unavailable(
            SearchRequest request, String step, RuntimeException failure) {
        log.error("Search is unavailable. requestId={} step={}",
                request.requestId(), step, failure);
        return new RetrievalUnavailableException(failure);
    }

    private SearchOutcome finish(
            SearchRequest request,
            QueryAnalysis analysis,
            Aliases aliases,
            List<GateDecision> decisions,
            ResultAssemblyService.Assembly assembly,
            long startedAt) {
        SearchResultPage page = assembly.page();
        SearchTrace trace = new SearchTrace(
                request,
                POLICY,
                config.version(),
                aliases.vocabularyVersion(),
                aliases.failure(),
                analysis,
                aliases.expansions(),
                decisions,
                assembly.droppedIds(),
                page.items().stream().map(entry -> entry.content().id()).toList(),
                page.hasMore(),
                page.noRelevantResult(),
                Duration.ofNanos(System.nanoTime() - startedAt));
        logTrace(trace);
        return new SearchOutcome(page, trace);
    }

    private static void logTrace(SearchTrace trace) {
        try {
            // The text of the trace is built only when DEBUG is on.
            log.debug("Search trace: {}", trace);
        } catch (RuntimeException failure) {
            // The log itself failed, so it cannot report this. The search is finished
            // and must still answer.
        }
    }

    private record Aliases(
            Long vocabularyVersion, List<AliasExpansion> expansions, String failure) {

        static final Aliases NONE = new Aliases(null, List.of(), null);
    }
}
