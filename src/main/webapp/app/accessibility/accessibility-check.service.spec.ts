import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AccessibilityReport } from 'app/accessibility/accessibility-check.model';
import { AccessibilityCheckService } from 'app/accessibility/accessibility-check.service';

describe('AccessibilityCheckService', () => {
    let service: AccessibilityCheckService;
    let httpMock: HttpTestingController;

    beforeEach(() => {
        TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
        service = TestBed.inject(AccessibilityCheckService);
        httpMock = TestBed.inject(HttpTestingController);
    });

    afterEach(() => {
        httpMock.verify();
    });

    it('posts the markdown to the course-scoped endpoint and returns the report', () => {
        const report: AccessibilityReport = { catalogVersion: '0.1.0', platform: 'Artemis', findings: [], criteria: [] };
        let received: AccessibilityReport | undefined;

        service.check(42, '# Task').subscribe((result) => (received = result));

        const request = httpMock.expectOne({ method: 'POST', url: 'api/accessibility/courses/42/problem-statements/check' });
        expect(request.request.body).toEqual({ markdown: '# Task' });
        request.flush(report);
        expect(received).toEqual(report);
    });
});
