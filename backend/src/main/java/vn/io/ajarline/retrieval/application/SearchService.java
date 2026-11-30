package vn.io.ajarline.retrieval.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import vn.io.ajarline.retrieval.gate.RelevanceGate;
import vn.io.ajarline.retrieval.model.GateDecision;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.retrieval.model.SearchTrace;
import vn.io.ajarline.retrieval.query.QueryAnalysis;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Runs one search over the search data. This is the only entry point of search.
 *
 * <p>This class has no transaction. Each read has its own one. So a failed alias read
 * does not stop the search, and the last public check sees the newest state.</p>
 *
 * <p>A data failure or a Gate failure becomes {@link RetrievalUnavailableException}. It
 * is never reported as an empty result.</p>
 */
@Service
public class SearchService {

    /** Lexical search only. */
    static final String POLICY = "S1";

    private static final Logger log = LoggerFactory.getLogger(SearchService.class);

    private final LexicalBranch lexicalBranch;
    private final ResultAssemblyService assemblyService;
    private final QueryAnalyzer analyzer;
    private final RelevanceGate gate;
    private final RetrievalConfig config;

    public SearchService(
            LexicalBranch lexicalBranch,
            ResultAssemblyService assemblyService,
            QueryAnalyzer analyzer,
            RelevanceGate gate,
            RetrievalConfig config) {
        this.lexicalBranch = lexicalBranch;
        this.assemblyService = assemblyService;
        this.analyzer = analyzer;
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
            return finish(request, analysis, LexicalBranch.Result.NOT_RUN, List.of(),
                    ResultAssemblyService.Assembly.NOTHING, startedAt);
        }

        LexicalBranch.Result lexical = readData(request, "candidates",
                () -> lexicalBranch.run(request, analysis));
        // The Gate reads every ranked candidate before the page is cut.
        List<GateDecision> decisions = applyGate(request, lexical.candidates());

        List<UUID> acceptedIds = decisions.stream()
                .filter(GateDecision::passed)
                .map(decision -> decision.candidate().contentId())
                .toList();
        ResultAssemblyService.Assembly assembly = acceptedIds.isEmpty()
                ? ResultAssemblyService.Assembly.NOTHING
                : readData(request, "assembly", () -> assemblyService.assemble(
                        acceptedIds, request.types(), request.page(), request.size()));
        return finish(request, analysis, lexical, decisions, assembly, startedAt);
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
            LexicalBranch.Result lexical,
            List<GateDecision> decisions,
            ResultAssemblyService.Assembly assembly,
            long startedAt) {
        SearchResultPage page = assembly.page();
        SearchTrace trace = new SearchTrace(
                request,
                POLICY,
                config.version(),
                lexical.vocabularyVersion(),
                lexical.aliasFailure(),
                analysis,
                lexical.expansions(),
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
}
