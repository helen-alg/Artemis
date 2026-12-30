package de.tum.cit.aet.artemis.accessibility.service.check;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Diagram;
import de.tum.cit.aet.artemis.accessibility.dto.TextEditDTO;

/**
 * R3.a: {@code self.textAlternative <> null and self.textAlternative.trim() <> ''}
 * <p>
 * In Artemis this always fails, because PlantUML blocks have no text alternative (platform limitation, see binding).
 */
public class DiagramTextAlternativeCheck implements Check<Diagram> {

    @Override
    public Class<Diagram> target() {
        return Diagram.class;
    }

    @Override
    public CheckResult check(Diagram diagram) {
        String textAlternative = diagram.textAlternative();
        return textAlternative != null && !textAlternative.isBlank() ? CheckResult.pass() : CheckResult.fail("missing");
    }

    /**
     * Substitute action of the Artemis binding: a description as a new paragraph right after the diagram. The blank line after it keeps
     * the following text out of the new paragraph.
     */
    @Override
    public Repair repair(Diagram diagram, CheckResult result, String source) {
        int end = diagram.position().end();
        return Repair.withInput(new TextEditDTO(end, end, "\n\n" + TextEditDTO.INPUT + "\n"));
    }
}
