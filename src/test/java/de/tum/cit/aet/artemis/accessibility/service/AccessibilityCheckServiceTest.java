package de.tum.cit.aet.artemis.accessibility.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import de.tum.cit.aet.artemis.accessibility.dto.AccessibilityReportDTO;
import de.tum.cit.aet.artemis.accessibility.dto.CriterionSummaryDTO;
import de.tum.cit.aet.artemis.accessibility.dto.FindingDTO;
import de.tum.cit.aet.artemis.accessibility.dto.Outcome;
import de.tum.cit.aet.artemis.core.util.JsonObjectMapper;

/**
 * Reports for the test tasks A and B. Expected outcomes as agreed on 27.12.2026 (see BaselineTasksTest).
 */
class AccessibilityCheckServiceTest {

    private final AccessibilityCheckService service = new AccessibilityCheckService(new RuleCatalogService());

    @Test
    void reportForTaskA() throws IOException {
        AccessibilityReportDTO report = service.check(read("aufgabe-a.md"));

        assertThat(outcomes(report, "R1.a")).containsExactly(Outcome.FAILED, Outcome.FAILED); // file names as alt text
        assertThat(outcomes(report, "R1.b")).containsExactly(Outcome.CANT_TELL, Outcome.CANT_TELL); // manual
        assertThat(outcomes(report, "R2.a")).containsExactly(Outcome.CANT_TELL); // "hier": suspicion, not failed
        assertThat(outcomes(report, "R3.a")).containsExactly(Outcome.FAILED);
        assertThat(outcomes(report, "R3.b")).containsExactly(Outcome.CANT_TELL);
        assertThat(outcomes(report, "R4.a")).containsExactly(Outcome.FAILED);
        assertThat(outcomes(report, "R5.a")).containsExactly(Outcome.PASSED);

        // platform limits carry a reason and the substitute action instead of the catalog remediation (A2)
        assertThat(findings(report, "R3.a")).singleElement().satisfies(finding -> {
            assertThat(finding.platformLimit()).isTrue();
            assertThat(finding.reason()).isNotBlank();
            assertThat(finding.remediation().substitute()).isTrue();
        });
        // findings the author can fix are not platform limits
        assertThat(findings(report, "R1.a")).noneMatch(FindingDTO::platformLimit);

        assertThat(status(report)).containsEntry("1.1.1", Outcome.FAILED).containsEntry("2.4.4", Outcome.CANT_TELL).containsEntry("3.1.2", Outcome.FAILED).containsEntry("1.4.3",
                Outcome.PASSED);
    }

    @Test
    void reportForTaskB() throws IOException {
        AccessibilityReportDTO report = service.check(read("aufgabe-b.md"));

        assertThat(report.language()).isEqualTo("en");
        assertThat(outcomes(report, "R1.a")).containsExactly(Outcome.PASSED);
        assertThat(outcomes(report, "R2.a")).containsExactly(Outcome.CANT_TELL, Outcome.PASSED); // bare URL, descriptive link
        assertThat(outcomes(report, "R3.a")).containsExactly(Outcome.FAILED);
        assertThat(outcomes(report, "R4.a")).containsExactly(Outcome.PASSED); // substitute action applied
        assertThat(outcomes(report, "R5.a")).containsExactly(Outcome.PASSED); // known limitation <<#FF6666>>, see BaselineTasksTest

        assertThat(status(report)).containsEntry("1.1.1", Outcome.FAILED).containsEntry("2.4.4", Outcome.CANT_TELL).containsEntry("3.1.2", Outcome.PASSED);
    }

    @Test
    void rulesWithoutElementsAreInapplicable() {
        AccessibilityReportDTO report = service.check("# Title\n\nJust text.\n");

        assertThat(outcomes(report, "R1.a")).containsExactly(Outcome.INAPPLICABLE);
        assertThat(outcomes(report, "R2.a")).containsExactly(Outcome.INAPPLICABLE);
        assertThat(outcomes(report, "R5.a")).containsExactly(Outcome.INAPPLICABLE);
        assertThat(outcomes(report, "R4.a")).containsExactly(Outcome.FAILED); // a problem statement always exists
        assertThat(status(report)).containsEntry("1.1.1", Outcome.INAPPLICABLE).containsEntry("2.4.4", Outcome.INAPPLICABLE);
    }

    @Test
    void imageCriterionIsNeverPassedWithoutAHumanJudgement() {
        // even a good alt text leaves R1.b open: the report must not claim 1.1.1 is met (A9)
        AccessibilityReportDTO report = service.check("![Class diagram with Node and MyLinkedList](/files/diagram.png)\n\n<div lang=\"en\">\n\n</div>");
        assertThat(outcomes(report, "R1.a")).containsExactly(Outcome.PASSED);
        assertThat(outcomes(report, "R1.b")).containsExactly(Outcome.CANT_TELL);
        assertThat(report.criteria()).filteredOn(c -> c.criterion().equals("1.1.1")).extracting(CriterionSummaryDTO::status).containsExactly(Outcome.CANT_TELL);
    }

    @Test
    void reportUsesActNamesInJson() throws IOException {
        String json = JsonObjectMapper.get().writeValueAsString(service.check(read("aufgabe-a.md")));
        assertThat(json).contains("\"cantTell\"", "\"failed\"", "\"passed\"", "\"platformLimit\":true").doesNotContain("CANT_TELL");
    }

    @Test
    void findingsCarryTitleAndDescriptionFromTheCatalog() {
        FindingDTO finding = service.check("![bild.png](x.png)").findings().stream().filter(f -> f.expectationId().equals("R1.a")).findFirst().orElseThrow();
        assertThat(finding.title().en()).isEqualTo("Images have a text alternative");
        assertThat(finding.description().en()).startsWith("An informative image");
    }

    // ---------------------------------------------------------------- helpers

    private static List<FindingDTO> findings(AccessibilityReportDTO report, String expectationId) {
        return report.findings().stream().filter(finding -> finding.expectationId().equals(expectationId)).toList();
    }

    private static List<Outcome> outcomes(AccessibilityReportDTO report, String expectationId) {
        return findings(report, expectationId).stream().map(FindingDTO::outcome).toList();
    }

    private static Map<String, Outcome> status(AccessibilityReportDTO report) {
        return report.criteria().stream().collect(Collectors.toMap(CriterionSummaryDTO::criterion, CriterionSummaryDTO::status));
    }

    private static String read(String name) throws IOException {
        try (InputStream input = AccessibilityCheckServiceTest.class.getResourceAsStream("/accessibility/" + name)) {
            assertThat(input).as("test resource %s", name).isNotNull();
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
