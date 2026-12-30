package de.tum.cit.aet.artemis.accessibility.service.check;

import static java.util.Map.entry;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Colours and contrast ratio as defined in WCAG 2.2 ("relative luminance", "contrast ratio").
 */
public final class Contrast {

    /** An sRGB colour with channels from 0 to 255. */
    public record Color(int red, int green, int blue) {

        static Color of(int rgb) {
            return new Color((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
        }

        /**
         * @return the colour as {@code #RRGGBB}
         */
        public String hex() {
            return String.format(Locale.ROOT, "#%02X%02X%02X", red, green, blue);
        }
    }

    // Common colour names (CSS/PlantUML). Names that are not listed are reported as not evaluated instead of guessed.
    private static final Map<String, Color> NAMED = Map.ofEntries(entry("black", Color.of(0x000000)), entry("white", Color.of(0xFFFFFF)), entry("red", Color.of(0xFF0000)),
            entry("green", Color.of(0x008000)), entry("blue", Color.of(0x0000FF)), entry("yellow", Color.of(0xFFFF00)), entry("orange", Color.of(0xFFA500)),
            entry("purple", Color.of(0x800080)), entry("gray", Color.of(0x808080)), entry("grey", Color.of(0x808080)), entry("silver", Color.of(0xC0C0C0)),
            entry("maroon", Color.of(0x800000)), entry("navy", Color.of(0x000080)), entry("teal", Color.of(0x008080)), entry("olive", Color.of(0x808000)),
            entry("lime", Color.of(0x00FF00)), entry("aqua", Color.of(0x00FFFF)), entry("cyan", Color.of(0x00FFFF)), entry("fuchsia", Color.of(0xFF00FF)),
            entry("magenta", Color.of(0xFF00FF)), entry("pink", Color.of(0xFFC0CB)), entry("brown", Color.of(0xA52A2A)), entry("gold", Color.of(0xFFD700)),
            entry("lightblue", Color.of(0xADD8E6)), entry("lightgreen", Color.of(0x90EE90)), entry("lightgray", Color.of(0xD3D3D3)), entry("lightgrey", Color.of(0xD3D3D3)),
            entry("lightyellow", Color.of(0xFFFFE0)), entry("palegreen", Color.of(0x98FB98)), entry("darkblue", Color.of(0x00008B)), entry("darkgreen", Color.of(0x006400)),
            entry("darkred", Color.of(0x8B0000)), entry("darkgray", Color.of(0xA9A9A9)), entry("darkgrey", Color.of(0xA9A9A9)), entry("beige", Color.of(0xF5F5DC)),
            entry("lavender", Color.of(0xE6E6FA)), entry("salmon", Color.of(0xFA8072)), entry("skyblue", Color.of(0x87CEEB)), entry("lightpink", Color.of(0xFFB6C1)),
            entry("coral", Color.of(0xFF7F50)), entry("tomato", Color.of(0xFF6347)), entry("violet", Color.of(0xEE82EE)), entry("indigo", Color.of(0x4B0082)),
            entry("crimson", Color.of(0xDC143C)), entry("khaki", Color.of(0xF0E68C)));

    private Contrast() {
    }

    /**
     * @param value a colour as written in PlantUML: a name, {@code #RGB} or {@code #RRGGBB}, with or without {@code #}
     * @return the colour, or empty if it is not understood
     */
    public static Optional<Color> parse(String value) {
        String color = value.trim().toLowerCase(Locale.ROOT);
        if (color.startsWith("#")) {
            color = color.substring(1);
        }
        Color named = NAMED.get(color);
        if (named != null) {
            return Optional.of(named);
        }
        if (color.matches("[0-9a-f]{6}")) {
            return Optional.of(Color.of(Integer.parseInt(color, 16)));
        }
        if (color.matches("[0-9a-f]{3}")) {
            String expanded = "" + color.charAt(0) + color.charAt(0) + color.charAt(1) + color.charAt(1) + color.charAt(2) + color.charAt(2);
            return Optional.of(Color.of(Integer.parseInt(expanded, 16)));
        }
        return Optional.empty();
    }

    /**
     * @param color an sRGB colour
     * @return the relative luminance as defined in WCAG 2.2, from 0 (black) to 1 (white)
     */
    public static double relativeLuminance(Color color) {
        return 0.2126 * linear(color.red()) + 0.7152 * linear(color.green()) + 0.0722 * linear(color.blue());
    }

    private static double linear(int channel) {
        double value = channel / 255.0;
        return value <= 0.04045 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    /**
     * @param first  one colour
     * @param second the other colour
     * @return the contrast ratio as defined in WCAG 2.2, from 1 to 21
     */
    public static double ratio(Color first, Color second) {
        double lighter = Math.max(relativeLuminance(first), relativeLuminance(second));
        double darker = Math.min(relativeLuminance(first), relativeLuminance(second));
        return (lighter + 0.05) / (darker + 0.05);
    }

    /**
     * Changes only the lightness of a text colour, in steps of 1 %, until it reaches the minimum contrast against the background.
     * Moves towards black if black has more contrast on that background, otherwise towards white; the hue stays.
     *
     * @param text       the text colour set by the author
     * @param background the background colour set by the author
     * @param minimum    the minimum contrast ratio
     * @return the closest colour that reaches the minimum
     */
    public static Color adjustForContrast(Color text, Color background, double minimum) {
        boolean darken = ratio(Color.of(0x000000), background) >= ratio(Color.of(0xFFFFFF), background);
        for (int step = 0; step <= 100; step++) {
            double amount = step / 100.0;
            Color candidate = darken ? mix(text, Color.of(0x000000), amount) : mix(text, Color.of(0xFFFFFF), amount);
            if (ratio(candidate, background) >= minimum) {
                return candidate;
            }
        }
        return darken ? Color.of(0x000000) : Color.of(0xFFFFFF);
    }

    private static Color mix(Color color, Color target, double amount) {
        return new Color(channel(color.red(), target.red(), amount), channel(color.green(), target.green(), amount), channel(color.blue(), target.blue(), amount));
    }

    private static int channel(int from, int to, double amount) {
        return (int) Math.round(from + (to - from) * amount);
    }
}
