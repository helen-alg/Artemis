package de.tum.cit.aet.artemis.accessibility.service.check;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Diagram;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Image;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Link;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.ProblemStatement;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.SourcePosition;
import de.tum.cit.aet.artemis.accessibility.service.check.Contrast.Color;

class ChecksTest {

    private static final SourcePosition POSITION = new SourcePosition(0, 1, 1, 1);

    // ---------------------------------------------------------------- R1.a

    @Test
    void imageAltText() {
        var check = new ImageAltTextCheck();
        assertThat(check.check(image("Klassendiagramm mit A und B", false)).satisfied()).isTrue();
        assertThat(check.check(image("", true)).satisfied()).isTrue(); // decorative
        assertThat(check.check(image(null, false)).details()).containsExactly("missing");
        assertThat(check.check(image("  ", false)).details()).containsExactly("empty");
        assertThat(check.check(image("bild.png", false)).details()).containsExactly("fileName");
        assertThat(check.check(image("Bild von main.png", false)).satisfied()).isTrue();
    }

    // ---------------------------------------------------------------- R2.a

    @Test
    void genericLinkText() {
        var check = new GenericLinkTextCheck();
        assertThat(check.check(link("Java-Dokumentation zu ArrayList", "https://docs.oracle.com")).satisfied()).isTrue();
        assertThat(check.check(link("hier", "https://example.org")).details()).containsExactly("generic");
        assertThat(check.check(link("Hier klicken!", "https://example.org")).details()).containsExactly("generic");
        assertThat(check.check(link("https://example.org", "https://example.org")).details()).containsExactly("url");
    }

    // ---------------------------------------------------------------- R3.a, R4.a

    @Test
    void diagramTextAlternativeAlwaysMissingInArtemis() {
        assertThat(new DiagramTextAlternativeCheck().check(diagram("@startuml\nclass A\n@enduml")).details()).containsExactly("missing");
    }

    @Test
    void problemStatementLanguage() {
        var check = new ProblemStatementLanguageCheck();
        assertThat(check.check(new ProblemStatement("en", "", List.of(), POSITION)).satisfied()).isTrue();
        assertThat(check.check(new ProblemStatement(null, "", List.of(), POSITION)).details()).containsExactly("missing");
    }

    // ---------------------------------------------------------------- R5.a

    @Test
    void contrastFollowsWcagDefinition() {
        assertThat(Contrast.ratio(Color.of(0x000000), Color.of(0xFFFFFF))).isCloseTo(21.0, within(0.01));
        assertThat(Contrast.ratio(Color.of(0xFFFFFF), Color.of(0xFFFFFF))).isCloseTo(1.0, within(0.01));
        assertThat(Contrast.parse("#F00")).contains(Color.of(0xFF0000));
        assertThat(Contrast.parse("LightBlue")).contains(Color.of(0xADD8E6));
        assertThat(Contrast.parse("notacolor")).isEmpty();
    }

    @Test
    void diagramWithoutAuthorColorsPasses() {
        assertThat(new DiagramTextContrastCheck().check(diagram("@startuml\nclass A\nA --> B\n@enduml")).satisfied()).isTrue();
    }

    @Test
    void textAndBackgroundSetByAuthorPassInBothThemes() {
        assertThat(new DiagramTextContrastCheck().check(diagram("@startuml\nclass A #back:white;text:black\n@enduml")).satisfied()).isTrue();
    }

    @Test
    void lowContrastFailsInBothThemes() {
        CheckResult result = new DiagramTextContrastCheck().check(diagram("@startuml\nclass A #back:yellow;text:white\n@enduml"));
        assertThat(result.satisfied()).isFalse();
        assertThat(result.details()).anyMatch(detail -> detail.startsWith("A|light|")).anyMatch(detail -> detail.startsWith("A|dark|"));
    }

    @Test
    void textColorWithoutBackgroundFailsInAtLeastOneTheme() {
        // no text colour reaches 4.5:1 against white and #16191d at the same time (best: 4.2:1)
        CheckResult result = new DiagramTextContrastCheck().check(diagram("@startuml\nskinparam classFontColor gray\nclass A\n@enduml"));
        assertThat(result.satisfied()).isFalse();
    }

    @Test
    void testColorsOfThePlatformAreSkipped() {
        assertThat(new DiagramTextContrastCheck().check(diagram("@startuml\nclass A #testsColor(testA)\n@enduml")).satisfied()).isTrue();
    }

    @Test
    void unknownColorIsReportedNotGuessed() {
        CheckResult result = new DiagramTextContrastCheck().check(diagram("@startuml\nclass A #back:notacolor\n@enduml"));
        assertThat(result.satisfied()).isTrue();
        assertThat(result.details()).containsExactly("unparsed|notacolor");
    }

    // ---------------------------------------------------------------- helpers

    private static Image image(String altText, boolean decorative) {
        return new Image(altText, "bild.png", decorative, POSITION);
    }

    private static Link link(String text, String href) {
        return new Link(text, href, POSITION);
    }

    private static Diagram diagram(String source) {
        return new Diagram(null, source, POSITION);
    }
}
