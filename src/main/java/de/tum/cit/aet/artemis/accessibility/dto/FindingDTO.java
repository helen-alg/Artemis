package de.tum.cit.aet.artemis.accessibility.dto;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.SourcePosition;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.LocalizedText;

/**
 * Result of one expectation for one element.
 * {@code title} (of the rule) and {@code description} (of the expectation) come from the catalog, so that the client shows them without
 * keeping its own copy.
 * {@code position} is the trace link into the source (A3), absent if the rule is inapplicable.
 * {@code platformLimit} marks a violation the author cannot fix on this platform (A2); {@code reason} explains why.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record FindingDTO(String ruleId, String expectationId, LocalizedText title, LocalizedText description, List<String> successCriteria, Outcome outcome,
        @Nullable SourcePosition position, List<String> details, @Nullable LocalizedText prompt, @Nullable RemediationDTO remediation, boolean platformLimit,
        @Nullable String reason) {
}
