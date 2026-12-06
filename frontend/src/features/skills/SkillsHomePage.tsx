import { useState } from 'react';
import { Link } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { Compass, PauseCircle, Plus, Sprout, Tags } from 'lucide-react';
import {
  Badge, Button, ButtonLink, Card, ChipMultiSelect, EmptyState, ErrorState, PageSkeleton, ProgressBar, Switch, toast,
} from '@/design-system/components';
import { skillKeys, skills } from '@/lib/api/skills';
import { Loadable } from '../shared/ui';
import { formatDate, humanize } from '../shared/format';
import '../shared/pages.css';
import { usePreferences, useSavePreferences } from '@/lib/preferences';
import { errorMessage } from '@/lib/api/errors';

const INTEREST_OPTIONS = [
  'Programming', 'Web development', 'Data science', 'AI and machine learning', 'Mathematics', 'Electronics',
  'Design', 'Writing', 'Languages', 'Business', 'Science', 'Music',
];

function GoalsSection() {
  const goals = useQuery({ queryKey: skillKeys.goals, queryFn: skills.goals });
  return (
    <section aria-labelledby="goals-title" className="stack-sm">
      <div className="row-between">
        <h2 id="goals-title" style={{ fontSize: 'var(--text-xl)', margin: 0 }}>Your skill goals</h2>
        <div className="row">
          <ButtonLink to="/app/skills/explore" variant="secondary" icon={<Compass size={18} aria-hidden="true" />}>Explore skills</ButtonLink>
          <ButtonLink to="/app/skills/goals/new" icon={<Plus size={18} aria-hidden="true" />}>New goal</ButtonLink>
        </div>
      </div>
      <Loadable query={goals}>
        {(list) => list.length === 0 ? (
          <EmptyState icon={<Sprout aria-hidden="true" />} title="No skill goals yet"
            message="Pick a skill to learn — for example Python or Excel — and get a week-by-week roadmap that fits your time."
            action={<ButtonLink to="/app/skills/explore">Explore skills</ButtonLink>} />
        ) : (
          <div className="grid-2">
            {list.map((g) => (
              <Card key={g.id} as="article" section="skills" aria-labelledby={`g-${g.id}`}>
                <div className="row-between">
                  <h3 id={`g-${g.id}`} style={{ margin: 0 }}><Link to={`/app/skills/goals/${g.id}`}>{g.title}</Link></h3>
                  {g.status !== 'ACTIVE' && <Badge>{humanize(g.status)}</Badge>}
                </div>
                <p className="item-meta">{g.weeklyMinutes} min a week{g.skillTrackTitle ? ` · ${g.skillTrackTitle}` : ''}</p>
                {g.hasRoadmap ? (
                  <>
                    <ProgressBar value={g.totalSessions ? (100 * g.doneSessions) / g.totalSessions : 0} label={`${g.title}: sessions done`} />
                    <p className="item-meta" style={{ marginTop: 4 }}>
                      {g.doneSessions} of {g.totalSessions} sessions done
                      {g.projectedCompletionDate ? ` · expected finish around ${formatDate(g.projectedCompletionDate)}` : ''}
                    </p>
                  </>
                ) : <p className="item-meta">No roadmap yet — open the goal to build one.</p>}
              </Card>
            ))}
          </div>
        )}
      </Loadable>
    </section>
  );
}

/** Entry page for My Skill Development: goals with progress, plus interests and the pause switch. */
export default function SkillsHomePage() {
  const prefs = usePreferences();
  const save = useSavePreferences();
  const [interests, setInterests] = useState<string[] | null>(null);

  if (prefs.isPending) return <PageSkeleton />;
  if (prefs.isError) return <div className="page"><ErrorState message={errorMessage(prefs.error)} onRetry={() => prefs.refetch()} /></div>;
  const p = prefs.data;
  const chosen = interests ?? p.interests;
  const options = [...new Set([...INTEREST_OPTIONS, ...p.interests])].map((v) => ({ value: v, label: v }));
  const dirty = interests !== null && JSON.stringify([...interests].sort()) !== JSON.stringify([...p.interests].sort());

  const saveInterests = async () => {
    try {
      await save.mutateAsync({ ...p, interests: chosen });
      setInterests(null);
      toast.success('Interests saved');
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  const togglePause = async (paused: boolean) => {
    try {
      await save.mutateAsync({ ...p, skillsPaused: paused });
      toast.success(paused ? 'Skill suggestions paused' : 'Skill suggestions resumed');
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  return (
    <div className="page stack" style={{ gap: 'var(--space-6)' }}>
      <header className="page-header">
        <h1 className="row" style={{ gap: 12, color: 'var(--color-skills-text)' }}>
          <Sprout size={30} aria-hidden="true" /> My Skill Development
        </h1>
        <p>Learn what you care about, at your own pace, alongside college.</p>
      </header>

      <GoalsSection />

      <h2 style={{ fontSize: 'var(--text-xl)', margin: 0 }}>Your preferences</h2>
      <div className="grid-2">
        <Card aria-labelledby="interests-title">
          <h3 id="interests-title" className="row" style={{ gap: 8 }}><Tags size={20} aria-hidden="true" />Your interests</h3>
          <p className="muted text-sm">Used to suggest skills to explore. Choose up to 20.</p>
          <ChipMultiSelect legend={<span className="visually-hidden">Interests</span>} values={chosen} onChange={setInterests} options={options} max={20} />
          <div className="row" style={{ marginTop: 'var(--space-4)' }}>
            <Button onClick={saveInterests} disabled={!dirty} loading={save.isPending && dirty}>Save interests</Button>
          </div>
        </Card>
        <Card aria-labelledby="pause-title">
          <h3 id="pause-title" className="row" style={{ gap: 8 }}><PauseCircle size={20} aria-hidden="true" />Busy with college?</h3>
          <Switch label="Pause skill suggestions" checked={p.skillsPaused} onCheckedChange={togglePause}
            disabled={save.isPending}
            description="While paused, the dashboard only suggests College Learning. Your skill progress is kept." />
        </Card>
      </div>
    </div>
  );
}
