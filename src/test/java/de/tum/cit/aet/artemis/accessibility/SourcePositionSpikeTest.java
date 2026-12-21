package de.tum.cit.aet.artemis.accessibility;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.commonmark.ext.gfm.strikethrough.StrikethroughExtension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.Heading;
import org.commonmark.node.Image;
import org.commonmark.node.Link;
import org.commonmark.node.Node;
import org.commonmark.node.SourceSpan;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;
import org.junit.jupiter.api.Test;

/**
 * Spike, kein Produktivcode. Prüft, ob sich für alle relevanten Elemente einer Aufgabenstellung
 * die Position im Markdown-Quelltext bestimmen lässt (Trace-Links, Anforderung A3) und ob eine
 * Ersetzung an dieser Position wieder gültiges Markdown ergibt.
 *
 * Vorgehen wie im ProblemStatementRenderingService: erst Codeblöcke, dann PlantUML und Tasks per Regex,
 * zuletzt CommonMark. Statt Platzhaltern wird mit Leerzeichen gleicher Länge maskiert,
 * damit alle Offsets im Originaltext gültig bleiben.
 */
class SourcePositionSpikeTest {

    // Gleiche Muster wie im ProblemStatementRenderingService (dort private)
    private static final Pattern CODE_BLOCK_PATTERN = Pattern.compile("```[\\s\\S]*?```|`[^`\n]+`");

    private static final Pattern PLANTUML_PATTERN = Pattern.compile("@startuml([\\s\\S]*?)@enduml");

    private static final Pattern TASK_PATTERN = Pattern.compile("\\[task]\\[(?<name>[^\\[\\]]+)]\\((?<tests>[^()]*(?:\\([^()]*\\)[^()]*){0,100})\\)");

    private static final Parser PARSER = Parser.builder().extensions(List.of(TablesExtension.create(), StrikethroughExtension.create()))
            .includeSourceSpans(IncludeSourceSpans.BLOCKS_AND_INLINES).build();

    private static final String MARKDOWN = """
            # Aufgabe 1

            Lies zuerst die [Doku](https://example.org) und schau dir das Bild an:

            ![bild.png](/api/core/files/markdown/bild.png)

            @startuml
            class A

            class B
            A --> B
            @enduml

            ```java
            // kein Diagramm:
            // @startuml
            // @enduml
            ```

            [task][Klasse A anlegen](testA)
            """;

    record Fundstelle(String typ, int start, int end) {
    }

    // ---------------------------------------------------------------- Tests

    @Test
    void findetElementeMitPositionImQuelltext() {
        List<Fundstelle> funde = analysiere(MARKDOWN);
        funde.forEach(f -> System.out.println(f.typ() + " @ " + position(MARKDOWN, f.start()) + ": " + MARKDOWN.substring(f.start(), f.end()).replace("\n", "⏎")));

        assertThat(funde).filteredOn(f -> f.typ().equals("Ueberschrift")).hasSize(1);
        assertThat(funde).filteredOn(f -> f.typ().equals("Codeblock")).hasSize(1);
        assertThat(funde).filteredOn(f -> f.typ().equals("Task")).hasSize(1);

        // genau ein Diagramm: das @startuml im Codeblock darf nicht zählen
        assertThat(funde).filteredOn(f -> f.typ().equals("Diagramm")).singleElement()
                .satisfies(f -> assertThat(MARKDOWN.substring(f.start(), f.end())).startsWith("@startuml").endsWith("@enduml"));

        assertThat(funde).filteredOn(f -> f.typ().equals("Bild")).singleElement()
                .satisfies(f -> assertThat(MARKDOWN.substring(f.start(), f.end())).isEqualTo("![bild.png](/api/core/files/markdown/bild.png)"));

        // genau ein Link: die Task-Syntax darf nicht als Link zählen
        assertThat(funde).filteredOn(f -> f.typ().equals("Link")).singleElement()
                .satisfies(f -> assertThat(MARKDOWN.substring(f.start(), f.end())).isEqualTo("[Doku](https://example.org)"));
    }

    @Test
    void ersetzungAnDerPositionErgibtGueltigesMarkdown() {
        Fundstelle bild = analysiere(MARKDOWN).stream().filter(f -> f.typ().equals("Bild")).findFirst().orElseThrow();

        // Alt-Text liegt zwischen "![" und "]("
        int altStart = bild.start() + 2;
        int altEnde = bild.start() + MARKDOWN.substring(bild.start(), bild.end()).indexOf("](");
        String alt = "Klassendiagramm: A verweist auf B";
        String neu = MARKDOWN.substring(0, altStart) + alt + MARKDOWN.substring(altEnde);

        List<Fundstelle> vorher = analysiere(MARKDOWN);
        List<Fundstelle> nachher = analysiere(neu);

        // gleiche Struktur wie vorher
        assertThat(nachher).extracting(Fundstelle::typ).containsExactlyInAnyOrderElementsOf(vorher.stream().map(Fundstelle::typ).toList());

        // Bild hat jetzt den neuen Alt-Text, Rest des Textes unverändert
        Fundstelle neuesBild = nachher.stream().filter(f -> f.typ().equals("Bild")).findFirst().orElseThrow();
        assertThat(neu.substring(neuesBild.start(), neuesBild.end())).isEqualTo("![" + alt + "](/api/core/files/markdown/bild.png)");
        assertThat(neu).startsWith(MARKDOWN.substring(0, altStart)).endsWith(MARKDOWN.substring(altEnde));
    }

