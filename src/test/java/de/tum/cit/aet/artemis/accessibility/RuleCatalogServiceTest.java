package de.tum.cit.aet.artemis.accessibility.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import de.tum.cit.aet.artemis.accessibility.domain.PlatformBinding;
import de.tum.cit.aet.artemis.accessibility.domain.PlatformBinding.ContentTypeBinding;
import de.tum.cit.aet.artemis.accessibility.domain.PlatformBinding.ExpectationBinding;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.ConformanceLevel;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.Detection;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.Expectation;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.LocalizedText;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.Remediation;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.RemediationType;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.Rule;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.SuccessCriterion;

class RuleCatalogServiceTest {

    private final RuleCatalogService service = new RuleCatalogService();

    // ---------------------------------------------------------------- shipped catalog

    @Test
    void loadsAllFiveRules() {
        assertThat(service.getCatalog().rules()).extracting(Rule::id).containsExactly("R1", "R2", "R3", "R4", "R5");
    }

    @Test
    void shippedCatalogIsWellFormed() {
        assertThat(CatalogWellFormedness.check(service.getCatalog(), service.getBinding())).isEmpty();
    }

    @Test
    void derivesDetectionOfRuleFromItsExpectations() {
        Map<String, Detection> detectionById = service.getCatalog().rules().stream().collect(java.util.stream.Collectors.toMap(Rule::id, Rule::detection));
        assertThat(detectionById).containsEntry("R1", Detection.SEMI_AUTOMATIC) // A + M -> T
                .containsEntry("R2", Detection.SEMI_AUTOMATIC) // T
                .containsEntry("R3", Detection.SEMI_AUTOMATIC) // A + M -> T
                .containsEntry("R4", Detection.AUTOMATIC) // A
                .containsEntry("R5", Detection.AUTOMATIC); // A
    }

    @Test
    void marksPlatformLimitsInTheBinding() {
        assertThat(service.getExpectationBinding("R3.a")).hasValueSatisfying(b -> {
            assertThat(b.authorCanFix()).isFalse();
            assertThat(b.substitute()).isNotNull();
        });
        assertThat(service.getExpectationBinding("R4.a")).hasValueSatisfying(b -> {
            assertThat(b.authorCanFix()).isFalse();
            assertThat(b.substitute()).isNotNull();
        });
    }

    // ---------------------------------------------------------------- well-formedness rules

    @Test
    void rejectsAutomaticRemediationWithoutAutomaticDetection() {
        var expectation = expectation("X1.a", Detection.SEMI_AUTOMATIC, "true", prompt(), new Remediation(RemediationType.AUTOMATIC, text(), null));
        assertThat(check(expectation, bindingFor("X1.a", "SomeCheck", true, null))).contains("X1.a: automatic remediation requires automatic detection");
    }

    @Test
    void rejectsManualExpectationWithConstraintOrWithoutPrompt() {
        var expectation = expectation("X1.a", Detection.MANUAL, "true", null, new Remediation(RemediationType.GUIDANCE, text(), null));
        assertThat(check(expectation, bindingFor("X1.a", null, true, null))).contains("X1.a: semi-automatic and manual expectations need a prompt",
                "X1.a: manual expectations must not have a constraint");
    }

    @Test
    void rejectsPlatformLimitWithoutReason() {
        var expectation = expectation("X1.a", Detection.AUTOMATIC, "true", null, new Remediation(RemediationType.SUGGESTION, text(), null));
        assertThat(check(expectation, bindingFor("X1.a", "SomeCheck", false, null))).contains("X1.a: a platform limitation needs a reason");
    }

    @Test
    void rejectsExpectationWithoutBindingEntry() {
        var expectation = expectation("X1.a", Detection.AUTOMATIC, "true", null, new Remediation(RemediationType.SUGGESTION, text(), null));
        var emptyBinding = new PlatformBinding("Test", "Test", Map.of("Image", new ContentTypeBinding("test", Map.of())), Map.of());
        assertThat(check(expectation, emptyBinding)).contains("X1.a: no entry in the binding");
    }

    // ---------------------------------------------------------------- helpers

    private static List<String> check(Expectation expectation, PlatformBinding binding) {
        var rule = new Rule("X1", text(), List.of(new SuccessCriterion("1.1.1", ConformanceLevel.A)), "Image", List.of(), List.of(expectation));
        var catalog = new RuleCatalog("Test", "0", "WCAG 2.2", Map.of(), List.of(rule));
        return CatalogWellFormedness.check(catalog, binding);
    }

    private static PlatformBinding bindingFor(String expectationId, String checkClass, boolean authorCanFix, String reason) {
        var expectationBinding = new ExpectationBinding(checkClass, authorCanFix, null, reason, null, null, null);
        return new PlatformBinding("Test", "Test", Map.of("Image", new ContentTypeBinding("test", Map.of())), Map.of(expectationId, expectationBinding));
    }

    private static Expectation expectation(String id, Detection detection, String constraint, LocalizedText prompt, Remediation remediation) {
        return new Expectation(id, text(), detection, constraint, prompt, remediation);
    }

    private static LocalizedText text() {
        return new LocalizedText("de", "en");
    }

    private static LocalizedText prompt() {
        return new LocalizedText("Frage?", "Question?");
    }
}
