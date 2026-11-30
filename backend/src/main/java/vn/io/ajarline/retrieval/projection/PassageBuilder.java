package vn.io.ajarline.retrieval.projection;

import vn.io.ajarline.content.contract.ProjectionSource;
import vn.io.ajarline.retrieval.query.TechnicalExpressionExtractor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Splits one content item into passages, using its own data only.
 *
 * <p>The first passage holds the title, the summary and the text before the first
 * heading. Each later section has its own passages, and every passage starts with the
 * title and the heading path. Two sections never share a passage.</p>
 *
 * <p>A passage has at most {@value #MAX_PASSAGE_TOKENS} tokens. A block that is too
 * long is split into sentences, then into words. A single word that cannot fit is
 * dropped. A raw code block never goes into a passage; only some of its identifiers
 * do.</p>
 *
 * <p>The same input always gives the same passages. A change of these rules needs a new
 * {@link LexicalDocumentBuilder#PROJECTION_VERSION}.</p>
 */
public final class PassageBuilder {

    static final int MAX_PASSAGE_TOKENS = 256;
    static final int MAX_IDENTIFIERS = 8;
    // The title and the headings must leave room for the content.
    static final int MAX_HEADER_TOKENS = MAX_PASSAGE_TOKENS / 2;

    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?…])\\s+");
    private static final Pattern WHITE_SPACE =
            Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private final TechnicalExpressionExtractor extractor;
    private final TokenCounter tokens;

    public PassageBuilder(TechnicalExpressionExtractor extractor, TokenCounter tokens) {
        this.extractor = extractor;
        this.tokens = tokens;
    }

    /**
     * @param sections the parsed Markdown of this item: the body, or the overview of a
     *         Series or Module
     * @return at least one passage
     */
    public List<Passage> build(ProjectionSource source, List<MarkdownSection> sections) {
        List<Passage> passages = new ArrayList<>();
        boolean hasLeadText =
                !sections.isEmpty() && sections.getFirst().headingPath().isEmpty();

        Region opening = new Region(source.title(), List.of(), passages);
        if (source.summary() != null) {
            opening.addBlock(source.summary().strip());
        }
        if (hasLeadText) {
            sections.getFirst().blocks().forEach(opening::add);
        }
        opening.flush();
        // A draft may have a title only. It still needs one passage.
        if (passages.isEmpty()) {
            opening.emit();
        }

        for (MarkdownSection section : sections.subList(hasLeadText ? 1 : 0, sections.size())) {
            Region region = new Region(source.title(), section.headingPath(), passages);
            section.blocks().forEach(region::add);
            region.flush();
        }
        return List.copyOf(passages);
    }

    private String headerOf(String title, List<String> headingPath) {
        String full = joinLines(title, String.join(" > ", headingPath));
        if (tokens.count(full) <= MAX_HEADER_TOKENS) {
            return full;
        }
        StringBuilder kept = new StringBuilder();
        for (String word : WHITE_SPACE.split(full)) {
            String longer = kept.isEmpty() ? word : kept + " " + word;
            if (tokens.count(longer) > MAX_HEADER_TOKENS) {
                break;
            }
            kept.setLength(0);
            kept.append(longer);
        }
        return kept.isEmpty() ? cutFirstWord(full) : kept.toString();
    }

    // Used only when the first word of a title is longer than the whole header limit.
    private String cutFirstWord(String text) {
        int length = text.codePointCount(0, text.length());
        String start = text;
        while (tokens.count(start) > MAX_HEADER_TOKENS) {
            length /= 2;
            start = text.substring(0, text.offsetByCodePoints(0, length));
        }
        return start;
    }

    private static String linearize(List<String> headers, List<String> cells) {
        return IntStream.range(0, cells.size())
                .filter(column -> !cells.get(column).isEmpty())
                .mapToObj(column -> {
                    String header = column < headers.size() ? headers.get(column) : "";
                    String cell = cells.get(column);
                    return header.isEmpty() ? cell : header + ": " + cell;
                })
                .collect(Collectors.joining(" / "));
    }

    private static String joinLines(String... lines) {
        return Stream.of(lines)
                .filter(line -> !line.isBlank())
                .collect(Collectors.joining("\n"));
    }

    /**
     * Collects the passages of one section.
     */
    private final class Region {

        private final String header;
        private final List<String> headingPath;
        private final List<Passage> passages;
        private final StringBuilder body = new StringBuilder();
        private final Set<String> identifiers = new LinkedHashSet<>();

        private Region(String title, List<String> headingPath, List<Passage> passages) {
            this.header = headerOf(title, headingPath);
            this.headingPath = headingPath;
            this.passages = passages;
        }

        private void add(MarkdownSection.Block block) {
            switch (block) {
                case MarkdownSection.Prose(String text) -> addBlock(text);
                case MarkdownSection.ListItem(String text) -> addBlock(text);
                case MarkdownSection.TableRow(List<String> headers, List<String> cells) ->
                        addBlock(linearize(headers, cells));
                case MarkdownSection.CodeBlock(String language, String code) ->
                        extractor.fromCodeBlock(language, code)
                                .forEach(found -> addIdentifier(found.surface()));
            }
        }

        private void addBlock(String text) {
            if (addPiece(text, "\n")) {
                return;
            }
            flush();
            SENTENCE_END.splitAsStream(text).forEach(this::addSentence);
        }

        private void addSentence(String sentence) {
            if (!addPiece(sentence, " ")) {
                // A word that does not fit alone is dropped here.
                WHITE_SPACE.splitAsStream(sentence).forEach(word -> addPiece(word, " "));
            }
        }

        /**
         * Adds a piece to the open passage, or to a new one when the open passage is
         * full. Returns false when the piece cannot fit even in an empty passage.
         */
        private boolean addPiece(String piece, String separator) {
            if (piece.isBlank()) {
                return true;
            }
            if (!fits(textOf(piece, Set.of()))) {
                return false;
            }
            String longer = body.isEmpty() ? piece : body + separator + piece;
            if (!fits(textOf(longer, identifiers))) {
                flush();
                longer = piece;
            }
            body.setLength(0);
            body.append(longer);
            return true;
        }

        private void addIdentifier(String identifier) {
            if (identifiers.contains(identifier) || identifiers.size() == MAX_IDENTIFIERS) {
                return;
            }
            if (!fits(textOf("", Set.of(identifier)))) {
                return;
            }
            Set<String> more = new LinkedHashSet<>(identifiers);
            more.add(identifier);
            if (!fits(textOf(body.toString(), more))) {
                flush();
            }
            identifiers.add(identifier);
        }

        private void flush() {
            if (body.isEmpty() && identifiers.isEmpty()) {
                return;
            }
            emit();
            body.setLength(0);
            identifiers.clear();
        }

        private void emit() {
            String text = textOf(body.toString(), identifiers);
            passages.add(new Passage(passages.size(), headingPath, text, tokens.count(text)));
        }

        private String textOf(String content, Set<String> names) {
            return joinLines(header, content, String.join(", ", names));
        }

        private boolean fits(String text) {
            return tokens.count(text) <= MAX_PASSAGE_TOKENS;
        }
    }
}
