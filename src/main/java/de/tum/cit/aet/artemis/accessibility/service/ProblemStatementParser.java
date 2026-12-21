package de.tum.cit.aet.artemis.accessibility.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.HtmlInline;
import org.commonmark.node.Image;
import org.commonmark.node.Link;
import org.commonmark.node.Node;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.SourceSpan;
import org.commonmark.node.Text;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jspecify.annotations.Nullable;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.ProblemStatement;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.SourcePosition;

/**
 * Builds the content model from an Artemis problem statement (model-to-model transformation, PSM to PIM).
 * <p>
 * Artemis markdown is CommonMark plus PlantUML blocks, task syntax and formulas. Like the ProblemStatementRenderingService, the parser
 * first hides code blocks, then finds diagrams, tasks and formulas with regular expressions and only then runs CommonMark. Hidden parts
 * are replaced by spaces of the same length, so every offset still points into the original text.
 */
public final class ProblemStatementParser {

    // Same patterns as in ProblemStatementRenderingService (private there)
    private static final Pattern CODE_BLOCK_PATTERN = Pattern.compile("```[\\s\\S]*?```|`[^`\n]+`");

    private static final Pattern PLANTUML_PATTERN = Pattern.compile("@startuml([\\s\\S]*?)@enduml");

    private static final Pattern TASK_PATTERN = Pattern.compile("\\[task]\\[(?<name>[^\\[\\]]+)]\\((?<tests>[^()]*(?:\\([^()]*\\)[^()]*){0,100})\\)");

    // Simplified versions of the patterns in MathFormulaExtractor; only used to hide formulas, not to read them
    private static final Pattern DISPLAY_MATH_PATTERN = Pattern.compile("\\$\\$[^$]*\\$\\$");

    private static final Pattern INLINE_MATH_PATTERN = Pattern.compile("(?<!\\$)\\$(?!\\$)([^$\n]+)\\$(?!\\$)");

    // The web client renders with markdown-it and linkify, so students see bare URLs as links
    private static final Pattern BARE_URL_PATTERN = Pattern.compile("https?://[^\\s<>()]+");

    // Substitute action of R4: the whole problem statement wrapped in <div lang="..."> ... </div>
    private static final Pattern LANGUAGE_WRAPPER = Pattern.compile("\\A\\s*<div\\s+lang=\"([A-Za-z]{2,3}(?:-[A-Za-z0-9]+)*)\"\\s*>[\\s\\S]*</div>\\s*\\z");

    private static final Parser COMMONMARK = Parser.builder().extensions(List.of(TablesExtension.create(), StrikethroughExtension.create()))
            .includeSourceSpans(IncludeSourceSpans.BLOCKS_AND_INLINES).build();

    private ProblemStatementParser() {
    }

    /**
     * Parses a problem statement into the content model.
     *
     * @param markdown the problem statement as written by the author
     * @return the problem statement with all images, links and diagrams in source order
     */
    public static ProblemStatement parse(@Nullable String markdown) {
        String source = markdown == null ? "" : markdown;
        int[] lineStarts = lineStarts(source);
        List<ContentElement> elements = new ArrayList<>();

        // 1. Code blocks are hidden for all following regex passes
        String rest = hide(source, find(CODE_BLOCK_PATTERN, source));

        // 2. Diagrams, tasks and formulas are not CommonMark
        List<int[]> diagrams = find(PLANTUML_PATTERN, rest);
        for (int[] range : diagrams) {
            elements.add(new ContentElement.Diagram(null, source.substring(range[0], range[1]), positionOf(range[0], range[1], lineStarts)));
        }
        rest = hide(rest, diagrams);
        List<int[]> tasks = find(TASK_PATTERN, rest);
        List<int[]> displayMath = find(DISPLAY_MATH_PATTERN, rest);
        List<int[]> inlineMath = find(INLINE_MATH_PATTERN, hide(rest, displayMath));

        // 3. CommonMark runs on the original text with only these parts hidden; code blocks stay, CommonMark has to see them as code
        List<int[]> notCommonMark = new ArrayList<>(diagrams);
        notCommonMark.addAll(tasks);
        notCommonMark.addAll(displayMath);
        notCommonMark.addAll(inlineMath);
        COMMONMARK.parse(hide(source, notCommonMark)).accept(new ElementCollector(source, lineStarts, elements));

        elements.sort(Comparator.comparingInt(element -> element.position().start()));
        return new ProblemStatement(language(source), source, List.copyOf(elements), positionOf(0, source.length(), lineStarts));
    }

    private static @Nullable String language(String source) {
        Matcher matcher = LANGUAGE_WRAPPER.matcher(source);
        return matcher.matches() ? matcher.group(1) : null;
    }

