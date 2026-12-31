import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { TranslateService } from '@ngx-translate/core';
import { FontAwesomeModule } from '@fortawesome/angular-fontawesome';
import { faCheck } from '@fortawesome/free-solid-svg-icons/faCheck';
import { faLocationArrow } from '@fortawesome/free-solid-svg-icons/faLocationArrow';
import { faRotateLeft } from '@fortawesome/free-solid-svg-icons/faRotateLeft';
import { faSpinner } from '@fortawesome/free-solid-svg-icons/faSpinner';
import { faUniversalAccess } from '@fortawesome/free-solid-svg-icons/faUniversalAccess';
import { finalize } from 'rxjs';
import { TumAetUiButtonDirective } from '@tumaet/ui-angular/button';
import { TumAetUiInputDirective } from '@tumaet/ui-angular/input';
import { TumAetUiMessageComponent } from '@tumaet/ui-angular/message';
import { TumAetUiSelectButtonComponent } from '@tumaet/ui-angular/select-button';
import { TumAetUiTagComponent } from '@tumaet/ui-angular/tag';
import { ArtemisTranslatePipe } from 'app/foundation/pipes/artemis-translate.pipe';
import { TranslateDirective } from 'app/foundation/language/translate.directive';
import { getCurrentLocaleSignal } from 'app/foundation/util/global.utils';
import {
    AccessibilityFinding,
    AccessibilityOutcome,
    AccessibilityReport,
    INPUT_PLACEHOLDER,
    LocalizedText,
    SourcePosition,
    TextEdit,
} from 'app/accessibility/accessibility-check.model';
import { AccessibilityCheckService } from 'app/accessibility/accessibility-check.service';
import { InputContext, applyEdits, contextOf } from 'app/accessibility/apply-edits.util';

/** A translation key with its parameters, rendered with the artemisTranslate pipe. */
export interface TranslatedText {
    key: string;
    params?: Record<string, string>;
}

/** Everything the template shows for one finding; built in one computed so the template calls no functions. */
export interface FindingRow {
    key: string;
    finding: AccessibilityFinding;
    title: string;
    description: string;
    /** success criteria, e.g. "1.1.1" */
    criteria: string;
    severity: 'danger' | 'warn';
    prompt?: string;
    remediation?: string;
    substitute: boolean;
    details: TranslatedText[];
    judged: boolean;
    hasEdits: boolean;
    /** undefined if no edit needs input */
    inputContext?: InputContext;
    input: string;
    canPropose: boolean;
    automatic: boolean;
}

/**
 * Shows the result of the accessibility check next to the problem statement editor.
 * The panel does not know the editor: it gets the current text as input and asks the host to jump to a position or to show a diff.
 */
@Component({
    selector: 'jhi-accessibility-check-panel',
    templateUrl: './accessibility-check-panel.component.html',
    changeDetection: ChangeDetectionStrategy.OnPush,
    imports: [
        FormsModule,
        FontAwesomeModule,
        ArtemisTranslatePipe,
        TranslateDirective,
        TumAetUiButtonDirective,
        TumAetUiInputDirective,
        TumAetUiMessageComponent,
        TumAetUiSelectButtonComponent,
        TumAetUiTagComponent,
    ],
})
export class AccessibilityCheckPanelComponent {
    private readonly checkService = inject(AccessibilityCheckService);
    private readonly translateService = inject(TranslateService);
    private readonly destroyRef = inject(DestroyRef);

    readonly courseId = input.required<number>();
    /** The problem statement as it is in the editor right now. */
    readonly problemStatement = input.required<string>();
    /** True while Artemis shows the diff of a proposed change; no new proposal and no check meanwhile. */
    readonly diffOpen = input(false);

    readonly jumpTo = output<SourcePosition>();
    readonly diffRequested = output<string>();

    readonly report = signal<AccessibilityReport | undefined>(undefined);
    /** The source the report belongs to; all positions and edits refer to it. */
    readonly checkedSource = signal<string | undefined>(undefined);
    readonly isLoading = signal(false);
    readonly error = signal<'request' | 'apply' | undefined>(undefined);
    /** Author input per finding key. */
    readonly inputs = signal<ReadonlyMap<string, string>>(new Map());
    /** A11 (variant b): finding keys the author judged as fine; kept only while the panel lives. */
    readonly judgements = signal<ReadonlySet<string>>(new Set());

    protected readonly statusSeverity: Record<AccessibilityOutcome, 'danger' | 'warn' | 'success' | 'secondary'> = {
        failed: 'danger',
        cantTell: 'warn',
        passed: 'success',
        inapplicable: 'secondary',
    };
    protected readonly faCheck = faCheck;
    protected readonly faLocationArrow = faLocationArrow;
    protected readonly faRotateLeft = faRotateLeft;
    protected readonly faSpinner = faSpinner;
    protected readonly faUniversalAccess = faUniversalAccess;

    private readonly locale = getCurrentLocaleSignal(this.translateService);

    /** Languages for the language of the problem statement (R4), the only attribute input so far. */
    readonly languageOptions = computed(() => {
        this.locale();
        return ['en', 'de'].map((value) => ({ value, label: this.translateService.instant(`artemisApp.accessibilityCheck.language.${value}`) }));
    });

    /** The text was changed after the check: positions are outdated, proposals are blocked until the next check. */
    readonly stale = computed(() => {
        const checked = this.checkedSource();
        return checked !== undefined && checked !== this.problemStatement();
    });

