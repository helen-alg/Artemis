ReadMe als Kommentarersatz in JSON-Dateien!

### rule-catalog.json
Regelkatalog auf PIM-Ebene, dort stehen also keine Artemis-spezifischen Sachen.
Regelkatalog besteht aus:
- Informationen über den Katalog (catalog, version, standard)
- Hilfsfunktionen (definitions) -> nur WAS sie bedeuten, WIE steht in Java
  - isFileName: Alt-Text ist Dateiname (.png, .jpg, …)
  - isGenericLinkText: Linktext ohne Bezug zum Ziel ("hier", "link", …), Wortliste in Java
  - contrastRatio: Kontrastverhältnis nach WCAG-Definition
- Regeln
  - id, title (de und en), successCriteria (Nummer + Stufe), target, assumptions, expectations (ggf. mehrere)
  - expectation: id, description, detection, constraint, prompt, remediation
    - remediation hängt an der Erwartung, nicht an der Regel

Regeln für die Felder:
- detection AUTOMATIC -> constraint ja, prompt null, Ergebnis passed/failed
- detection SEMI_AUTOMATIC -> constraint ja, prompt ja, verletzt = cantTell
- detection MANUAL -> constraint null, prompt ja, immer cantTell
- remediation AUTOMATIC nur bei detection AUTOMATIC
- Einstufung der Regel: alle A -> A, kein A/T -> M, sonst T
- 
5 Regeln bisher, die jede Ebene einmal abdecken:
- R1: Bild: A+Vorschlag (R1.a) und M+Anleitung (R1.b) -> gesamt T
  - target = "Image"
  - assumptions = ""
  - expectations
    - R1.a: alt-text vorhanden, nicht leer,kein dateiname
      - detection = "AUTOMATIC"
      - constraint = dekoratives Bild ODER Alt-Text nicht leer und kein Dateiname
      - prompt = null, weil automatisch
      - remediation = "SUGGESTION"
    - R1.b: Alt-Text erfüllt denselben Zweck wie das Bild
      - detection = "MANUAL"
      - constraint = null, weil manuell
      - prompt = "Würde jemand, der das Bild nicht sieht, mit diesem Text genauso weiterkommen?"
      - remediation = "GUIDANCE" -> beschreiben, was das Bild zeigt, nicht wie es aussieht

- R2: Link, 2.4.4: T+Anleitung -> gesamt T
  - target = "Link"
  - assumptions = Wortliste ist Heuristik -> steht im PIM, weil jedes Format eine braucht
  - expectations
    - R2.a: Linktext nicht generisch und nicht die nackte URL
      - detection = "SEMI_AUTOMATIC" -> Verdacht, "hier" kann im Satzkontext ok sein
      - constraint = nicht isGenericLinkText und linkText ≠ href
      - prompt = "Wird aus dem Linktext oder dem Satz drumherum klar, wohin der Link führt?"
      - remediation = "GUIDANCE" -> Linktext nennt das Ziel, z. B. "Java-Doku zu ArrayList" statt "hier"

- R3: Diagramm, 1.1.1: A+Vorschlag (R3.a) und M+Anleitung (R3.b) -> gesamt T
  - im PIM normale Regel, Plattformgrenze steht erst im Binding
  - target = "Diagram" -> eigener Typ, nicht Unterfall von Image
  - assumptions = []
  - expectations
    - R3.a: Diagramm hat Textalternative
      - detection = "AUTOMATIC"
      - constraint = textAlternative nicht leer
      - prompt = null, weil automatisch
      - remediation = "SUGGESTION" -> Eingabefeld für Textalternative (in Artemis nicht möglich -> Binding)
    - R3.b: Beschreibung gibt Inhalte und Beziehungen gleichwertig wieder
      - detection = "MANUAL"
      - constraint = null, weil manuell
      - prompt = "Steht im Text alles, was man aus dem Diagramm ablesen soll?"
      - remediation = "GUIDANCE" -> Elemente und Beziehungen als Liste oder Absatz beschreiben

- R4: Sprache, 3.1.2: A+Vorschlag -> gesamt A
  - 3.1.2 statt 3.1.1: Seitensprache = UI-Sprache (je Studi de/en), Aufgabentext immer englisch
    -> Aufgabenstellung ist ein Teil in anderer Sprache
  - target = "ProblemStatement" -> ganze Aufgabenstellung
  - assumptions = []
  - expectations
    - R4.a: Sprache der Aufgabenstellung ist angegeben
      - detection = "AUTOMATIC" -> keine Spracherkennung nötig, weicht für irgendwen immer ab
      - constraint = language nicht null
      - prompt = null, weil automatisch
      - remediation = "SUGGESTION" -> Sprache auswählen lassen (in Artemis nicht möglich -> Binding)

