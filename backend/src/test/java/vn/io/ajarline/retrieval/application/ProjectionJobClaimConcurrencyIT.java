package vn.io.ajarline.retrieval.application;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import vn.io.ajarline.content.contract.PublicationStatus;
import vn.io.ajarline.retrieval.infrastructure.postgres.ClaimedProjectionJob;
import vn.io.ajarline.support.ConcurrentActors;
import vn.io.ajarline.support.ContentApplicationTestConfiguration;
import vn.io.ajarline.support.LearningTestData;
import vn.io.ajarline.support.MutableClock;
import vn.io.ajarline.support.PostgreSqlTestConfiguration;
import vn.io.ajarline.support.ProjectionTestData;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import({PostgreSqlTestConfiguration.class, ContentApplicationTestConfiguration.class})
class ProjectionJobClaimConcurrencyIT {

    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");

    @Autowired private ProjectionJobService jobs;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private MutableClock clock;
    @Autowired private JdbcTemplate jdbc;

    private final UUID contentId = UUID.randomUUID();

    @BeforeEach
    void createContent() {
        deleteRows();
        clock.set(NOW);
        LearningTestData.insertContentItem(
                jdbc, contentId, "ARTICLE", "an-article", PublicationStatus.DRAFT);
    }

    @AfterEach
    void deleteRows() {
        LearningTestData.deleteAll(jdbc);
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void claim_ShouldTakeNextJob_WhenFirstJobIsBeingClaimed() throws Exception {
        UUID first = pendingJob(NOW.minusSeconds(60));
        UUID second = pendingJob(NOW.minusSeconds(1));

        claimWhileAnotherClaimIsOpen(first, Optional.of(second));
    }

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void claim_ShouldReturnEmpty_WhenOnlyJobIsBeingClaimed() throws Exception {
        UUID only = pendingJob(NOW);

        claimWhileAnotherClaimIsOpen(only, Optional.empty());
    }

    private void claimWhileAnotherClaimIsOpen(UUID heldJobId, Optional<UUID> expected)
            throws Exception {
        CountDownLatch claimed = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        Future<ConcurrentActors.Outcome> holder = null;

        try {
            holder = executor.submit(() -> ConcurrentActors.inTransaction(
                    transactionManager, () -> {
                        UUID id = jobs.claim().orElseThrow().id();
                        claimed.countDown();
                        ConcurrentActors.awaitLatch(
                                release, 10, "The first claim was not released.");
                        return id;
                    }));
            ConcurrentActors.awaitSignal(claimed, holder, "The first claim did not happen.");

            Optional<UUID> other = jobs.claim().map(ClaimedProjectionJob::id);
            release.countDown();

            assertThat(other).isEqualTo(expected);
            ConcurrentActors.Outcome outcome = holder.get(15, TimeUnit.SECONDS);
            assertThat(outcome.failure()).isNull();
            assertThat(outcome.result()).isEqualTo(heldJobId);
        } finally {
            release.countDown();
            ConcurrentActors.stop(executor, holder);
        }
    }

    private UUID pendingJob(Instant availableAt) {
        return ProjectionTestData.insertPendingJob(jdbc, contentId, availableAt);
    }
}
