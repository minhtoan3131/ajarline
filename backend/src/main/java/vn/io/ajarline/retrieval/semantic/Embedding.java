package vn.io.ajarline.retrieval.semantic;

/**
 * One vector of the embedding model. It always has {@value #DIMENSION} finite numbers
 * and a length of 1.
 */
public record Embedding(float[] values) {

    public static final int DIMENSION = 384;

    // Float numbers lose some precision, so the length is never exactly 1.
    private static final double NORM_TOLERANCE = 1e-3;

    public Embedding {
        if (values == null || values.length != DIMENSION) {
            throw new IllegalArgumentException(
                    "An embedding must have " + DIMENSION + " numbers");
        }
        values = values.clone();
        double squares = 0;
        for (float value : values) {
            if (!Float.isFinite(value)) {
                throw new IllegalArgumentException("An embedding must have finite numbers only");
            }
            squares += (double) value * value;
        }
        double norm = Math.sqrt(squares);
        if (Math.abs(norm - 1) > NORM_TOLERANCE) {
            throw new IllegalArgumentException("An embedding must have length 1, not " + norm);
        }
    }

    @Override
    public float[] values() {
        return values.clone();
    }
}