- R5: Diagramm, 1.4.3: A+automatisch -> gesamt A
  - einzige Regel mit Autofix, Fälle nur im Beispielkurs (echte Kurse haben keine eigenen Farben)
  - target = "Diagram"
  - assumptions
    - Ausnahmen von 1.4.3 (Logo, Dekoration) gelten nicht
    - großer Text wie normaler Text -> immer 4.5:1 (Schriftgröße nicht sicher ableitbar)
  - expectations
    - R5.a: jeder Text im Diagramm hat mind. 4.5:1 Kontrast
      - detection = "AUTOMATIC"
      - constraint = für alle Texte contrastRatio(Farbe, Hintergrund) ≥ 4.5
      - prompt = null, weil automatisch
      - remediation = "AUTOMATIC" -> Helligkeit anpassen, Farbton bleibt
        - fallback = "SUGGESTION" -> wenn keine Farbe in beiden Themes 4.5:1 schafft

### binding-artemis.json
Abbildung auf Artemis (PSM). Hier steht alles, was nur für Artemis gilt.
Binding besteht aus:
- platform (Artemis 10.9) und format (CommonMark + PlantUML + Task-Syntax)
- contentTypes: woraus jeder PIM-Typ in Artemis entsteht
  - "nicht verfügbar" -> Format liefert das Attribut nicht -> Annahme oder Plattformgrenze
- expectations: je Erwartung aus dem Katalog
  - checkClass -> Java-Klasse, die prüft (null bei MANUAL)
  - authorCanFix -> true = E, false = G
  - bei G: reason (wird angezeigt) und substitute (Ersatzhandlung oder null)

contentTypes:
- Image: CommonMark-Knoten Image
  - altText = Text in den eckigen Klammern
  - fileName = letztes Pfadsegment
  - decorative = nicht verfügbar
- Link: CommonMark-Knoten Link, nach Ausblenden der Task-Syntax (sonst [task][…](…) = Link)
  - linkText, href
- Diagram: @startuml … @enduml per Regex, außerhalb von Codeblöcken
  - textAlternative = nicht verfügbar
  - texts = Farbangaben im PlantUML-Quelltext
- ProblemStatement: ganzer Markdown-Text
  - language = nicht verfügbar

expectations:
- R1.a: ImageAltTextCheck, E
  - Annahme: jedes Bild ist informativ (Markdown kennt kein "dekorativ") -> bekannter Fehlalarm bei dekorativen Bildern
- R1.b: keine Klasse (manuell), E
- R2.a: GenericLinkTextCheck, E
- R3.a: DiagramTextAlternativeCheck, G
  - liefert in Artemis immer failed
  - reason: PlantUML hat kein Feld für eine Textalternative
  - substitute: Beschreibung direkt unter dem Diagramm einfügen -> wird dann über R3.b geprüft
- R3.b: keine Klasse (manuell), E
- R4.a: ProblemStatementLanguageCheck, G
  - liefert in Artemis immer failed
  - reason: kein Sprachfeld, Renderer entfernt lang (Safelist.relaxed)
  - substitute: null -> reine Plattformgrenze, hie kann mans aber in html packen also substitute: SUGGESTION
- R5.a: DiagramTextContrastCheck, E
  - scope: nur selbst gesetzte Farben, Testfarben der Plattform (PlantUmlTaskColorResolver) ausgenommen
  - backgrounds: helles und dunkles Theme

## Binding ergänzen!!

### Behebungen: wer liest was?
- remediation.description (Katalog) und substitute.description (Binding) richten sich an die Lehrenden
  -> Du-Form, so wie Artemis auf Deutsch duzt
  -> werden im Prüf-Panel angezeigt
- WIE das Werkzeug die Behebung umsetzt, steht NICHT im Katalog (ist Spezifikation, nicht Anleitung), sondern hier:
  - R1.a: Eingabefeld für den Alt-Text, leer, nicht mit dem Dateinamen vorbelegt (Mack et al. 2021: vorbelegte Felder werden oft übernommen)
  - R2.a: keine Textänderung, nur Sprung zur Stelle (Verdacht, Kontext kann reichen, WCAG 2.4.4 "in context")
  - R3.a (Ersatz): Absatz direkt nach @enduml, mit Leerzeile davor und danach
  - R4.a (Ersatz): <div lang="…"> mit Leerzeile nach dem öffnenden und vor dem schließenden Tag (sonst liest CommonMark den Inhalt nicht als Markdown), Sprache wählt die Lehrperson, nichts vorbelegt
  - R5.a: automatisch nur, wenn Text- UND Hintergrundfarbe selbst gesetzt sind, sonst fallback SUGGESTION (Rechnung: gegen beide Theme-Hintergründe max. 4.2:1)
- Textänderungen kommen vom Server (TextEditDTO, Platzhalter ${input}), der Client setzt nur die Eingabe ein, escaped sie und zeigt den Diff
- reason (Binding) gibt es nur auf Deutsch, weil String statt LocalizedText -> bekannte Einschränkung
