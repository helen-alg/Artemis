package de.tum.cit.aet.artemis.accessibility.service.check;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Comparator;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Diagram;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Image;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Link;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.ProblemStatement;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.RemediationType;
import de.tum.cit.aet.artemis.accessibility.dto.FindingDTO;
import de.tum.cit.aet.artemis.accessibility.dto.TextEditDTO;
import de.tum.cit.aet.artemis.accessibility.service.AccessibilityCheckService;
import de.tum.cit.aet.artemis.accessibility.service.ProblemStatementParser;
import de.tum.cit.aet.artemis.accessibility.service.RuleCatalogService;

/**
 * Every repair is applied, the result parsed and checked again: after the repair the rule has to be satisfied.
 */
class RepairTest {

    @Test
    void imageAltTextIsReplacedByInput() {
        String source = "Text ![bild.png](x.png)\n";
        Image image = ProblemStatementParser.parse(source).elementsOf(Image.class).getFirst();
        ImageAltTextCheck check = new ImageAltTextCheck();
        Repair repair = check.repair(image, check.check(image), source);

        assertThat(repair.needsInput()).isTrue();
        String fixed = apply(source, repair, "Klassendiagramm mit A und B");
        assertThat(fixed).isEqualTo("Text ![Klassendiagramm mit A und B](x.png)\n");
        assertThat(check.check(ProblemStatementParser.parse(fixed).elementsOf(Image.class).getFirst()).satisfied()).isTrue();
    }

    @Test
    void htmlImageGetsNoEdit() {
        String source = "<img src=\"/x/chart.png\">\n";
        Image image = ProblemStatementParser.parse(source).elementsOf(Image.class).getFirst();
        assertThat(new ImageAltTextCheck().repair(image, CheckResult.fail("missing"), source)).isEqualTo(Repair.NONE);
    }

    @Test
    void linkTextIsReplacedAndBareUrlBecomesLink() {
        GenericLinkTextCheck check = new GenericLinkTextCheck();

        String markdown = "Die Javadoc findet ihr [hier](https://a.org/doc).\n";
        Link link = ProblemStatementParser.parse(markdown).elementsOf(Link.class).getFirst();
        assertThat(apply(markdown, check.repair(link, check.check(link), markdown), "Javadoc zu LinkedList"))
                .isEqualTo("Die Javadoc findet ihr [Javadoc zu LinkedList](https://a.org/doc).\n");

        String bare = "See https://visualgo.net/en/sorting for more.\n";
        Link bareLink = ProblemStatementParser.parse(bare).elementsOf(Link.class).getFirst();
        String fixed = apply(bare, check.repair(bareLink, check.check(bareLink), bare), "VisuAlgo sorting visualization");
        assertThat(fixed).isEqualTo("See [VisuAlgo sorting visualization](https://visualgo.net/en/sorting) for more.\n");
        assertThat(check.check(ProblemStatementParser.parse(fixed).elementsOf(Link.class).getFirst()).satisfied()).isTrue();
    }

    @Test
    void diagramDescriptionIsInsertedAsParagraphAfterTheDiagram() {
        String source = "@startuml\nclass A\n@enduml\nNext.\n";
        Diagram diagram = ProblemStatementParser.parse(source).elementsOf(Diagram.class).getFirst();
        DiagramTextAlternativeCheck check = new DiagramTextAlternativeCheck();
        String fixed = apply(source, check.repair(diagram, check.check(diagram), source), "There is one class A.");
        assertThat(fixed).isEqualTo("@startuml\nclass A\n@enduml\n\nThere is one class A.\n\nNext.\n");
    }

    @Test
    void languageWrapperIsRecognizedAfterwards() {
        String source = "# Task\n\nSome text.\n";
        ProblemStatement statement = ProblemStatementParser.parse(source);
        ProblemStatementLanguageCheck check = new ProblemStatementLanguageCheck();
        String fixed = apply(source, check.repair(statement, check.check(statement), source), "en");

        ProblemStatement after = ProblemStatementParser.parse(fixed);
        assertThat(after.language()).isEqualTo("en");
        assertThat(check.check(after).satisfied()).isTrue();
    }

    @Test
    void contrastIsFixedAutomaticallyWhereTextAndBackgroundAreSet() {
        String source = "Intro\n\n@startuml\nclass A #back:white;text:lightgray\n@enduml\n";
        Diagram diagram = ProblemStatementParser.parse(source).elementsOf(Diagram.class).getFirst();
        DiagramTextContrastCheck check = new DiagramTextContrastCheck();
        assertThat(check.check(diagram).satisfied()).isFalse();

        Repair repair = check.repair(diagram, check.check(diagram), source);
        assertThat(repair.needsInput()).isFalse();
        assertThat(repair.edits()).singleElement().satisfies(edit -> assertThat(source.substring(edit.start(), edit.end())).isEqualTo("lightgray"));

        String fixed = apply(source, repair, null);
        assertThat(check.check(ProblemStatementParser.parse(fixed).elementsOf(Diagram.class).getFirst()).satisfied()).isTrue();
    }

    @Test
    void textColorWithoutBackgroundGetsNoAutomaticFix() {
        String source = "@startuml\nskinparam classFontColor gray\nclass A\n@enduml\n";
        Diagram diagram = ProblemStatementParser.parse(source).elementsOf(Diagram.class).getFirst();
        DiagramTextContrastCheck check = new DiagramTextContrastCheck();
        assertThat(check.repair(diagram, check.check(diagram), source)).isEqualTo(Repair.NONE);
    }

    @Test
    void validatorFallsBackToSuggestionWhenNoAutomaticFixIsPossible() {
        var report = new AccessibilityCheckService(new RuleCatalogService()).check("@startuml\nskinparam classFontColor gray\nclass A\n@enduml\n");
        FindingDTO finding = report.findings().stream().filter(f -> f.expectationId().equals("R5.a")).findFirst().orElseThrow();
        assertThat(finding.remediation().type()).isEqualTo(RemediationType.SUGGESTION);
        assertThat(finding.remediation().edits()).isEmpty();
    }

    @Test
    void adjustedColorKeepsDirectionAndReachesMinimum() {
        Contrast.Color background = Contrast.Color.of(0xFFFFFF);
        Contrast.Color fixed = Contrast.adjustForContrast(Contrast.Color.of(0xD3D3D3), background, 4.5);
        assertThat(Contrast.ratio(fixed, background)).isGreaterThanOrEqualTo(4.5);
        assertThat(Contrast.relativeLuminance(fixed)).isLessThan(Contrast.relativeLuminance(Contrast.Color.of(0xD3D3D3))); // darker on white
    }

    // ---------------------------------------------------------------- helper: what the client will do

    private static String apply(String source, Repair repair, String input) {
        StringBuilder result = new StringBuilder(source);
        List<TextEditDTO> edits = repair.edits().stream().sorted(Comparator.comparingInt(TextEditDTO::start).reversed()).toList();
        for (TextEditDTO edit : edits) {
            String text = input == null ? edit.text() : edit.text().replace(TextEditDTO.INPUT, input);
            result.replace(edit.start(), edit.end(), text);
        }
        return result.toString();
    }
}
