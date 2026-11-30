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
import vn.io.ajarline.retrieval.model.SearchPolicy;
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
 * <p>A data failure, a branch failure or a Gate failure becomes
 * {@link RetrievalUnavailableException}. It is never reported as an empty result.</p>
 */
@Service
public class SearchService {

    private static final Logger log = LoggerFactory.getLogger(SearchService.class);

    private final LexicalBranch lexicalBranch;
    private final SemanticBranch semanticBranch;
    private final ResultAssemblyService assemblyService;
    private final QueryAnalyzer analyzer;
    private final RelevanceGate gate;
    private final RetrievalConfig config;

    public SearchService(
            LexicalBranch lexicalBranch,
            SemanticBranch semanticBranch,
            ResultAssemblyService assemblyService,
            QueryAnalyzer analyzer,
            RelevanceGate gate,
            RetrievalConfig config) {
        this.lexicalBranch = lexicalBranch;
        this.semanticBranch = semanticBranch;
        this.assemblyService = assemblyService;
        this.analyzer = analyzer;
        this.gate = gate;
        this.config = config;
    }

    /**
     * Runs the public search policy, which is {@link SearchPolicy#S1}.
     *
     * @throws RetrievalUnavailableException when data cannot be read or the Gate fails
     */
    public SearchOutcome search(SearchRequest request) {
        return search(request, SearchPolicy.S1);
    }

    /**
     * Returns one page of results and the trace of this run.
     *
     * @throws RetrievalUnavailableException when the branch of the policy cannot run,
     *         when data cannot be read or when the Gate fails
     */
    public SearchOutcome search(SearchRequest request, SearchPolicy policy) {
        long startedAt = System.nanoTime();
        QueryAnalysis analysis = analyzer.analyze(request.query());
        // Punctuation only: there is nothing to look up, so no data is read.
        if (!analysis.hasWords()) {
            return finish(request, policy, analysis,
                    LexicalBranch.Result.NOT_RUN, SemanticBranch.Result.NOT_RUN,
                    List.of(), ResultAssemblyService.Assembly.NOTHING, startedAt);
        }

        LexicalBranch.Result lexical = policy == SearchPolicy.S1
                ? readData(request, "candidates",
                        () -> lexicalBranch.run(request, analysis))
                : LexicalBranch.Result.NOT_RUN;
        SemanticBranch.Result semantic = policy == SearchPolicy.S2
                ? runSemantic(request, analysis)
                : SemanticBranch.Result.NOT_RUN;
        List<RetrievalCandidate> ranked = switch (policy) {
            case S1 -> lexical.candidates();
            case S2 -> semantic.candidates();
        };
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
        return finish(request, policy, analysis, lexical, semantic,
                decisions, assembly, startedAt);
    }

    private SemanticBranch.Result runSemantic(
            SearchRequest request, QueryAnalysis analysis) {
        try {
            return semanticBranch.run(request, analysis);
        } catch (BranchUnavailableException failure) {
            throw unavailable(request, "semantic", failure);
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
            SearchPolicy policy,
            QueryAnalysis analysis,
            LexicalBranch.Result lexical,
            SemanticBranch.Result semantic,
            List<GateDecision> decisions,
            ResultAssemblyService.Assembly assembly,
            long startedAt) {
        SearchResultPage page = assembly.page();
        SearchTrace trace = new SearchTrace(
                request,
                policy.name(),
                config.version(),
                lexical.vocabularyVersion(),
                lexical.aliasFailure(),
                semantic.embeddingModel(),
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
