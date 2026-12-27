package de.tum.cit.aet.artemis.accessibility.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.ConformanceLevel;

/**
 * Status of one success criterion (A9, ATAG B.3.1.4): what was checked and what still needs a human judgement.
 * {@code status} is the worst outcome: failed before cantTell before passed; inapplicable if no element was checked.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record CriterionSummaryDTO(String criterion, ConformanceLevel level, Outcome status, int passed, int failed, int cantTell, int platformLimits) {
}
