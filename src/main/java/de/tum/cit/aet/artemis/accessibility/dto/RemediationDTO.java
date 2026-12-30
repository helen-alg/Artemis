package de.tum.cit.aet.artemis.accessibility.dto;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.LocalizedText;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.RemediationType;

/**
 * How a finding can be remediated. {@code substitute} is true if this is the substitute action of a platform limitation (A2).
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record RemediationDTO(RemediationType type, LocalizedText description, @Nullable RemediationType fallback, boolean substitute, List<TextEditDTO> edits, boolean needsInput) {
}
