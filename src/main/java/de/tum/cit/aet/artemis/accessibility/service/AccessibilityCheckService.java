package de.tum.cit.aet.artemis.accessibility.service;

import static de.tum.cit.aet.artemis.core.config.Constants.PROFILE_CORE;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import de.tum.cit.aet.artemis.accessibility.domain.ContentElement;
import de.tum.cit.aet.artemis.accessibility.domain.ContentElement.ProblemStatement;
import de.tum.cit.aet.artemis.accessibility.domain.PlatformBinding.ExpectationBinding;
import de.tum.cit.aet.artemis.accessibility.domain.PlatformBinding.Substitute;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.ConformanceLevel;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.Detection;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.Expectation;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.RemediationType;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.Rule;
import de.tum.cit.aet.artemis.accessibility.domain.RuleCatalog.SuccessCriterion;
import de.tum.cit.aet.artemis.accessibility.dto.AccessibilityReportDTO;
import de.tum.cit.aet.artemis.accessibility.dto.CriterionSummaryDTO;
import de.tum.cit.aet.artemis.accessibility.dto.FindingDTO;
import de.tum.cit.aet.artemis.accessibility.dto.Outcome;
import de.tum.cit.aet.artemis.accessibility.dto.RemediationDTO;
import de.tum.cit.aet.artemis.accessibility.service.check.Check;
import de.tum.cit.aet.artemis.accessibility.service.check.CheckRegistry;
import de.tum.cit.aet.artemis.accessibility.service.check.CheckResult;
import de.tum.cit.aet.artemis.accessibility.service.check.Repair;

/**
 * Validator: applies every rule of the catalog to every element of its target type and builds the report
 * Whether a violated constraint is failed or cantTell follows from the detection in the catalog (A5, A9)
 */
@Profile(PROFILE_CORE)
@Lazy
@Service
public class AccessibilityCheckService {

    private final RuleCatalogService ruleCatalogService;

    public AccessibilityCheckService(RuleCatalogService ruleCatalogService) {
        this.ruleCatalogService = ruleCatalogService;
    }

    /**
     * Checks a problem statement
     *
     * @param markdown the problem statement as written by the author, also unsaved
     * @return the report with all findings and the status per success criterion
     */
    public AccessibilityReportDTO check(@Nullable String markdown) {
        ProblemStatement statement = ProblemStatementParser.parse(markdown);
        RuleCatalog catalog = ruleCatalogService.getCatalog();
        List<FindingDTO> findings = new ArrayList<>();

        for (Rule rule : catalog.rules()) {
            List<ContentElement> targets = targetsOf(statement, rule.target());
            for (Expectation expectation : rule.expectations()) {
                // present for every expectation, the catalog is checked for well-formedness when it is loaded
                ExpectationBinding binding = ruleCatalogService.getExpectationBinding(expectation.id()).orElseThrow();
                if (targets.isEmpty()) {
                    findings.add(new FindingDTO(rule.id(), expectation.id(), rule.title(), expectation.description(), criteriaOf(rule), Outcome.INAPPLICABLE, null, List.of(), null,
                            null, false, null));
                    continue;
                }
                for (ContentElement element : targets) {
                    findings.add(evaluate(rule, expectation, binding, element, statement.source()));
                }
            }
        }
        return new AccessibilityReportDTO(catalog.version(), ruleCatalogService.getBinding().platform(), statement.language(), findings, summarize(catalog, findings));
    }

    private static List<ContentElement> targetsOf(ProblemStatement statement, String target) {
        if (target.equals(statement.type())) {
            return List.of(statement);
        }
        return statement.elements().stream().filter(element -> element.type().equals(target)).toList();
    }

    private static FindingDTO evaluate(Rule rule, Expectation expectation, ExpectationBinding binding, ContentElement element, String source) {
        Outcome outcome;
        List<String> details = List.of();
        Repair repair = Repair.NONE;
        if (expectation.detection() == Detection.MANUAL) {
            outcome = Outcome.CANT_TELL;
        }
        else {
            Check<?> check = CheckRegistry.find(binding.checkClass()).orElseThrow();
            CheckResult result = check.checkElement(element);
            details = result.details();
            if (result.satisfied()) {
                outcome = Outcome.PASSED;
            }
            else {
                outcome = expectation.detection() == Detection.AUTOMATIC ? Outcome.FAILED : Outcome.CANT_TELL;
                repair = check.repairElement(element, result, source);
            }
        }

        if (outcome == Outcome.PASSED) {
            return new FindingDTO(rule.id(), expectation.id(), rule.title(), expectation.description(), criteriaOf(rule), outcome, element.position(), details, null, null, false,
                    null);
        }
        boolean platformLimit = Boolean.FALSE.equals(binding.authorCanFix());
        return new FindingDTO(rule.id(), expectation.id(), rule.title(), expectation.description(), criteriaOf(rule), outcome, element.position(), details, expectation.prompt(),
                remediationFor(expectation, binding, repair), platformLimit, platformLimit ? binding.reason() : null);
    }

    /**
     * The remediation from the catalog with the proposed edits, or on a platform limitation the substitute action from the binding (A2).
     * An automatic remediation without edits falls back to the fallback type of the catalog.
     */
    private static @Nullable RemediationDTO remediationFor(Expectation expectation, ExpectationBinding binding, Repair repair) {
        if (Boolean.TRUE.equals(binding.authorCanFix())) {
            RemediationType type = expectation.remediation().type();
            RemediationType fallback = expectation.remediation().fallback();
            if (type == RemediationType.AUTOMATIC && repair.edits().isEmpty()) {
                type = fallback != null ? fallback : RemediationType.SUGGESTION;
            }
            return new RemediationDTO(type, expectation.remediation().description(), fallback, false, repair.edits(), repair.needsInput());
        }
        Substitute substitute = binding.substitute();
        return substitute == null ? null : new RemediationDTO(substitute.type(), substitute.description(), null, true, repair.edits(), repair.needsInput());
    }

    private static List<String> criteriaOf(Rule rule) {
        return rule.successCriteria().stream().map(SuccessCriterion::number).toList();
    }

    private static List<CriterionSummaryDTO> summarize(RuleCatalog catalog, List<FindingDTO> findings) {
        // criteria in the order they appear in the catalog
        Map<String, ConformanceLevel> levels = new LinkedHashMap<>();
        catalog.rules().forEach(rule -> rule.successCriteria().forEach(criterion -> levels.putIfAbsent(criterion.number(), criterion.level())));

        List<CriterionSummaryDTO> summaries = new ArrayList<>();
        levels.forEach((criterion, level) -> {
            List<FindingDTO> ofCriterion = findings.stream().filter(finding -> finding.successCriteria().contains(criterion)).toList();
            int passed = count(ofCriterion, Outcome.PASSED);
            int failed = count(ofCriterion, Outcome.FAILED);
            int cantTell = count(ofCriterion, Outcome.CANT_TELL);
            int platformLimits = (int) ofCriterion.stream().filter(FindingDTO::platformLimit).count();
            Outcome status = failed > 0 ? Outcome.FAILED : cantTell > 0 ? Outcome.CANT_TELL : passed > 0 ? Outcome.PASSED : Outcome.INAPPLICABLE;
            summaries.add(new CriterionSummaryDTO(criterion, level, status, passed, failed, cantTell, platformLimits));
        });
        return summaries;
    }

    private static int count(List<FindingDTO> findings, Outcome outcome) {
        return (int) findings.stream().filter(finding -> finding.outcome() == outcome).count();
    }
}
