package de.tum.cit.aet.artemis.accessibility.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Problem statement to check, sent as text so that unsaved changes and exercises that do not exist yet can be checked.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record AccessibilityCheckRequestDTO(@NotNull @Size(max = 100_000) String markdown) {
}
