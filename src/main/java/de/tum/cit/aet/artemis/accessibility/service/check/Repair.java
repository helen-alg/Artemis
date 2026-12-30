package de.tum.cit.aet.artemis.accessibility.service.check;

import java.util.List;

import de.tum.cit.aet.artemis.accessibility.dto.TextEditDTO;

/**
 * Text changes that remediate a violation. If {@code needsInput} is true, the edits contain {@link TextEditDTO#INPUT}.
 */
public record Repair(List<TextEditDTO> edits, boolean needsInput) {

    /** No text change can be proposed; the author follows the guidance. */
    public static final Repair NONE = new Repair(List.of(), false);

    public static Repair withInput(TextEditDTO... edits) {
        return new Repair(List.of(edits), true);
    }

    public static Repair automatic(List<TextEditDTO> edits) {
        return edits.isEmpty() ? NONE : new Repair(List.copyOf(edits), false);
    }
}
