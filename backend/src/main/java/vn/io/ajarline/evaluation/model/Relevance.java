package vn.io.ajarline.evaluation.model;

/**
 * How well one content item answers a query. The gain is its weight in nDCG.
 */
public enum Relevance {
    HIGHLY_RELEVANT(3),
    ACCEPTABLE(1),
    IRRELEVANT(0);

    private final int gain;

    Relevance(int gain) {
        this.gain = gain;
    }

    public int gain() {
        return gain;
    }

    public boolean isPositive() {
        return gain > 0;
    }
}
