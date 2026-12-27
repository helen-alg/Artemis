package de.tum.cit.aet.artemis.accessibility.service.check;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.Diagram;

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
}
