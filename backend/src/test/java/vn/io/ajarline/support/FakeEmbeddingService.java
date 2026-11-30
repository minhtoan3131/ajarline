package vn.io.ajarline.support;

import org.springframework.transaction.support.TransactionSynchronizationManager;
import vn.io.ajarline.retrieval.projection.TokenCounter;
import vn.io.ajarline.retrieval.semantic.Embedding;
import vn.io.ajarline.retrieval.semantic.EmbeddingModel;
import vn.io.ajarline.retrieval.semantic.EmbeddingService;

import java.util.Random;

/**
 * Replaces the real model in tests. The same text always gives the same vector, and one
 * token is one word.
 */
public final class FakeEmbeddingService implements EmbeddingService, TokenCounter {

    private boolean available = true;
    private int calls;
    private int failingCall;
    private boolean calledInTransaction;
    private String lastQuery;

    /**
     * Makes the model available again and forgets all earlier calls.
     */
    public void reset() {
        available = true;
        calls = 0;
        failingCall = 0;
        calledInTransaction = false;
        lastQuery = null;
    }

    public void makeUnavailable() {
        available = false;
    }

    /**
     * Makes one embed call fail. The first call after a reset is call 1.
     */
    public void failOnCall(int call) {
        failingCall = call;
    }

    public boolean wasCalledInTransaction() {
        return calledInTransaction;
    }

    /**
     * Returns the last query that was embedded, or null when there was none.
     */
    public String lastQuery() {
        return lastQuery;
    }

    @Override
    public boolean isAvailable() {
        return available;
    }

    @Override
    public EmbeddingModel model() {
        requireAvailable();
        return PassageTestData.MODEL;
    }

    @Override
    public Embedding embedDocument(String text) {
        return embed(text);
    }

    @Override
    public Embedding embedQuery(String text) {
        lastQuery = text;
        return embed(text);
    }

    @Override
    public int count(String text) {
        return text.isBlank() ? 0 : text.strip().split("\\s+").length;
    }

    private Embedding embed(String text) {
        requireAvailable();
        calls++;
        calledInTransaction |= TransactionSynchronizationManager.isActualTransactionActive();
        if (calls == failingCall) {
            throw new IllegalStateException("The fake model failed");
        }
        return vectorOf(text);
    }

    private void requireAvailable() {
        if (!available) {
            throw new IllegalStateException("The embedding model is not available");
        }
    }

    private static Embedding vectorOf(String text) {
        Random random = new Random(text.hashCode());
        float[] values = new float[Embedding.DIMENSION];
        double squares = 0;
        for (int index = 0; index < values.length; index++) {
            values[index] = (float) random.nextGaussian();
            squares += (double) values[index] * values[index];
        }
        double length = Math.sqrt(squares);
        for (int index = 0; index < values.length; index++) {
            values[index] = (float) (values[index] / length);
        }
        return new Embedding(values);
    }
}
