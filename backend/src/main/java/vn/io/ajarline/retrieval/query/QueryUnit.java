package vn.io.ajarline.retrieval.query;

/**
 * One different meaningful word or technical expression of a query.
 *
 * @param index the position among the units, starting at 0
 * @param text the text of the first time the unit appears
 */
public record QueryUnit(int index, String text, Kind kind) {

    public enum Kind {
        NATURAL,
        TECHNICAL
    }
}
