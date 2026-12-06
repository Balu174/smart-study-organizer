import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft } from 'lucide-react';
import { Button, Card, ChoiceGroup, TextAreaField, TextField, toast } from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { skillKeys, skills, type GoalInput } from '@/lib/api/skills';
import { Crumb, Loadable } from '../shared/ui';
import { minutesLabel } from '../shared/format';
import '../shared/pages.css';

const LEVELS = [
  { value: 'NONE', label: 'Completely new' },
  { value: 'BEGINNER', label: 'Beginner' },
  { value: 'INTERMEDIATE', label: 'Intermediate' },
  { value: 'ADVANCED', label: 'Advanced' },
];

/** The fields shared by "new goal" and "edit goal". */
export function GoalFields({ form, set, errors }: { form: GoalInput; set: (p: Partial<GoalInput>) => void; errors: Record<string, string> }) {
  return (
    <div className="stack">
      <TextField label="What do you want to learn?" value={form.title} error={errors.title} onChange={(e) => set({ title: e.target.value })} />
      <TextAreaField label="Why do you want to learn it? (optional)" rows={2} value={form.motivation ?? ''} error={errors.motivation}
        onChange={(e) => set({ motivation: e.target.value })} />
      <TextAreaField label="What would you like to be able to do? (optional)" rows={2} value={form.desiredOutcome ?? ''} error={errors.desiredOutcome}
        onChange={(e) => set({ desiredOutcome: e.target.value })} />
      <ChoiceGroup legend="Your level right now" name="level" value={form.currentLevel} onChange={(currentLevel) => set({ currentLevel })} options={LEVELS} />
      <div className="grid-2">
        <TextField label="Minutes a week for this skill" type="number" min={15} max={3000} step={15} value={form.weeklyMinutes}
          error={errors.weeklyMinutes} hint={form.weeklyMinutes >= 15 ? `That is about ${minutesLabel(Math.round(form.weeklyMinutes / 7))} a day.` : undefined}
          onChange={(e) => set({ weeklyMinutes: Number(e.target.value) })} />
        <TextField label="Target date (optional)" type="date" value={form.targetDate ?? ''} error={errors.targetDate}
          onChange={(e) => set({ targetDate: e.target.value || null })} />
      </div>
    </div>
  );
}

export default function NewGoalPage() {
  const [params] = useSearchParams();
  const trackId = params.get('track');
  const navigate = useNavigate();
  const qc = useQueryClient();
  const track = useQuery({ queryKey: skillKeys.track(trackId ?? ''), queryFn: () => skills.track(trackId!), enabled: !!trackId });
  const [form, setForm] = useState<GoalInput>({ title: '', motivation: '', desiredOutcome: '', currentLevel: 'NONE', weeklyMinutes: 180, targetDate: null });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  const [touched, setTouched] = useState(false);
  const title = touched ? form.title : (track.data?.track.title ?? '');

  const submit = async () => {
    setErrors({});
    setSaving(true);
    try {
      const goal = await skills.createGoal({
        ...form, title, skillTrackId: trackId, motivation: form.motivation || null, desiredOutcome: form.desiredOutcome || null,
      });
      await qc.invalidateQueries({ queryKey: ['skills'] });
      toast.success('Goal created. Next: build your roadmap.');
      navigate(`/app/skills/goals/${goal.id}`);
    } catch (e) {
      if (e instanceof ApiError) setErrors(e.fieldErrors);
      toast.error(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  const body = (
    <Card>
      <GoalFields form={{ ...form, title }} set={(p) => { if (p.title !== undefined) setTouched(true); setForm({ ...form, title, ...p }); }} errors={errors} />
      <div className="row" style={{ marginTop: 'var(--space-4)' }}><Button onClick={submit} loading={saving}>Create goal</Button></div>
    </Card>
  );

  return (
    <div className="page stack">
      <Crumb><Link to={trackId ? `/app/skills/tracks/${trackId}` : '/app/skills'}><ArrowLeft size={16} aria-hidden="true" />Back</Link></Crumb>
      <header className="page-header">
        <h1>New skill goal</h1>
        <p>{trackId ? 'You’re starting from a ready-made learning path. You can change its topics later.' : 'Your own subject: you’ll add the topics after this step.'}</p>
      </header>
      {trackId ? <Loadable query={track}>{(t) => <><p className="item-meta">Learning path: {t.track.title} · {t.concepts.length} topics</p>{body}</>}</Loadable> : body}
    </div>
  );
}
