import { useEffect, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, ArrowRight, Timer } from 'lucide-react';
import { Alert, Badge, Button, ButtonLink, Card, ErrorState, PageSkeleton, ProgressBar } from '@/design-system/components';
import { errorMessage } from '@/lib/api/errors';
import { studioApi, type PracticeSession, type SessionResults } from '@/lib/api/studio';
import { useCompanionUi } from '@/features/companion/companionStore';
import { QuestionPanel } from './QuestionPanel';
import { categoryLabel, describeCorrect } from './questionHelpers';
import { Markdown } from '@/features/companion/Markdown';
import '../shared/pages.css';
import './studio.css';

const TITLES: Record<string, string> = {
  LESSON_CHECK: 'Lesson check', PRACTICE: 'Practice', QUIZ: 'Quick quiz', DIAGNOSTIC: 'Find my gaps', RETENTION_CHECK: 'Retention check',
  MOCK_EXAM: 'Mock exam', PYQ_PRACTICE: 'Previous-year practice',
};

function useCountdown(deadline?: string | null) {
  const [left, setLeft] = useState<number | null>(null);
  useEffect(() => {
    if (!deadline) return;
    const tick = () => setLeft(Math.max(0, Math.round((new Date(deadline).getTime() - Date.now()) / 1000)));
    tick();
    const t = setInterval(tick, 1000);
    return () => clearInterval(t);
  }, [deadline]);
  return left;
}

const mmss = (s: number) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;

function Timer_({ deadline, onTimeUp }: { deadline: string; onTimeUp: () => void }) {
  const left = useCountdown(deadline);
  useEffect(() => { if (left === 0) onTimeUp(); }, [left, onTimeUp]);
  if (left === null) return null;
  // Screen readers hear the time left only once a minute (and in the last minute), not every second.
  const announce = left % 60 === 0 || left <= 10 ? `${Math.ceil(left / 60)} minutes left` : '';
  return (
    <div className="exam-timer" role="timer" aria-label="Time left">
      <Timer size={18} aria-hidden="true" /> <strong>{mmss(left)}</strong> left
      <span className="visually-hidden" aria-live="polite">{announce}</span>
    </div>
  );
}

function ResultsView({ r, session }: { r: SessionResults; session?: PracticeSession }) {
  const [sp] = useSearchParams();
  const back = sp.get('returnTo');
  const returnTo = back && /^\/app\/gaps\/[\w-]+$/.test(back) ? back : null;
  const cats = Object.entries(r.errorCategories);
  return (
    <div className="stack">
      <Card aria-labelledby="score-title">
        <h2 id="score-title" className="card-title">Your result</h2>
        <p className="score-big"><strong>{r.score}</strong> of {r.maxScore} marks <span className="text-muted">({r.percent}%)</span></p>
        <ProgressBar value={r.percent} label={`Score ${r.percent} percent`} />
        <p className="text-sm text-muted">{r.answered} of {r.questionCount} questions answered. Unanswered questions count as zero.</p>
        {r.hasAiEstimate && <p className="text-sm"><em>{r.aiNote}</em></p>}
      </Card>
      {r.byConcept.length > 0 && (
        <Card aria-labelledby="by-topic">
          <h2 id="by-topic" className="card-title">By topic</h2>
          <ul className="list">
            {r.byConcept.map((c) => (
              <li key={c.conceptId} className="list-row">
                <div><div className="item-title">{c.title}</div><div className="item-meta">{c.score} of {c.max} marks · {c.percent}%</div></div>
                <ButtonLink size="sm" variant="secondary" to={`/app/learn/${c.conceptId}`}>Open lesson</ButtonLink>
              </li>
            ))}
          </ul>
        </Card>
      )}
      {cats.length > 0 && (
        <Card aria-labelledby="mistakes">
          <h2 id="mistakes" className="card-title">What went wrong</h2>
          <ul className="chips">{cats.map(([k, n]) => <li key={k}><Badge tone="attention">{categoryLabel(k)}</Badge> × {n}</li>)}</ul>
        </Card>
      )}
      {r.nextSteps.length > 0 && (
        <Card aria-labelledby="next">
          <h2 id="next" className="card-title">What to do next</h2>
          <ul className="list">
            {r.nextSteps.map((s, i) => (
              <li key={i} className="list-row">
                <span>{s.label}</span>
                {s.conceptId && s.kind === 'REVIEW_LESSON' && <ButtonLink size="sm" to={`/app/learn/${s.conceptId}`}>Open</ButtonLink>}
                {s.conceptId && s.kind === 'PRACTICE' && <ButtonLink size="sm" to={`/app/learn/${s.conceptId}/practice`}>Practise</ButtonLink>}
              </li>
            ))}
          </ul>
        </Card>
      )}
      <Card aria-labelledby="review">
        <h2 id="review" className="card-title">Review your answers</h2>
        <ol className="review-list">
          {r.items.map((it) => {
            const q = session?.questions.find((x) => x.id === it.questionId);
            const correct = describeCorrect({ type: it.type, options: q?.options }, it.correctAnswer);
            const ca = it.correctAnswer as { modelAnswer?: string } | undefined;
            return (
              <li key={it.questionId}>
                <div className="stem"><Markdown text={it.stem} /></div>
                <p className="item-meta">
                  {it.answered ? (it.correct ? 'Correct' : (it.score ?? 0) > 0 ? 'Partly correct' : 'Not quite') : 'Not answered'} · {it.answered ? it.score : 0} / {it.marks}
                  {it.errorCategory && it.errorCategory !== 'NONE' && ` · ${categoryLabel(it.errorCategory)}`}
                </p>
                {!it.correct && correct && <p><strong>Correct answer:</strong> {correct}</p>}
                {!it.correct && ca?.modelAnswer && <Markdown text={ca.modelAnswer} />}
                {it.explanation && <Markdown text={it.explanation} />}
              </li>
            );
          })}
        </ol>
      </Card>
      <div className="row-wrap">
        {returnTo && <ButtonLink to={returnTo}>Back to the gap check</ButtonLink>}
        {r.conceptId && !returnTo && <ButtonLink to={`/app/learn/${r.conceptId}/practice`}>Practise again</ButtonLink>}
        {r.conceptId && <ButtonLink variant="secondary" to={`/app/concepts/${r.conceptId}`}>Your progress on this topic</ButtonLink>}
        <ButtonLink variant="secondary" to="/app/learn">Back to Learn</ButtonLink>
      </div>
    </div>
  );
}