    /**
     * Collects images and links from the CommonMark tree.
     */
    private static final class ElementCollector extends AbstractVisitor {

        private final String source;

        private final int[] lineStarts;

        private final List<ContentElement> elements;

        private int linkDepth = 0;

        private ElementCollector(String source, int[] lineStarts, List<ContentElement> elements) {
            this.source = source;
            this.lineStarts = lineStarts;
            this.elements = elements;
        }

        @Override
        public void visit(Image image) {
            // Markdown cannot mark an image as decorative (A6), so it is always informative here
            elements.add(new ContentElement.Image(textOf(image), fileName(image.getDestination()), false, positionOf(image)));
        }

        @Override
        public void visit(Link link) {
            elements.add(new ContentElement.Link(textOf(link), link.getDestination(), positionOf(link)));
            linkDepth++;
            visitChildren(link);
            linkDepth--;
        }

        @Override
        public void visit(Text text) {
            if (linkDepth > 0 || text.getSourceSpans().isEmpty()) {
                return;
            }
            // Search the source, not the literal: escapes like \_ would shift the offsets otherwise
            SourcePosition span = positionOf(text);
            Matcher matcher = BARE_URL_PATTERN.matcher(source.substring(span.start(), span.end()));
            while (matcher.find()) {
                String url = matcher.group().replaceAll("[.,;:!?]+$", "");
                int start = span.start() + matcher.start();
                elements.add(new ContentElement.Link(url, url, ProblemStatementParser.positionOf(start, start + url.length(), lineStarts)));
            }
        }

        @Override
        public void visit(HtmlInline html) {
            collectHtmlImages(html.getLiteral(), positionOf(html));
        }

        @Override
        public void visit(HtmlBlock html) {
            collectHtmlImages(html.getLiteral(), positionOf(html));
        }

        private void collectHtmlImages(String html, SourcePosition position) {
            for (Element image : Jsoup.parseBodyFragment(html).select("img")) {
                String altText = image.hasAttr("alt") ? image.attr("alt") : null;
                // HTML can mark an image as decorative with alt="", Markdown cannot (A6)
                boolean decorative = altText != null && altText.isEmpty();
                elements.add(new ContentElement.Image(altText, fileName(image.attr("src")), decorative, position));
            }
        }

        private SourcePosition positionOf(Node node) {
            SourceSpan first = node.getSourceSpans().getFirst();
            SourceSpan last = node.getSourceSpans().getLast();
            int start = lineStarts[first.getLineIndex()] + first.getColumnIndex();
            int end = lineStarts[last.getLineIndex()] + last.getColumnIndex() + last.getLength();
            return ProblemStatementParser.positionOf(start, end, lineStarts);
        }
    }

    // ---------------------------------------------------------------- helpers

    private static String textOf(Node node) {
        StringBuilder text = new StringBuilder();
        node.accept(new AbstractVisitor() {

            @Override
            public void visit(Text textNode) {
                text.append(textNode.getLiteral());
            }

            @Override
            public void visit(Code code) {
                text.append(code.getLiteral());
            }

            @Override
            public void visit(SoftLineBreak lineBreak) {
                text.append(' ');
            }
        });
        return text.toString();
    }

    private static @Nullable String fileName(@Nullable String destination) {
        if (destination == null || destination.isBlank()) {
            return null;
        }
        String path = destination.split("[?#]", 2)[0];
        String name = path.substring(path.lastIndexOf('/') + 1);
        return name.isBlank() ? null : name;
    }

    private static List<int[]> find(Pattern pattern, String text) {
        List<int[]> ranges = new ArrayList<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            ranges.add(new int[] { matcher.start(), matcher.end() });
        }
        return ranges;
    }

    /** Replaces every character in the ranges by a space; line breaks stay so that lines and offsets do not move. */
    private static String hide(String text, List<int[]> ranges) {
        char[] chars = text.toCharArray();
        for (int[] range : ranges) {
            for (int i = range[0]; i < range[1]; i++) {
                if (chars[i] != '\n' && chars[i] != '\r') {
                    chars[i] = ' ';
                }
            }
        }
        return new String(chars);
    }

    private static int[] lineStarts(String text) {
        List<Integer> starts = new ArrayList<>();
        starts.add(0);
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                starts.add(i + 1);
            }
        }
        return starts.stream().mapToInt(Integer::intValue).toArray();
    }

    private static SourcePosition positionOf(int start, int end, int[] lineStarts) {
        int index = Arrays.binarySearch(lineStarts, start);
        int line = index >= 0 ? index : -index - 2;
        return new SourcePosition(start, end, line + 1, start - lineStarts[line] + 1);
    }
}
