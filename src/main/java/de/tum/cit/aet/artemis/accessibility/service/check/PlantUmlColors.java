package de.tum.cit.aet.artemis.accessibility.service.check;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import de.tum.cit.aet.artemis.accessibility.service.check.Contrast.Color;

/**
 * Reads the colours an author set in a PlantUML diagram (part of the Artemis binding of the content type Diagram).
 * Supports a subset of the PlantUML syntax: colours on elements, skinparam lines and blocks, and colour tags. Colours set by the platform
 * ({@code testsColor(...)}) are skipped.
 */
public final class PlantUmlColors {

    /** Range of characters in the diagram source, end exclusive. */
    public record Span(int start, int end) {
    }

    /**
     * Text whose colour or background the author set. A null colour means: the theme decides.
     * {@code textSpan} is where the text colour is written in the diagram source, null if the author set none.
     */
    public record ColoredText(String label, @Nullable Color text, @Nullable Color background, @Nullable Span textSpan) {
    }

    /** All coloured texts, and the colour values that could not be read. */
    public record Extraction(List<ColoredText> texts, List<String> unparsed) {
    }

    private static final Pattern ELEMENT = Pattern.compile(
            "(?m)^\\s*(?:abstract\\s+class|class|interface|enum|object|component|node|package|rectangle|actor|usecase|entity|card|state|note)\\b\\s*(\"[^\"]*\"|[\\w.$]+)?[^#\\n]*?(#[^\\s{]+)");

    private static final Pattern SKINPARAM_LINE = Pattern.compile("(?mi)^\\s*skinparam\\s+(\\w*?)(FontColor|BackgroundColor)\\s+(\\S+)\\s*$");

    private static final Pattern SKINPARAM_BLOCK = Pattern.compile("(?mis)^\\s*skinparam\\s+(\\w+)\\s*\\{(.*?)\\}");

    private static final Pattern BLOCK_ENTRY = Pattern.compile("(?mi)^\\s*(FontColor|BackgroundColor)\\s+(\\S+)");

    private static final Pattern COLOR_TAG = Pattern.compile("<color[:\\s]+([^>]+)>(.*?)</color>");

    /** Colours collected for one kind of skinparam, e.g. "class" or "" for all elements. */
    private static final class SkinparamColors {

        private @Nullable Color text;

        private @Nullable Color background;

        private @Nullable Span textSpan;
    }

    private PlantUmlColors() {
    }

    /**
     * @param source the PlantUML source of a diagram
     * @return all texts with author colours, in the order found
     */
    public static Extraction extract(String source) {
        List<ColoredText> texts = new ArrayList<>();
        List<String> unparsed = new ArrayList<>();

        // skinparam: collected per element kind, lines and blocks together
        Map<String, SkinparamColors> skinparams = new LinkedHashMap<>();
        Matcher line = SKINPARAM_LINE.matcher(source);
        while (line.find()) {
            setColor(skinparams, line.group(1), line.group(2), line.group(3), new Span(line.start(3), line.end(3)), unparsed);
        }
        Matcher block = SKINPARAM_BLOCK.matcher(source);
        while (block.find()) {
            Matcher entry = BLOCK_ENTRY.matcher(block.group(2));
            while (entry.find()) {
                Span span = new Span(block.start(2) + entry.start(2), block.start(2) + entry.end(2));
                setColor(skinparams, block.group(1), entry.group(1), entry.group(2), span, unparsed);
            }
        }
        skinparams.forEach((kind, colors) -> texts.add(new ColoredText("skinparam " + kind, colors.text, colors.background, colors.textSpan)));

        // Colours on single elements: #back or #back:X;text:Y
        Matcher element = ELEMENT.matcher(source);
        while (element.find()) {
            String spec = element.group(2);
            if (spec.contains("testsColor")) {
                continue; // set by the platform depending on test results (G)
            }
            Color text = null;
            Color background = null;
            Span textSpan = null;
            int offset = element.start(2) + 1; // after '#'
            boolean first = true;
            for (String token : spec.substring(1).split(";")) {
                String[] parts = token.split(":", 2);
                String key = parts.length == 2 ? parts[0].toLowerCase(Locale.ROOT) : (first ? "back" : "");
                String value = parts.length == 2 ? parts[1] : parts[0];
                int valueStart = offset + (parts.length == 2 ? parts[0].length() + 1 : 0);
                offset += token.length() + 1;
                first = false;
                if (!key.equals("back") && !key.equals("text")) {
                    continue; // line colours etc. are not text
                }
                Optional<Color> color = Contrast.parse(value);
                if (color.isEmpty()) {
                    unparsed.add(value);
                }
                else if (key.equals("back")) {
                    background = color.get();
                }
                else {
                    text = color.get();
                    textSpan = new Span(valueStart, valueStart + value.length());
                }
            }
            if (text != null || background != null) {
                String label = element.group(1) != null ? element.group(1).replace("\"", "") : "element";
                texts.add(new ColoredText(label, text, background, textSpan));
            }
        }

        // Colour tags inside texts
        Matcher tag = COLOR_TAG.matcher(source);
        while (tag.find()) {
            if (tag.group(1).contains("testsColor")) {
                continue;
            }
            Span span = new Span(tag.start(1), tag.end(1));
            Contrast.parse(tag.group(1)).ifPresentOrElse(color -> texts.add(new ColoredText(tag.group(2), color, null, span)), () -> unparsed.add(tag.group(1)));
        }
        return new Extraction(texts, unparsed);
    }

    private static void setColor(Map<String, SkinparamColors> skinparams, String kind, String property, String value, Span span, List<String> unparsed) {
        Optional<Color> color = Contrast.parse(value);
        if (color.isEmpty()) {
            unparsed.add(value);
            return;
        }
        SkinparamColors colors = skinparams.computeIfAbsent(kind.toLowerCase(Locale.ROOT), key -> new SkinparamColors());
        if (property.equalsIgnoreCase("FontColor")) {
            colors.text = color.get();
            colors.textSpan = span;
        }
        else {
            colors.background = color.get();
        }
    }
}
