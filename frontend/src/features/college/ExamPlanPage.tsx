import { useState } from 'react';
import { Link, useParams } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, CheckCircle2, Circle, Flag, RefreshCcw, SkipForward } from 'lucide-react';
import {
  Badge, Button, Card, ChoiceGroup, Dialog, ErrorState, IconButton, PageSkeleton, ProgressBar, TextField, toast,
} from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { usePreferences } from '@/lib/preferences';
import { DAYS } from '@/lib/api/types';
import {
  college, collegeKeys, type ExamPlan, type PlanItem, type PlanMode, type TriageOption,
} from '@/lib/api/college';
import { Crumb, Loadable } from '../shared/ui';
import { formatDay, humanize, minutesLabel } from '../shared/format';
import '../shared/pages.css';

const MODES: { value: PlanMode; label: string; description: string }[] = [
  { value: 'DEEP_LEARNING', label: 'Deep learning', description: 'Plenty of time: understand every topic properly, with extra practice.' },
  { value: 'EXAM_PREPARATION', label: 'Exam preparation', description: 'Balanced: learn, practise exam-style questions, revise, mock exam.' },
  { value: 'EXAM_SPRINT', label: 'Exam sprint', description: 'Little time: the most important topics first, short sessions.' },
];

function ItemRow({ item, onChange }: { item: PlanItem; onChange: () => void }) {
  const [longer, setLonger] = useState(false);
  const [actual, setActual] = useState(item.minutes * 2);
  const done = item.status === 'DONE';
  const update = async (status: string, actualMinutes?: number) => {
    try {
      const r = await college.updateItem(item.id, { status, actualMinutes: actualMinutes ?? null });
      if (r.change) toast.success(r.change.summary);
      onChange();
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  return (
    <li className={`list-row ${done ? 'is-done' : ''}`}>
      <div className="row" style={{ flex: '1 1 260px', flexWrap: 'nowrap', alignItems: 'flex-start' }}>
        <IconButton aria-label={done ? `Mark "${item.title}" as not done` : `Mark "${item.title}" as done`} aria-pressed={done}
          onClick={() => update(done ? 'PENDING' : 'DONE')}>
          {done ? <CheckCircle2 aria-hidden="true" color="var(--color-success)" /> : <Circle aria-hidden="true" />}
        </IconButton>
        <div>
          <div className="item-title">{item.title}</div>
          <div className="item-meta">
            {humanize(item.activityType)} · {minutesLabel(item.minutes)}
            {item.priority === 'MUST' ? ' · Must do' : ''}{item.foundation ? ' · Foundation' : ''}
            {item.status === 'MISSED' ? ' · Missed' : item.status === 'SKIPPED' ? ' · Skipped' : ''}
            {item.actualMinutes ? ` · took ${item.actualMinutes} min` : ''}
          </div>
          {item.reason && <div className="item-meta">Why: {item.reason}</div>}
        </div>
      </div>
      {!done && item.status !== 'SKIPPED' && (
        <div className="row">
          <Button variant="ghost" size="sm" onClick={() => setLonger(true)}>It took longer</Button>
          <Button variant="ghost" size="sm" icon={<SkipForward size={16} aria-hidden="true" />} onClick={() => update('SKIPPED')}>Skip</Button>
        </div>
      )}
      <Dialog open={longer} onOpenChange={setLonger} title="How long did it take?"
        description="If a session takes much longer than planned, the rest of the plan is adjusted.">
        <div className="stack">
          <TextField label="Minutes it actually took" type="number" min={1} max={1440} value={actual} onChange={(e) => setActual(Number(e.target.value))} />
          <Button onClick={async () => { await update('DONE', actual); setLonger(false); }}>Save as done</Button>
        </div>
      </Dialog>
    </li>
  );
}

function Generate({ examId, suggested, existing, onDone }: { examId: string; suggested?: PlanMode; existing?: ExamPlan; onDone: (p: ExamPlan) => void }) {
  const [mode, setMode] = useState<PlanMode>(existing?.mode ?? suggested ?? 'EXAM_PREPARATION');
  const [busy, setBusy] = useState(false);
  const go = async () => {
    setBusy(true);
    try {
      onDone(await college.generatePlan(examId, { mode }));
      toast.success(existing ? 'New plan made. Finished sessions were kept.' : 'Your plan is ready');
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };
  return (
    <div className="stack">
      <ChoiceGroup legend="How do you want to prepare?" name="mode" variant="card" value={mode} onChange={setMode}
        options={MODES.map((m) => ({ value: m.value, label: <>{m.label}{m.value === suggested ? ' (suggested)' : ''}</>, description: m.description }))} />
      <div><Button onClick={go} loading={busy}>{existing ? 'Make a new plan' : 'Make my plan'}</Button></div>
    </div>
  );
}

function ReadinessCard({ examId }: { examId: string }) {
  const r = useQuery({ queryKey: collegeKeys.readiness(examId), queryFn: () => college.readiness(examId) });
  return (
    <Card aria-labelledby="ready-title">
      <h2 id="ready-title" className="card-title">Exam readiness</h2>
      <Loadable query={r}>
        {(d) => (
          <div className="stack-sm">
            <div className="grid-2">
              <div className="stat"><span className="stat-value">{d.readinessPercent}%</span><span className="item-meta">Exam readiness</span></div>
              <div className="stat"><span className="stat-value">{d.masteryPercent}%</span><span className="item-meta">Topic mastery</span></div>
            </div>
            <p className="item-meta">{d.note}{d.weightsAssumed ? ' Units are weighted equally because no previous-year papers were added.' : ''}</p>
          </div>
        )}
      </Loadable>
    </Card>
  );
}

function PlanView({ plan, refresh }: { plan: ExamPlan; refresh: (p?: ExamPlan) => void }) {
  const prefs = usePreferences();
  const [switching, setSwitching] = useState(false);
  const decide = async (accept: boolean) => {
    try {
      refresh(await college.decideChange(plan.examId, plan.pendingChange!.id, accept));
      toast.success(accept ? 'Changes applied' : 'Kept your current plan');
    } catch (e) {
      toast.error(errorMessage(e));
      if (e instanceof ApiError && e.code === 'CONFLICT_VERSION') refresh();
    }
  };
  const replan = async () => {
    try {
      const c = await college.replan(plan.examId);
      toast.success(c ? c.summary : 'Your plan already fits. Nothing changed.');
      refresh();
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  const triage = async (o: TriageOption) => {
    if (o.code === 'KEEP') {
      toast.success('Kept as is. The set-aside sessions stay listed below.');
      return;
    }
    try {
      if (o.code === 'SWITCH_TO_SPRINT') {
        refresh(await college.generatePlan(plan.examId, { mode: 'EXAM_SPRINT' }));
      } else if (o.code === 'ADD_MINUTES' && prefs.data) {
        const p = prefs.data;
        const overrides = Object.fromEntries(DAYS.filter((d) => !p.restDays.includes(d))
          .map((d) => [d, Math.min(600, (plan.minutesOverrides?.[d] ?? p.weekdayMinutes?.[d] ?? p.dailyStudyMinutes) + (o.minutesPerDay ?? 0))]));
        refresh(await college.generatePlan(plan.examId, { mode: plan.mode, minutesOverrides: overrides }));
      }
      toast.success('Plan updated');
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  const pct = plan.totalSessions ? (100 * plan.doneSessions) / plan.totalSessions : 0;

  return (
    <div className="stack">
      {plan.pendingChange && (
        <div className="notice" role="region" aria-label="Suggested change">
          <p style={{ margin: 0 }}><strong>Suggested change:</strong> {plan.pendingChange.summary}</p>
          <div className="row" style={{ marginTop: 'var(--space-3)' }}>
            <Button size="sm" onClick={() => decide(true)}>Accept changes</Button>
            <Button size="sm" variant="secondary" onClick={() => decide(false)}>Keep my plan</Button>
          </div>
        </div>
      )}
      <Card aria-labelledby="summary-title">
        <div className="row-between">
          <h2 id="summary-title" className="card-title">{humanize(plan.mode)} plan · version {plan.planVersion}</h2>
          <div className="row">
            <Button variant="secondary" size="sm" icon={<RefreshCcw size={16} aria-hidden="true" />} onClick={replan}>Fit the plan again</Button>
            <Button variant="ghost" size="sm" onClick={() => setSwitching(true)}>Change mode</Button>
          </div>
        </div>
        <ProgressBar value={pct} label="Sessions done" />
        <p className="item-meta" style={{ marginTop: 4 }}>{plan.doneSessions} of {plan.totalSessions} sessions done · needs {minutesLabel(plan.summary.requiredMinutes)}, {minutesLabel(plan.summary.availableMinutes)} available before the exam</p>
        {plan.summary.notes.length > 0 && <ul className="text-sm">{plan.summary.notes.map((n) => <li key={n}>{n}</li>)}</ul>}
        {plan.summary.options.length > 0 && (
          <div className="row">{plan.summary.options.map((o) => <Button key={o.code} size="sm" variant={o.code === 'KEEP' ? 'ghost' : 'secondary'} onClick={() => triage(o)}>{o.label}</Button>)}</div>
        )}
      </Card>

      <section aria-labelledby="days-title">
        <h2 id="days-title" style={{ fontSize: 'var(--text-xl)', margin: 0 }}>Day by day</h2>
        {plan.days.length === 0 && <p className="muted">No sessions are scheduled.</p>}
        {plan.days.map((d) => (
          <div key={d.date} className="day-block">
            <div className="day-head">
              <h3>{formatDay(d.date)}{d.today ? ' — today' : ''}</h3>
              <span className="item-meta">{d.revisionDay ? <Badge tone="info" icon={<Flag aria-hidden="true" />}>Revision day</Badge> : null} {minutesLabel(d.plannedMinutes)}</span>
            </div>
            <ul className="list">{d.items.map((i) => <ItemRow key={i.id} item={i} onChange={() => refresh()} />)}</ul>
          </div>
        ))}
      </section>

      {plan.setAside.length > 0 && (
        <Card aria-labelledby="aside-title">
          <h2 id="aside-title" className="card-title">Set aside for now</h2>
          <p className="muted text-sm">There isn’t time for these before the exam. They are not deleted; adding time brings them back.</p>
          <ul className="list">{plan.setAside.map((i) => (
            <li key={i.id} className="list-row"><div><div className="item-title">{i.title}</div><div className="item-meta">{minutesLabel(i.minutes)}{i.reason ? ` · ${i.reason}` : ''}</div></div></li>
          ))}</ul>
        </Card>
      )}
      <ReadinessCard examId={plan.examId} />
      <Dialog open={switching} onOpenChange={setSwitching} title="Change how you prepare" description="Finished sessions are kept.">
        <Generate examId={plan.examId} suggested={plan.suggestedMode} existing={plan} onDone={(p) => { refresh(p); setSwitching(false); }} />
      </Dialog>
    </div>
  );
}

export default function ExamPlanPage() {
  const { id = '' } = useParams();
  const qc = useQueryClient();
  const exam = useQuery({ queryKey: collegeKeys.exam(id), queryFn: () => college.exam(id) });
  const plan = useQuery({ queryKey: collegeKeys.plan(id), queryFn: () => college.plan(id) });
  const refresh = (p?: ExamPlan) => {
    if (p) qc.setQueryData(collegeKeys.plan(id), p);
    else qc.invalidateQueries({ queryKey: collegeKeys.plan(id) });
    qc.invalidateQueries({ queryKey: collegeKeys.readiness(id) });
  };
  const noPlan = plan.isError && plan.error instanceof ApiError && plan.error.status === 404;

  return (
    <div className="page stack">
      <Crumb><Link to="/app/college/exams"><ArrowLeft size={16} aria-hidden="true" />Exams</Link></Crumb>
      <Loadable query={exam}>
        {(e) => (
          <header className="page-header">
            <h1>{e.name} — {e.subjectName}</h1>
            <p>{formatDay(e.examDate)} · {e.daysLeft === 0 ? 'today' : `${e.daysLeft} days left`}{e.sample ? ' · SAMPLE DATA — not a real curriculum' : ''}</p>
          </header>
        )}
      </Loadable>
      {plan.isPending ? <PageSkeleton label="Loading your plan…" />
        : noPlan ? (
          <Card aria-label="Make a plan">
            <h2 className="card-title">Make a study plan for this exam</h2>
            <p className="muted text-sm">The plan uses your study time, rest days, the exam portions and what you already know.</p>
            <Generate examId={id} suggested={undefined} onDone={(p) => refresh(p)} />
          </Card>
        ) : plan.isError ? <ErrorState message={errorMessage(plan.error)} onRetry={() => plan.refetch()} />
          : <PlanView plan={plan.data} refresh={refresh} />}
    </div>
  );
}
