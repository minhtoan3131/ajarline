package vn.io.ajarline.retrieval.projection;

import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.ProjectionSource;
import vn.io.ajarline.retrieval.query.ExpressionSourceKind;
import vn.io.ajarline.retrieval.query.TechnicalExpression;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Builds the lexical document of one content item from its own data only.
 *
 * <p>The same input always gives the same document. An item keeps at most
 * {@value #MAX_DISTINCT_EXPRESSIONS} different expressions. A raw code block never goes
 * into a text field. The identifiers found in it go into the code text only.</p>
 *
 * <p>A compound name such as {@code Thread.sleep} or {@code HTTP/2} also adds its parts
 * to the same field, because the database reads such a name as one word.</p>
 */
public final class LexicalDocumentBuilder {

    /**
     * Version of the rules that build the search data. Raise it when the same content
     * can give a different lexical document or different passages, also after a change
     * in a parser or the extractor.
     */
    public static final int PROJECTION_VERSION = 3;

    private static final int MAX_DISTINCT_EXPRESSIONS = 200;

    // Letters, marks, digits, "_" and the two characters that join a compound name.
    private static final Pattern NAME_RUN = Pattern.compile("[\\p{L}\\p{M}\\p{N}_./]+");
    private static final Pattern NAME_SEPARATOR = Pattern.compile("[./]");

    private final TechnicalExpressionExtractor extractor;

    public LexicalDocumentBuilder(TechnicalExpressionExtractor extractor) {
        this.extractor = extractor;
    }

    /**
     * @param structure the parsed Markdown of this item: the body, or the overview of
     *         a Series or Module
     */
    public LexicalDocument build(ProjectionSource source, MarkdownStructure structure) {
        List<EntityExpression> expressions = select(findExpressions(source, structure));
        return new LexicalDocument(
                source.type(),
                source.title(),
                source.summary() == null ? "" : source.summary(),
                field(Stream.of(source.title())),
                field(
                        structure.headings().stream(),
                        source.topicNames().stream(),
                        surfaces(expressions, ExpressionSourceKind.INLINE_CODE)),
                field(Stream.of(source.summary(), source.sourceName())),
                field(structure.textBlocks().stream()),
                field(surfaces(expressions, ExpressionSourceKind.CODE_BLOCK)),
                freshnessAt(source),
                expressions);
    }

    private Map<ExpressionSourceKind, List<TechnicalExpression>> findExpressions(
            ProjectionSource source, MarkdownStructure structure) {
        Map<ExpressionSourceKind, List<TechnicalExpression>> found =
                new EnumMap<>(ExpressionSourceKind.class);
        found.put(ExpressionSourceKind.TITLE, extractor.fromText(source.title()));
        found.put(ExpressionSourceKind.HEADING,
                findAll(structure.headings().stream(), extractor::fromText));
        found.put(ExpressionSourceKind.TOPIC,
                findAll(source.topicNames().stream(), extractor::fromText));
        found.put(ExpressionSourceKind.INLINE_CODE,
                findAll(structure.inlineCodes().stream(), extractor::fromInlineCode));
        found.put(ExpressionSourceKind.BODY, findAll(
                Stream.concat(
                        Stream.ofNullable(source.summary()), structure.textBlocks().stream()),
                extractor::fromText));
        found.put(ExpressionSourceKind.CODE_BLOCK, findAll(
                structure.codeBlocks().stream(),
                block -> extractor.fromCodeBlock(block.language(), block.code())));
        return found;
    }

    private static <T> List<TechnicalExpression> findAll(
            Stream<T> values, Function<T, List<TechnicalExpression>> finder) {
        return values.flatMap(value -> finder.apply(value).stream()).toList();
    }

    /**
     * Keeps each expression once for each source kind. The kinds are read from the most
     * important one, so the limit drops the least important expressions.
     */
    private static List<EntityExpression> select(
            Map<ExpressionSourceKind, List<TechnicalExpression>> found) {
        List<EntityExpression> selected = new ArrayList<>();
        Set<String> distinct = new HashSet<>();
        for (ExpressionSourceKind kind : ExpressionSourceKind.values()) {
            Set<String> seenInKind = new HashSet<>();
            for (TechnicalExpression expression : found.get(kind)) {
                String surface = expression.surface();
                boolean isOverLimit = !distinct.contains(surface)
                        && distinct.size() == MAX_DISTINCT_EXPRESSIONS;
                if (!isOverLimit && seenInKind.add(surface)) {
                    distinct.add(surface);
                    selected.add(new EntityExpression(expression, kind, selected.size()));
                }
            }
        }
        return selected;
    }

    private static Stream<String> surfaces(
            List<EntityExpression> expressions, ExpressionSourceKind kind) {
        return expressions.stream()
                .filter(entry -> entry.sourceKind() == kind)
                .map(entry -> entry.expression().surface());
    }

    /**
     * Joins the lines of one field, then adds each part of its compound names once.
     */
    @SafeVarargs
    private static String field(Stream<String>... sources) {
        List<String> lines = Arrays.stream(sources)
                .flatMap(Function.identity())
                .filter(line -> line != null && !line.isBlank())
                .toList();
        Stream<String> parts = lines.stream()
                .flatMap(LexicalDocumentBuilder::nameParts)
                .distinct();
        return Stream.concat(lines.stream(), parts).collect(Collectors.joining("\n"));
    }

    private static Stream<String> nameParts(String line) {
        return NAME_RUN.matcher(line).results()
                .flatMap(run -> partsOf(run.group()));
    }

    /**
     * Returns nothing for a single word, and for a value without a letter such as
     * {@code 18.6}.
     */
    private static Stream<String> partsOf(String run) {
        // A dot at the start or at the end of a run gives an empty part or one part only.
        List<String> parts = NAME_SEPARATOR.splitAsStream(run)
                .filter(part -> !part.isEmpty())
                .toList();
        boolean isCompoundName =
                parts.size() > 1 && run.codePoints().anyMatch(Character::isLetter);
        return isCompoundName ? parts.stream() : Stream.empty();
    }

    private static Instant freshnessAt(ProjectionSource source) {
        if (source.type() != ContentType.NEWS) {
            return null;
        }
        if (source.sourcePublishedAt() != null) {
            return source.sourcePublishedAt();
        }
        return source.publishedAt();
    }
}
