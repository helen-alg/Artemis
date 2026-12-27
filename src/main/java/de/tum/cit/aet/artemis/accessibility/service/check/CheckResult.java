package de.tum.cit.aet.artemis.accessibility.service.check;

import java.util.List;

/**
 * Result of a check: whether the constraint holds, and machine-readable details (codes, not sentences).
 */
public record CheckResult(boolean satisfied, List<String> details) {

    public static CheckResult pass() {
        return new CheckResult(true, List.of());
    }

    public static CheckResult fail(String... details) {
        return new CheckResult(false, List.of(details));
    }
}
