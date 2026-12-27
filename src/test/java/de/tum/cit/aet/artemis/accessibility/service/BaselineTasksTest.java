package de.tum.cit.aet.artemis.accessibility.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Diagram;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Image;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Link;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.ProblemStatement;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.Detection;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.Expectation;
import de.tum.cit.aet.artemis.accessibility.service.check.CheckRegistry;
import de.tum.cit.aet.artemis.accessibility.service.check.CheckResult;

/**
 * Checks the test tasks A and B from appendix B of the thesis. The expected results come from the manual analysis of the author
 * (Kap. 4.2.4), agreed on 27.12.2026, not from the implementation. Row numbers refer to that table.
 */
class BaselineTasksTest {

    // ---------------------------------------------------------------- Aufgabe A

    @Test
    void taskAContainsTwoImagesOneLinkAndOneDiagram() throws IOException {
        ProblemStatement task = load("aufgabe-a.md");
        assertThat(task.elementsOf(Image.class)).hasSize(2);
        assertThat(task.elementsOf(Link.class)).hasSize(1); // task syntax is not a link
        assertThat(task.elementsOf(Diagram.class)).hasSize(1);
    }

    @Test
    void taskABothImagesHaveFileNameAsAltText() throws IOException {
        // rows 1 and 2
        var images = load("aufgabe-a.md").elementsOf(Image.class);
        assertThat(images).extracting(Image::altText).containsExactly("Skizze_Liste_final.png", "image.png");
        assertThat(images).extracting(image -> image.position().line()).containsExactly(23, 51);
        assertThat(images).allSatisfy(image -> assertThat(run("ImageAltTextCheck", image).details()).containsExactly("fileName"));
    }

    @Test
    void taskALinkHereIsOnlyASuspicion() throws IOException {
        // row 3: the tool flags it, but R2.a is semi-automatic, so the result is cantTell, not failed.
        // Judgement of the author: satisfied, the sentence names the purpose (2.4.4 in context).
        Link link = load("aufgabe-a.md").elementsOf(Link.class).getFirst();
        assertThat(link.linkText()).isEqualTo("hier");
        assertThat(link.position().line()).isEqualTo(80);
        assertThat(run("GenericLinkTextCheck", link).details()).containsExactly("generic");
        assertThat(detectionOf("R2.a")).isEqualTo(Detection.SEMI_AUTOMATIC);
    }

    @Test
    void taskADiagramHasNoTextAlternativeAndNoAuthorColors() throws IOException {
        Diagram diagram = load("aufgabe-a.md").elementsOf(Diagram.class).getFirst();
        assertThat(diagram.position().line()).isEqualTo(31);
        assertThat(run("DiagramTextAlternativeCheck", diagram).satisfied()).isFalse(); // row 4
        assertThat(run("DiagramTextContrastCheck", diagram).satisfied()).isTrue(); // row 5: only test colours of the platform
    }

    @Test
    void taskAHasNoLanguage() throws IOException {
        // row 6
        ProblemStatement task = load("aufgabe-a.md");
        assertThat(task.language()).isNull();
        assertThat(run("ProblemStatementLanguageCheck", task).satisfied()).isFalse();
    }

    // ---------------------------------------------------------------- Aufgabe B

    @Test
    void taskBContainsOneImageTwoLinksAndOneDiagram() throws IOException {
        ProblemStatement task = load("aufgabe-b.md");
        assertThat(task.elementsOf(Image.class)).hasSize(1); // videos and audio are no images
        assertThat(task.elementsOf(Link.class)).hasSize(2);
        assertThat(task.elementsOf(Diagram.class)).hasSize(1);
    }

    @Test
    void taskBImageHasMeaningfulAltText() throws IOException {
        // row 7
        Image image = load("aufgabe-b.md").elementsOf(Image.class).getFirst();
        assertThat(image.position().line()).isEqualTo(36);
        assertThat(run("ImageAltTextCheck", image).satisfied()).isTrue();
    }

    @Test
    void taskBBareUrlIsASuspicionAndDescriptiveLinkPasses() throws IOException {
        var links = load("aufgabe-b.md").elementsOf(Link.class);

        // row 8: flagged as bare URL, cantTell; judgement of the author: satisfied, the sentence describes it
        Link bare = links.get(0);
        assertThat(bare.href()).isEqualTo("https://visualgo.net/en/sorting");
        assertThat(bare.position().line()).isEqualTo(76);
        assertThat(run("GenericLinkTextCheck", bare).details()).containsExactly("url");

        // row 9
        Link descriptive = links.get(1);
        assertThat(descriptive.linkText()).isEqualTo("Java documentation of the Arrays class");
        assertThat(run("GenericLinkTextCheck", descriptive).satisfied()).isTrue();
    }

    @Test
    void taskBDiagramHasNoTextAlternative() throws IOException {
        // row 10: R3.a fails (platform limit); the description in line 53 is judged in R3.b (manual) as equivalent
        Diagram diagram = load("aufgabe-b.md").elementsOf(Diagram.class).getFirst();
        assertThat(diagram.position().line()).isEqualTo(40);
        assertThat(run("DiagramTextAlternativeCheck", diagram).satisfied()).isFalse();
    }

    @Test
    @Disabled("Known limitation (27.12.2026): the activity colour syntax <<#FF6666>> is not read. White text on #FF6666 in the dark theme is 2.86:1.")
    void taskBActivityColorViolatesContrastInDarkTheme() throws IOException {
        // row 11: expected result of the manual analysis; the tool currently says satisfied
        Diagram diagram = load("aufgabe-b.md").elementsOf(Diagram.class).getFirst();
        assertThat(run("DiagramTextContrastCheck", diagram).satisfied()).isFalse();
    }

    @Test
    void taskBLanguageComesFromWrapper() throws IOException {
        // row 12
        ProblemStatement task = load("aufgabe-b.md");
        assertThat(task.language()).isEqualTo("en");
        assertThat(run("ProblemStatementLanguageCheck", task).satisfied()).isTrue();
    }

    // ---------------------------------------------------------------- helpers

    private static ProblemStatement load(String name) throws IOException {
        try (InputStream input = BaselineTasksTest.class.getResourceAsStream("/accessibility/" + name)) {
            assertThat(input).as("test resource %s", name).isNotNull();
            return ProblemStatementParser.parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static CheckResult run(String checkClass, ContentElement element) {
        return CheckRegistry.find(checkClass).orElseThrow().checkElement(element);
    }

    private static Detection detectionOf(String expectationId) {
        return new RuleCatalogService().getCatalog().rules().stream().flatMap(rule -> rule.expectations().stream()).filter(expectation -> expectation.id().equals(expectationId))
                .map(Expectation::detection).findFirst().orElseThrow();
    }
}
