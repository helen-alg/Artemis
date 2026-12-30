import { describe, expect, it } from 'vitest';
import { INPUT_PLACEHOLDER as INPUT, TextEdit } from 'app/accessibility/accessibility-check.model';
import { applyEdits, escapeInput } from 'app/accessibility/apply-edits.util';

describe('applyEdits', () => {
    const image = 'Text ![bild.png](x.png)\n';
    const altText: TextEdit = { start: 7, end: 15, text: INPUT };

    it('replaces the alt text of an image (as RepairTest on the server)', () => {
        expect(applyEdits(image, [altText], 'Klassendiagramm mit A und B')).toBe('Text ![Klassendiagramm mit A und B](x.png)\n');
    });

    it('inserts the diagram description as its own paragraph (R3)', () => {
        const source = '@startuml\nclass A\n@enduml\nNext.\n';
        const edit: TextEdit = { start: 25, end: 25, text: `\n\n${INPUT}\n` };
        expect(applyEdits(source, [edit], 'There is one class A.')).toBe('@startuml\nclass A\n@enduml\n\nThere is one class A.\n\nNext.\n');
    });

    it('wraps the statement in a language div, in any order of the edits (R4)', () => {
        const source = '# Task\n\nSome text.\n';
        const edits: TextEdit[] = [
            { start: 0, end: 0, text: `<div lang="${INPUT}">\n\n` },
            { start: 19, end: 19, text: '\n\n</div>\n' },
        ];
        const expected = '<div lang="en">\n\n# Task\n\nSome text.\n\n\n</div>\n';
        expect(applyEdits(source, edits, 'en')).toBe(expected);
        expect(applyEdits(source, [...edits].reverse(), 'en')).toBe(expected);
    });

    it('keeps the order of two insertions at the same offset', () => {
        const edits: TextEdit[] = [
            { start: 0, end: 0, text: `<div lang="${INPUT}">\n\n` },
            { start: 0, end: 0, text: '\n\n</div>\n' },
        ];
        expect(applyEdits('', edits, 'de')).toBe('<div lang="de">\n\n\n\n</div>\n');
    });

    it('applies an automatic edit without input (R5)', () => {
        const source = 'Intro\n\n@startuml\nclass A #back:white;text:lightgray\n@enduml\n';
        expect(applyEdits(source, [{ start: 42, end: 51, text: '#767676' }])).toBe('Intro\n\n@startuml\nclass A #back:white;text:#767676\n@enduml\n');
    });

    it('escapes brackets in an alt text', () => {
        expect(applyEdits(image, [altText], 'Pfeil ] Knoten')).toBe('Text ![Pfeil \\] Knoten](x.png)\n');
    });

    it('keeps "$&" in the input as it is', () => {
        expect(applyEdits(image, [altText], 'Kosten $& mehr')).toBe('Text ![Kosten $& mehr](x.png)\n');
    });

    it('needs an input where the edit has a placeholder', () => {
        expect(() => applyEdits(image, [altText])).toThrow();
        expect(() => applyEdits(image, [altText], '   ')).toThrow();
    });

    it('rejects edits outside of the source or overlapping each other', () => {
        expect(() => applyEdits('abc', [{ start: 2, end: 9, text: 'x' }])).toThrow();
        expect(() =>
            applyEdits('abcdefgh', [
                { start: 0, end: 5, text: 'x' },
                { start: 3, end: 8, text: 'y' },
            ]),
        ).toThrow();
    });
});

describe('escapeInput', () => {
    it('makes an attribute value safe', () => {
        expect(escapeInput('en"><script>', 'attribute')).toBe('en&quot;&gt;&lt;script&gt;');
    });

    it('leaves Markdown in a block as it is', () => {
        expect(escapeInput('A **bold** [link](x)', 'block')).toBe('A **bold** [link](x)');
    });
});
