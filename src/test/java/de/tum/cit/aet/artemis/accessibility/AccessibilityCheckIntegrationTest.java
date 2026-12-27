package de.tum.cit.aet.artemis.accessibility;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;

import de.tum.cit.aet.artemis.accessibility.dto.AccessibilityCheckRequestDTO;
import de.tum.cit.aet.artemis.accessibility.dto.AccessibilityReportDTO;
import de.tum.cit.aet.artemis.accessibility.dto.FindingDTO;
import de.tum.cit.aet.artemis.accessibility.dto.Outcome;
import de.tum.cit.aet.artemis.core.domain.CourseRole;
import de.tum.cit.aet.artemis.core.test_repository.CourseTestRepository;
import de.tum.cit.aet.artemis.core.util.CourseFactory;
import de.tum.cit.aet.artemis.course.domain.Course;
import de.tum.cit.aet.artemis.shared.base.AbstractSpringIntegrationIndependentTest;

class AccessibilityCheckIntegrationTest extends AbstractSpringIntegrationIndependentTest {

    private static final String TEST_PREFIX = "accessibilitycheck";

    private static final AccessibilityCheckRequestDTO REQUEST = new AccessibilityCheckRequestDTO("![bild.png](/api/core/files/markdown/bild.png)\n");

    @Autowired
    private CourseTestRepository courseRepository;

    private long courseId;

    @BeforeEach
    void setUp() {
        userUtilService.addUsers(TEST_PREFIX, 1, 1, 1, 1);
        Course course = courseRepository.save(CourseFactory.generateMinimalCourse());
        courseId = course.getId();
        userUtilService.enrollUserInCourse(userUtilService.getUserByLogin(TEST_PREFIX + "student1"), course, CourseRole.STUDENT);
        userUtilService.enrollUserInCourse(userUtilService.getUserByLogin(TEST_PREFIX + "tutor1"), course, CourseRole.TEACHING_ASSISTANT);
        userUtilService.enrollUserInCourse(userUtilService.getUserByLogin(TEST_PREFIX + "editor1"), course, CourseRole.EDITOR);
        userUtilService.enrollUserInCourse(userUtilService.getUserByLogin(TEST_PREFIX + "instructor1"), course, CourseRole.INSTRUCTOR);
    }

    private String url() {
        return "/api/accessibility/courses/" + courseId + "/problem-statements/check";
    }

    @Test
    @WithMockUser(username = TEST_PREFIX + "editor1", roles = "USER")
    void editorGetsReportWithPosition() throws Exception {
        AccessibilityReportDTO report = request.postWithResponseBody(url(), REQUEST, AccessibilityReportDTO.class, HttpStatus.OK);
        assertThat(report.findings()).filteredOn(finding -> finding.expectationId().equals("R1.a")).singleElement().satisfies(finding -> {
            assertThat(finding.outcome()).isEqualTo(Outcome.FAILED);
            assertThat(finding.details()).containsExactly("fileName");
            assertThat(finding.position().line()).isEqualTo(1);
        });
        assertThat(report.findings()).extracting(FindingDTO::expectationId).contains("R1.a", "R1.b", "R2.a", "R3.a", "R3.b", "R4.a", "R5.a");
    }

    @Test
    @WithMockUser(username = TEST_PREFIX + "instructor1", roles = "USER")
    void instructorGetsReport() throws Exception {
        request.postWithResponseBody(url(), REQUEST, AccessibilityReportDTO.class, HttpStatus.OK);
    }

    @Test
    @WithMockUser(username = TEST_PREFIX + "tutor1", roles = "USER")
    void tutorIsForbidden() throws Exception {
        request.postWithoutResponseBody(url(), REQUEST, HttpStatus.FORBIDDEN);
    }

    @Test
    @WithMockUser(username = TEST_PREFIX + "student1", roles = "USER")
    void studentIsForbidden() throws Exception {
        request.postWithoutResponseBody(url(), REQUEST, HttpStatus.FORBIDDEN);
    }

    @Test
    @WithMockUser(username = TEST_PREFIX + "editor1", roles = "USER")
    void missingMarkdownIsBadRequest() throws Exception {
        request.postWithoutResponseBody(url(), new AccessibilityCheckRequestDTO(null), HttpStatus.BAD_REQUEST);
    }
}
