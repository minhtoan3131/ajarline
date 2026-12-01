package vn.io.ajarline.retrieval.contract;

/**
 * One value of the retrieval config that differs from the built-in set. The values are text,
 * so a report can show them as they are.
 *
 * @param field the name of the value, for example {@code ranking.timeWeight}
 * @param from the value of the built-in set
 * @param to the value that the run uses
 */
public record ConfigChange(String field, String from, String to) {

    public ConfigChange {
        if (field == null || field.isBlank() || from == null || to == null) {
            throw new IllegalArgumentException("field, from and to are required.");
        }
    }
}
