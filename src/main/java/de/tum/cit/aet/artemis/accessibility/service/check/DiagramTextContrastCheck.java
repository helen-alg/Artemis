package de.tum.cit.aet.artemis.accessibility.service.check;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Diagram;
import de.tum.cit.aet.artemis.accessibility.dto.TextEditDTO;
import de.tum.cit.aet.artemis.accessibility.service.check.Contrast.Color;
import de.tum.cit.aet.artemis.accessibility.service.check.PlantUmlColors.ColoredText;
import de.tum.cit.aet.artemis.accessibility.service.check.PlantUmlColors.Extraction;

/**
 * R5.a: {@code self.texts->forAll(t | contrastRatio(t.color, t.background) >= 4.5)}
 * <p>
 * Only colours set by the author are checked. Where the author set only one of text and background, the other comes from the theme, and
 * the contrast has to hold in both themes of Artemis.
 */
public class DiagramTextContrastCheck implements Check<Diagram> {

    /** WCAG 1.4.3; large text is treated like normal text (assumption of R5). */
    static final double MINIMUM_RATIO = 4.5;

    /** Defaults of the Artemis PlantUML themes (binding R5.a, backgrounds). */
    private record Theme(String name, Color text, Color background) {
    }

    private static final List<Theme> THEMES = List.of(new Theme("light", Color.of(0x000000), Color.of(0xFFFFFF)), new Theme("dark", Color.of(0xFFFFFF), Color.of(0x16191D)));

    @Override
    public Class<Diagram> target() {
        return Diagram.class;
    }

    @Override
    public CheckResult check(Diagram diagram) {
        Extraction extraction = PlantUmlColors.extract(diagram.source());
        List<String> violations = new ArrayList<>();
        for (ColoredText text : extraction.texts()) {
            for (Theme theme : THEMES) {
                Color foreground = text.text() != null ? text.text() : theme.text();
                Color background = text.background() != null ? text.background() : theme.background();
                double ratio = Contrast.ratio(foreground, background);
                if (ratio < MINIMUM_RATIO) {
                    // label|theme|ratio, e.g. "A|dark|2.10"
                    violations.add(text.label() + "|" + theme.name() + "|" + String.format(Locale.ROOT, "%.2f", ratio));
                }
            }
        }
        List<String> details = new ArrayList<>(violations);
        extraction.unparsed().forEach(value -> details.add("unparsed|" + value));
        return new CheckResult(violations.isEmpty(), List.copyOf(details));
    }

    /**
     * Autofix: only where the author set both text and background colour. Then the background is the same in both themes and only the
     * lightness of the text colour changes. In all other cases no edit is possible and the validator falls back to a suggestion.
     */
    @Override
    public Repair repair(Diagram diagram, CheckResult result, String source) {
        int diagramStart = diagram.position().start();
        List<TextEditDTO> edits = new ArrayList<>();
        for (ColoredText text : PlantUmlColors.extract(diagram.source()).texts()) {
            if (text.text() == null || text.background() == null || text.textSpan() == null) {
                continue;
            }
            if (Contrast.ratio(text.text(), text.background()) >= MINIMUM_RATIO) {
                continue;
            }
            Color fixed = Contrast.adjustForContrast(text.text(), text.background(), MINIMUM_RATIO);
            edits.add(new TextEditDTO(diagramStart + text.textSpan().start(), diagramStart + text.textSpan().end(), fixed.hex()));
        }
        return Repair.automatic(edits);
    }
}
