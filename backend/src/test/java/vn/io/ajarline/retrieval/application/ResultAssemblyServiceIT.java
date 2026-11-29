package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.PublicContentSummary;
import vn.io.ajarline.content.contract.TopicLabel;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.io.ajarline.content.contract.PublicationStatus.DRAFT;
import static vn.io.ajarline.content.contract.PublicationStatus.PUBLISHED;
import static vn.io.ajarline.support.ContentTestData.insertArticle;
import static vn.io.ajarline.support.LearningTestData.ARTICLE_C1;
import static vn.io.ajarline.support.LearningTestData.MODULE_C1;
import static vn.io.ajarline.support.TopicTestData.insertAssignment;
import static vn.io.ajarline.support.TopicTestData.insertTopic;
import static vn.io.ajarline.support.TopicTestData.uuid;

@SpringBootTest(properties = "ajarline.projection.worker.enabled=false")
@Import(PostgreSqlTestConfiguration.class)
class ResultAssemblyServiceIT {

    private static final Set<ContentType> ALL_TYPES = EnumSet.allOf(ContentType.class);
    private static final UUID FIRST = uuid(1);
    private static final UUID SECOND = uuid(2);
    private static final UUID THIRD = uuid(3);
    private static final UUID DRAFT_ID = uuid(4);

    @Autowired private ResultAssemblyService assemblyService;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void resetDatabase() {
        deleteRows();
        insertArticle(jdbc, FIRST, "first", "First", PUBLISHED);
        insertArticle(jdbc, SECOND, "second", "Second", PUBLISHED);
        insertArticle(jdbc, THIRD, "third", "Third", PUBLISHED);
        insertArticle(jdbc, DRAFT_ID, "draft", "Draft", DRAFT);
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
        jdbc.update("DELETE FROM topic");
    }

    @Test
    void assemble_ShouldKeepTheGivenOrderAndAddTopics_WhenAllIdsArePublic() {
        insertTopic(jdbc, uuid(50), "java", "Java", true);
        insertAssignment(jdbc, THIRD, uuid(50));

        SearchResultPage page = assemblyService
                .assemble(List.of(THIRD, FIRST, SECOND), ALL_TYPES, 0, 10)
                .page();

        assertThat(ids(page)).containsExactly(THIRD, FIRST, SECOND);
        assertThat(page.items().getFirst().topics())
                .extracting(TopicLabel::slug).containsExactly("java");
        assertThat(page.hasMore()).isFalse();
        assertThat(page.noRelevantResult()).isFalse();
    }

    @Test
    void assemble_ShouldFillThePage_WhenAHiddenIdIsBetweenPublicIds() {
        List<UUID> ranked = List.of(FIRST, DRAFT_ID, SECOND, THIRD);

        ResultAssemblyService.Assembly first = assemblyService.assemble(ranked, ALL_TYPES, 0, 2);
        ResultAssemblyService.Assembly second = assemblyService.assemble(ranked, ALL_TYPES, 1, 2);

        assertThat(ids(first.page())).containsExactly(FIRST, SECOND);
        assertThat(first.page().hasMore()).isTrue();
        assertThat(first.droppedIds()).containsExactly(DRAFT_ID);
        assertThat(ids(second.page())).containsExactly(THIRD);
        assertThat(second.page().hasMore()).isFalse();
    }

    @Test
    void assemble_ShouldReturnAnEmptyPageWithResults_WhenPageIsAfterTheLast() {
        SearchResultPage page = assemblyService
                .assemble(List.of(FIRST), ALL_TYPES, Integer.MAX_VALUE, 50)
                .page();

        assertThat(page.items()).isEmpty();
        assertThat(page.hasMore()).isFalse();
        assertThat(page.noRelevantResult()).isFalse();
    }

    @Test
    void assemble_ShouldReportNoResult_WhenNoIdIsPublic() {
        SearchResultPage page = assemblyService
                .assemble(List.of(DRAFT_ID, uuid(999)), ALL_TYPES, 0, 10)
                .page();

        assertThat(page.items()).isEmpty();
        assertThat(page.noRelevantResult()).isTrue();
    }

    @Test
    void assemble_ShouldReportNoResult_WhenTheTypeIsNotAsked() {
        ResultAssemblyService.Assembly assembly = assemblyService.assemble(
                List.of(FIRST), Set.of(ContentType.NEWS), 0, 10);

        assertThat(assembly.page().noRelevantResult()).isTrue();
        assertThat(assembly.droppedIds()).containsExactly(FIRST);
    }

    @Test
    void assemble_ShouldHideAParent_WhenTheParentIsNotPublic() {
        LearningTestData.deleteAll(jdbc);
        LearningTestData.insertStandardScenarios(jdbc);

        // Article C1 is in Module C1, and Series C is a draft.
        PublicContentSummary article = assemblyService
                .assemble(List.of(ARTICLE_C1), ALL_TYPES, 0, 10)
                .page().items().getFirst().content();

        assertThat(article.context().series()).isNull();
        assertThat(article.context().module().id()).isEqualTo(MODULE_C1);
    }

    private static List<UUID> ids(SearchResultPage page) {
        return page.items().stream().map(entry -> entry.content().id()).toList();
    }
}
