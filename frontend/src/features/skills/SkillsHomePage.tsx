import { useState } from 'react';
import { PauseCircle, Sprout, Tags } from 'lucide-react';
import {
  Button, Card, ChipMultiSelect, ComingLaterBadge, ErrorState, PageSkeleton, Switch, toast,
} from '@/design-system/components';
import { usePreferences, useSavePreferences } from '@/lib/preferences';
import { errorMessage } from '@/lib/api/errors';

const INTEREST_OPTIONS = [
  'Programming', 'Web development', 'Data science', 'AI and machine learning', 'Mathematics', 'Electronics',
  'Design', 'Writing', 'Languages', 'Business', 'Science', 'Music',
];

/**
 * Entry page for My Skill Development. Goals and roadmaps arrive in a later build phase; the interests and the
 * pause switch below already work and shape what the dashboard suggests.
 */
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

      <Card section="skills" aria-labelledby="goal-title">
        <div className="row-between">
          <h2 id="goal-title" className="card-title">Create your first skill goal</h2>
          <ComingLaterBadge />
        </div>
        <p className="muted" style={{ margin: 0 }}>
          Soon you will pick a skill (for example Python), say why you want it and how much time you have, and get a
          step-by-step roadmap with lessons, practice and projects. This arrives in a later update of the app.
        </p>
      </Card>

      <h2 style={{ fontSize: 'var(--text-xl)', margin: 0 }}>What you can do now</h2>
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
