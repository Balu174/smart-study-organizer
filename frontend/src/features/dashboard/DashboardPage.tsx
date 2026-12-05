import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router';
import { ArrowRight, CalendarDays, Compass, Flame, GraduationCap, Sparkles, Sprout, Target, Zap } from 'lucide-react';
import {
  Badge, ButtonLink, Card, EmptyState, ErrorState, PageSkeleton, ProgressBar, VerificationBadge,
  type VerificationStatus,
} from '@/design-system/components';
import { endpoints } from '@/lib/api/endpoints';
import { queryKeys } from '@/lib/queryClient';
import { errorMessage } from '@/lib/api/errors';
import type { Dashboard, LaneItem } from '@/lib/api/types';
import './dashboard.css';

function greeting(date = new Date()) {
  const h = date.getHours();
  if (h < 12) return 'Good morning';
  if (h < 17) return 'Good afternoon';
  return 'Good evening';
}

const LANES: { key: keyof Dashboard['lanes']; title: string; Icon: typeof Target; empty: string }[] = [
  { key: 'MUST', title: 'Must do', Icon: Target, empty: 'Nothing urgent. Exam deadlines will appear here once your semester is set up.' },
  { key: 'SHOULD', title: 'Should do', Icon: Sparkles, empty: 'Revision and practice suggestions appear here as you learn.' },
  { key: 'EXPLORE', title: 'Explore', Icon: Compass, empty: 'Ideas from your skill goals and interests appear here.' },
];

function Lane({ title, Icon, items, empty }: { title: string; Icon: typeof Target; items: LaneItem[]; empty: string }) {
  return (
    <Card className="lane" as="section" aria-label={title}>
      <h3><Icon size={18} aria-hidden="true" /> {title}</h3>
      {items.length === 0 ? (
        <p className="lane-empty">{empty}</p>
      ) : (
        <ul className="lane-list">
          {items.slice(0, 3).map((i) => (
            <li key={i.ref}>
              <Link className="lane-item" to={i.action.path}>
                <strong>{i.title}</strong>
                <div className="muted text-sm">{i.reason}</div>
              </Link>
            </li>
          ))}
        </ul>
      )}
    </Card>
  );
}

export default function DashboardPage() {
  const { data, isPending, isError, error, refetch } = useQuery({ queryKey: queryKeys.dashboard, queryFn: endpoints.dashboard });

  if (isPending) return <PageSkeleton label="Loading your dashboard…" />;
  if (isError) return <div className="page"><ErrorState message={errorMessage(error)} onRetry={() => refetch()} /></div>;

  const { college, skills } = data.progress;

  return (
    <div className="page stack" style={{ gap: 'var(--space-6)' }}>
      <header className="row-between">
        <div>
          <h1 style={{ marginBottom: 4 }}>{greeting()}, {data.displayName}</h1>
          <p className="muted" style={{ margin: 0 }}>Here is what makes sense to do next.</p>
        </div>
        <div className="chips" aria-label="Today">
          <Badge tone="attention" icon={<Flame aria-hidden="true" />}>{data.streak.current}-day streak</Badge>
          <Badge tone="primary" icon={<Zap aria-hidden="true" />}>{data.xpToday} XP today</Badge>
        </div>
      </header>

      {data.nextUp ? (
        <Card className="next-up" aria-labelledby="next-up-title">
          <div>
            <span className="eyebrow">Next up</span>
            <h2 id="next-up-title">{data.nextUp.title}</h2>
            <p className="muted" style={{ margin: 0 }}>
              {data.nextUp.reason}
              {data.nextUp.estimatedMinutes ? ` · about ${data.nextUp.estimatedMinutes} min` : ''}
            </p>
          </div>
          <ButtonLink to={data.nextUp.action.path} size="lg" icon={<ArrowRight size={18} aria-hidden="true" />}>Start</ButtonLink>
        </Card>
      ) : (
        <Card><EmptyState title="You are all caught up" message="Nothing is waiting for you right now." /></Card>
      )}

      <div className="lanes">
        {LANES.map((l) => <Lane key={l.key} title={l.title} Icon={l.Icon} items={data.lanes[l.key] ?? []} empty={l.empty} />)}
      </div>

      <div className="grid-2">
        <Card section="college" aria-labelledby="college-progress">
          <div className="row-between">
            <h2 id="college-progress" className="card-title row" style={{ gap: 8 }}><GraduationCap size={20} aria-hidden="true" />College Learning</h2>
            <Link to="/app/college">Open</Link>
          </div>
          {college.hasAcademicProfile ? (
            <div className="stat-row">
              <div><div className="stat">{college.conceptsDemonstrated}</div><div className="muted text-sm">concepts understood</div></div>
              {college.readiness != null && <div><div className="stat">{Math.round(college.readiness)}%</div><div className="muted text-sm">estimated readiness</div></div>}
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
              <span className="muted text-sm">{skills.conceptsDemonstrated} concepts understood{skills.projectedCompletion ? ` · on track for ${skills.projectedCompletion}` : ''}</span>
            </div>
          ) : (
            <p className="muted" style={{ margin: 0 }}>No skill goal yet. Your roadmap progress will show here.</p>
          )}
        </Card>
      </div>

      <Card aria-labelledby="coming-up">
        <h2 id="coming-up" className="card-title row" style={{ gap: 8 }}><CalendarDays size={20} aria-hidden="true" />Coming up</h2>
        {data.upcoming.length === 0 ? (
          <p className="muted" style={{ margin: 0 }}>No dates in the next 14 days. Exams and deadlines you add will appear here.</p>
        ) : (
          <ul className="lane-list">
            {data.upcoming.slice(0, 5).map((u) => (
              <li key={`${u.date}-${u.title}`} className="row-between lane-item">
                <span><strong>{u.title}</strong> <span className="muted text-sm">· {u.date}</span></span>
                <VerificationBadge status={u.verificationStatus as VerificationStatus} />
              </li>
            ))}
          </ul>
        )}
      </Card>
    </div>
  );
}
