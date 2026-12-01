package vn.io.ajarline.retrieval.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import vn.io.ajarline.learning.contract.LearningPosition;
import vn.io.ajarline.retrieval.contract.SearchPolicy;
import vn.io.ajarline.retrieval.fusion.ReciprocalRankFusion;
import vn.io.ajarline.retrieval.gate.RelevanceGate;
import vn.io.ajarline.retrieval.model.GateDecision;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.retrieval.model.SearchTrace;
import vn.io.ajarline.retrieval.query.QueryAnalysis;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.retrieval.query.QuerySignal;
import vn.io.ajarline.retrieval.ranking.BoundedReranker;
import vn.io.ajarline.retrieval.ranking.ExactEvidenceRule;
import vn.io.ajarline.retrieval.ranking.ExactLookupRule;
import vn.io.ajarline.retrieval.ranking.FreshnessRule;
import vn.io.ajarline.retrieval.ranking.LearningRule;
import vn.io.ajarline.retrieval.ranking.RankingContext;
import vn.io.ajarline.retrieval.ranking.RankingRule;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Runs one search over the search data. This is the only entry point of search.
 *
 * <p>Policy S0 is only for comparison. It skips the Gate and never falls back to
 * another policy.</p>
 *
 * <p>Policy S1 or S2 runs one branch. When it cannot run, the other branch runs once.
 * Policies S3, S4 and S5 run both branches and merge their ranked lists. S4 then ranks
 * the merged list again by exact matches. S5 also uses what the query asks for, and
 * reads the data of a signal only when the query has that signal. When that data cannot
 * be read, S4 ranks the list instead. When one branch cannot run, the list of the other
 * one is used alone and is not ranked again. No branch runs twice. A result of another
 * policy than the requested one is marked as degraded.</p>
 *
 * <p>This class has no transaction. Each read has its own one. So a failed alias read
 * does not stop the search, and the last public check sees the newest state.</p>
 *
 * <p>When no safe answer exists, the search ends with
 * {@link RetrievalUnavailableException}. A failure is never reported as an empty
 * result.</p>
 */
@Service
public class SearchService {

    private static final Logger log = LoggerFactory.getLogger(SearchService.class);

    private final LexicalBranch lexicalBranch;
    private final SemanticBranch semanticBranch;
    private final SimpleBranch simpleBranch;
    private final ReciprocalRankFusion fusion;
    private final BoundedReranker reranker;
    private final ExactEvidenceRule exactEvidenceRule;
    private final LearningRule learningRule;
    private final FreshnessRule freshnessRule;
    private final ExactLookupRule exactLookupRule;
    private final RankingFactService rankingFacts;
    private final ResultAssemblyService assemblyService;
    private final QueryAnalyzer analyzer;
    private final RelevanceGate gate;
    private final RetrievalConfig config;
    private final SearchProperties properties;
    private final Clock clock;

