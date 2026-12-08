import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Award, Flame, Snowflake, Star, Target } from 'lucide-react';
import { Alert, Badge, Button, Card, ErrorState, PageSkeleton, TextField, toast } from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { motivationApi, type MotivationSummary } from '@/lib/api/motivation';
import '@/features/shared/pages.css';
import './rewards.css';

function GoalEditor({ goal }: { goal: MotivationSummary['weeklyGoal'] }) {
  const qc = useQueryClient();
  const [minutes, setMinutes] = useState(String(goal.targetMinutes));
  const [items, setItems] = useState(String(goal.targetItems));
  const [errs, setErrs] = useState<Record<string, string>>({});
  const save = useMutation({
    mutationFn: () => motivationApi.setWeeklyGoal({ targetMinutes: Number(minutes), targetItems: Number(items) }),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['motivation'] }); qc.invalidateQueries({ queryKey: ['dashboard'] }); toast.success('Weekly goal saved.'); },
    onError: (e) => { setErrs(e instanceof ApiError ? e.fieldErrors : {}); toast.error(errorMessage(e)); },
  });
  return (
    <form className="row" style={{ alignItems: 'flex-end' }} onSubmit={(e) => { e.preventDefault(); setErrs({}); save.mutate(); }} noValidate>
      <TextField label="Minutes of study per week" type="number" min={0} value={minutes} onChange={(e) => setMinutes(e.target.value)} error={errs.targetMinutes} />
      <TextField label="Learning actions per week" type="number" min={0} value={items} onChange={(e) => setItems(e.target.value)} error={errs.targetItems} />
      <Button type="submit" variant="secondary" loading={save.isPending}>Save goal</Button>
    </form>
  );
}

export default function RewardsPage() {
  const q = useQuery({ queryKey: ['motivation', 'summary'], queryFn: motivationApi.summary });
  if (q.isPending) return <PageSkeleton label="Loading your progress…" />;
  if (q.isError) return <div className="page"><ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} /></div>;
  const d = q.data;
  const cb = d.streak.comeback;
  return (
    <div className="page stack" style={{ gap: 'var(--space-5)' }}>
      <header className="page-header">
        <h1>Rewards</h1>
        <p>Streaks, XP and badges only count real learning: practice, lessons, reviews, finished plan items and goals. Opening the app does not count.</p>
      </header>

      {cb && (
        <Alert tone="info" title="Welcome back — you can rebuild your streak">
          Complete {cb.target} learning actions by {cb.until} to restore your {cb.brokenLength}-day streak. Progress: {cb.progress} of {cb.target}.
        </Alert>
      )}

      <div className="rewards-grid">
        <Card aria-label="Streak">
          <h2 className="h3"><Flame size={18} aria-hidden="true" /> Streak</h2>
          <p className="big-number">{d.streak.current} <span>{d.streak.current === 1 ? 'day' : 'days'}</span></p>
          <p className="item-meta">Longest: {d.streak.longest} · {d.streak.qualifiedToday ? 'Today counts ✓' : d.streak.restDayToday ? 'Rest day — streak is safe' : 'Do one learning action today to keep it going'}</p>
          <p className="item-meta"><Snowflake size={14} aria-hidden="true" /> Streak freezes: {d.streak.freezes} (you earn one after 7 days in a row; a freeze covers one missed day)</p>
        </Card>
        <Card aria-label="Experience points">
          <h2 className="h3"><Star size={18} aria-hidden="true" /> XP</h2>
          <p className="big-number">{d.xp.total} <span>XP</span></p>
          <p className="item-meta">Today: {d.xp.today} · Practice XP today: {d.xp.practiceToday} of {d.xp.practiceCap}</p>
          <p className="item-meta">XP is not awarded for viewing a solution, repeating a question you just answered, or anything outside learning.</p>
        </Card>
      </div>

      <Card aria-label="Today's missions">
        <h2 className="h3"><Target size={18} aria-hidden="true" /> Today’s missions</h2>
        {d.missions.length === 0 ? <p className="item-meta">No missions today. Missions appear when you have a plan, reviews or a goal to work on.</p> : (
          <ul className="list">
            {d.missions.map((m) => (
              <li key={m.type + m.lane} className="list-row">
                <span>{m.title}</span>
                <span className="row" style={{ gap: 6 }}>
                  <Badge tone={m.status === 'DONE' ? 'success' : 'neutral'}>{m.status === 'DONE' ? 'Done' : `${m.progress} of ${m.target}`}</Badge>
                  <span className="item-meta">+{m.xpReward} XP</span>
                </span>
              </li>
            ))}
          </ul>
        )}
      </Card>

      <Card aria-label="Weekly goal">
        <h2 className="h3">Weekly goal</h2>
        <p>{d.weeklyGoal.progressMinutes} of {d.weeklyGoal.targetMinutes} minutes · {d.weeklyGoal.progressItems} of {d.weeklyGoal.targetItems} learning actions</p>
        <GoalEditor goal={d.weeklyGoal} />
      </Card>

      <Card aria-label="Badges">
        <h2 className="h3"><Award size={18} aria-hidden="true" /> Badges</h2>
        {d.badges.every((b) => !b.earnedAt) && <p className="item-meta">No badges earned yet — your first practice session earns one.</p>}
        {d.badges.length > 0 && (
          <ul className="badge-grid">
            {d.badges.map((b) => (
              <li key={b.code} className={b.earnedAt ? 'badge-tile earned' : 'badge-tile'}>
                <strong>{b.title}</strong>
                <span className="item-meta">{b.description}</span>
                <Badge tone={b.earnedAt ? 'success' : 'neutral'}>{b.earnedAt ? `Earned ${b.earnedAt.slice(0, 10)}` : 'Not yet earned'}</Badge>
              </li>
            ))}
          </ul>
        )}
      </Card>

      <Card aria-label="Recent XP">
        <h2 className="h3">Recent XP</h2>
        {d.recentXp.length === 0 ? <p className="item-meta">Nothing yet.</p> : (
          <ul className="list">{d.recentXp.map((x, i) => <li key={i} className="list-row"><span>{x.reason.replace(/_/g, ' ').toLowerCase()}</span><span>+{x.amount} XP</span></li>)}</ul>
        )}
      </Card>
    </div>
  );
}
