import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router';
import { ArrowRight, BellOff, CalendarDays, Clock, Compass, Flame, GraduationCap, Pin, PinOff, Sparkles, Sprout, Target, Trophy, Zap } from 'lucide-react';
import {
  Alert, Badge, Button, ButtonLink, Card, EmptyState, ErrorState, PageSkeleton, ProgressBar, VerificationBadge, toast,
  type VerificationStatus,
} from '@/design-system/components';
import { endpoints } from '@/lib/api/endpoints';
import { dashboardApi, motivationApi } from '@/lib/api/motivation';
import { queryKeys } from '@/lib/queryClient';
import { errorMessage } from '@/lib/api/errors';
import type { Dashboard, LaneItem, LaneKey } from '@/lib/api/types';
import './dashboard.css';

function greeting(date = new Date()) {
  const h = date.getHours();
  if (h < 12) return 'Good morning';
  if (h < 17) return 'Good afternoon';
  return 'Good evening';
}

const LANES: { key: LaneKey; title: string; Icon: typeof Target; empty: string }[] = [
  { key: 'MUST', title: 'Must do', Icon: Target, empty: 'Nothing urgent. Exam-plan sessions and deadlines due soon appear here.' },
  { key: 'SHOULD', title: 'Should do', Icon: Sparkles, empty: 'Revision, practice and your next skill steps appear here as you learn.' },
  { key: 'EXPLORE', title: 'Explore', Icon: Compass, empty: 'Optional ideas from your skill goals and interests appear here.' },
];

function LaneRow({ item, onChanged }: { item: LaneItem; onChanged: () => void }) {
  const act = useMutation({
    mutationFn: (a: 'pin' | 'unpin' | 'snooze' | 'skip') =>
      a === 'pin' ? dashboardApi.pin(item.ref) : a === 'unpin' ? dashboardApi.clear(item.ref) : a === 'snooze' ? dashboardApi.snooze(item.ref, 3) : dashboardApi.skip(item.ref),
    onSuccess: (_d, a) => {
      toast.success(a === 'pin' ? 'Pinned to the top.' : a === 'unpin' ? 'Unpinned.' : a === 'snooze' ? 'Hidden for 3 days.' : 'Skipped for today.');
      onChanged();
    },
    onError: (e) => toast.error(errorMessage(e)),
  });
  return (
    <li className="lane-entry">
      <Link className="lane-item" to={item.action.path}>
        <strong>{item.title}</strong>
        <div className="muted text-sm">{item.reason}</div>
        <div className="muted text-sm">
          {item.section === 'SKILL' ? 'My Skills' : 'College'}{item.estimatedMinutes ? ` · about ${item.estimatedMinutes} min` : ''}{item.pinned ? ' · pinned' : ''}
        </div>
      </Link>
      <div className="lane-actions" role="group" aria-label={`Actions for ${item.title}`}>
        <Button size="sm" variant="ghost" loading={act.isPending} onClick={() => act.mutate(item.pinned ? 'unpin' : 'pin')}
          icon={item.pinned ? <PinOff size={14} aria-hidden="true" /> : <Pin size={14} aria-hidden="true" />}>{item.pinned ? 'Unpin' : 'Pin'}</Button>
        <Button size="sm" variant="ghost" loading={act.isPending} onClick={() => act.mutate('snooze')} icon={<Clock size={14} aria-hidden="true" />}>Snooze 3 days</Button>
        <Button size="sm" variant="ghost" loading={act.isPending} onClick={() => act.mutate('skip')} icon={<BellOff size={14} aria-hidden="true" />}>Skip today</Button>
      </div>
    </li>
  );
}

function Lane({ laneKey, title, Icon, data, empty, onChanged }: {
  laneKey: LaneKey; title: string; Icon: typeof Target; data: Dashboard; empty: string; onChanged: () => void;
}) {
  const items = data.lanes[laneKey] ?? [];
  const total = data.laneCounts?.[laneKey] ?? items.length;
  const [all, setAll] = useState(false);
  const full = useQuery({ queryKey: ['dashboard-lane', laneKey, total], queryFn: () => dashboardApi.lane(laneKey), enabled: all });
  const shown = all && full.data ? full.data : items;
  return (
    <Card className="lane" as="section" aria-label={title}>
      <h3><Icon size={18} aria-hidden="true" /> {title}</h3>
      {shown.length === 0 ? (
        <p className="lane-empty">{empty}</p>
      ) : (
        <ul className="lane-list">{shown.map((i) => <LaneRow key={i.ref} item={i} onChanged={onChanged} />)}</ul>
      )}
      {full.isError && <p className="field-error" role="alert">{errorMessage(full.error)}</p>}
      {total > items.length && (
        <Button size="sm" variant="ghost" aria-expanded={all} onClick={() => setAll((v) => !v)}>
          {all ? 'Show fewer' : `See all (${total})`}
        </Button>
      )}
    </Card>
  );
}

