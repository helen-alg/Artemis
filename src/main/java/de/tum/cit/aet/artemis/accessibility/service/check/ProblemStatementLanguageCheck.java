package de.tum.cit.aet.artemis.accessibility.service.check;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.ProblemStatement;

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
}
