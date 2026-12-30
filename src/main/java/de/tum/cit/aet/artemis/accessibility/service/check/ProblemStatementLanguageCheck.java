package de.tum.cit.aet.artemis.accessibility.service.check;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.ProblemStatement;
import de.tum.cit.aet.artemis.accessibility.dto.TextEditDTO;

/**
 * R4.a: {@code self.language <> null}
 */
public class ProblemStatementLanguageCheck implements Check<ProblemStatement> {

    @Override
    public Class<ProblemStatement> target() {
        return ProblemStatement.class;
    }

    @Override
    public CheckResult check(ProblemStatement statement) {
        return statement.language() != null ? CheckResult.pass() : CheckResult.fail("missing");
    }

    /** Substitute action of the Artemis binding: wrap the whole statement in a div with the language chosen by the author. */
    @Override
    public Repair repair(ProblemStatement statement, CheckResult result, String source) {
        return Repair.withInput(new TextEditDTO(0, 0, "<div lang=\"" + TextEditDTO.INPUT + "\">\n\n"), new TextEditDTO(source.length(), source.length(), "\n\n</div>\n"));
    }
}
