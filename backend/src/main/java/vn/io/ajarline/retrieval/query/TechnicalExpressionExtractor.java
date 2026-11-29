package vn.io.ajarline.retrieval.query;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Finds technical expressions such as {@code foo_bar}, {@code C++} or
 * {@code Thread.sleep()}.
 *
 * <p>The rules are simple guesses based on the shape of the text. Comments and string
 * literals never become expressions. The result keeps the order of the source and may
 * repeat an expression. Short words, long words, numbers and language keywords are
 * dropped.</p>
 */
public final class TechnicalExpressionExtractor {

    private static final int MIN_LENGTH = 2;
    // A long value is a hash or encoded data. It can also be too big for the database index.
    private static final int MAX_LENGTH = 200;

    private static final String TRAILING_PUNCTUATION = ".,;:!?\"'”’…";
    private static final String LEADING_QUOTES = "\"'“‘";
    // The two texts match by position.
    private static final String OPENING_BRACKETS = "([{";
    private static final String CLOSING_BRACKETS = ")]}";

    private static final Pattern WHITE_SPACE =
            Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private static final String NAME = "[A-Za-z_$][A-Za-z0-9_$]*";
    private static final String NAME_OR_CALL = NAME + "(?:\\([^()]*\\))?";

    private static final List<Pattern> TECHNICAL_SHAPES = List.of(
            // Annotation: @Transactional
            Pattern.compile("@" + NAME + "(?:\\." + NAME + ")*(?:\\(.*\\))?"),
            // Qualified name or call chain: java.util.concurrent, Thread.sleep()
            Pattern.compile(NAME_OR_CALL + "(?:\\." + NAME_OR_CALL + ")+"),
            // Call: save()
            Pattern.compile(NAME + "\\([^()]*\\)"),
            // Snake case: foo_bar
            Pattern.compile("[A-Za-z0-9$]*_[A-Za-z0-9_$]*"),
            // Camel case: CompletableFuture
            Pattern.compile("[A-Za-z]*[a-z0-9][A-Z][A-Za-z0-9]*"),
            // Acronym: HTTP
            Pattern.compile("[A-Z]{2,}[0-9]*"),
            // Generic type: CompletableFuture<T>
            Pattern.compile("[A-Za-z_][A-Za-z0-9_.]*<[A-Za-z0-9_.<>?,]*>"),
            // C++, C#
            Pattern.compile("[A-Za-z](?:\\+\\+|#)"),
            // .NET
            Pattern.compile("\\.[A-Z][A-Za-z0-9]+"),
            // HTTP/2
            Pattern.compile("[A-Za-z]+/[0-9]+(?:\\.[0-9]+)?"),
            // foo-bar
            Pattern.compile("[A-Za-z][A-Za-z0-9]*(?:-[A-Za-z0-9]+)+"));

    // Words like "e.g" and "v.v" look like qualified names, but they are not.
    private static final Pattern DOTTED_ABBREVIATION =
            Pattern.compile("[A-Za-z](?:\\.[A-Za-z])+");

    // A name must not start inside a longer word, for example "x1F" inside "0x1F".
    private static final Pattern CODE_NAME = Pattern.compile(
            "(?<![A-Za-z0-9_$])@?" + NAME + "(?:\\(\\))?(?:\\." + NAME + "(?:\\(\\))?)*");

    // Used for code only. In normal text, every first word of a sentence looks like this.
    private static final Pattern TYPE_NAME = Pattern.compile("[A-Z][a-z][A-Za-z0-9]*");

