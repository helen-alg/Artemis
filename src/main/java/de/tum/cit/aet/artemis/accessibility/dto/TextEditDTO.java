package de.tum.cit.aet.artemis.accessibility.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Replaces the characters from {@code start} (inclusive) to {@code end} (exclusive) of the source by {@code text}.
 * {@code start == end} inserts. Offsets refer to the source as it was checked.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public record TextEditDTO(int start, int end, String text) {

    /** Placeholder for the author's input; the client replaces every occurrence before applying the edits. */
    public static final String INPUT = "${input}";
}