export default function SessionPage() {
  const { sessionId = '' } = useParams();
  const qc = useQueryClient();
  const setGraded = useCompanionUi((s) => s.setGraded);
  const [i, setI] = useState(0);
  const session = useQuery({ queryKey: ['session', sessionId], queryFn: () => studioApi.session(sessionId) });
  const s = session.data;
  const active = s?.status === 'ACTIVE';
  const results = useQuery({ queryKey: ['session-results', sessionId], queryFn: () => studioApi.results(sessionId), enabled: !!s && !active });
  const finish = useMutation({
    mutationFn: () => studioApi.complete(sessionId),
    onSuccess: (r) => {
      qc.setQueryData(['session-results', sessionId], r);
      qc.invalidateQueries({ queryKey: ['session', sessionId] });
    },
  });

  // While a graded attempt is running the AI tutor only gives hints (the server enforces this too).
  useEffect(() => {
    setGraded(!!s && active && s.graded);
    return () => setGraded(false);
  }, [s, active, setGraded]);

  if (session.isPending) return <div className="page"><PageSkeleton label="Opening your session…" /></div>;
  if (session.isError || !s) return <div className="page"><ErrorState message={errorMessage(session.error)} onRetry={() => session.refetch()} /></div>;

  const back = s.conceptId ? `/app/learn/${s.conceptId}` : '/app/learn';
  const q = s.questions[Math.min(i, s.questions.length - 1)];

  if (!active) {
    return (
      <div className="page stack">
        <Link to={back} className="crumb"><ArrowLeft size={16} aria-hidden="true" />Back</Link>
        <header className="page-header"><h1>{TITLES[s.type] ?? 'Practice'} — results</h1></header>
        {results.isPending && <PageSkeleton label="Working out your results…" />}
        {results.isError && <ErrorState message={errorMessage(results.error)} onRetry={() => results.refetch()} />}
        {results.data && <ResultsView r={results.data} session={s} />}
      </div>
    );
  }

  const answeredCount = s.questions.filter((x) => x.state?.submitted).length;
  return (
    <div className="page stack session-page">
      <Link to={back} className="crumb"><ArrowLeft size={16} aria-hidden="true" />Leave for now (your progress is saved)</Link>
      <header className="page-header row-between">
        <div>
          <h1>{TITLES[s.type] ?? 'Practice'}</h1>
          <p className="item-meta">{answeredCount} of {s.questions.length} answered</p>
        </div>
        {s.deadline && <Timer_ deadline={s.deadline} onTimeUp={() => !finish.isPending && !finish.isSuccess && finish.mutate()} />}
      </header>
      <ProgressBar value={(100 * answeredCount) / s.questions.length} label="Questions answered" />
      {s.type === 'MOCK_EXAM' && <Alert tone="info" title="Mock exam">Hints and solutions are switched off, and you see your results when you finish.</Alert>}
      {s.graded && s.type !== 'MOCK_EXAM' && <Alert tone="info">This is a graded attempt: the AI tutor will only give hints, not answers.</Alert>}
      {q && (
        <Card>
          <QuestionPanel key={q.id} sessionId={s.id} question={q} index={i} total={s.questions.length} deferred={s.feedbackDeferred}
            noHints={s.type === 'MOCK_EXAM'} codeRunnerAvailable={s.codeRunnerAvailable} aiAvailable={s.aiFeedbackAvailable}
            onGraded={() => qc.invalidateQueries({ queryKey: ['session', sessionId] })} />
        </Card>
      )}
      <nav className="row-between" aria-label="Question navigation">
        <Button variant="secondary" disabled={i === 0} icon={<ArrowLeft size={16} aria-hidden="true" />} onClick={() => setI(i - 1)}>Previous</Button>
        {i < s.questions.length - 1 ? (
          <Button variant="secondary" onClick={() => setI(i + 1)}>Next <ArrowRight size={16} aria-hidden="true" /></Button>
        ) : (
          <Button loading={finish.isPending} onClick={() => finish.mutate()}>Finish and see results</Button>
        )}
      </nav>
      {i < s.questions.length - 1 && <div><Button variant="ghost" size="sm" loading={finish.isPending} onClick={() => finish.mutate()}>Finish now</Button></div>}
      {finish.isError && <p className="field-error" role="alert">{errorMessage(finish.error)}</p>}
    </div>
  );
}