    private static final Set<String> KEYWORDS = Set.of(
            "abstract", "alter", "and", "as", "async", "await", "boolean", "break", "by",
            "byte", "case", "catch", "char", "class", "const", "continue", "create", "def",
            "default", "delete", "do", "double", "drop", "elif", "else", "enum", "export",
            "extends", "false", "final", "finally", "float", "for", "from", "function",
            "group", "if", "implements", "import", "in", "insert", "instanceof", "int",
            "interface", "into", "is", "join", "let", "long", "new", "nil", "none", "not",
            "null", "on", "or", "order", "package", "private", "protected", "public",
            "record", "return", "select", "set", "short", "static", "super", "switch",
            "synchronized", "table", "this", "throw", "throws", "transient", "true", "try",
            "typeof", "undefined", "update", "values", "var", "void", "volatile", "where",
            "while", "with", "yield");

    public List<TechnicalExpression> fromText(String text) {
        return WHITE_SPACE.splitAsStream(text)
                .map(TechnicalExpressionExtractor::trimPunctuation)
                .filter(word -> !isNoise(word) && hasTechnicalShape(word))
                .map(TechnicalExpression::of)
                .toList();
    }

    /**
     * Returns the whole span as one expression. When the span has a string literal,
     * returns only the names outside the literal.
     */
    public List<TechnicalExpression> fromInlineCode(String code) {
        String span = code.strip();
        String withoutStrings = removeCommentsAndStrings(span, CommentStyle.NONE);
        if (!withoutStrings.equals(span)) {
            return codeNames(withoutStrings);
        }
        if (isNoise(span)) {
            return List.of();
        }
        return List.of(TechnicalExpression.of(span));
    }

    /**
     * @param language the language tag of the block, or null. It only selects the
     *         comment syntax and never becomes an expression.
     */
    public List<TechnicalExpression> fromCodeBlock(String language, String code) {
        return codeNames(removeCommentsAndStrings(code, CommentStyle.of(language)));
    }

    private static List<TechnicalExpression> codeNames(String code) {
        return CODE_NAME.matcher(code).results()
                .map(MatchResult::group)
                .filter(name -> !isNoise(name)
                        && (hasTechnicalShape(name) || TYPE_NAME.matcher(name).matches()))
                .map(TechnicalExpression::of)
                .toList();
    }

    private static boolean isNoise(String candidate) {
        int length = candidate.codePointCount(0, candidate.length());
        // Check the length first, so the patterns never run on a very long text.
        if (length < MIN_LENGTH || length > MAX_LENGTH) {
            return true;
        }
        // A value that starts with a digit is a number literal.
        if (Character.isDigit(candidate.charAt(0))
                || candidate.chars().noneMatch(Character::isLetter)) {
            return true;
        }
        return KEYWORDS.contains(candidate.toLowerCase(Locale.ROOT));
    }

    private static boolean hasTechnicalShape(String candidate) {
        if (DOTTED_ABBREVIATION.matcher(candidate).matches()) {
            return false;
        }
        return TECHNICAL_SHAPES.stream().anyMatch(shape -> shape.matcher(candidate).matches());
    }

    /**
     * Removes sentence punctuation around a word. Brackets that belong to the word
     * stay, as in {@code sleep()}.
     */
    private static String trimPunctuation(String word) {
        int start = 0;
        int end = word.length();
        while (start < end) {
            String part = word.substring(start, end);
            char first = part.charAt(0);
            char last = part.charAt(part.length() - 1);
            int opening = OPENING_BRACKETS.indexOf(first);
            int closing = CLOSING_BRACKETS.indexOf(last);
            if (TRAILING_PUNCTUATION.indexOf(last) >= 0) {
                end--;
            } else if (LEADING_QUOTES.indexOf(first) >= 0) {
                start++;
            } else if (opening >= 0 && opening == closing) {
                start++;
                end--;
            } else if (opening >= 0
                    && count(part, first) > count(part, CLOSING_BRACKETS.charAt(opening))) {
                start++;
            } else if (closing >= 0
                    && count(part, last) > count(part, OPENING_BRACKETS.charAt(closing))) {
                end--;
            } else {
                return part;
            }
        }
        return "";
    }

    private static long count(String text, char wanted) {
        return text.chars().filter(character -> character == wanted).count();
    }