    public SearchService(
            LexicalBranch lexicalBranch,
            SemanticBranch semanticBranch,
            SimpleBranch simpleBranch,
            ReciprocalRankFusion fusion,
            BoundedReranker reranker,
            ExactEvidenceRule exactEvidenceRule,
            LearningRule learningRule,
            FreshnessRule freshnessRule,
            ExactLookupRule exactLookupRule,
            RankingFactService rankingFacts,
            ResultAssemblyService assemblyService,
            QueryAnalyzer analyzer,
            RelevanceGate gate,
            RetrievalConfig config,
            SearchProperties properties,
            Clock clock) {
        this.lexicalBranch = lexicalBranch;
        this.semanticBranch = semanticBranch;
        this.simpleBranch = simpleBranch;
        this.fusion = fusion;
        this.reranker = reranker;
        this.exactEvidenceRule = exactEvidenceRule;
        this.learningRule = learningRule;
        this.freshnessRule = freshnessRule;
        this.exactLookupRule = exactLookupRule;
        this.rankingFacts = rankingFacts;
        this.assemblyService = assemblyService;
        this.analyzer = analyzer;
        this.gate = gate;
        this.config = config;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Runs the default policy of this environment.
     *
     * @throws RetrievalUnavailableException when no branch can run, when data cannot be
     *         read or when the Gate fails
     */
    public SearchOutcome search(SearchRequest request) {
        return search(request, properties.defaultPolicy());
    }

    /**
     * Returns one page of results and the trace of this run.
     *
     * @param requestedPolicy the policy to try first
     * @throws RetrievalUnavailableException when no branch can run, when data cannot be
     *         read or when the Gate fails
     */
    public SearchOutcome search(SearchRequest request, SearchPolicy requestedPolicy) {
        long startedAt = System.nanoTime();
        QueryAnalysis analysis = analyzer.analyze(request.query());
        // Punctuation only: there is nothing to look up, so no data is read.
        if (!analysis.hasWords()) {
            return finish(request, requestedPolicy, analysis,
                    CandidateRun.nothing(requestedPolicy),
                    List.of(), ResultAssemblyService.Assembly.NOTHING, startedAt);
        }

        CandidateRun run = findCandidates(request, requestedPolicy, analysis);
        // S0 is only for comparison. It skips the Gate, so it has no Gate decisions.
        boolean skipsGate = requestedPolicy == SearchPolicy.S0;
        // The Gate reads every ranked candidate before the page is cut.
        List<GateDecision> decisions =
                skipsGate ? List.of() : applyGate(request, run.candidates());

        List<UUID> acceptedIds = skipsGate
                ? run.candidates().stream().map(RetrievalCandidate::contentId).toList()
                : decisions.stream()
                        .filter(GateDecision::passed)
                        .map(decision -> decision.candidate().contentId())
                        .toList();
        ResultAssemblyService.Assembly assembly = acceptedIds.isEmpty()
                ? ResultAssemblyService.Assembly.NOTHING
                : readData(request, "assembly", () -> assemblyService.assemble(
                        acceptedIds, request.types(), request.page(), request.size()));
        return finish(request, requestedPolicy, analysis, run,
                decisions, assembly, startedAt);
    }

    private CandidateRun findCandidates(
            SearchRequest request, SearchPolicy requestedPolicy, QueryAnalysis analysis) {
        return switch (requestedPolicy) {
            case S0 -> runSimple(request);
            case S1, S2 -> runOneBranch(request, requestedPolicy, analysis);
            case S3 -> runBothBranches(request, requestedPolicy, analysis);
            case S4, S5 -> runAndRank(request, requestedPolicy, analysis);
        };
    }

    // S0 has no other branch to fall back to, so a failed read ends the search.
    private CandidateRun runSimple(SearchRequest request) {
        return CandidateRun.bySimpleWords(
                readData(request, "simple", () -> simpleBranch.run(request)));
    }

    // A branch that finds nothing gives a normal answer. Only a branch that cannot run
    // starts the other one.
    private CandidateRun runOneBranch(
            SearchRequest request, SearchPolicy requestedPolicy, QueryAnalysis analysis) {
        try {
            return runBranch(requestedPolicy, request, analysis);
        } catch (BranchUnavailableException failure) {
            return runFallback(request, requestedPolicy, analysis, failure);
        }
    }

    // Only a merged list can be ranked again. A result of one branch stays as it is.
    private CandidateRun runAndRank(
            SearchRequest request, SearchPolicy requestedPolicy, QueryAnalysis analysis) {
        CandidateRun merged = runBothBranches(request, requestedPolicy, analysis);
        if (merged.policy() != SearchPolicy.S3) {
            return merged;
        }
        List<RetrievalCandidate> pool = merged.candidates();
        // An empty list has nothing to rank, so no ranking data is read.
        if (pool.isEmpty()) {
            return merged.reranked(requestedPolicy, pool, null, null);
        }
        SearchPolicy rankedPolicy = requestedPolicy;
        String fallbackReason = null;
        RankingContext context = RankingContext.forS4(analysis.signals());
        if (requestedPolicy == SearchPolicy.S5) {
            try {
                context = readRankingContext(analysis, pool);
            } catch (DataAccessException | TransactionException failure) {
                // Without the data, no rule of S5 can run. S4 needs no data.
                rankedPolicy = SearchPolicy.S4;
                fallbackReason = failure.getClass().getSimpleName();
                logRankingFallback(request, fallbackReason, failure);
            }
        }
        // A failure of a rule is a bug, so it is not caught.
        return merged.reranked(
                rankedPolicy,
                reranker.rerank(pool, rulesOf(rankedPolicy), context),
                context.now(),
                fallbackReason);
    }

    // Data is read only for the signals that this query has. A failed read stops the
    // reading, so the caller can drop every rule of S5 at once.
    private RankingContext readRankingContext(
            QueryAnalysis analysis, List<RetrievalCandidate> pool) {
        List<UUID> ids = pool.stream().map(RetrievalCandidate::contentId).toList();
        Map<UUID, LearningPosition> positions =
                analysis.hasSignal(QuerySignal.Type.LEARNING)
                        ? rankingFacts.positionsOf(ids)
                        : Map.of();
        Map<UUID, Instant> freshness = Map.of();
        Instant now = null;
        if (analysis.hasSignal(QuerySignal.Type.TIME)) {
            freshness = rankingFacts.freshnessOf(ids);
            // Read one time, so every age is measured from the same moment.
            now = clock.instant();
        }
        return RankingContext.forS5(analysis.signals(), positions, freshness, now);
    }

    // The order of the rules is fixed, so the same input always gives the same sum.
    private List<RankingRule> rulesOf(SearchPolicy policy) {
        return policy == SearchPolicy.S5
                ? List.of(exactEvidenceRule, learningRule, freshnessRule, exactLookupRule)
                : List.of(exactEvidenceRule);
    }

    // The lexical branch runs first because it needs no model.
    private CandidateRun runBothBranches(
            SearchRequest request, SearchPolicy requestedPolicy, QueryAnalysis analysis) {
        LexicalBranch.Result byWords;
        try {
            byWords = lexicalBranch.run(request, analysis);
        } catch (BranchUnavailableException wordsFailure) {
            return runByMeaningAlone(request, requestedPolicy, analysis, wordsFailure);
        }
        SemanticBranch.Result byMeaning;
        try {
            byMeaning = semanticBranch.run(request, analysis);
        } catch (BranchUnavailableException meaningFailure) {
            logFallback(request, requestedPolicy, meaningFailure);
            return CandidateRun.byWords(byWords).after(meaningFailure);
        }
        return CandidateRun.hybrid(byWords, byMeaning,
                fusion.fuse(byWords.candidates(), byMeaning.candidates()));
    }

    private CandidateRun runByMeaningAlone(
            SearchRequest request,
            SearchPolicy requestedPolicy,
            QueryAnalysis analysis,
            BranchUnavailableException wordsFailure) {
        CandidateRun run;
        try {
            run = CandidateRun.byMeaning(semanticBranch.run(request, analysis));
        } catch (BranchUnavailableException meaningFailure) {
            throw noBranchLeft(request, wordsFailure, meaningFailure);
        }
        // Log only now: the search is degraded only when this branch has answered.
        logFallback(request, requestedPolicy, wordsFailure);
        return run.after(wordsFailure);
    }

    private CandidateRun runFallback(
            SearchRequest request,
            SearchPolicy requestedPolicy,
            QueryAnalysis analysis,
            BranchUnavailableException firstFailure) {
        CandidateRun run;
        try {
            run = runBranch(otherPolicy(requestedPolicy), request, analysis);
        } catch (BranchUnavailableException secondFailure) {
            throw noBranchLeft(request, firstFailure, secondFailure);
        }
        logFallback(request, requestedPolicy, firstFailure);
        return run.after(firstFailure);
    }

    private CandidateRun runBranch(
            SearchPolicy policy, SearchRequest request, QueryAnalysis analysis) {
        return switch (policy) {
            case S1 -> CandidateRun.byWords(lexicalBranch.run(request, analysis));
            case S2 -> CandidateRun.byMeaning(semanticBranch.run(request, analysis));
            case S0, S3, S4, S5 -> throw new IllegalStateException(
                    policy + " does not run one branch.");
        };
    }

    private static SearchPolicy otherPolicy(SearchPolicy policy) {
        return switch (policy) {
            case S1 -> SearchPolicy.S2;
            case S2 -> SearchPolicy.S1;
            case S0, S3, S4, S5 -> throw new IllegalStateException(
                    policy + " has no other branch.");
        };
    }

    private static void logFallback(
            SearchRequest request,
            SearchPolicy failedPolicy,
            BranchUnavailableException failure) {
        // A missing model is logged once at startup. It must not fill the log.
        if (!BranchUnavailableException.MODEL_UNAVAILABLE.equals(failure.reason())) {
            log.warn("Search is degraded. requestId={} failedPolicy={} reason={}",
                    request.requestId(), failedPolicy, failure.reason(), failure);
        }
    }

    private static void logRankingFallback(
            SearchRequest request, String reason, RuntimeException failure) {
        // A failed read is not reported at startup, so each run logs it.
        log.warn("Search is degraded. requestId={} failedPolicy={} reason={}",
                request.requestId(), SearchPolicy.S5, reason, failure);
    }

    private static RetrievalUnavailableException noBranchLeft(
            SearchRequest request,
            BranchUnavailableException firstFailure,
            BranchUnavailableException secondFailure) {
        RetrievalUnavailableException unavailable =
                new RetrievalUnavailableException(secondFailure);
        // The first failure is often the one to fix, so the log must show it too.
        unavailable.addSuppressed(firstFailure);
        log.error("Search is unavailable. requestId={} step=candidates",
                request.requestId(), unavailable);
        return unavailable;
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
            SearchPolicy requestedPolicy,
            QueryAnalysis analysis,
            CandidateRun run,
            List<GateDecision> decisions,
            ResultAssemblyService.Assembly assembly,
            long startedAt) {
        SearchResultPage page = assembly.page();
        SearchTrace trace = new SearchTrace(
                request,
                requestedPolicy.name(),
                run.policy().name(),
                config.version(),
                run.lexical().vocabularyVersion(),
                run.lexical().aliasFailure(),
                run.semantic().embeddingModel(),
                run.fallbackReason(),
                run.rerankNow(),
                analysis,
                run.lexical().expansions(),
                decisions,
                assembly.droppedIds(),
                page.items().stream().map(entry -> entry.content().id()).toList(),
                page.hasMore(),
                page.noRelevantResult(),
                Duration.ofNanos(System.nanoTime() - startedAt));
        logTrace(trace);
        boolean degraded = run.policy() != requestedPolicy;
        return new SearchOutcome(page, trace, degraded);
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

    /**
     * What the branches of one search have found. A branch that did not run has the
     * value {@code NOT_RUN}.
     *
     * @param candidates what the Gate reads, in rank order
     * @param fallbackReason why the requested policy did not run; null when it ran
     * @param rerankNow the time that ranking measured ages from; null when it did not
     */
    private record CandidateRun(
            SearchPolicy policy,
            LexicalBranch.Result lexical,
            SemanticBranch.Result semantic,
            List<RetrievalCandidate> candidates,
            String fallbackReason,
            Instant rerankNow) {

        static CandidateRun nothing(SearchPolicy policy) {
            return new CandidateRun(policy, LexicalBranch.Result.NOT_RUN,
                    SemanticBranch.Result.NOT_RUN, List.of(), null, null);
        }

        static CandidateRun byWords(LexicalBranch.Result result) {
            return new CandidateRun(SearchPolicy.S1, result,
                    SemanticBranch.Result.NOT_RUN, result.candidates(), null, null);
        }

        static CandidateRun byMeaning(SemanticBranch.Result result) {
            return new CandidateRun(SearchPolicy.S2, LexicalBranch.Result.NOT_RUN,
                    result, result.candidates(), null, null);
        }

        static CandidateRun hybrid(
                LexicalBranch.Result byWords,
                SemanticBranch.Result byMeaning,
                List<RetrievalCandidate> merged) {
            return new CandidateRun(
                    SearchPolicy.S3, byWords, byMeaning, merged, null, null);
        }

        static CandidateRun bySimpleWords(List<RetrievalCandidate> found) {
            return new CandidateRun(SearchPolicy.S0, LexicalBranch.Result.NOT_RUN,
                    SemanticBranch.Result.NOT_RUN, found, null, null);
        }

        CandidateRun after(BranchUnavailableException failure) {
            return new CandidateRun(
                    policy, lexical, semantic, candidates, failure.reason(), rerankNow);
        }

        CandidateRun reranked(
                SearchPolicy rankedPolicy,
                List<RetrievalCandidate> ranked,
                Instant now,
                String reason) {
            return new CandidateRun(
                    rankedPolicy, lexical, semantic, ranked, reason, now);
        }
    }
}
