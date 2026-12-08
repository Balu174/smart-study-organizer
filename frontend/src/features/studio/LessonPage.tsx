import { lazy, Suspense, useMemo, useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Flag, MessageCircle, Sparkles } from 'lucide-react';
import { Alert, Badge, Button, ButtonLink, Card, EmptyState, ErrorState, PageSkeleton, SelectField, toast } from '@/design-system/components';
import { errorMessage } from '@/lib/api/errors';
import { studioApi, type LessonBlock, type LessonResponse, type StudyQuestion } from '@/lib/api/studio';
import { Markdown } from '@/features/companion/Markdown';
import { useCompanionUi } from '@/features/companion/companionStore';
import { Crumb } from '../shared/ui';
import { QuestionPanel } from './QuestionPanel';
import '../shared/pages.css';
import './studio.css';

const MermaidView = lazy(() => import('./MermaidView'));

const CONTROLS: { id: string; label: string }[] = [
  { id: 'SIMPLER', label: 'Explain simpler' }, { id: 'MORE_DETAIL', label: 'More detail' }, { id: 'REAL_WORLD', label: 'Real-world example' },
  { id: 'VISUAL', label: 'Show a visual' }, { id: 'STEP_BY_STEP', label: 'Step by step' }, { id: 'ADVANCED', label: 'Make it advanced' },
  { id: 'MORE_PRACTICE', label: 'More practice' },
];

function Block({ block, sessionId, lesson, onChecked }: { block: LessonBlock; sessionId: string | null; lesson: LessonResponse; onChecked: () => void }) {
  const text = (k: string) => String(block[k] ?? '');
  switch (block.type) {
    case 'HOOK':
      return <blockquote className="lesson-hook"><Sparkles size={18} aria-hidden="true" /> <span>{text('text')}</span></blockquote>;
    case 'EXPLANATION':
      return <div className="lesson-block"><Markdown text={text('markdown')} /></div>;
    case 'ANALOGY':
      return <aside className="lesson-block callout"><strong>Think of it like this</strong><Markdown text={text('text')} /></aside>;
    case 'VISUAL': {
      if (block.kind === 'MERMAID') {
        return <Suspense fallback={<pre><code>{text('source')}</code></pre>}><MermaidView source={text('source')} caption={text('caption')} /></Suspense>;
      }
      const headers = (block.headers as string[]) ?? [];
      const rows = (block.rows as string[][]) ?? [];
      return (
        <figure className="visual">
          <div className="md-table" role="region" aria-label={text('caption') || 'Table'} tabIndex={0}>
            <table>
              <thead><tr>{headers.map((h, i) => <th key={i} scope="col">{h}</th>)}</tr></thead>
              <tbody>{rows.map((r, i) => <tr key={i}>{r.map((c, j) => <td key={j}>{c}</td>)}</tr>)}</tbody>
            </table>
          </div>
          {text('caption') && <figcaption>{text('caption')}</figcaption>}
        </figure>
      );
    }
    case 'WORKED_EXAMPLE': {
      const steps = (block.steps as { text: string; code?: string }[]) ?? [];
      return (
        <section className="lesson-block worked" aria-label={`Worked example: ${text('title')}`}>
          <h3>Worked example: {text('title')}</h3>
          <ol>
            {steps.map((s, i) => (
              <li key={i}>
                <Markdown text={s.text} />
                {s.code && <pre tabIndex={0}><code>{s.code}</code></pre>}
              </li>
            ))}
          </ol>
        </section>
      );
    }
    case 'CHECK_QUESTION': {
      const q = block.question as StudyQuestion | undefined;
      if (!q) return null;
      return (
        <section className="lesson-block check" aria-label="Check your understanding">
          <h3>Check your understanding</h3>
          {sessionId ? (
            <QuestionPanel sessionId={sessionId} question={q} aiAvailable={lesson.aiAvailable} onGraded={onChecked} />
          ) : (
            <p className="text-muted">Getting the question ready…</p>
          )}
        </section>
      );
    }
    case 'TRY_IT':
      return <section className="lesson-block try"><h3>Try it yourself</h3><Markdown text={text('prompt')} /></section>;
    case 'COMMON_MISTAKES':
      return <section className="lesson-block"><h3>Common mistakes</h3><ul>{((block.items as string[]) ?? []).map((m, i) => <li key={i}><Markdown text={m} /></li>)}</ul></section>;
    case 'REAL_WORLD':
      return <section className="lesson-block"><h3>In the real world</h3><Markdown text={text('text')} /></section>;
    case 'SUMMARY':
      return <section className="lesson-block summary"><h3>Summary</h3><ul>{((block.points as string[]) ?? []).map((m, i) => <li key={i}><Markdown text={m} /></li>)}</ul></section>;
    case 'EXPLORE_MORE':
      return (
        <details className="lesson-block explore" open={!block.collapsed}>
          <summary>Explore more</summary>
          {((block.items as { title: string; text: string }[]) ?? []).map((it, i) => <div key={i}><strong>{it.title}</strong><Markdown text={it.text} /></div>)}
        </details>
      );
    default:
      return null;
  }
}

