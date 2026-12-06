import { lazy, Suspense, useId } from 'react';
import { ArrowDown, ArrowUp, Plus, Trash2 } from 'lucide-react';
import { Button, Checkbox, TextAreaField, TextField } from '@/design-system/components';
import type { StudyQuestion } from '@/lib/api/studio';
import type { Draft } from './questionHelpers';

const CodeEditor = lazy(() => import('./CodeEditor'));

interface Props { question: StudyQuestion; draft: Draft; onChange: (d: Draft) => void; disabled?: boolean; codeRunnerAvailable?: boolean }

export function QuestionInputs({ question: q, draft, onChange, disabled, codeRunnerAvailable }: Props) {
  const uid = useId();
  const set = (patch: Draft) => onChange({ ...draft, ...patch });

  if (q.type === 'MCQ' || q.type === 'MULTI_SELECT') {
    const multi = q.type === 'MULTI_SELECT';
    const selected = (draft.selected as string[]) ?? [];
    return (
      <fieldset className="choice-list" disabled={disabled}>
        <legend className="visually-hidden">{multi ? 'Choose all that apply' : 'Choose one answer'}</legend>
        {multi && <p className="text-sm text-muted">Choose all that apply.</p>}
        {(q.options ?? []).map((o) => (
          <label key={o.id} className="choice">
            <input
              type={multi ? 'checkbox' : 'radio'} name={`${uid}-choice`} checked={selected.includes(o.id)}
              onChange={(e) => set({ selected: multi ? (e.target.checked ? [...selected, o.id] : selected.filter((x) => x !== o.id)) : [o.id] })}
            />
            <span>{o.text}</span>
          </label>
        ))}
      </fieldset>
    );
  }
  if (q.type === 'TRUE_FALSE') {
    return (
      <fieldset className="choice-list" disabled={disabled}>
        <legend className="visually-hidden">True or false</legend>
        {[true, false].map((v) => (
          <label key={String(v)} className="choice">
            <input type="radio" name={`${uid}-tf`} checked={draft.selected === v} onChange={() => set({ selected: v })} />
            <span>{v ? 'True' : 'False'}</span>
          </label>
        ))}
      </fieldset>
    );
  }
  if (q.type === 'FILL_BLANK') {
    const blanks = (draft.blanks as string[]) ?? [];
    return (
      <div className="stack-sm">
        {blanks.map((b, i) => (
          <TextField key={i} label={blanks.length > 1 ? `Blank ${i + 1}` : 'Your answer'} value={b} disabled={disabled} autoComplete="off"
            onChange={(e) => set({ blanks: blanks.map((x, n) => (n === i ? e.target.value : x)) })} />
        ))}
      </div>
    );
  }
  if (q.type === 'NUMERICAL') {
    return (
      <div className="row-wrap">
        <TextField label="Your answer (a number)" inputMode="decimal" value={String(draft.value ?? '')} disabled={disabled} autoComplete="off"
          onChange={(e) => set({ value: e.target.value })} />
        {q.unit && (
          <TextField label={q.requireUnit ? 'Unit (required)' : 'Unit'} value={String(draft.unit ?? '')} disabled={disabled} autoComplete="off"
            hint={q.requireUnit ? undefined : `Expected unit: ${q.unit}`} onChange={(e) => set({ unit: e.target.value })} />
        )}
      </div>
    );
  }
  if (q.type === 'ORDERING') {
    const order = (draft.order as string[]) ?? [];
    const text = (id: string) => q.options?.find((o) => o.id === id)?.text ?? id;
    const move = (i: number, d: number) => {
      const next = [...order];
      [next[i], next[i + d]] = [next[i + d], next[i]];
      set({ order: next });
    };
    return (
      <div>
        <p className="text-sm text-muted">Use the arrows to put the items in the right order (first at the top).</p>
        <ol className="order-list">
          {order.map((id, i) => (
            <li key={id}>
              <span className="order-n" aria-hidden="true">{i + 1}</span>
              <span className="order-text">{text(id)}</span>
              <Button size="sm" variant="secondary" aria-label={`Move “${text(id)}” up`} disabled={disabled || i === 0} onClick={() => move(i, -1)} icon={<ArrowUp size={16} aria-hidden="true" />} />
              <Button size="sm" variant="secondary" aria-label={`Move “${text(id)}” down`} disabled={disabled || i === order.length - 1} onClick={() => move(i, 1)} icon={<ArrowDown size={16} aria-hidden="true" />} />
            </li>
          ))}
        </ol>
      </div>
    );
  }
  if (q.type === 'JOURNAL_ENTRY') {
    const rows = (draft.rows as { account: string; debit: string; credit: string }[]) ?? [];
    const upd = (i: number, patch: Partial<{ account: string; debit: string; credit: string }>) => set({ rows: rows.map((r, n) => (n === i ? { ...r, ...patch } : r)) });
    return (
      <div className="journal">
        <p className="text-sm text-muted">Write each account on its own row. Put the amount in Debit or Credit, not both.</p>
        <div className="md-table" role="region" aria-label="Journal entry" tabIndex={0}>
          <table>
            <thead><tr><th scope="col">Account</th><th scope="col">Debit</th><th scope="col">Credit</th><th scope="col"><span className="visually-hidden">Remove row</span></th></tr></thead>
            <tbody>
              {rows.map((r, i) => (
                <tr key={i}>
                  <td><input aria-label={`Row ${i + 1} account`} value={r.account} disabled={disabled} onChange={(e) => upd(i, { account: e.target.value })} /></td>
                  <td><input aria-label={`Row ${i + 1} debit`} inputMode="decimal" value={r.debit} disabled={disabled} onChange={(e) => upd(i, { debit: e.target.value })} /></td>
                  <td><input aria-label={`Row ${i + 1} credit`} inputMode="decimal" value={r.credit} disabled={disabled} onChange={(e) => upd(i, { credit: e.target.value })} /></td>
                  <td>
                    <Button size="sm" variant="ghost" aria-label={`Remove row ${i + 1}`} disabled={disabled || rows.length <= 2}
                      onClick={() => set({ rows: rows.filter((_, n) => n !== i) })} icon={<Trash2 size={16} aria-hidden="true" />} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <Button size="sm" variant="secondary" disabled={disabled || rows.length >= 8} icon={<Plus size={16} aria-hidden="true" />}
          onClick={() => set({ rows: [...rows, { account: '', debit: '', credit: '' }] })}>Add a row</Button>
      </div>
    );
  }
  if (q.type === 'SHORT_ANSWER' || q.type === 'LONG_ANSWER') {
    return (
      <TextAreaField label="Your answer" rows={q.type === 'LONG_ANSWER' ? 10 : 5} value={String(draft.text ?? '')} disabled={disabled}
        hint="Saved automatically as you type." maxLength={8000} onChange={(e) => set({ text: e.target.value })} />
    );
  }
  // CODE
  const checks = q.code?.selfCheck ?? [];
  const ticked = (draft.selfChecked as string[]) ?? [];
  return (
    <div className="stack-sm">
      {q.code && q.code.visibleTests.length > 0 && (
        <div className="md-table" role="region" aria-label="Example tests" tabIndex={0}>
          <table>
            <caption className="text-sm text-muted">Example tests{q.code.hiddenTestCount > 0 ? ` (${q.code.hiddenTestCount} more are hidden)` : ''}</caption>
            <thead><tr><th scope="col">Input</th><th scope="col">Expected output</th></tr></thead>
            <tbody>{q.code.visibleTests.map((t) => <tr key={t.id}><td><pre>{t.input || '(none)'}</pre></td><td><pre>{t.expected}</pre></td></tr>)}</tbody>
          </table>
        </div>
      )}
      <Suspense fallback={<div className="code-editor code-loading">Loading the code editor…</div>}>
        <CodeEditor value={String(draft.source ?? '')} onChange={(source) => set({ source })} readOnly={disabled} label="Your code" />
      </Suspense>
      {!codeRunnerAvailable && (
        <p className="text-sm text-muted">
          Running code is not set up on this server, so your code will <strong>not be run</strong>. Write your answer, then tick what you checked yourself.
        </p>
      )}
      {!codeRunnerAvailable && checks.length > 0 && (
        <fieldset disabled={disabled}>
          <legend className="field-label">My self-check</legend>
          {checks.map((c) => (
            <Checkbox key={c.id} label={c.text} checked={ticked.includes(c.id)}
              onChange={(e) => set({ selfChecked: e.target.checked ? [...ticked, c.id] : ticked.filter((x) => x !== c.id) })} />
          ))}
        </fieldset>
      )}
    </div>
  );
}
