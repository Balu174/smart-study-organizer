import { useEffect, useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { CheckCircle2, CircleHelp, Lightbulb, Play, XCircle } from 'lucide-react';
import { Alert, Badge, Button } from '@/design-system/components';
import { errorMessage } from '@/lib/api/errors';
import { studioApi, type AnswerOutcome, type QuestionResult, type SelfEvaluation, type StudyQuestion } from '@/lib/api/studio';
import { Markdown } from '@/features/companion/Markdown';
import { QuestionInputs } from './QuestionInputs';
import { categoryLabel, describeCorrect, emptyDraft, isAnswered, type Draft } from './questionHelpers';

export function ResultView({ q, r, sessionId, aiAvailable }: { q: Pick<StudyQuestion, 'id' | 'type' | 'options'>; r: QuestionResult; sessionId: string; aiAvailable?: boolean }) {
  const fb = (r.feedback ?? {}) as Record<string, unknown>;
  const written = q.type === 'SHORT_ANSWER' || q.type === 'LONG_ANSWER';
  const correctText = describeCorrect(q, r.correctAnswer);
  const ca = r.correctAnswer as { modelAnswer?: string } | undefined;
  const explain = useMutation({ mutationFn: () => studioApi.explainMistake(sessionId, q.id) });
  const full = r.correct === true;
  return (
    <div className="result" role="status" aria-live="polite">
      <p className="result-head">
        {full ? <CheckCircle2 size={20} aria-hidden="true" /> : <XCircle size={20} aria-hidden="true" />}
        <strong>{full ? 'Correct' : r.score > 0 ? 'Partly correct' : 'Not quite'}</strong>
        <span className="text-muted"> — {r.score} of {r.maxScore} {r.maxScore === 1 ? 'mark' : 'marks'}</span>
        {r.feedbackSource === 'SELF' && <Badge tone="neutral">Scored by you</Badge>}
        {r.feedbackSource === 'AI' && <Badge tone="info">AI estimate</Badge>}
      </p>
      {r.aiNote && <p className="text-sm"><em>{r.aiNote}</em></p>}
      {typeof fb.message === 'string' && fb.message && <p>{fb.message}</p>}
      {typeof fb.notExecutedNote === 'string' && <Alert tone="attention">{fb.notExecutedNote}</Alert>}
      {!full && r.errorCategory && r.errorCategory !== 'NONE' && <p className="text-sm"><Badge tone="attention">{categoryLabel(r.errorCategory)}</Badge></p>}
      {written && Array.isArray(fb.criteria) && (
        <div className="md-table" role="region" aria-label="Marking by criterion" tabIndex={0}>
          <table>
            <thead><tr><th scope="col">Point</th><th scope="col">Marks</th><th scope="col">Evidence from your answer</th></tr></thead>
            <tbody>
              {(fb.criteria as { id: string; text: string; marks: number; score: number; evidence: string }[]).map((c) => (
                <tr key={c.id}><td>{c.text}</td><td>{c.score} / {c.marks}</td><td>{c.evidence || '—'}</td></tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {written && Array.isArray(fb.missingPoints) && (fb.missingPoints as string[]).length > 0 && (
        <div><strong>Missing points</strong><ul>{(fb.missingPoints as string[]).map((m, i) => <li key={i}>{m}</li>)}</ul></div>
      )}
      {written && typeof fb.organisation === 'string' && fb.organisation && <p><strong>Organisation:</strong> {fb.organisation}</p>}
      {written && Array.isArray(fb.improvedOutline) && (fb.improvedOutline as string[]).length > 0 && (
        <div><strong>An improved outline</strong><ol>{(fb.improvedOutline as string[]).map((m, i) => <li key={i}>{m}</li>)}</ol></div>
      )}
      {Array.isArray((r.response as { tests?: unknown[] } | undefined)?.tests) && (
        <ul className="test-results">
          {((r.response as { tests: { id: string; passed: boolean; hidden: boolean; actual?: string }[] }).tests).map((t) => (
            <li key={t.id}>{t.passed ? '✔ Passed' : '✘ Failed'} — test {t.id}{t.hidden ? ' (hidden)' : t.actual !== undefined && !t.passed ? ` (your output: ${t.actual || 'nothing'})` : ''}</li>
          ))}
        </ul>
      )}
      {!full && correctText && <p><strong>Correct answer:</strong> {correctText}</p>}
      {!full && ca?.modelAnswer && <div><strong>Model answer</strong><Markdown text={ca.modelAnswer} /></div>}
      {r.explanation && <div className="explain"><strong>Why</strong><Markdown text={r.explanation} /></div>}
      {!full && aiAvailable && (
        <div>
          <Button size="sm" variant="secondary" loading={explain.isPending} icon={<Lightbulb size={16} aria-hidden="true" />} onClick={() => explain.mutate()}>Explain my mistake (AI)</Button>
          {explain.data && <Markdown text={explain.data.explanation} />}
          {explain.isError && <p className="field-error" role="alert">{errorMessage(explain.error)}</p>}
        </div>
      )}
    </div>
  );
}

function SelfEvaluate({ q, evalInfo, onSubmit, busy }: { q: StudyQuestion; evalInfo: SelfEvaluation; onSubmit: (scores: Record<string, number> | number) => void; busy: boolean }) {
  const [scores, setScores] = useState<Record<string, string>>({});
  const [total, setTotal] = useState('');
  const hasCriteria = evalInfo.criteria.length > 0;
  return (
    <div className="self-eval">
      <Alert tone="info" title="Score your own answer">Compare it with the model answer below, then give yourself marks.</Alert>
      {evalInfo.modelAnswer && <div><strong>Model answer</strong><Markdown text={evalInfo.modelAnswer} /></div>}
      {hasCriteria ? (
        <div className="stack-sm">
          {evalInfo.criteria.map((c) => (
            <label key={c.id} className="self-row">
              <span>{c.text} <span className="text-muted">(0–{c.marks})</span></span>
              <input type="number" min={0} max={c.marks} step={0.5} value={scores[c.id] ?? ''} aria-label={`Marks for: ${c.text}`}
                onChange={(e) => setScores({ ...scores, [c.id]: e.target.value })} />
            </label>
          ))}
        </div>
      ) : (
        <label className="self-row"><span>Your marks <span className="text-muted">(0–{q.marks})</span></span>
          <input type="number" min={0} max={q.marks} step={0.5} value={total} aria-label="Your marks" onChange={(e) => setTotal(e.target.value)} />
        </label>
      )}
      <Button loading={busy} onClick={() => onSubmit(hasCriteria ? Object.fromEntries(evalInfo.criteria.map((c) => [c.id, Number(scores[c.id] ?? 0) || 0])) : Number(total) || 0)}>
        Save my score
      </Button>
    </div>
  );
}

interface PanelProps {
  sessionId: string;
  question: StudyQuestion;
  index?: number;
  total?: number;
  /** No feedback until the session ends (mock exam). */
  deferred?: boolean;
  noHints?: boolean;
  codeRunnerAvailable?: boolean;
  aiAvailable?: boolean;
  onGraded?: (r: AnswerOutcome) => void;
}

/** One question with its inputs, hints, solution and feedback. Used inside lessons and in practice sessions. */
export function QuestionPanel({ sessionId, question: q, index, total, deferred, noHints, codeRunnerAvailable, aiAvailable, onGraded }: PanelProps) {
  const [draft, setDraft] = useState<Draft>(() => ({ ...emptyDraft(q), ...((q.state?.response as Draft) ?? {}) }));
  const [hints, setHints] = useState<string[]>([]);
  const [hintMsg, setHintMsg] = useState<string | null>(null);
  const [outcome, setOutcome] = useState<AnswerOutcome | null>(null);
  const [solution, setSolution] = useState<{ explanation?: string; correctAnswer?: unknown } | null>(null);
  const [started] = useState(() => Date.now());
  const written = q.type === 'SHORT_ANSWER' || q.type === 'LONG_ANSWER';
  const saved = q.state?.submitted ? q.state.result : undefined;
  const selfEval = outcome?.status === 'SELF_EVALUATION_NEEDED' ? outcome.selfEvaluation : q.state?.pendingSelfEvaluation;
  const done = !!saved || outcome?.status === 'GRADED' || outcome?.status === 'SAVED';

  // A written answer is saved as a draft after a short pause so nothing is lost on a refresh.
  const text = String(draft.text ?? '');
  useEffect(() => {
    if (!written || done || text === '') return;
    const t = setTimeout(() => { studioApi.saveDraft(q.id, text).catch(() => undefined); }, 1200);
    return () => clearTimeout(t);
  }, [text, written, done, q.id]);
  useEffect(() => {
    if (!written || done || text !== '') return;
    studioApi.draft(q.id).then((d) => { if (d.content) setDraft((x) => ({ ...x, text: d.content })); }).catch(() => undefined);
    // load the saved draft once when the question appears
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [q.id]);

  const submit = useMutation({
    mutationFn: (body: Draft) => studioApi.answer(sessionId, q.id, body, Date.now() - started),
    onSuccess: (r) => { setOutcome(r); onGraded?.(r); },
  });
  const hint = useMutation({
    mutationFn: () => studioApi.hint(sessionId, q.id),
    onSuccess: (h) => { if (h.hint) setHints((x) => [...x, h.hint]); setHintMsg(h.message ?? null); },
  });
  const solve = useMutation({ mutationFn: () => studioApi.solution(sessionId, q.id), onSuccess: setSolution });

  const result: QuestionResult | undefined = saved ?? (outcome?.status === 'GRADED' ? outcome : undefined);
  const hintCount = Math.max(q.hintCount, 0);
  const hintsShown = hints.length || (q.state?.hintsUsed ?? 0);

  return (
    <article className="question" aria-labelledby={`q-${q.id}`}>
      <header>
        <p className="text-sm text-muted">
          {index !== undefined && total ? `Question ${index + 1} of ${total} · ` : ''}{q.marks} {q.marks === 1 ? 'mark' : 'marks'}
          {q.application && <> · <Badge tone="skills">Application</Badge></>}
        </p>
        <div id={`q-${q.id}`} className="stem"><Markdown text={q.stem} /></div>
      </header>

      {!done && (
        <>
          <QuestionInputs question={q} draft={draft} onChange={setDraft} disabled={submit.isPending || !!selfEval} codeRunnerAvailable={codeRunnerAvailable} />
          {q.type === 'CODE' && codeRunnerAvailable && <RunCode questionId={q.id} source={String(draft.source ?? '')} />}
          {hints.map((h, i) => <Alert key={i} tone="info" title={`Hint ${i + 1}`}>{h}</Alert>)}
          {hintMsg && <p className="text-sm text-muted">{hintMsg}</p>}
          {submit.isError && <p className="field-error" role="alert">{errorMessage(submit.error)}</p>}
          {selfEval ? (
            <SelfEvaluate q={q} evalInfo={selfEval} busy={submit.isPending}
              onSubmit={(s) => submit.mutate(typeof s === 'number' ? { ...draft, selfScore: s } : { ...draft, criterionScores: s })} />
          ) : (
            <div className="row-wrap">
              <Button loading={submit.isPending} disabled={!isAnswered(q, draft)} onClick={() => submit.mutate(draft)}>
                {written ? 'Check my answer' : 'Submit answer'}
              </Button>
              {!noHints && !deferred && (
                <Button variant="secondary" icon={<CircleHelp size={16} aria-hidden="true" />} loading={hint.isPending} disabled={hintsShown >= hintCount && hintCount > 0 && hints.length >= hintCount}
                  onClick={() => hint.mutate()}>
                  {hintCount > 0 ? `Hint (${Math.min(hintsShown, hintCount)}/${hintCount})` : 'Hint'}
                </Button>
              )}
              {!deferred && (
                <Button variant="ghost" loading={solve.isPending} onClick={() => solve.mutate()}>Show solution</Button>
              )}
            </div>
          )}
          {solution && (
            <Alert tone="attention" title="Solution">
              {describeCorrect(q, solution.correctAnswer) ?? ''}
            </Alert>
          )}
          {solution?.explanation && <Markdown text={solution.explanation} />}
          {solve.isError && <p className="field-error" role="alert">{errorMessage(solve.error)}</p>}
        </>
      )}

      {done && deferred && !result && <Alert tone="success" title="Answer saved">Your results appear when you finish.</Alert>}
      {result && <ResultView q={q} r={result} sessionId={sessionId} aiAvailable={aiAvailable} />}
    </article>
  );
}

function RunCode({ questionId, source }: { questionId: string; source: string }) {
  const run = useMutation({ mutationFn: () => studioApi.runCode(questionId, source) });
  return (
    <div className="stack-sm">
      <Button size="sm" variant="secondary" loading={run.isPending} icon={<Play size={16} aria-hidden="true" />} onClick={() => run.mutate()}>Run code</Button>
      {run.data && (
        <>
          <pre className="run-output" tabIndex={0} aria-label="Program output">{run.data.stdout || run.data.stderr || '(no output)'}{!run.data.ok ? `\n[${run.data.status}]` : ''}</pre>
        </>
      )}
      {run.isError && <p className="field-error" role="alert">{errorMessage(run.error)}</p>}
    </div>
  );
}

