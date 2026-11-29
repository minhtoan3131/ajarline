package vn.io.ajarline.retrieval.query;

import java.util.List;
import java.util.UUID;

/**
 * The active Concepts that one search may use.
 *
 * @param version the vocabulary version read together with the Concepts
 * @param concepts active Concepts only
 */
public record AliasVocabulary(long version, List<Concept> concepts) {

    public AliasVocabulary {
        concepts = List.copyOf(concepts);
    }

    public record Concept(UUID id, List<Expression> expressions) {

        public Concept {
            expressions = List.copyOf(expressions);
        }
    }

    /**
     * @param normalized the text from {@link ExpressionNormalizer#normalize(String)}
     */
    public record Expression(String text, String normalized, boolean autoExpand) {
    }
}
