package vn.io.ajarline.retrieval.application;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionSystemException;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.retrieval.gate.RelevanceGate;
import vn.io.ajarline.retrieval.lexical.LexicalEvidenceAggregator;
import vn.io.ajarline.retrieval.lexical.LexicalRankingPolicy;
import vn.io.ajarline.retrieval.model.FtsHit;
import vn.io.ajarline.retrieval.model.GateDecision;
import vn.io.ajarline.retrieval.model.LexicalField;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.model.SearchPolicy;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.retrieval.model.SemanticEvidence;
import vn.io.ajarline.retrieval.query.AliasExpander;
import vn.io.ajarline.retrieval.query.AliasVocabulary;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.retrieval.query.SearchProbes;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SearchServiceTest {

    private static final Set<ContentType> ALL_TYPES = EnumSet.allOf(ContentType.class);
    private static final UUID STRONG = new UUID(0, 1);
    private static final UUID WEAK = new UUID(0, 2);
    private static final ResultAssemblyService.Assembly ASSEMBLED =
            new ResultAssemblyService.Assembly(
                    new SearchResultPage(List.of(), false, false), List.of());
    private static final EmbeddingModel MODEL =
            new EmbeddingModel("test-model", "test-revision");

    private final RetrievalConfig config = RetrievalConfig.current();
    private final AliasVocabularyService vocabularies = mock();
    private final LexicalCandidateService candidates = mock();
    private final ResultAssemblyService assemblyService = mock();
    private final RelevanceGate gate = spy(new RelevanceGate(config));
    private final SemanticBranch semanticBranch = mock();
    private final SearchService search = new SearchService(
            new LexicalBranch(
                    vocabularies,
                    candidates,
                    new AliasExpander(),
                    new LexicalEvidenceAggregator(),
                    new LexicalRankingPolicy(config)),
            semanticBranch,
            assemblyService,
            new QueryAnalyzer(
                    new TechnicalExpressionExtractor(), config.lowInformationWords()),
            gate,
            config);

    // The package logger also receives the events of the search branches.
    private final Logger logger = (Logger) LoggerFactory.getLogger(
            SearchService.class.getPackageName());
    private final Level levelBefore = logger.getLevel();

    @BeforeEach
    void prepareAWorkingSearch() {
        when(vocabularies.read()).thenReturn(new AliasVocabulary(7, List.of()));
        when(candidates.find(any(), any()))
                .thenAnswer(invocation -> hitsFor(invocation.getArgument(0)));
        when(assemblyService.assemble(any(), any(), anyInt(), anyInt())).thenReturn(ASSEMBLED);
    }

    @AfterEach
    void restoreLogger() {
        logger.setLevel(levelBefore);
        logger.detachAndStopAllAppenders();
    }

    @ParameterizedTest
    @EnumSource(SearchPolicy.class)
    void search_ShouldReadNoData_WhenQueryHasPunctuationOnly(SearchPolicy policy) {
        SearchOutcome outcome = search.search(request("?!"), policy);

        assertThat(outcome.page().noRelevantResult()).isTrue();
        verifyNoInteractions(vocabularies, candidates, semanticBranch, assemblyService);
    }

    @ParameterizedTest
    @MethodSource("dataFailures")
    void search_ShouldBeUnavailable_WhenCandidatesCannotBeRead(RuntimeException failure) {
        doThrow(failure).when(candidates).find(any(), any());

        assertThatThrownBy(() -> search.search(request("alpha")))
                .isInstanceOf(RetrievalUnavailableException.class)
                .hasCause(failure);
    }

    @ParameterizedTest
    @MethodSource("dataFailures")
    void search_ShouldBeUnavailable_WhenResultsCannotBeRead(RuntimeException failure) {
        doThrow(failure).when(assemblyService).assemble(any(), any(), anyInt(), anyInt());

        assertThatThrownBy(() -> search.search(request("alpha")))
                .isInstanceOf(RetrievalUnavailableException.class)
                .hasCause(failure);
    }

    @Test
    void search_ShouldBeUnavailable_WhenGateFails() {
        doThrow(new IllegalStateException("broken gate")).when(gate).evaluate(any());

        assertThatThrownBy(() -> search.search(request("alpha")))
                .isInstanceOf(RetrievalUnavailableException.class);
        verifyNoInteractions(assemblyService);
    }

    @Test
    void search_ShouldKeepTheError_WhenTheFailureIsNotADataFailure() {
        IllegalStateException bug = new IllegalStateException("broken data");
        doThrow(bug).when(candidates).find(any(), any());

        assertThatThrownBy(() -> search.search(request("alpha"))).isSameAs(bug);
    }

    @Test
    void search_ShouldSearchTheTypedWords_WhenAliasesCannotBeRead() {
        doThrow(new DataAccessResourceFailureException("no vocabulary"))
                .when(vocabularies).read();

        SearchOutcome outcome = search.search(request("alpha"));

        assertThat(outcome.page()).isEqualTo(ASSEMBLED.page());
        assertThat(outcome.trace().aliasFailure())
                .isEqualTo("DataAccessResourceFailureException");
        assertThat(outcome.trace().vocabularyVersion()).isNull();
    }

    @Test
    void search_ShouldSendOnlyAcceptedIds_WhenOneCandidateFailsTheGate() {
        search.search(request("alpha beta gamma"));

        verify(assemblyService).assemble(List.of(STRONG), ALL_TYPES, 0, 10);
    }

    @Test
    void search_ShouldNotAssembleResults_WhenNoCandidatePasses() {
        SearchOutcome outcome = search.search(request("alpha beta gamma delta epsilon"));

        assertThat(outcome.page().noRelevantResult()).isTrue();
        assertThat(outcome.trace().decisions())
                .extracting(GateDecision::reason)
                .containsOnly(GateDecision.Reason.LOW_LEXICAL_QUALITY);
        verify(assemblyService, never()).assemble(any(), any(), anyInt(), anyInt());
    }

    @Test
    void search_ShouldRecordTheRunInTheTrace_WhenItSucceeds() {
        SearchOutcome outcome = search.search(request("alpha beta gamma"));

        assertThat(outcome.trace().request().requestId()).isEqualTo("a-request");
        assertThat(outcome.trace().policy()).isEqualTo("S1");
        assertThat(outcome.trace().configVersion()).isEqualTo(config.version());
        assertThat(outcome.trace().vocabularyVersion()).isEqualTo(7);
        assertThat(outcome.trace().decisions())
                .extracting(decision -> decision.candidate().contentId(), GateDecision::passed)
                .containsExactly(tuple(STRONG, true), tuple(WEAK, false));
        assertThat(outcome.trace().embeddingModel()).isNull();
        verifyNoInteractions(semanticBranch);
    }

    @Test
    void search_ShouldGiveTheSameResult_WhenDebugTraceIsOn() {
        logger.setLevel(Level.INFO);
        SearchOutcome quiet = search.search(request("alpha"));
        ListAppender<ILoggingEvent> log = recordLog(Level.DEBUG);

        SearchOutcome traced = search.search(request("alpha"));

        assertThat(traced.page()).isEqualTo(quiet.page());
        assertThat(traced.trace().decisions()).isEqualTo(quiet.trace().decisions());
        assertThat(log.list).extracting(ILoggingEvent::getFormattedMessage)
                .anyMatch(message -> message.startsWith("Search trace: "));
    }

    @Test
    void search_ShouldStillAnswer_WhenTheTraceLogFails() {
        Appender<ILoggingEvent> broken = mock();
        doThrow(new IllegalStateException("broken log"))
                .when(broken).doAppend(argThat(event -> event.getLevel() == Level.DEBUG));
        logger.setLevel(Level.DEBUG);
        logger.addAppender(broken);

        SearchOutcome outcome = search.search(request("alpha"));

        assertThat(outcome.page()).isEqualTo(ASSEMBLED.page());
    }

    @Test
    void search_ShouldNotLogTheQuery_WhenStepsFailAndDebugIsOff() {
        ListAppender<ILoggingEvent> log = recordLog(Level.INFO);
        doThrow(new IllegalStateException("no vocabulary")).when(vocabularies).read();
        doThrow(new IllegalStateException("broken gate")).when(gate).evaluate(any());

        assertThatThrownBy(() -> search.search(request("secretword")))
                .isInstanceOf(RetrievalUnavailableException.class);

        assertThat(log.list).hasSize(2).allSatisfy(event -> {
            assertThat(event.getFormattedMessage())
                    .contains("a-request")
                    .doesNotContain("secretword");
            assertThat(event.getThrowableProxy().getMessage()).doesNotContain("secretword");
        });
    }

    @Test
    void search_ShouldReturnNoResult_WhenSemanticBranchFindsNothing() {
        when(semanticBranch.run(any(), any()))
                .thenReturn(new SemanticBranch.Result(List.of(), MODEL));

        SearchOutcome outcome = search.search(request("alpha"), SearchPolicy.S2);

        assertThat(outcome.page().noRelevantResult()).isTrue();
        assertThat(outcome.trace().policy()).isEqualTo("S2");
        assertThat(outcome.trace().embeddingModel()).isEqualTo(MODEL);
        verifyNoInteractions(vocabularies, candidates, assemblyService);
    }

    @Test
    void search_ShouldSendOnlyNearCandidates_WhenPolicyIsSemantic() {
        when(semanticBranch.run(any(), any())).thenReturn(new SemanticBranch.Result(
                List.of(near(STRONG, 1), near(WEAK, -1)), MODEL));

        search.search(request("alpha"), SearchPolicy.S2);

        verify(assemblyService).assemble(List.of(STRONG), ALL_TYPES, 0, 10);
    }

    @Test
    void search_ShouldBeUnavailable_WhenSemanticBranchCannotRun() {
        BranchUnavailableException failure = BranchUnavailableException.modelUnavailable();
        doThrow(failure).when(semanticBranch).run(any(), any());

        assertThatThrownBy(() -> search.search(request("alpha"), SearchPolicy.S2))
                .isInstanceOf(RetrievalUnavailableException.class)
                .hasCause(failure);
        verifyNoInteractions(candidates, assemblyService);
    }

    private static Stream<RuntimeException> dataFailures() {
        return Stream.of(
                new DataAccessResourceFailureException("no database"),
                new CannotCreateTransactionException("no connection"),
                new TransactionSystemException("commit failed"));
    }

    /** The first candidate matches the first two units. The second one matches the first. */
    private static LexicalCandidateService.Hits hitsFor(SearchProbes probes) {
        List<FtsHit> hits = new ArrayList<>();
        List<SearchProbes.FtsProbe> typed = probes.ftsProbes();
        typed.stream().limit(2).forEach(probe -> hits.add(hit(STRONG, probe)));
        hits.add(hit(WEAK, typed.getFirst()));
        return new LexicalCandidateService.Hits(hits, List.of());
    }

    private static RetrievalCandidate near(UUID contentId, double similarity) {
        return RetrievalCandidate.semantic(
                contentId, new SemanticEvidence(0, 1, similarity));
    }

    private static FtsHit hit(UUID contentId, SearchProbes.FtsProbe probe) {
        return new FtsHit(contentId, probe, Set.of(LexicalField.A), 1);
    }

    private ListAppender<ILoggingEvent> recordLog(Level level) {
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.setLevel(level);
        logger.addAppender(appender);
        return appender;
    }

    private static SearchRequest request(String query) {
        return new SearchRequest("a-request", query, ALL_TYPES, 0, 10);
    }
}
