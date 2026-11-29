package vn.io.ajarline.retrieval.query;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Computes the normalized forms of an expression.
 *
 * <p>The steps are Unicode NFKC, one space for each run of white space, then trim.
 * {@link #normalize(String)} also uses lowercase. Accents stay, so "má" and "ma" are
 * different. Index and search must use these same functions.</p>
 */
public final class ExpressionNormalizer {

    private static final Pattern WHITE_SPACE =
            Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private ExpressionNormalizer() {
    }

    public static String normalize(String expression) {
        return normalizeKeepingCase(expression).toLowerCase(Locale.ROOT);
    }

    public static String normalizeKeepingCase(String expression) {
        String composed = Normalizer.normalize(expression, Normalizer.Form.NFKC);
        // Trim last. NFKC turns a no-break space into a normal space.
        return WHITE_SPACE.matcher(composed).replaceAll(" ").strip();
    }
}
