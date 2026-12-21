package de.tum.cit.aet.artemis.accessibility.domain;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Platform-independent rule catalog (PIM, level M1). Mirrors {@code accessibility/rule-catalog.json}.
 * Contains no Artemis or Markdown terms; the mapping to Artemis lives in {@link PlatformBinding}.
 */
public record RuleCatalog(String catalog, String version, String standard, Map<String, String> definitions, List<Rule> rules) {

    /** How far a violation can be detected without a human judgement (TF2). */
    public enum Detection {
        AUTOMATIC, SEMI_AUTOMATIC, MANUAL
    }

    /** How a violation is remediated (TF4). */
    public enum RemediationType {
        AUTOMATIC, SUGGESTION, GUIDANCE
    }

    /** Conformance level of a WCAG success criterion. */
    public enum ConformanceLevel {
        A, AA, AAA
    }

    /** Text shown to authors, in both languages Artemis supports. */
    public record LocalizedText(String de, String en) {
    }

    /** A WCAG success criterion, e.g. 1.1.1 on level A. */
    public record SuccessCriterion(String number, ConformanceLevel level) {
    }

    /** Remediation of one expectation. {@code fallback} is used when an automatic remediation is not possible. */
    public record Remediation(RemediationType type, LocalizedText description, @Nullable RemediationType fallback) {
    }

    /** One partial check of a rule (ACT: expectation) with its own detection and remediation. */
    public record Expectation(String id, LocalizedText description, Detection detection, @Nullable String constraint, @Nullable LocalizedText prompt, Remediation remediation) {
    }

    /** A rule: applies to one content type ({@code target}) and consists of one or more expectations. */
    public record Rule(String id, LocalizedText title, List<SuccessCriterion> successCriteria, String target, List<String> assumptions, List<Expectation> expectations) {

        /**
         * Detection of the rule as a whole: automatic if every expectation is automatic, manual if every expectation is manual,
         * semi-automatic otherwise.
         *
         * @return the derived detection of this rule
         */
        public Detection detection() {
            if (expectations.stream().allMatch(expectation -> expectation.detection() == Detection.AUTOMATIC)) {
                return Detection.AUTOMATIC;
            }
            if (expectations.stream().allMatch(expectation -> expectation.detection() == Detection.MANUAL)) {
                return Detection.MANUAL;
            }
            return Detection.SEMI_AUTOMATIC;
        }
    }
}
