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
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Builds the lexical document of one content item from its own data only.
 *
 * <p>The same input always gives the same document. An item keeps at most
 * {@value #MAX_DISTINCT_EXPRESSIONS} different expressions. Raw code blocks never go
 * into a text field; only the expressions found in them do.</p>
 */
public final class LexicalDocumentBuilder {

    /**
     * Version of the rules that build a document. Raise it when the same content can give
     * a different document, also after a change in the parser or the extractor.
     */
    public static final int PROJECTION_VERSION = 1;

    private static final int MAX_DISTINCT_EXPRESSIONS = 200;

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
                join(Stream.of(source.title())),
                join(
                        structure.headings().stream(),
                        source.topicNames().stream(),
                        surfaces(expressions, ExpressionSourceKind.INLINE_CODE)),
                join(Stream.of(source.summary(), source.sourceName())),
                join(
                        structure.textBlocks().stream(),
                        surfaces(expressions, ExpressionSourceKind.CODE_BLOCK)),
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

    @SafeVarargs
    private static String join(Stream<String>... parts) {
        return Arrays.stream(parts)
                .flatMap(Function.identity())
                .filter(part -> part != null && !part.isBlank())
                .collect(Collectors.joining("\n"));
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
