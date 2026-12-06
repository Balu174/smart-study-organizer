import type { StudyQuestion } from '@/lib/api/studio';

/** The answer a student is building for one question; its shape is what the server's evaluator for that type reads. */
export type Draft = Record<string, unknown>;

export function emptyDraft(q: StudyQuestion): Draft {
  switch (q.type) {
    case 'MCQ': case 'MULTI_SELECT': return { selected: [] };
    case 'TRUE_FALSE': return {};
    case 'FILL_BLANK': return { blanks: Array.from({ length: q.blanks ?? 1 }, () => '') };
    case 'NUMERICAL': return { value: '', unit: '' };
    case 'ORDERING': return { order: (q.options ?? []).map((o) => o.id) };
    case 'JOURNAL_ENTRY': return { rows: [{ account: '', debit: '', credit: '' }, { account: '', debit: '', credit: '' }] };
    case 'SHORT_ANSWER': case 'LONG_ANSWER': return { text: '' };
    case 'CODE': return { source: q.code?.starter ?? '', selfChecked: [] };
  }
}

export function isAnswered(q: StudyQuestion, d: Draft): boolean {
  switch (q.type) {
    case 'MCQ': case 'MULTI_SELECT': return ((d.selected as string[]) ?? []).length > 0;
    case 'TRUE_FALSE': return typeof d.selected === 'boolean';
    case 'FILL_BLANK': return ((d.blanks as string[]) ?? []).some((b) => b.trim() !== '');
    case 'NUMERICAL': return String(d.value ?? '').trim() !== '';
    case 'ORDERING': return true;
    case 'JOURNAL_ENTRY': return ((d.rows as { account: string }[]) ?? []).some((r) => r.account.trim() !== '');
    case 'SHORT_ANSWER': case 'LONG_ANSWER': return String(d.text ?? '').trim() !== '';
    case 'CODE': return String(d.source ?? '').trim() !== '';
  }
}


const CATEGORY_LABEL: Record<string, string> = {
  CONCEPTUAL: 'A concept to revisit', APPLICATION: 'Applying it needs practice', CARELESS: 'A careless slip', NEEDS_PRACTICE: 'Needs more practice',
  FORGOTTEN: 'Something you knew before', UNKNOWN: 'Not answered clearly',
};
export const categoryLabel = (c: string) => CATEGORY_LABEL[c] ?? c;

interface OptionLike { id: string; text: string }

/** Turns the stored answer key into words the student can read. */
export function describeCorrect(q: { type: string; options?: OptionLike[] }, key: unknown): string | null {
  const text = (id: string) => q.options?.find((o) => o.id === id)?.text ?? id;
  const k = key as Record<string, unknown> | null;
  if (!k) return null;
  switch (q.type) {
    case 'MCQ': case 'MULTI_SELECT': return ((k.correct as string[]) ?? []).map(text).join('; ');
    case 'TRUE_FALSE': return k.correct === true ? 'True' : 'False';
    case 'FILL_BLANK': return ((k.accepted as string[][]) ?? []).map((a) => a[0]).join(' / ');
    case 'NUMERICAL': return `${k.value}${k.unit ? ' ' + k.unit : ''}`;
    case 'ORDERING': return ((k.order as string[]) ?? []).map((id, i) => `${i + 1}. ${text(id)}`).join('  ');
    case 'JOURNAL_ENTRY': return ((k.entries as { account: string; debit?: number; credit?: number }[]) ?? [])
      .map((e) => `${e.account} ${e.debit ? 'Dr ' + e.debit : 'Cr ' + e.credit}`).join('; ');
    default: return null;
  }
}

