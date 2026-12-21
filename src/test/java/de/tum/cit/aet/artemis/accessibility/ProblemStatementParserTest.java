package de.tum.cit.aet.artemis.accessibility.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.ProblemStatement;

class ProblemStatementParserTest {

    private static final String TASK = """
            # Task 1

            Read the [docs](https://example.org) first.

            ![bild.png](/api/core/files/markdown/bild.png)

            @startuml
            class A

            class B
            A --> B
            @enduml

            ```java
            // @startuml
            // @enduml
            ```

            [task][Create class A](testA)
            """;

    @Test
    void findsImagesLinksAndDiagramsInSourceOrder() {
        ProblemStatement statement = ProblemStatementParser.parse(TASK);
        assertThat(statement.elements()).extracting(ContentElement::type).containsExactly("Link", "Image", "Diagram");
    }

    @Test
    void linkHasTextTargetAndPosition() {
        ProblemStatement statement = ProblemStatementParser.parse(TASK);
        ContentElement.Link link = statement.elementsOf(ContentElement.Link.class).getFirst();
        assertThat(link.linkText()).isEqualTo("docs");
        assertThat(link.href()).isEqualTo("https://example.org");
        assertThat(link.position().line()).isEqualTo(3);
        assertThat(link.position().column()).isEqualTo(10);
        assertThat(TASK.substring(link.position().start(), link.position().end())).isEqualTo("[docs](https://example.org)");
    }

    @Test
    void imageHasAltTextAndFileName() {
        ContentElement.Image image = ProblemStatementParser.parse(TASK).elementsOf(ContentElement.Image.class).getFirst();
        assertThat(image.altText()).isEqualTo("bild.png");
        assertThat(image.fileName()).isEqualTo("bild.png");
        assertThat(image.decorative()).isFalse();
        assertThat(image.position().line()).isEqualTo(5);
    }

    @Test
    void diagramSpansAllLinesAndIgnoresCodeBlocks() {
        ProblemStatement statement = ProblemStatementParser.parse(TASK);
        assertThat(statement.elementsOf(ContentElement.Diagram.class)).singleElement().satisfies(diagram -> {
            assertThat(diagram.source()).startsWith("@startuml").endsWith("@enduml").contains("class B");
            assertThat(diagram.textAlternative()).isNull();
            assertThat(diagram.position().line()).isEqualTo(7);
        });
    }

    @Test
    void taskSyntaxIsNotALink() {
        assertThat(ProblemStatementParser.parse(TASK).elementsOf(ContentElement.Link.class)).extracting(ContentElement.Link::href).doesNotContain("testA");
    }

    @Test
    void formulasAreNotLinks() {
        ProblemStatement statement = ProblemStatementParser.parse("Compute $[x](y)$ inline and $$[a](b)$$ as display.");
        assertThat(statement.elementsOf(ContentElement.Link.class)).isEmpty();
    }

    @Test
    void bareUrlsAreLinksLikeInTheWebClient() {
        String markdown = "See https://example.org/doc. Or <https://example.org>.";
        ProblemStatement statement = ProblemStatementParser.parse(markdown);
        assertThat(statement.elementsOf(ContentElement.Link.class)).hasSize(2).allSatisfy(link -> assertThat(link.linkText()).isEqualTo(link.href()));

        ContentElement.Link bare = statement.elementsOf(ContentElement.Link.class).getFirst();
        assertThat(bare.href()).isEqualTo("https://example.org/doc");
        assertThat(markdown.substring(bare.position().start(), bare.position().end())).isEqualTo("https://example.org/doc");
    }

    @Test
    void htmlImagesCanBeDecorative() {
        String markdown = """
                <img src="/files/deko.png" alt="">

                Text with <img src="/files/chart.png"> inline.
                """;
        var images = ProblemStatementParser.parse(markdown).elementsOf(ContentElement.Image.class);
        assertThat(images).hasSize(2);

        assertThat(images.get(0).decorative()).isTrue();
        assertThat(images.get(0).altText()).isEmpty();
        assertThat(images.get(0).fileName()).isEqualTo("deko.png");

        assertThat(images.get(1).decorative()).isFalse();
        assertThat(images.get(1).altText()).isNull();
        assertThat(markdown.substring(images.get(1).position().start(), images.get(1).position().end())).isEqualTo("<img src=\"/files/chart.png\">");
    }

    @Test
    void languageComesFromWrapper() {
        assertThat(ProblemStatementParser.parse("<div lang=\"en\">\n\n# Task\n\n</div>\n").language()).isEqualTo("en");
        assertThat(ProblemStatementParser.parse("# Task\n").language()).isNull();
    }
}
