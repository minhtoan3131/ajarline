package vn.io.ajarline.retrieval.infrastructure.postgres;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.ArticleContentInput;
import vn.io.ajarline.content.contract.ArticleCreator;
import vn.io.ajarline.retrieval.application.ProjectionWorker;
import vn.io.ajarline.retrieval.model.ExactHit;
import vn.io.ajarline.retrieval.model.FtsHit;
import vn.io.ajarline.retrieval.model.LexicalField;
import vn.io.ajarline.retrieval.model.RetrievalConfig;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;
import vn.io.ajarline.retrieval.query.QueryAnalyzer;
import vn.io.ajarline.retrieval.query.SearchProbes;
import vn.io.ajarline.retrieval.query.TechnicalExpression;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionRunner;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class LexicalSearchStoreIT {

    @Autowired private LexicalSearchStore store;
    @Autowired private ArticleCreator articleCreator;
    @Autowired private ProjectionWorker worker;
    @Autowired private JdbcTemplate jdbc;

    private final QueryAnalyzer analyzer = new QueryAnalyzer(
            new TechnicalExpressionExtractor(),
            RetrievalConfig.current().lowInformationWords());

    @BeforeEach
    void resetDatabase() {
        deleteRows();
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @ParameterizedTest
    @ValueSource(strings = {"da luong", "đa luồng", "ĐA LUỒNG"})
    void findFtsHits_ShouldMatch_WhenAccentsOrCaseDiffer(String text) {
        UUID id = indexArticle("an-article", "Đa luồng", "Nội dung.");

        assertThat(ftsHits(text, Set.of(id)))
                .extracting(FtsHit::contentId)
                .containsExactly(id);
    }

    @Test
    void findFtsHits_ShouldReportTheMatchedField_WhenEachPartHasOtherWords() {
        UUID id = indexArticle("an-article", "Alpha guide", """
                ## Charlie

                Delta text.

                ```java
                EchoService echo = null;
                ```
                """);
        List<SearchProbes.FtsProbe> probes = List.of(
                probe("alpha"), probe("charlie"), probe("summary"),
                probe("delta"), probe("EchoService"));

        List<FtsHit> hits = store.findFtsHits(probes, Set.of(id));

        assertThat(hits)
                .extracting(hit -> hit.probe().text(), FtsHit::fields)
                .containsExactlyInAnyOrder(
                        tuple("alpha", Set.of(LexicalField.A)),
                        tuple("charlie", Set.of(LexicalField.B)),
                        tuple("summary", Set.of(LexicalField.C)),
                        tuple("delta", Set.of(LexicalField.D)),
                        tuple("EchoService", Set.of(LexicalField.CODE)));
        assertThat(hits).allSatisfy(hit -> {
            if (hit.matchesOutsideCode()) {
                assertThat(hit.rank()).isPositive();
            } else {
                assertThat(hit.rank()).isZero();
            }
        });
    }

    @Test
    void findFtsHits_ShouldNotMatch_WhenPhraseCrossesTwoFields() {
        UUID id = indexArticle("an-article", "Alpha", "Nội dung.");

        // "Alpha" ends the title. "summary" is the last word of the summary.
        assertThat(ftsHits("alpha a summary", Set.of(id))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "alpha | zulu", "alph:*", "!zulu", "' OR 1=1 --", "<->", "++"})
    void findFtsHits_ShouldReadTextAsWords_WhenItLooksLikeQuerySyntax(String text) {
        UUID id = indexArticle("an-article", "Alpha", "Nội dung.");

        assertThat(ftsHits(text, Set.of(id))).isEmpty();
    }

    @Test
    void findFtsHits_ShouldMatchPartOfName_WhenBodyHasCompoundName() {
        UUID id = indexArticle("an-article", "A title", "Gọi Thread.sleep() ở đây.");

        assertThat(ftsHits("sleep", Set.of(id))).hasSize(1);
        assertThat(ftsHits("Thread.sleep", Set.of(id))).hasSize(1);
    }

    @Test
    void findHits_ShouldNotMatchC_WhenQueryIsCSharp() {
        UUID sharp = indexArticle("c-sharp", "Bài một", "Viết bằng C# hôm nay.");
        UUID listItem = indexArticle("list-item", "Bài hai", "Xem mục c) ở trên.");
        SearchProbes probes = SearchProbes.from(analyzer.analyze("C#"), List.of());

        assertThat(store.findFtsHits(probes.ftsProbes(), Set.of(sharp, listItem))).isEmpty();
        assertThat(store.findExactHits(probes.exactLookups(), Set.of(sharp, listItem)))
                .extracting(ExactHit::contentId)
                .containsOnly(sharp);
    }

    @Test
    void findExactHits_ShouldReturnTheStoredForm_WhenLookupsDifferInCaseOnly() {
        UUID id = indexArticle("an-article", "Dùng @Transactional", "Nội dung.");
        List<SearchProbes.ExactLookup> lookups = List.of(
                lookup("@Transactional"), lookup("@transactional"));

        List<ExactHit> hits = store.findExactHits(lookups, Set.of(id));

        assertThat(hits)
                .extracting(
                        hit -> hit.lookup().expression().surface(),
                        ExactHit::normalized,
                        ExactHit::sourceKind,
                        ExactHit::isSameCase)
                .containsExactlyInAnyOrder(
                        tuple("@Transactional", "@Transactional",
                                ExpressionSourceKind.TITLE, true),
                        tuple("@transactional", "@Transactional",
                                ExpressionSourceKind.TITLE, false));
    }

    @Test
    void findHits_ShouldReadOnlyTheGivenIds_WhenOtherItemsMatchToo() {
        UUID wanted = indexArticle("wanted", "Dùng @Async", "Nội dung.");
        indexArticle("other", "Dùng @Async", "Nội dung.");

        assertThat(ftsHits("@Async", Set.of(wanted)))
                .extracting(FtsHit::contentId)
                .containsExactly(wanted);
        assertThat(store.findExactHits(List.of(lookup("@Async")), Set.of(wanted)))
                .extracting(ExactHit::contentId)
                .containsOnly(wanted);
    }

    @Test
    void findHits_ShouldReturnNothing_WhenThereIsNothingToLookUp() {
        UUID id = indexArticle("an-article", "Alpha", "Nội dung.");

        assertThat(store.findFtsHits(List.of(), Set.of(id))).isEmpty();
        assertThat(store.findExactHits(List.of(), Set.of(id))).isEmpty();
        assertThat(ftsHits("alpha", Set.of())).isEmpty();
    }

    private UUID indexArticle(String slug, String title, String body) {
        UUID id = articleCreator.create(
                new ArticleContentInput(title, slug, "A summary", body, List.of())).id();
        ProjectionRunner.runAll(worker, jdbc);
        return id;
    }

    private List<FtsHit> ftsHits(String text, Set<UUID> contentIds) {
        return store.findFtsHits(List.of(probe(text)), contentIds);
    }

    private static SearchProbes.FtsProbe probe(String text) {
        return new SearchProbes.FtsProbe(text, Set.of(0), SearchProbes.FtsProbe.Type.UNIT);
    }

    private static SearchProbes.ExactLookup lookup(String text) {
        return new SearchProbes.ExactLookup(TechnicalExpression.of(text), Set.of(0), false);
    }
}
