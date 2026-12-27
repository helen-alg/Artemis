package de.tum.cit.aet.artemis.accessibility.dto;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Accessibility report for one problem statement. There is deliberately no overall verdict, only the status per criterion (A9).
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record AccessibilityReportDTO(String catalogVersion, String platform, @Nullable String language, List<FindingDTO> findings, List<CriterionSummaryDTO> criteria) {
}