    /** Findings that need attention: violations and open questions; the author's own fixes first, platform limits last. */
    readonly rows = computed<FindingRow[]>(() => {
        const report = this.report();
        const source = this.checkedSource() ?? '';
        if (!report) {
            return [];
        }
        return report.findings
            .filter((finding) => finding.outcome === 'failed' || finding.outcome === 'cantTell')
            .sort((a, b) => Number(a.platformLimit) - Number(b.platformLimit) || (a.position?.start ?? 0) - (b.position?.start ?? 0))
            .map((finding) => this.toRow(finding, source));
    });

    readonly passedCount = computed(() => this.report()?.findings.filter((finding) => finding.outcome === 'passed').length ?? 0);
    readonly criteria = computed(() => this.report()?.criteria ?? []);

    /** Checks the current text. */
    check(): void {
        if (this.isLoading() || this.diffOpen()) {
            return;
        }
        const source = this.problemStatement();
        this.isLoading.set(true);
        this.error.set(undefined);
        this.checkService
            .check(this.courseId(), source)
            .pipe(
                finalize(() => this.isLoading.set(false)),
                takeUntilDestroyed(this.destroyRef),
            )
            .subscribe({
                next: (report) => {
                    // judgements and inputs survive only for findings whose text did not change (A11: they expire with the element)
                    const keys = new Set(report.findings.map((finding) => keyOf(finding, source)));
                    this.judgements.update((old) => new Set([...old].filter((key) => keys.has(key))));
                    this.inputs.update((old) => new Map([...old].filter(([key]) => keys.has(key))));
                    this.checkedSource.set(source);
                    this.report.set(report);
                },
                error: () => this.error.set('request'),
            });
    }

    /** Called by the host after the diff view was closed: the text has changed, so check again. */
    recheckAfterDiff(): void {
        if (this.report()) {
            this.check();
        }
    }

    jump(row: FindingRow): void {
        if (row.finding.position && !this.stale()) {
            this.jumpTo.emit(row.finding.position);
        }
    }

    judge(row: FindingRow): void {
        this.judgements.update((old) => new Set([...old, row.key]));
    }

    undoJudgement(row: FindingRow): void {
        this.judgements.update((old) => new Set([...old].filter((key) => key !== row.key)));
    }

    setInput(row: FindingRow, value: string): void {
        this.inputs.update((old) => new Map(old).set(row.key, value));
    }

    /** Applies the edits to the checked text and hands the result to the host, which shows it as a diff to accept or revert. */
    propose(row: FindingRow): void {
        const source = this.checkedSource();
        const edits = row.finding.remediation?.edits;
        if (!row.canPropose || source === undefined || !edits) {
            return;
        }
        try {
            this.diffRequested.emit(applyEdits(source, edits, row.input));
        } catch {
            this.error.set('apply');
        }
    }

    private toRow(finding: AccessibilityFinding, source: string): FindingRow {
        const key = keyOf(finding, source);
        const remediation = finding.remediation;
        const edits = remediation?.edits ?? [];
        const input = this.inputs().get(key) ?? '';
        const needsInput = remediation?.needsInput ?? false;
        return {
            key,
            finding,
            title: this.text(finding.title),
            description: this.text(finding.description),
            criteria: finding.successCriteria.join(', '),
            severity: finding.outcome === 'failed' ? 'danger' : 'warn',
            prompt: finding.prompt ? this.text(finding.prompt) : undefined,
            remediation: remediation ? this.text(remediation.description) : undefined,
            substitute: remediation?.substitute ?? false,
            details: (finding.details ?? []).map((detail) => detailText(finding.ruleId, detail)),
            judged: this.judgements().has(key),
            hasEdits: edits.length > 0,
            inputContext: inputContextOf(source, edits),
            input,
            canPropose: edits.length > 0 && !this.diffOpen() && !this.stale() && !this.isLoading() && (!needsInput || input.trim().length > 0),
            automatic: remediation?.type === 'AUTOMATIC',
        };
    }

    private text(text: LocalizedText): string {
        return this.locale() === 'de' ? text.de : text.en;
    }
}

/**
 * Identifies a finding across checks: expectation plus the text at its position.
 * The key stays the same if the element only moves, and changes if its text changes, so a judgement expires with the element.
 * Two elements with the same text share a key (known limitation).
 */
export function keyOf(finding: AccessibilityFinding, source: string): string {
    const position = finding.position;
    return `${finding.expectationId}|${position ? source.slice(position.start, position.end) : ''}`;
}

/** Context of the first placeholder in the edits, which decides the input field; undefined if no edit needs input. */
function inputContextOf(source: string, edits: readonly TextEdit[]): InputContext | undefined {
    for (const edit of edits) {
        const index = edit.text.indexOf(INPUT_PLACEHOLDER);
        if (index >= 0) {
            return contextOf(source, edit, index);
        }
    }
    return undefined;
}

/**
 * Maps a detail code of the server to a translation.
 * Plain codes ("fileName") are translated per rule; R5 sends "label|theme|ratio" and "unparsed|value".
 */
export function detailText(ruleId: string, detail: string): TranslatedText {
    const parts = detail.split('|');
    if (parts[0] === 'unparsed') {
        return { key: 'artemisApp.accessibilityCheck.detail.unparsed', params: { value: parts[1] ?? '' } };
    }
    if (parts.length === 3) {
        return {
            key: `artemisApp.accessibilityCheck.detail.contrast.${parts[1]}`,
            params: { label: parts[0], ratio: parts[2] },
        };
    }
    return { key: `artemisApp.accessibilityCheck.detail.${ruleId}.${detail}` };
}
