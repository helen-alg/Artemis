/**
 * Types of the accessibility report as the server sends it (AccessibilityReportDTO and the DTOs it contains).
 * Written by hand: the module is not part of the generated OpenAPI client, so a change to a server DTO has to be repeated here.
 * Fields the server omits when they are null or empty (@JsonInclude(NON_EMPTY)) are optional.
 */

/** Result of an expectation on one element, as in the ACT Rules Format 1.1. */
export type AccessibilityOutcome = 'passed' | 'failed' | 'cantTell' | 'inapplicable';

export type RemediationType = 'AUTOMATIC' | 'SUGGESTION' | 'GUIDANCE';

export type ConformanceLevel = 'A' | 'AA' | 'AAA';

export interface LocalizedText {
    de: string;
    en: string;
}

/** Offsets into the checked source; end is exclusive, line and column start at 1. */
export interface SourcePosition {
    start: number;
    end: number;
    line: number;
    column: number;
}

/** Replace source[start, end) by text; start === end inserts. */
export interface TextEdit {
    start: number;
    end: number;
    text: string;
}

/** Placeholder for the author's input in TextEdit.text (TextEditDTO.INPUT on the server). */
export const INPUT_PLACEHOLDER = '${input}';

export interface AccessibilityRemediation {
    type: RemediationType;
    description: LocalizedText;
    fallback?: RemediationType;
    /** true if this is the substitute action of a platform limitation */
    substitute: boolean;
    edits?: TextEdit[];
    needsInput: boolean;
}

export interface AccessibilityFinding {
    ruleId: string;
    expectationId: string;
    /** title of the rule, from the catalog */
    title: LocalizedText;
    /** description of the expectation, from the catalog */
    description: LocalizedText;
    successCriteria: string[];
    outcome: AccessibilityOutcome;
    /** missing for inapplicable findings */
    position?: SourcePosition;
    /** codes such as "fileName" or "A|dark|2.10" */
    details?: string[];
    /** question to the author, for cantTell */
    prompt?: LocalizedText;
    remediation?: AccessibilityRemediation;
    platformLimit: boolean;
    reason?: string;
}

export interface CriterionSummary {
    criterion: string;
    level: ConformanceLevel;
    status: AccessibilityOutcome;
    passed: number;
    failed: number;
    cantTell: number;
    platformLimits: number;
}

export interface AccessibilityReport {
    catalogVersion: string;
    platform: string;
    language?: string;
    findings: AccessibilityFinding[];
    criteria: CriterionSummary[];
}
