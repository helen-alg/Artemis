package de.tum.cit.aet.artemis.accessibility.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import de.tum.cit.aet.artemis.accessibility.domain.PlatformBinding;
import de.tum.cit.aet.artemis.accessibility.domain.PlatformBinding.ExpectationBinding;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.Detection;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.Expectation;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.RemediationType;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.Rule;
import de.tum.cit.aet.artemis.accessibility.service.check.CheckRegistry;

/**
 * Well-formedness rules for the rule catalog and its platform binding, comparable to OCL well-formedness rules on a metamodel
 * Only checks the model to see if PIM and PSM match.
 */
public final class CatalogWellFormedness {

    private CatalogWellFormedness() {
    }

    /**
     * Checks the catalog and the binding against each other
     *
     * @param catalog the platform-independent rule catalog
     * @param binding the binding of the catalog onto one platform
     * @return one message per violation; empty if both are well-formed
     */
    public static List<String> check(RuleCatalog catalog, PlatformBinding binding) {
        List<String> violations = new ArrayList<>();
        if (catalog.rules() == null || catalog.rules().isEmpty()) {
            violations.add("catalog has no rules");
            return violations;
        }

        Set<String> ruleIds = new HashSet<>();
        Set<String> expectationIds = new HashSet<>();

        for (Rule rule : catalog.rules()) {
            String ruleId = rule.id();
            if (!ruleIds.add(ruleId)) {
                violations.add(ruleId + ": duplicate rule id");
            }
            if (rule.successCriteria() == null || rule.successCriteria().isEmpty()) {
                violations.add(ruleId + ": needs at least one success criterion");
            }
            if (binding.contentTypes() == null || !binding.contentTypes().containsKey(rule.target())) {
                violations.add(ruleId + ": target '" + rule.target() + "' has no content type in the binding");
            }
            if (rule.expectations() == null || rule.expectations().isEmpty()) {
                violations.add(ruleId + ": needs at least one expectation");
                continue;
            }
            for (Expectation expectation : rule.expectations()) {
                if (!expectationIds.add(expectation.id())) {
                    violations.add(expectation.id() + ": duplicate expectation id");
                }
                checkExpectation(rule, expectation, binding, violations);
            }
        }

        if (binding.expectations() != null) {
            for (String id : binding.expectations().keySet()) {
                if (!expectationIds.contains(id)) {
                    violations.add(id + ": binding entry without expectation in the catalog");
                }
            }
        }
        return violations;
    }

    private static void checkExpectation(Rule rule, Expectation expectation, PlatformBinding binding, List<String> violations) {
        String ruleId = rule.id();
        String id = expectation.id();
        if (!id.startsWith(ruleId + ".")) {
            violations.add(id + ": id must start with '" + ruleId + ".'");
        }

        Detection detection = expectation.detection();
        if (detection == null) {
            violations.add(id + ": detection missing");
            return;
        }
        if (expectation.remediation() == null || expectation.remediation().type() == null) {
            violations.add(id + ": remediation missing");
            return;
        }
        RemediationType remediation = expectation.remediation().type();
        RemediationType fallback = expectation.remediation().fallback();

        // A8: only what is detected automatically may be fixed automatically
        if (remediation == RemediationType.AUTOMATIC && detection != Detection.AUTOMATIC) {
            violations.add(id + ": automatic remediation requires automatic detection");
        }
        if (fallback != null && remediation != RemediationType.AUTOMATIC) {
            violations.add(id + ": a fallback is only allowed for automatic remediation");
        }
        if (fallback == RemediationType.AUTOMATIC) {
            violations.add(id + ": the fallback must not be automatic");
        }

        // A7: everything that needs a judgement carries a question for the author
        if (detection != Detection.AUTOMATIC && expectation.prompt() == null) {
            violations.add(id + ": semi-automatic and manual expectations need a prompt");
        }
        if (detection == Detection.MANUAL && expectation.constraint() != null) {
            violations.add(id + ": manual expectations must not have a constraint");
        }
        if (detection != Detection.MANUAL && (expectation.constraint() == null || expectation.constraint().isBlank())) {
            violations.add(id + ": automatic and semi-automatic expectations need a constraint");
        }

        // Binding (PSM)
        ExpectationBinding expectationBinding = binding.expectations() == null ? null : binding.expectations().get(id);
        if (expectationBinding == null) {
            violations.add(id + ": no entry in the binding");
            return;
        }
        if (expectationBinding.authorCanFix() == null) {
            violations.add(id + ": authorCanFix missing in the binding");
        }
        if (detection == Detection.MANUAL && expectationBinding.checkClass() != null) {
            violations.add(id + ": manual expectations must not have a check class");
        }
        if (detection != Detection.MANUAL && expectationBinding.checkClass() == null) {
            violations.add(id + ": automatic and semi-automatic expectations need a check class");
        }
        // A2: a platform limitation is explained to the author, not attributed to them
        if (Boolean.FALSE.equals(expectationBinding.authorCanFix()) && (expectationBinding.reason() == null || expectationBinding.reason().isBlank())) {
            violations.add(id + ": a platform limitation needs a reason");
        }
        // PSM: the check class exists and checks the content type the rule targets
        String checkClass = expectationBinding.checkClass();
        if (checkClass != null) {
            CheckRegistry.find(checkClass).ifPresentOrElse(check -> {
                if (!check.target().getSimpleName().equals(rule.target())) {
                    violations.add(id + ": check class " + checkClass + " checks " + check.target().getSimpleName() + ", but the rule targets " + rule.target());
                }
            }, () -> violations.add(id + ": check class " + checkClass + " does not exist"));
        }
    }
}