export default function LessonPage() {
  const { conceptId = '' } = useParams();
  const [sp] = useSearchParams();
  // A fresh view for every topic / level / style / mode, so no state leaks from one lesson to another.
  return <LessonView key={`${conceptId}|${sp.get('level')}|${sp.get('style')}|${sp.get('mode')}`} />;
}

function LessonView() {
  const { conceptId = '' } = useParams();
  const [sp, setSp] = useSearchParams();
  const level = sp.get('level') ?? 'BEGINNER';
  const style = sp.get('style') ?? 'BALANCED';
  const mode = sp.get('mode') === 'EXAM' ? 'EXAM' : 'NORMAL';
  const qc = useQueryClient();
  const openAbout = useCompanionUi((s) => s.openAbout);
  const [variant, setVariant] = useState<LessonResponse | null>(null);

  const base = useQuery({
    queryKey: ['lesson', conceptId, level, style, mode],
    queryFn: () => studioApi.lesson(conceptId, { level, style, mode }),
  });
  const activeJob = base.data?.status === 'GENERATING' ? base.data.jobId ?? null : null;
  const job = useQuery({
    queryKey: ['lesson-job', activeJob, mode],
    queryFn: () => studioApi.job(activeJob!, mode),
    enabled: !!activeJob,
    refetchInterval: (q) => (q.state.data?.status === 'GENERATING' || !q.state.data ? 2000 : false),
  });
  const lesson: LessonResponse | undefined = variant ?? (job.data && job.data.status !== 'GENERATING' ? job.data : base.data);

  const checkIds = useMemo(() => (lesson?.blocks ?? []).filter((b) => b.type === 'CHECK_QUESTION' && b.question).map((b) => (b.question as StudyQuestion).id), [lesson]);
  const session = useQuery({
    queryKey: ['lesson-check', lesson?.lessonId, checkIds.join(',')],
    queryFn: () => studioApi.start({ type: 'LESSON_CHECK', conceptId, questionIds: checkIds }),
    enabled: lesson?.status === 'READY' && checkIds.length > 0,
    staleTime: Infinity,
    gcTime: 30 * 60_000,
  });

  const makeVariant = useMutation({
    mutationFn: (control: string) => studioApi.variant(lesson!.lessonId!, control, mode),
    onSuccess: (v, control) => {
      setVariant(v);
      studioApi.saveProgress(lesson!.lessonId!, { control }).catch(() => undefined);
      toast.success('Here is a new version of the lesson.');
    },
  });
  const [passed, setPassed] = useState(0);
  const checked = () => {
    setPassed((n) => n + 1);
    if (lesson?.lessonId) studioApi.saveProgress(lesson.lessonId, { checkpointsPassed: passed + 1 }).catch(() => undefined);
  };
  const done = useMutation({
    mutationFn: () => studioApi.saveProgress(lesson!.lessonId!, { completed: true, checkpointsPassed: passed }),
    onSuccess: () => { toast.success('Lesson marked as done.'); qc.invalidateQueries({ queryKey: ['lesson', conceptId] }); },
  });
  const report = useMutation({
    mutationFn: () => studioApi.report('LESSON', lesson!.lessonId!),
    onSuccess: () => toast.success('Thank you — we noted this lesson for review.'),
  });

  if (base.isPending) return <div className="page"><PageSkeleton label="Opening the lesson…" /></div>;
  if (base.isError) return <div className="page"><ErrorState message={errorMessage(base.error)} onRetry={() => base.refetch()} /></div>;
  const data = lesson ?? base.data;
  const concept = data.concept;

  return (
    <div className="page stack lesson-page">
      <Crumb><Link to="/app/learn"><ArrowLeft size={16} aria-hidden="true" />Learn</Link></Crumb>
      <header className="page-header">
        <h1>{concept.title}</h1>
        <p className="item-meta">{concept.where}</p>
      </header>

      {data.prerequisites.length > 0 && (
        <Card aria-labelledby="pre-title">
          <h2 id="pre-title" className="card-title">Before you start</h2>
          <ul className="chips">
            {data.prerequisites.map((p) => (
              <li key={p.id}><Link to={`/app/learn/${p.id}`}>{p.title}</Link> <Badge tone={p.state === 'NOT_STARTED' ? 'neutral' : 'success'}>{p.state === 'NOT_STARTED' ? 'Not started' : p.state.toLowerCase().replace(/_/g, ' ')}</Badge></li>
            ))}
          </ul>
          <ButtonLink variant="secondary" size="sm" to={`/app/learn/${conceptId}/practice?type=DIAGNOSTIC`}>Check what I already know</ButtonLink>
        </Card>
      )}

      {data.status === 'AI_SETUP_NEEDED' && (
        <Card>
          <EmptyState icon={<Sparkles aria-hidden="true" />} title="AI lessons need setup"
            message={data.message ?? 'There is no written lesson for this topic yet.'}
            action={data.hasPractice ? <ButtonLink to={`/app/learn/${conceptId}/practice`}>Practise this topic</ButtonLink> : undefined} />
          {!data.hasPractice && <p className="text-sm text-muted">There are no practice questions for this topic yet either. Add some in the question bank.</p>}
        </Card>
      )}

      {data.status === 'GENERATING' && (
        <Card role="status" aria-live="polite">
          <h2 className="card-title">Writing your lesson…</h2>
          <p className="text-muted">This usually takes under a minute. You can keep this page open.</p>
          <PageSkeleton label="Writing your lesson…" />
        </Card>
      )}

      {data.status === 'FAILED' && (
        <ErrorState title="The lesson could not be written" message={data.message ?? 'Please try again.'} onRetry={() => base.refetch()} />
      )}
      {job.isError && <ErrorState message={errorMessage(job.error)} onRetry={() => job.refetch()} />}

      {data.status === 'READY' && data.blocks && (
        <>
          <Card aria-label="Lesson settings" className="lesson-controls">
            <div className="row-wrap">
              <SelectField label="Level" value={level} onChange={(e) => setSp({ level: e.target.value, style, mode }, { replace: true })}
                options={[{ value: 'BEGINNER', label: 'Beginner' }, { value: 'INTERMEDIATE', label: 'Intermediate' }, { value: 'ADVANCED', label: 'Advanced' }]} disabled={data.origin === 'CURATED'} />
              <SelectField label="Style" value={style} onChange={(e) => setSp({ level, style: e.target.value, mode }, { replace: true })}
                options={[{ value: 'SIMPLE', label: 'Simple' }, { value: 'BALANCED', label: 'Balanced' }, { value: 'DETAILED', label: 'Detailed' }]} disabled={data.origin === 'CURATED'} />
              <label className="check-inline">
                <input type="checkbox" checked={mode === 'EXAM'} onChange={(e) => setSp({ level, style, mode: e.target.checked ? 'EXAM' : 'NORMAL' }, { replace: true })} />
                <span>Exam revision (shorter)</span>
              </label>
            </div>
            <div className="row-wrap" role="group" aria-label="Explain differently">
              {CONTROLS.map((c) => (
                <Button key={c.id} size="sm" variant="secondary" loading={makeVariant.isPending && makeVariant.variables === c.id}
                  disabled={!data.aiAvailable || makeVariant.isPending} onClick={() => makeVariant.mutate(c.id)}>{c.label}</Button>
              ))}
            </div>
            {!data.aiAvailable && <p className="text-sm text-muted">“Explain differently” needs an AI connection, which is not set up yet. The lesson below is complete without it.</p>}
            {makeVariant.isError && <p className="field-error" role="alert">{errorMessage(makeVariant.error)}</p>}
          </Card>

          {data.aiGenerated && <Alert tone="attention" title="AI-written lesson">{data.label}</Alert>}

          <div className="lesson-body">
            {data.blocks.map((b, i) => (
              <Block key={`${data.lessonId}-${i}`} block={b} lesson={data} sessionId={session.data?.id ?? null} onChecked={checked} />
            ))}
          </div>

          <Card className="row-wrap lesson-actions">
            {data.hasPractice && <ButtonLink to={`/app/learn/${conceptId}/practice`}>Practise this topic</ButtonLink>}
            <ButtonLink variant="secondary" to={`/app/concepts/${conceptId}`}>Your progress on this topic</ButtonLink>
            <Button variant="secondary" loading={done.isPending} onClick={() => done.mutate()} disabled={data.progress?.completed || done.isSuccess}>
              {data.progress?.completed || done.isSuccess ? 'Lesson done ✔' : 'Mark lesson as done'}
            </Button>
            <Button variant="ghost" icon={<MessageCircle size={16} aria-hidden="true" />} onClick={() => openAbout('CONCEPT', conceptId)}>Ask the tutor about this</Button>
            <Button variant="ghost" icon={<Flag size={16} aria-hidden="true" />} loading={report.isPending} disabled={report.isSuccess} onClick={() => report.mutate()}>
              {report.isSuccess ? 'Reported' : 'Report a mistake'}
            </Button>
          </Card>
        </>
      )}
    </div>
  );
}
