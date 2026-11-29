package vn.io.ajarline.retrieval.model;

/**
 * The parts of the search text, from the strongest to the weakest. {@code CODE} holds
 * identifiers from code blocks. The ranking uses this order.
 */
public enum LexicalField {
    A,
    B,
    C,
    D,
    CODE
}