export default function DashboardPage() {
  const qc = useQueryClient();
  const { data, isPending, isError, error, refetch } = useQuery({ queryKey: queryKeys.dashboard, queryFn: endpoints.dashboard });
  const refresh = () => qc.invalidateQueries({ queryKey: queryKeys.dashboard });
  const dismiss = useMutation({ mutationFn: motivationApi.dismissReminder, onSuccess: refresh });

  if (isPending) return <PageSkeleton label="Loading your dashboard…" />;
  if (isError) return <div className="page"><ErrorState message={errorMessage(error)} onRetry={() => refetch()} /></div>;

  const { college, skills } = data.progress;
  const goal = data.weeklyGoal;

  return (
    <div className="page stack" style={{ gap: 'var(--space-6)' }}>
      <header className="row-between">
        <div>
          <h1 style={{ marginBottom: 4 }}>{greeting()}, {data.displayName}</h1>
          <p className="muted" style={{ margin: 0 }}>Here is what makes sense to do next.</p>
        </div>
        <Link to="/app/rewards" className="chips" style={{ textDecoration: 'none' }}>
          <Badge tone="attention" icon={<Flame aria-hidden="true" />}>{data.streak.current}-day streak{data.streak.qualifiedToday ? ' ✓' : ''}</Badge>
          <Badge tone="primary" icon={<Zap aria-hidden="true" />}>{data.xpToday} XP today</Badge>
          <span className="visually-hidden">Open rewards</span>
        </Link>
      </header>

      {data.reminder && (
        <Alert tone="info" title="A gentle nudge">
          <div className="row-between">
            <span>{data.reminder}</span>
            <Button size="sm" variant="secondary" loading={dismiss.isPending} onClick={() => dismiss.mutate()}>Dismiss for today</Button>
          </div>
        </Alert>
      )}
      {data.streak.comebackAvailable && (
        <Alert tone="success" title="Comeback mission">
          Your streak paused, and you can bring it back: finish 3 learning actions (for example 3 practice questions) within 2 days. See Rewards for progress.
        </Alert>
      )}

      {data.nextUp ? (
        <Card className="next-up" aria-labelledby="next-up-title">
          <div>
            <span className="eyebrow">Next up</span>
            <h2 id="next-up-title">{data.nextUp.title}</h2>
            <p className="muted" style={{ margin: 0 }}>
              Why: {data.nextUp.reason}
              {data.nextUp.estimatedMinutes ? ` · about ${data.nextUp.estimatedMinutes} min` : ''}
            </p>
          </div>
          <ButtonLink to={data.nextUp.action.path} size="lg" icon={<ArrowRight size={18} aria-hidden="true" />}>Start</ButtonLink>
        </Card>
      ) : (
        <Card><EmptyState title="You are all caught up" message="Nothing is waiting for you right now. Explore a skill or add an exam to get suggestions." /></Card>
      )}

      {data.balanceNote && <p className="muted text-sm" role="note">{data.balanceNote}</p>}

      <div className="lanes">
        {LANES.map((l) => <Lane key={l.key} laneKey={l.key} title={l.title} Icon={l.Icon} data={data} empty={l.empty} onChanged={refresh} />)}
      </div>

      <details className="card-like" open>
        <summary><strong>Today's missions</strong> <span className="muted text-sm">({data.missions.filter((m) => m.status === 'DONE').length} of {data.missions.length} done)</span></summary>
        {data.streak.restDayToday ? (
          <p className="muted">Today is one of your rest days. Rest days never break your streak.</p>
        ) : data.missions.length === 0 ? (
          <p className="muted">Missions appear once you have started learning today.</p>
        ) : (
          <ul className="lane-list" style={{ marginTop: 'var(--space-3)' }}>
            {data.missions.map((m) => (
              <li key={m.type} className="lane-item">
                <div className="row-between">
                  <span><strong>{m.title}</strong> {m.lane === 'EXPLORE' && <Badge>Optional</Badge>}</span>
                  <span className="text-sm">{m.status === 'DONE' ? 'Done ✓' : `${m.progress}/${m.target}`} · {m.xpReward} XP</span>
                </div>
                <ProgressBar value={Math.round((100 * m.progress) / m.target)} label={`${m.title}: ${m.progress} of ${m.target}`} />
              </li>
            ))}
          </ul>
        )}
        {goal.targetMinutes + goal.targetItems > 0 && (
          <div className="stack-sm" style={{ marginTop: 'var(--space-3)' }}>
            <span className="text-sm"><strong>Weekly goal</strong> — {goal.progressMinutes}/{goal.targetMinutes} min · {goal.progressItems}/{goal.targetItems} items (estimates)</span>
            {goal.targetMinutes > 0 && <ProgressBar value={Math.min(100, Math.round((100 * goal.progressMinutes) / goal.targetMinutes))} label="Weekly minutes" />}
          </div>
        )}
      </details>

      <div className="grid-2">
        <Card section="college" aria-labelledby="college-progress">
          <div className="row-between">
            <h2 id="college-progress" className="card-title row" style={{ gap: 8 }}><GraduationCap size={20} aria-hidden="true" />College Learning</h2>
            <Link to="/app/college">Open</Link>
          </div>
          {college.hasAcademicProfile ? (
            <div className="stack-sm">
              <div className="stat-row">
                <div><div className="stat">{college.conceptsDemonstrated}</div><div className="muted text-sm">concepts understood</div></div>
                {college.readiness != null && <div><div className="stat">{Math.round(college.readiness)}%</div><div className="muted text-sm">readiness for {college.nextExam}</div></div>}
              </div>
              {college.nextExam && <span className="muted text-sm">Next exam: {college.nextExam}{college.nextExamDate ? ` · ${college.nextExamDate}` : ''}{college.readiness == null ? ' (readiness appears once there are practice results)' : ''}</span>}
            </div>
          ) : (
            <p className="muted" style={{ margin: 0 }}>No semester set up yet. Your subjects, exams and readiness will show here.</p>
          )}
        </Card>
        <Card section="skills" aria-labelledby="skills-progress">
          <div className="row-between">
            <h2 id="skills-progress" className="card-title row" style={{ gap: 8 }}><Sprout size={20} aria-hidden="true" />My Skills</h2>
            <Link to="/app/skills">Open</Link>
          </div>
          {skills.activeGoals > 0 ? (
            <div className="stack-sm">
              <strong>{skills.activeGoal}</strong>
              {skills.percentComplete != null && <ProgressBar value={skills.percentComplete} label={`${skills.activeGoal} progress`} color="var(--color-skills)" />}
              <span className="muted text-sm">{skills.percentComplete ?? 0}% of the roadmap done · {skills.conceptsDemonstrated} concepts understood{skills.projectedCompletion ? ` · on track for ${skills.projectedCompletion}` : ''}</span>
            </div>
          ) : (
            <p className="muted" style={{ margin: 0 }}>No skill goal yet. <Link to="/app/skills/explore">Explore a skill track</Link> to get started.</p>
          )}
        </Card>
      </div>

      <div className="grid-2">
        <Card aria-labelledby="coming-up">
          <h2 id="coming-up" className="card-title row" style={{ gap: 8 }}><CalendarDays size={20} aria-hidden="true" />Coming up</h2>
          {data.upcoming.length === 0 ? (
            <p className="muted" style={{ margin: 0 }}>No dates in the next 14 days. <Link to="/app/college/exams">Add an exam</Link> or <Link to="/app/college/calendar">calendar event</Link>.</p>
          ) : (
            <ul className="lane-list">
              {data.upcoming.map((u) => (
                <li key={`${u.date}-${u.title}`} className="row-between lane-item">
                  <span><strong>{u.title}</strong> <span className="muted text-sm">· {u.date}</span></span>
                  <VerificationBadge status={u.verificationStatus as VerificationStatus} />
                </li>
              ))}
            </ul>
          )}
        </Card>
        <Card aria-labelledby="recent">
          <details>
            <summary><h2 id="recent" className="card-title row" style={{ gap: 8, display: 'inline-flex' }}><Trophy size={20} aria-hidden="true" />Recent activity</h2></summary>
            {data.recentActivity.length === 0 ? (
              <p className="muted">Finished sessions and plan items show up here.</p>
            ) : (
              <ul className="lane-list">{data.recentActivity.map((r, i) => <li key={i} className="lane-item text-sm">{r.text}</li>)}</ul>
            )}
          </details>
        </Card>
      </div>
    </div>
  );
}
