package de.tum.cit.aet.artemis.accessibility.dto;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Outcome of an expectation for one element, as defined in the ACT Rules Format 1.1.
 */
public enum Outcome {

    PASSED("passed"), FAILED("failed"), CANT_TELL("cantTell"), INAPPLICABLE("inapplicable");

    private final String actName;

    Outcome(String actName) {
        this.actName = actName;
    }

    /**
     * @return the name used in the ACT Rules Format and in the JSON report
     */
    @JsonValue
    public String actName() {
        return actName;
    }
}
