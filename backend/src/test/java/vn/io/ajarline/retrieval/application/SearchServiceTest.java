package vn.io.ajarline.retrieval.application;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.read.ListAppender;
import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionSystemException;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.learning.contract.LearningPosition;
import vn.io.ajarline.retrieval.contract.SearchPolicy;
import vn.io.ajarline.retrieval.fusion.ReciprocalRankFusion;
import vn.io.ajarline.retrieval.gate.RelevanceGate;
import vn.io.ajarline.retrieval.lexical.LexicalEvidenceAggregator;
import vn.io.ajarline.retrieval.lexical.LexicalRankingPolicy;
import vn.io.ajarline.retrieval.model.Adjustment;
import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.FtsHit;
import vn.io.ajarline.retrieval.model.FusionRank;
import vn.io.ajarline.retrieval.model.GateDecision;
import vn.io.ajarline.retrieval.model.LexicalEvidence;
import vn.io.ajarline.retrieval.model.LexicalField;
import vn.io.ajarline.retrieval.model.LexicalHitFixture;
import vn.io.ajarline.retrieval.model.RankingRuleName;
import vn.io.ajarline.retrieval.model.RetrievalCandidate;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.model.SearchRequest;
import vn.io.ajarline.retrieval.model.SemanticEvidence;
import vn.io.ajarline.retrieval.query.AliasExpander;
import vn.io.ajarline.retrieval.query.AliasVocabulary;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.retrieval.query.SearchProbes;
import vn.io.ajarline.retrieval.ranking.BoundedReranker;
import vn.io.ajarline.retrieval.ranking.ExactEvidenceRule;
import vn.io.ajarline.retrieval.ranking.ExactLookupRule;
import vn.io.ajarline.retrieval.ranking.FreshnessRule;
import vn.io.ajarline.retrieval.ranking.LearningRule;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;
import vn.io.ajarline.support.QueryAnalyzerFixture;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SearchServiceTest {

    private static final Set<ContentType> ALL_TYPES = EnumSet.allOf(ContentType.class);
    private static final UUID STRONG = new UUID(0, 1);
    private static final UUID WEAK = new UUID(0, 2);
    private static final UUID BOOSTED = new UUID(0, 3);
    private static final ResultAssemblyService.Assembly ASSEMBLED =
            new ResultAssemblyService.Assembly(
                    new SearchResultPage(List.of(), false, false), List.of());
    private static final EmbeddingModel MODEL =
            new EmbeddingModel("test-model", "test-revision");

    private static final Instant NOW = Instant.parse("2026-11-30T00:00:00Z");

    private final RetrievalConfig config = RetrievalConfig.current();
    private final AliasVocabularyService vocabularies = mock();
    private final LexicalCandidateService candidates = mock();
    private final ResultAssemblyService assemblyService = mock();
    private final RelevanceGate gate = spy(new RelevanceGate(config));
    private final SemanticBranch semanticBranch = mock();
    private final SimpleBranch simpleBranch = mock();
    private final RankingFactService rankingFacts = mock();

    private final SearchService search = searchWithDefault(SearchPolicy.S1);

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
        assertThat(outcome.degraded()).isFalse();
        verifyNoInteractions(
                vocabularies, candidates, semanticBranch, simpleBranch, rankingFacts, assemblyService);
    }

    @Test
    void search_ShouldRunTheDefaultPolicy_WhenNoPolicyIsGiven() {
        semanticBranchFinds();

        SearchOutcome outcome =
                searchWithDefault(SearchPolicy.S2).search(request("alpha"));

        assertThat(outcome.trace().requestedPolicy()).isEqualTo("S2");
        assertThat(outcome.trace().policy()).isEqualTo("S2");
        assertThat(outcome.degraded()).isFalse();
        verifyNoInteractions(candidates);
    }

    @Test
    void search_ShouldSkipTheGate_WhenPolicyIsS0() {
        when(simpleBranch.run(any())).thenReturn(List.of(simpleCandidate(STRONG)));

        SearchOutcome outcome = search.search(request("alpha"), SearchPolicy.S0);

        assertThat(outcome.degraded()).isFalse();
        assertThat(outcome.trace().policy()).isEqualTo("S0");
        assertThat(outcome.trace().decisions()).isEmpty();
        verify(gate, never()).evaluate(any());
        verify(assemblyService).assemble(eq(List.of(STRONG)), eq(ALL_TYPES), eq(0), eq(10));
        verifyNoInteractions(vocabularies, candidates, semanticBranch, rankingFacts);
    }

    @Test
    void search_ShouldBeUnavailable_WhenTheS0ReadFails() {
        when(simpleBranch.run(any()))
                .thenThrow(new DataAccessResourceFailureException("no database"));

        assertThatThrownBy(() -> search.search(request("alpha"), SearchPolicy.S0))
                .isInstanceOf(RetrievalUnavailableException.class);
        verifyNoInteractions(semanticBranch, assemblyService);
    }

    @ParameterizedTest
    @MethodSource("dataFailures")
    void search_ShouldUseSemanticBranch_WhenLexicalCandidatesCannotBeRead(
            RuntimeException failure) {
        doThrow(failure).when(candidates).find(any(), any());
        semanticBranchFinds(near(STRONG, 1));

        SearchOutcome outcome = search.search(request("alpha"));

        assertThat(outcome.degraded()).isTrue();
        assertThat(outcome.page()).isEqualTo(ASSEMBLED.page());
        assertThat(outcome.trace().requestedPolicy()).isEqualTo("S1");
        assertThat(outcome.trace().policy()).isEqualTo("S2");
        assertThat(outcome.trace().fallbackReason())
                .isEqualTo(failure.getClass().getSimpleName());
        assertThat(outcome.trace().embeddingModel()).isEqualTo(MODEL);
        assertThat(outcome.trace().decisions())
                .extracting(decision -> decision.candidate().semantic())
                .containsExactly(new SemanticEvidence(0, 1, 1));
        verify(assemblyService).assemble(List.of(STRONG), ALL_TYPES, 0, 10);
    }

    @Test
    void search_ShouldUseLexicalBranch_WhenSemanticBranchCannotRun() {
        semanticBranchFails(BranchUnavailableException.modelUnavailable());

        SearchOutcome outcome =
                search.search(request("alpha beta gamma"), SearchPolicy.S2);

        assertThat(outcome.degraded()).isTrue();
        assertThat(outcome.trace().requestedPolicy()).isEqualTo("S2");
        assertThat(outcome.trace().policy()).isEqualTo("S1");
        assertThat(outcome.trace().fallbackReason())
                .isEqualTo(BranchUnavailableException.MODEL_UNAVAILABLE);
        assertThat(outcome.trace().vocabularyVersion()).isEqualTo(7);
        assertThat(outcome.trace().embeddingModel()).isNull();
        verify(assemblyService).assemble(List.of(STRONG), ALL_TYPES, 0, 10);
    }

    @ParameterizedTest
    @MethodSource("dataFailures")
    void search_ShouldBeUnavailable_WhenFallbackBranchCannotRunToo(
            RuntimeException failure) {
        doThrow(failure).when(candidates).find(any(), any());
        BranchUnavailableException noModel =
                BranchUnavailableException.modelUnavailable();
        semanticBranchFails(noModel);

        assertThatThrownBy(() -> search.search(request("alpha")))
                .isInstanceOfSatisfying(RetrievalUnavailableException.class,
                        unavailable -> {
                            assertThat(unavailable).hasCause(noModel);
                            assertThat(unavailable.getSuppressed()).hasSize(1);
                            assertThat(unavailable.getSuppressed()[0]).hasCause(failure);
                        });
        verify(candidates).find(any(), any());
        verify(semanticBranch).run(any(), any());
        verifyNoInteractions(assemblyService);
    }

    @Test
    void search_ShouldBeUnavailable_WhenBothBranchesFailForSemanticPolicy() {
        BranchUnavailableException noModel =
                BranchUnavailableException.modelUnavailable();
        semanticBranchFails(noModel);
        DataAccessResourceFailureException failure =
                new DataAccessResourceFailureException("no database");
        doThrow(failure).when(candidates).find(any(), any());

        assertThatThrownBy(() -> search.search(request("alpha"), SearchPolicy.S2))
                .isInstanceOfSatisfying(RetrievalUnavailableException.class,
                        unavailable -> {
                            assertThat(unavailable)
                                    .hasCauseInstanceOf(BranchUnavailableException.class)
                                    .hasRootCause(failure);
                            assertThat(unavailable.getSuppressed())
                                    .containsExactly(noModel);
                        });
        verify(semanticBranch).run(any(), any());
        verifyNoInteractions(assemblyService);
    }

    @ParameterizedTest
    @MethodSource("dataFailures")
    void search_ShouldBeUnavailable_WhenResultsCannotBeRead(RuntimeException failure) {
        doThrow(failure).when(assemblyService).assemble(any(), any(), anyInt(), anyInt());

        assertThatThrownBy(() -> search.search(request("alpha")))
                .isInstanceOf(RetrievalUnavailableException.class)
                .hasCause(failure);
        verifyNoInteractions(semanticBranch);
    }

    @Test
    void search_ShouldBeUnavailable_WhenGateFails() {
        doThrow(new IllegalStateException("broken gate")).when(gate).evaluate(any());

        assertThatThrownBy(() -> search.search(request("alpha")))
                .isInstanceOf(RetrievalUnavailableException.class);
        verifyNoInteractions(semanticBranch, assemblyService);
    }

    @Test
    void search_ShouldKeepTheError_WhenTheFailureIsNotADataFailure() {
        IllegalStateException bug = new IllegalStateException("broken data");
        doThrow(bug).when(candidates).find(any(), any());

        assertThatThrownBy(() -> search.search(request("alpha"))).isSameAs(bug);
        verifyNoInteractions(semanticBranch);
    }

    @Test
    void search_ShouldKeepTheError_WhenSemanticBranchHasABug() {
        NullPointerException bug = new NullPointerException("broken branch");
        semanticBranchFails(bug);

        assertThatThrownBy(() -> search.search(request("alpha"), SearchPolicy.S2))
                .isSameAs(bug);
        verifyNoInteractions(candidates, assemblyService);
    }

    @Test
    void search_ShouldSearchTheTypedWords_WhenAliasesCannotBeRead() {
        doThrow(new DataAccessResourceFailureException("no vocabulary"))
                .when(vocabularies).read();

        SearchOutcome outcome = search.search(request("alpha"));

        assertThat(outcome.page()).isEqualTo(ASSEMBLED.page());
        assertThat(outcome.degraded()).isFalse();
        assertThat(outcome.trace().aliasFailure())
                .isEqualTo("DataAccessResourceFailureException");
        assertThat(outcome.trace().vocabularyVersion()).isNull();
        verifyNoInteractions(semanticBranch);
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
        verifyNoInteractions(semanticBranch);
    }

    @Test
    void search_ShouldRecordTheRunInTheTrace_WhenItSucceeds() {
        SearchOutcome outcome = search.search(request("alpha beta gamma"));

        assertThat(outcome.degraded()).isFalse();
        assertThat(outcome.trace().request().requestId()).isEqualTo("a-request");
        assertThat(outcome.trace().requestedPolicy()).isEqualTo("S1");
        assertThat(outcome.trace().policy()).isEqualTo("S1");
        assertThat(outcome.trace().fallbackReason()).isNull();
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
    void search_ShouldWarnOnce_WhenABranchCannotRead() {
        ListAppender<ILoggingEvent> log = recordLog(Level.INFO);
        doThrow(new DataAccessResourceFailureException("no database"))
                .when(candidates).find(any(), any());
        semanticBranchFinds();

        search.search(request("secretword"));

        assertThat(log.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getFormattedMessage())
                    .contains("a-request", "failedPolicy=S1",
                            "DataAccessResourceFailureException")
                    .doesNotContain("secretword");
        });
    }

    @Test
    void search_ShouldNotWarn_WhenTheModelIsMissing() {
        ListAppender<ILoggingEvent> log = recordLog(Level.INFO);
        semanticBranchFails(BranchUnavailableException.modelUnavailable());

        search.search(request("alpha"), SearchPolicy.S2);

        assertThat(log.list).isEmpty();
    }

    @Test
    void search_ShouldLogBothFailuresOnce_WhenNoBranchCanRun() {
        ListAppender<ILoggingEvent> log = recordLog(Level.INFO);
        doThrow(new DataAccessResourceFailureException("no database"))
                .when(candidates).find(any(), any());
        semanticBranchFails(BranchUnavailableException.modelUnavailable());

        assertThatThrownBy(() -> search.search(request("alpha")))
                .isInstanceOf(RetrievalUnavailableException.class);

        assertThat(log.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getThrowableProxy().getSuppressed()).hasSize(1);
        });
    }

    @Test
    void search_ShouldReturnNoResult_WhenSemanticBranchFindsNothing() {
        semanticBranchFinds();

        SearchOutcome outcome = search.search(request("alpha"), SearchPolicy.S2);

        assertThat(outcome.page().noRelevantResult()).isTrue();
        assertThat(outcome.degraded()).isFalse();
        assertThat(outcome.trace().policy()).isEqualTo("S2");
        assertThat(outcome.trace().embeddingModel()).isEqualTo(MODEL);
        verifyNoInteractions(vocabularies, candidates, assemblyService);
    }

    @Test
    void search_ShouldSendOnlyNearCandidates_WhenPolicyIsSemantic() {
        semanticBranchFinds(near(STRONG, 1), near(WEAK, -1));

        search.search(request("alpha"), SearchPolicy.S2);

        verify(assemblyService).assemble(List.of(STRONG), ALL_TYPES, 0, 10);
    }

    @Test
    void search_ShouldRunEachBranchOnceAndMergeThem_WhenPolicyIsHybrid() {
        semanticBranchFinds(near(WEAK, 1));

        SearchOutcome outcome =
                search.search(request("alpha beta gamma"), SearchPolicy.S3);

        InOrder branches = inOrder(candidates, semanticBranch);
        branches.verify(candidates).find(any(), any());
        branches.verify(semanticBranch).run(any(), any());
        assertThat(outcome.degraded()).isFalse();
        assertThat(outcome.trace().requestedPolicy()).isEqualTo("S3");
        assertThat(outcome.trace().policy()).isEqualTo("S3");
        assertThat(outcome.trace().fallbackReason()).isNull();
        assertThat(outcome.trace().vocabularyVersion()).isEqualTo(7);
        assertThat(outcome.trace().embeddingModel()).isEqualTo(MODEL);
        assertThat(outcome.trace().decisions())
                .extracting(
                        decision -> decision.candidate().contentId(),
                        decision -> decision.candidate().fusion(),
                        decision -> decision.combinedStrength() != null)
                .containsExactly(
                        tuple(WEAK, new FusionRank(2, 1, 1.0 / 62 + 1.0 / 61), true),
                        tuple(STRONG, new FusionRank(1, null, 1.0 / 61), false));
        verify(assemblyService).assemble(List.of(WEAK, STRONG), ALL_TYPES, 0, 10);
    }

    @Test
    void search_ShouldStayHybrid_WhenOneBranchFindsNothing() {
        semanticBranchFinds();

        SearchOutcome outcome =
                search.search(request("alpha beta gamma"), SearchPolicy.S3);

        assertThat(outcome.degraded()).isFalse();
        assertThat(outcome.trace().policy()).isEqualTo("S3");
        assertThat(outcome.trace().decisions())
                .extracting(decision -> decision.candidate().fusion().semanticRank())
                .containsOnlyNulls();
        verify(assemblyService).assemble(List.of(STRONG), ALL_TYPES, 0, 10);
    }

    @ParameterizedTest
    @MethodSource("dataFailures")
    void search_ShouldUseMeaningOnly_WhenHybridCannotReadWords(RuntimeException failure) {
        doThrow(failure).when(candidates).find(any(), any());
        semanticBranchFinds(near(WEAK, 1), near(STRONG, 1));

        SearchOutcome outcome = search.search(request("alpha"), SearchPolicy.S3);

        assertThat(outcome.degraded()).isTrue();
        assertThat(outcome.trace().requestedPolicy()).isEqualTo("S3");
        assertThat(outcome.trace().policy()).isEqualTo("S2");
        assertThat(outcome.trace().fallbackReason())
                .isEqualTo(failure.getClass().getSimpleName());
        assertThat(outcome.trace().embeddingModel()).isEqualTo(MODEL);
        assertThat(outcome.trace().decisions())
                .extracting(
                        decision -> decision.candidate().contentId(),
                        decision -> decision.candidate().fusion())
                .containsExactly(tuple(WEAK, null), tuple(STRONG, null));
        verify(candidates).find(any(), any());
        verify(semanticBranch).run(any(), any());
        verify(assemblyService).assemble(List.of(WEAK, STRONG), ALL_TYPES, 0, 10);
    }

    @ParameterizedTest
    @MethodSource("branchFailures")
    void search_ShouldUseWordsOnly_WhenHybridCannotSearchByMeaning(
            BranchUnavailableException failure) {
        semanticBranchFails(failure);

        SearchOutcome outcome =
                search.search(request("alpha beta gamma"), SearchPolicy.S3);

        assertThat(outcome.degraded()).isTrue();
        assertThat(outcome.trace().requestedPolicy()).isEqualTo("S3");
        assertThat(outcome.trace().policy()).isEqualTo("S1");
        assertThat(outcome.trace().fallbackReason()).isEqualTo(failure.reason());
        assertThat(outcome.trace().vocabularyVersion()).isEqualTo(7);
        assertThat(outcome.trace().embeddingModel()).isNull();
        assertThat(outcome.trace().decisions())
                .extracting(
                        decision -> decision.candidate().contentId(),
                        decision -> decision.candidate().fusion())
                .containsExactly(tuple(STRONG, null), tuple(WEAK, null));
        verify(candidates).find(any(), any());
        verify(semanticBranch).run(any(), any());
        verify(assemblyService).assemble(List.of(STRONG), ALL_TYPES, 0, 10);
    }

    @ParameterizedTest
    @MethodSource("dataFailures")
    void search_ShouldBeUnavailable_WhenNoHybridBranchCanRun(RuntimeException failure) {
        doThrow(failure).when(candidates).find(any(), any());
        BranchUnavailableException noModel =
                BranchUnavailableException.modelUnavailable();
        semanticBranchFails(noModel);

        assertThatThrownBy(() -> search.search(request("alpha"), SearchPolicy.S3))
                .isInstanceOfSatisfying(RetrievalUnavailableException.class,
                        unavailable -> {
                            assertThat(unavailable).hasCause(noModel);
                            assertThat(unavailable.getSuppressed()).hasSize(1);
                            assertThat(unavailable.getSuppressed()[0]).hasCause(failure);
                        });
        verify(candidates).find(any(), any());
        verify(semanticBranch).run(any(), any());
        verifyNoInteractions(assemblyService);
    }

    @Test
    void search_ShouldKeepTheError_WhenHybridLexicalBranchHasABug() {
        NullPointerException bug = new NullPointerException("broken branch");
        doThrow(bug).when(candidates).find(any(), any());

        assertThatThrownBy(() -> search.search(request("alpha"), SearchPolicy.S3))
                .isSameAs(bug);
        verifyNoInteractions(semanticBranch, assemblyService);
    }

    @Test
    void search_ShouldWarnOnce_WhenAHybridBranchCannotRead() {
        ListAppender<ILoggingEvent> log = recordLog(Level.INFO);
        doThrow(new DataAccessResourceFailureException("no database"))
                .when(candidates).find(any(), any());
        semanticBranchFinds();

        search.search(request("secretword"), SearchPolicy.S3);

        assertThat(log.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getFormattedMessage())
                    .contains("a-request", "failedPolicy=S3",
                            "DataAccessResourceFailureException")
                    .doesNotContain("secretword");
        });
    }

    @Test
    void search_ShouldNotWarn_WhenHybridRunsWithoutTheModel() {
        ListAppender<ILoggingEvent> log = recordLog(Level.INFO);
        semanticBranchFails(BranchUnavailableException.modelUnavailable());

        search.search(request("alpha"), SearchPolicy.S3);

        assertThat(log.list).isEmpty();
    }

    @Test
    void search_ShouldLogBothFailuresOnce_WhenNoHybridBranchCanRun() {
        ListAppender<ILoggingEvent> log = recordLog(Level.INFO);
        doThrow(new DataAccessResourceFailureException("no database"))
                .when(candidates).find(any(), any());
        semanticBranchFails(BranchUnavailableException.modelUnavailable());

        assertThatThrownBy(() -> search.search(request("alpha"), SearchPolicy.S3))
                .isInstanceOf(RetrievalUnavailableException.class);

        assertThat(log.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getThrowableProxy().getSuppressed()).hasSize(1);
        });
    }

    @Test
    void search_ShouldGateInTheNewOrder_WhenRankingLiftsAWeakCandidate() {
        semanticBranchFinds();
        doAnswer(invocation -> hitsWithExactMatches(invocation.getArgument(0)))
                .when(candidates).find(any(), any());

        SearchOutcome outcome = search.search(
                request("alpha beta gamma delta epsilon"), SearchPolicy.S4);

        assertThat(outcome.degraded()).isFalse();
        assertThat(outcome.trace().policy()).isEqualTo("S4");
        assertThat(outcome.trace().decisions())
                .extracting(
                        decision -> decision.candidate().contentId(),
                        GateDecision::passed)
                .containsExactly(
                        tuple(BOOSTED, true), tuple(WEAK, false), tuple(STRONG, true));
        assertThat(outcome.trace().decisions().get(1).candidate().rerank().adjustments())
                .extracting(Adjustment::value)
                .containsExactly(0.04);
        verify(assemblyService).assemble(List.of(BOOSTED, STRONG), ALL_TYPES, 0, 10);
    }

    @ParameterizedTest
    @MethodSource("branchFailures")
    void search_ShouldNotRankAgain_WhenRankedSearchCannotSearchByMeaning(
            BranchUnavailableException failure) {
        semanticBranchFails(failure);

        SearchOutcome outcome =
                search.search(request("alpha beta gamma"), SearchPolicy.S4);

        assertThat(outcome.degraded()).isTrue();
        assertThat(outcome.trace().requestedPolicy()).isEqualTo("S4");
        assertThat(outcome.trace().policy()).isEqualTo("S1");
        assertThat(outcome.trace().fallbackReason()).isEqualTo(failure.reason());
        assertThat(outcome.trace().decisions())
                .extracting(
                        decision -> decision.candidate().contentId(),
                        decision -> decision.candidate().fusion(),
                        decision -> decision.candidate().rerank())
                .containsExactly(tuple(STRONG, null, null), tuple(WEAK, null, null));
        verify(assemblyService).assemble(List.of(STRONG), ALL_TYPES, 0, 10);
    }

    @ParameterizedTest
    @MethodSource("dataFailures")
    void search_ShouldNotRankAgain_WhenRankedSearchCannotReadWords(
            RuntimeException failure) {
        doThrow(failure).when(candidates).find(any(), any());
        semanticBranchFinds(near(WEAK, 1), near(STRONG, 1));

        SearchOutcome outcome = search.search(request("alpha"), SearchPolicy.S4);

        assertThat(outcome.degraded()).isTrue();
        assertThat(outcome.trace().requestedPolicy()).isEqualTo("S4");
        assertThat(outcome.trace().policy()).isEqualTo("S2");
        assertThat(outcome.trace().decisions())
                .extracting(
                        decision -> decision.candidate().contentId(),
                        decision -> decision.candidate().rerank())
                .containsExactly(tuple(WEAK, null), tuple(STRONG, null));
        verify(assemblyService).assemble(List.of(WEAK, STRONG), ALL_TYPES, 0, 10);
    }

    @Test
    void search_ShouldNameTheRequestedPolicy_WhenARankedSearchLosesABranch() {
        ListAppender<ILoggingEvent> log = recordLog(Level.INFO);
        doThrow(new DataAccessResourceFailureException("no database"))
                .when(candidates).find(any(), any());
        semanticBranchFinds();

        search.search(request("secretword"), SearchPolicy.S4);

        assertThat(log.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getFormattedMessage()).contains("failedPolicy=S4");
        });
    }

    @ParameterizedTest
    @CsvSource({
            "alpha,              0, 0",
            "tryLock(),          0, 0",
            "học alpha,          1, 0",
            "alpha mới nhất,     0, 1",
            "học alpha mới nhất, 1, 1"
    })
    void search_ShouldReadOnlyWhatTheSignalsNeed_WhenPolicyUsesSignals(
            String query, int positionReads, int freshnessReads) {
        semanticBranchFinds(near(STRONG, 1));

        SearchOutcome outcome = search.search(request(query), SearchPolicy.S5);

        verify(rankingFacts, times(positionReads)).positionsOf(any());
        verify(rankingFacts, times(freshnessReads)).freshnessOf(any());
        assertThat(outcome.degraded()).isFalse();
        assertThat(outcome.trace().policy()).isEqualTo("S5");
        assertThat(outcome.trace().rerankNow())
                .isEqualTo(freshnessReads == 0 ? null : NOW);
    }

    @Test
    void search_ShouldReadNoRankingData_WhenNothingIsFound() {
        doReturn(LexicalCandidateService.Hits.NONE).when(candidates).find(any(), any());
        semanticBranchFinds();

        SearchOutcome outcome =
                search.search(request("học alpha mới nhất"), SearchPolicy.S5);

        assertThat(outcome.page().noRelevantResult()).isTrue();
        assertThat(outcome.degraded()).isFalse();
        assertThat(outcome.trace().policy()).isEqualTo("S5");
        assertThat(outcome.trace().rerankNow()).isNull();
        verifyNoInteractions(rankingFacts);
    }

    @Test
    void search_ShouldGateInTheNewOrder_WhenLearningLiftsAWeakCandidate() {
        semanticBranchFinds();
        doAnswer(invocation -> hitsWithExactMatches(invocation.getArgument(0)))
                .when(candidates).find(any(), any());
        doReturn(Map.of(WEAK, new LearningPosition(LearningPosition.Level.SERIES, null)))
                .when(rankingFacts).positionsOf(any());

        SearchOutcome outcome = search.search(
                request("học alpha beta gamma delta"), SearchPolicy.S5);

        assertThat(outcome.trace().decisions())
                .extracting(
                        decision -> decision.candidate().contentId(),
                        GateDecision::passed)
                .containsExactly(
                        tuple(WEAK, false), tuple(BOOSTED, true), tuple(STRONG, true));
        assertThat(outcome.trace().decisions().getFirst().candidate().rerank().adjustments())
                .extracting(Adjustment::value)
                .containsExactly(0.04, 0.10);
        verify(assemblyService).assemble(List.of(BOOSTED, STRONG), ALL_TYPES, 0, 10);
    }

    @ParameterizedTest
    @MethodSource("branchFailures")
    void search_ShouldReadNoRankingData_WhenFullRankingLosesABranch(
            BranchUnavailableException failure) {
        semanticBranchFails(failure);

        SearchOutcome outcome = search.search(
                request("học alpha beta mới nhất"), SearchPolicy.S5);

        assertThat(outcome.degraded()).isTrue();
        assertThat(outcome.trace().requestedPolicy()).isEqualTo("S5");
        assertThat(outcome.trace().policy()).isEqualTo("S1");
        assertThat(outcome.trace().decisions())
                .extracting(decision -> decision.candidate().rerank())
                .containsOnlyNulls();
        verifyNoInteractions(rankingFacts);
    }

    @ParameterizedTest
    @MethodSource("dataFailures")
    void search_ShouldRankLikeS4_WhenPositionsCannotBeRead(RuntimeException failure) {
        semanticBranchFinds();
        doAnswer(invocation -> hitsWithExactMatches(invocation.getArgument(0)))
                .when(candidates).find(any(), any());
        doThrow(failure).when(rankingFacts).positionsOf(any());
        List<Tuple> rankedByS4 =
                rankedOf(search.search(request("học alpha mới nhất"), SearchPolicy.S4));

        SearchOutcome outcome =
                search.search(request("học alpha mới nhất"), SearchPolicy.S5);

        assertThat(outcome.degraded()).isTrue();
        assertThat(outcome.trace().requestedPolicy()).isEqualTo("S5");
        assertThat(outcome.trace().policy()).isEqualTo("S4");
        assertThat(outcome.trace().fallbackReason())
                .isEqualTo(failure.getClass().getSimpleName());
        assertThat(outcome.trace().rerankNow()).isNull();
        assertThat(rankedOf(outcome)).isNotEmpty().isEqualTo(rankedByS4);
        assertThat(ruleNamesOf(outcome)).containsOnly(RankingRuleName.EXACT_EVIDENCE);
        verify(rankingFacts).positionsOf(any());
        verify(rankingFacts, never()).freshnessOf(any());
    }

    @ParameterizedTest
    @MethodSource("dataFailures")
    void search_ShouldDropEveryRuleOfS5_WhenFreshnessCannotBeRead(RuntimeException failure) {
        semanticBranchFinds();
        doAnswer(invocation -> hitsWithExactMatches(invocation.getArgument(0)))
                .when(candidates).find(any(), any());
        doReturn(Map.of(WEAK, new LearningPosition(LearningPosition.Level.SERIES, null)))
                .when(rankingFacts).positionsOf(any());
        doThrow(failure).when(rankingFacts).freshnessOf(any());
        List<Tuple> rankedByS4 =
                rankedOf(search.search(request("học alpha mới nhất"), SearchPolicy.S4));

        SearchOutcome outcome =
                search.search(request("học alpha mới nhất"), SearchPolicy.S5);

        assertThat(outcome.degraded()).isTrue();
        assertThat(outcome.trace().policy()).isEqualTo("S4");
        assertThat(outcome.trace().fallbackReason())
                .isEqualTo(failure.getClass().getSimpleName());
        assertThat(outcome.trace().rerankNow()).isNull();
        assertThat(rankedOf(outcome)).isNotEmpty().isEqualTo(rankedByS4);
        assertThat(ruleNamesOf(outcome)).containsOnly(RankingRuleName.EXACT_EVIDENCE);
        verify(rankingFacts).positionsOf(any());
        verify(rankingFacts).freshnessOf(any());
    }

    @Test
    void search_ShouldWarnOnce_WhenRankingDataCannotBeRead() {
        ListAppender<ILoggingEvent> log = recordLog(Level.INFO);
        semanticBranchFinds(near(STRONG, 1));
        doThrow(new DataAccessResourceFailureException("no database"))
                .when(rankingFacts).positionsOf(any());

        search.search(request("học alpha"), SearchPolicy.S5);

        assertThat(log.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.WARN);
            assertThat(event.getFormattedMessage()).contains(
                    "requestId=a-request",
                    "failedPolicy=S5",
                    "reason=DataAccessResourceFailureException");
        });
    }

    @Test
    void search_ShouldKeepTheError_WhenFreshnessDataIsBroken() {
        IllegalStateException bug = new IllegalStateException("broken freshness");
        semanticBranchFinds(near(STRONG, 1));
        doThrow(bug).when(rankingFacts).freshnessOf(any());

        assertThatThrownBy(() -> search.search(request("alpha mới nhất"), SearchPolicy.S5))
                .isSameAs(bug);
        verifyNoInteractions(assemblyService);
    }

    @Test
    void search_ShouldKeepTheError_WhenRankingDataIsBroken() {
        IllegalStateException bug = new IllegalStateException("broken hierarchy");
        semanticBranchFinds(near(STRONG, 1));
        doThrow(bug).when(rankingFacts).positionsOf(any());

        assertThatThrownBy(() -> search.search(request("học alpha"), SearchPolicy.S5))
                .isSameAs(bug);
        verifyNoInteractions(assemblyService);
    }

    private SearchService searchWithDefault(SearchPolicy defaultPolicy) {
        ExactEvidenceRule exactEvidence = new ExactEvidenceRule(config);
        return new SearchService(
                new LexicalBranch(
                        vocabularies,
                        candidates,
                        new AliasExpander(),
                        new LexicalEvidenceAggregator(),
                        new LexicalRankingPolicy(config)),
                semanticBranch,
                simpleBranch,
                new ReciprocalRankFusion(config),
                new BoundedReranker(config),
                exactEvidence,
                new LearningRule(config),
                new FreshnessRule(config),
                new ExactLookupRule(exactEvidence),
                rankingFacts,
                assemblyService,
                QueryAnalyzerFixture.current(),
                gate,
                config,
                new SearchProperties(defaultPolicy),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static List<Tuple> rankedOf(SearchOutcome outcome) {
        return outcome.trace().decisions().stream()
                .map(decision -> tuple(
                        decision.candidate().contentId(),
                        decision.passed(),
                        decision.candidate().rerank()))
                .toList();
    }

    private static List<RankingRuleName> ruleNamesOf(SearchOutcome outcome) {
        return outcome.trace().decisions().stream()
                .flatMap(decision -> decision.candidate().rerank().adjustments().stream())
                .map(Adjustment::rule)
                .toList();
    }

    private void semanticBranchFinds(RetrievalCandidate... found) {
        when(semanticBranch.run(any(), any()))
                .thenReturn(new SemanticBranch.Result(List.of(found), MODEL));
    }

    private void semanticBranchFails(RuntimeException failure) {
        doThrow(failure).when(semanticBranch).run(any(), any());
    }

    private static RetrievalCandidate simpleCandidate(UUID contentId) {
        return RetrievalCandidate.lexical(contentId,
                new LexicalEvidence(Set.of(0), Set.of(0), 1, List.of(), false, null, 0));
    }

    private static Stream<BranchUnavailableException> branchFailures() {
        return Stream.of(
                BranchUnavailableException.modelUnavailable(),
                BranchUnavailableException.causedBy(
                        new IllegalStateException("embedding failed")),
                BranchUnavailableException.causedBy(
                        new DataAccessResourceFailureException("no database")));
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

    /**
     * STRONG matches four units, BOOSTED three and WEAK one, so the merged list has
     * this order. BOOSTED and WEAK also have an exact title match in another letter
     * case, which is not enough for the strong exact route.
     */
    private static LexicalCandidateService.Hits hitsWithExactMatches(SearchProbes probes) {
        List<SearchProbes.FtsProbe> typed = probes.ftsProbes();
        List<FtsHit> hits = new ArrayList<>();
        typed.stream().limit(4).forEach(probe -> hits.add(hit(STRONG, probe)));
        typed.stream().limit(3).forEach(probe -> hits.add(hit(BOOSTED, probe)));
        return new LexicalCandidateService.Hits(
                hits, List.of(otherCaseTitleHit(BOOSTED), otherCaseTitleHit(WEAK)));
    }

    private static ExactHit otherCaseTitleHit(UUID contentId) {
        return LexicalHitFixture.exactHit(
                contentId, "alpha", "Alpha", ExpressionSourceKind.TITLE, false, 0);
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
