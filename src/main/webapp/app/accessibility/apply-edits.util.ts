import { INPUT_PLACEHOLDER, TextEdit } from 'app/accessibility/accessibility-check.model';

/** Where the author's input ends up; decides how it is escaped. */
export type InputContext = 'brackets' | 'attribute' | 'block';

/**
 * Applies the edits of one finding to the source the server checked.
 * Edits are applied from the end to the start, so that an edit does not shift the offsets of the ones before it.
 * Two insertions at the same offset keep their order from the list.
 *
 * @param source the problem statement exactly as it was sent to the check
 * @param edits the edits of one finding
 * @param input the author's input; required if an edit contains the placeholder
 * @returns the changed problem statement
 * @throws Error if the input is missing, or an edit is out of range or overlaps another
 */
export function applyEdits(source: string, edits: readonly TextEdit[], input?: string): string {
    const order = edits.map((edit, index) => ({ edit, index })).sort((a, b) => b.edit.start - a.edit.start || b.index - a.index);
    let result = source;
    let limit = source.length;
    for (const { edit } of order) {
        if (edit.start < 0 || edit.end < edit.start || edit.end > source.length) {
            throw new Error(`Edit ${edit.start}-${edit.end} is outside of the source (length ${source.length})`);
        }
        if (edit.end > limit) {
            throw new Error(`Edit ${edit.start}-${edit.end} overlaps another edit`);
        }
        result = result.slice(0, edit.start) + fillPlaceholder(source, edit, input) + result.slice(edit.end);
        limit = edit.start;
    }
    return result;
}

function fillPlaceholder(source: string, edit: TextEdit, input: string | undefined): string {
    const index = edit.text.indexOf(INPUT_PLACEHOLDER);
    if (index < 0) {
        return edit.text;
    }
    const trimmed = input?.trim() ?? '';
    if (!trimmed) {
        throw new Error('This remediation needs an input from the author');
    }
    // split/join instead of replace: a "$&" in the input must stay as it is
    return edit.text.split(INPUT_PLACEHOLDER).join(escapeInput(trimmed, contextOf(source, edit, index)));
}

/**
 * Reads the context from the characters right before and after the placeholder,
 * inside the edit text or, at its edges, in the source.
 */
export function contextOf(source: string, edit: TextEdit, placeholderIndex: number): InputContext {
    const before = placeholderIndex > 0 ? edit.text[placeholderIndex - 1] : source[edit.start - 1];
    const afterIndex = placeholderIndex + INPUT_PLACEHOLDER.length;
    const after = afterIndex < edit.text.length ? edit.text[afterIndex] : source[edit.end];
    if (before === '[' && after === ']') {
        return 'brackets';
    }
    if (before === '"' && after === '"') {
        return 'attribute';
    }
    return 'block';
}

/** Escapes the input so that it cannot break the Markdown or HTML around it. */
export function escapeInput(input: string, context: InputContext): string {
    switch (context) {
        case 'brackets':
            return input.replace(/\s*\n\s*/g, ' ').replace(/[\\[\]]/g, '\\$&');
        case 'attribute':
            return input.replace(/\s+/g, ' ').replace(/&/g, '&amp;').replace(/"/g, '&quot;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
        case 'block':
            return input;
    }
}