    /**
     * Replaces each comment and string literal with one space. The text is read from
     * left to right, so a comment mark inside a string does not start a comment.
     */
    private static String removeCommentsAndStrings(String code, CommentStyle style) {
        StringBuilder kept = new StringBuilder();
        int index = 0;
        while (index < code.length()) {
            int end = endOfRemovedPart(code, index, style);
            if (end > index) {
                kept.append(' ');
                index = end;
            } else {
                kept.append(code.charAt(index));
                index++;
            }
        }
        return kept.toString();
    }

    /**
     * Returns the end of the comment or string that starts at the index. Returns the
     * index itself when nothing starts there.
     */
    private static int endOfRemovedPart(String code, int index, CommentStyle style) {
        if (style.startsLineComment(code, index)) {
            return endOfLine(code, index);
        }
        if (style.blockStart != null && code.startsWith(style.blockStart, index)) {
            return endAfter(code, style.blockEnd, index + style.blockStart.length());
        }
        // Text blocks and docstrings can use many lines.
        if (code.startsWith("\"\"\"", index)) {
            return endAfter(code, "\"\"\"", index + 3);
        }
        if (code.startsWith("'''", index)) {
            return endAfter(code, "'''", index + 3);
        }
        char current = code.charAt(index);
        if (current == '"' || current == '\'' || current == '`') {
            return endOfString(code, index);
        }
        return index;
    }

    private static int endOfLine(String code, int from) {
        int newLine = code.indexOf('\n', from);
        return newLine < 0 ? code.length() : newLine;
    }

    private static int endAfter(String code, String endMark, int from) {
        int found = code.indexOf(endMark, from);
        return found < 0 ? code.length() : found + endMark.length();
    }

    private static int endOfString(String code, int start) {
        char quote = code.charAt(start);
        int index = start + 1;
        while (index < code.length()) {
            char current = code.charAt(index);
            if (current == '\\') {
                index += 2;
            } else if (current == quote) {
                return index + 1;
            } else if (current == '\n' && quote != '`') {
                // A single quote mark without a pair must not remove the next lines.
                return index;
            } else {
                index++;
            }
        }
        return code.length();
    }

    private enum CommentStyle {
        C_LIKE("//", "/*", "*/"),
        HASH("#", null, null),
        SQL("--", "/*", "*/"),
        MARKUP(null, "<!--", "-->"),
        UNKNOWN("//", "/*", "*/"),
        NONE(null, null, null);

        private final String lineStart;
        private final String blockStart;
        private final String blockEnd;

        CommentStyle(String lineStart, String blockStart, String blockEnd) {
            this.lineStart = lineStart;
            this.blockStart = blockStart;
            this.blockEnd = blockEnd;
        }

        static CommentStyle of(String language) {
            if (language == null) {
                return UNKNOWN;
            }
            return switch (language.toLowerCase(Locale.ROOT)) {
                case "java", "javascript", "js", "jsx", "typescript", "ts", "tsx", "c", "cpp",
                        "c++", "csharp", "cs", "go", "rust", "kotlin", "scala", "swift", "css",
                        "scss", "json" -> C_LIKE;
                case "python", "py", "ruby", "rb", "sh", "bash", "shell", "zsh", "yaml", "yml",
                        "toml", "properties", "dockerfile", "makefile", "conf", "env" -> HASH;
                case "sql", "postgresql", "plpgsql", "mysql" -> SQL;
                case "html", "xml", "svg" -> MARKUP;
                default -> UNKNOWN;
            };
        }

        boolean startsLineComment(String code, int index) {
            if (lineStart != null && code.startsWith(lineStart, index)) {
                return true;
            }
            // Without a language, "#" starts a comment only as the first mark of a line.
            return this == UNKNOWN
                    && code.charAt(index) == '#'
                    && code.substring(code.lastIndexOf('\n', index) + 1, index).isBlank();
        }
    }
}