    @Test
    void ohneVorstufeWirdDieTaskSyntaxAlsLinkGelesen() {
        // Zeigt, warum die Regex-Vorstufe nötig ist: reines CommonMark hält [task][Name](testA) für einen Link
        List<String> ziele = new ArrayList<>();
        PARSER.parse(MARKDOWN).accept(new AbstractVisitor() {

            @Override
            public void visit(Link link) {
                ziele.add(link.getDestination());
                visitChildren(link);
            }
        });
        System.out.println("Link-Ziele ohne Vorstufe: " + ziele);
        assertThat(ziele).contains("testA");
    }

    // ---------------------------------------------------------------- Analyse

    private static List<Fundstelle> analysiere(String md) {
        List<Fundstelle> result = new ArrayList<>();

        // 1. Codeblöcke maskieren (gleiche Länge, Offsets bleiben gültig)
        String ohneCode = ausblenden(md, treffer(CODE_BLOCK_PATTERN, md));

        // 2. Diagramme und Tasks auf dem maskierten Text suchen
        List<int[]> diagramme = treffer(PLANTUML_PATTERN, ohneCode);
        List<int[]> tasks = treffer(TASK_PATTERN, ohneCode);
        diagramme.forEach(r -> result.add(new Fundstelle("Diagramm", r[0], r[1])));
        tasks.forEach(r -> result.add(new Fundstelle("Task", r[0], r[1])));

        // 3. CommonMark auf dem Original, in dem nur Diagramme und Tasks ausgeblendet sind
        List<int[]> nichtCommonMark = new ArrayList<>(diagramme);
        nichtCommonMark.addAll(tasks);
        Node dokument = PARSER.parse(ausblenden(md, nichtCommonMark));
        int[] zeilenAnfaenge = zeilenAnfaenge(md);

        dokument.accept(new AbstractVisitor() {

            @Override
            public void visit(Heading heading) {
                merke("Ueberschrift", heading);
                visitChildren(heading);
            }

            @Override
            public void visit(Image image) {
                merke("Bild", image);
            }

            @Override
            public void visit(Link link) {
                merke("Link", link);
                visitChildren(link);
            }

            @Override
            public void visit(FencedCodeBlock codeBlock) {
                merke("Codeblock", codeBlock);
            }

            private void merke(String typ, Node node) {
                SourceSpan erster = node.getSourceSpans().getFirst();
                SourceSpan letzter = node.getSourceSpans().getLast();
                int start = zeilenAnfaenge[erster.getLineIndex()] + erster.getColumnIndex();
                int ende = zeilenAnfaenge[letzter.getLineIndex()] + letzter.getColumnIndex() + letzter.getLength();
                result.add(new Fundstelle(typ, start, ende));
            }
        });
        return result;
    }

    // ---------------------------------------------------------------- Hilfsmethoden

    private static List<int[]> treffer(Pattern pattern, String text) {
        List<int[]> result = new ArrayList<>();
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            result.add(new int[] { matcher.start(), matcher.end() });
        }
        return result;
    }

    /** Ersetzt alle Zeichen in den Bereichen durch Leerzeichen, Zeilenumbrüche bleiben erhalten. */
    private static String ausblenden(String text, List<int[]> bereiche) {
        char[] zeichen = text.toCharArray();
        for (int[] bereich : bereiche) {
            for (int i = bereich[0]; i < bereich[1]; i++) {
                if (zeichen[i] != '\n') {
                    zeichen[i] = ' ';
                }
            }
        }
        return new String(zeichen);
    }

    private static int[] zeilenAnfaenge(String text) {
        List<Integer> anfaenge = new ArrayList<>();
        anfaenge.add(0);
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                anfaenge.add(i + 1);
            }
        }
        return anfaenge.stream().mapToInt(Integer::intValue).toArray();
    }

    private static String position(String text, int offset) {
        int zeile = 1;
        int letzterUmbruch = -1;
        for (int i = 0; i < offset; i++) {
            if (text.charAt(i) == '\n') {
                zeile++;
                letzterUmbruch = i;
            }
        }
        return "Zeile " + zeile + ", Spalte " + (offset - letzterUmbruch);
    }
}
