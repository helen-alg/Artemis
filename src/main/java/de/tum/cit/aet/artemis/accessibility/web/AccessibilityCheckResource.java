package de.tum.cit.aet.artemis.accessibility.web;

import static de.tum.cit.aet.artemis.core.config.Constants.PROFILE_CORE;

import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import de.tum.cit.aet.artemis.accessibility.dto.AccessibilityCheckRequestDTO;
import de.tum.cit.aet.artemis.accessibility.dto.AccessibilityReportDTO;
import de.tum.cit.aet.artemis.accessibility.service.AccessibilityCheckService;
import de.tum.cit.aet.artemis.core.security.annotations.enforceRoleInCourse.EnforceAtLeastEditorInCourse;
import de.tum.cit.aet.artemis.core.service.featureusage.FeatureUsage;
import de.tum.cit.aet.artemis.core.service.featureusage.UserFeature;

/**
 * REST endpoint of the accessibility check for problem statements.
 */
@Profile(PROFILE_CORE)
@Lazy
@FeatureUsage(UserFeature.PROGRAMMING_AUTHORING)
@RestController
@RequestMapping("api/accessibility/")
public class AccessibilityCheckResource {

    private static final Logger log = LoggerFactory.getLogger(AccessibilityCheckResource.class);

    private final AccessibilityCheckService accessibilityCheckService;

    public AccessibilityCheckResource(AccessibilityCheckService accessibilityCheckService) {
        this.accessibilityCheckService = accessibilityCheckService;
    }

    /**
     * POST courses/{courseId}/problem-statements/check: checks a problem statement against the accessibility rule catalog.
     *
     * @param courseId the course the problem statement belongs to; only editors and instructors of this course may check
     * @param request  the problem statement, also unsaved
     * @return the report with all findings and the status per success criterion
     */
    @PostMapping("courses/{courseId}/problem-statements/check")
    @EnforceAtLeastEditorInCourse
    public ResponseEntity<AccessibilityReportDTO> checkProblemStatement(@PathVariable long courseId, @Valid @RequestBody AccessibilityCheckRequestDTO request) {
        log.debug("REST request to check the accessibility of a problem statement in course {}", courseId);
        return ResponseEntity.ok(accessibilityCheckService.check(request.markdown()));
    }
}
