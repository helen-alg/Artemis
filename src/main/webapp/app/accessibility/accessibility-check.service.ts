import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { AccessibilityReport } from 'app/accessibility/accessibility-check.model';

/**
 * Calls the accessibility check of the server for a problem statement, also an unsaved one.
 */
@Service()
export class AccessibilityCheckService {
    private readonly http = inject(HttpClient);
    private readonly resourceUrl = 'api/accessibility/courses';

    /**
     * @param courseId the course of the exercise; the server checks that the user is at least editor there
     * @param markdown the problem statement as it is in the editor right now
     */
    check(courseId: number, markdown: string): Observable<AccessibilityReport> {
        return this.http.post<AccessibilityReport>(`${this.resourceUrl}/${courseId}/problem-statements/check`, { markdown });
    }
}
