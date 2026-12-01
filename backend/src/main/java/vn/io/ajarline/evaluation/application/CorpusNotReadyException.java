package vn.io.ajarline.evaluation.application;

import java.util.List;

/**
 * The search data is not complete, so a comparison would be wrong.
 */
public class CorpusNotReadyException extends RuntimeException {

    private final List<String> problems;

    public CorpusNotReadyException(List<String> problems) {
        super("The search data is not ready. " + String.join(" ", problems));
        this.problems = List.copyOf(problems);
    }

    public List<String> problems() {
        return problems;
    }
}
