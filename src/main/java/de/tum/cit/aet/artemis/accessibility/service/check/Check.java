package de.tum.cit.aet.artemis.accessibility.service.check;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement;

/**
 * Evaluates the constraint of one expectation on one content element (PSM part of an expectation)
 * Whether a violated constraint becomes failed or cantTell is decided by the detection in the rule catalog, not here
 *
 * @param <T> the content type the check applies to
 */
public interface Check<T extends ContentElement> {

    /**
     * @return the content type this check applies to; must match {@code target} of the rule
     */
    Class<T> target();

    /**
     * @param element the element to check
     * @return whether the constraint holds, with details
     */
    CheckResult check(T element);

    /**
     * Checks an element whose type is only known at runtime.
     *
     * @param element an element of type {@link #target()}
     * @return the result of {@link #check(ContentElement)}
     */
    default CheckResult checkElement(ContentElement element) {
        return check(target().cast(element));
    }

    /**
     * Proposes text changes for a violation. Called only if the constraint is violated.
     *
     * @param element the violating element
     * @param result  the result of {@link #check(ContentElement)}
     * @param source  the whole problem statement, the offsets of the edits refer to it
     * @return the proposed changes; {@link Repair#NONE} if none can be computed
     */
    default Repair repair(T element, CheckResult result, String source) {
        return Repair.NONE;
    }

    /**
     * Proposes text changes for an element whose type is only known at runtime.
     *
     * @param element an element of type {@link #target()}
     * @param result  the result of the check
     * @param source  the whole problem statement
     * @return the result of {@link #repair(ContentElement, CheckResult, String)}
     */
    default Repair repairElement(ContentElement element, CheckResult result, String source) {
        return repair(target().cast(element), result, source);
    }
}
