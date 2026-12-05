import { useState, type FormEvent } from 'react';
import { Button, ChoiceGroup, Switch, TextField, toast } from '@/design-system/components';
import { useSavePreferences } from '@/lib/preferences';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { DAYS, type DayOfWeek, type ExplanationStyle, type Preferences } from '@/lib/api/types';

const DAY_LABEL: Record<DayOfWeek, string> = {
  MONDAY: 'Monday', TUESDAY: 'Tuesday', WEDNESDAY: 'Wednesday', THURSDAY: 'Thursday', FRIDAY: 'Friday',
  SATURDAY: 'Saturday', SUNDAY: 'Sunday',
};

/** Learning preferences: time per weekday, rest days, style, visuals, balance, reminders. */
export function StudySection({ prefs }: { prefs: Preferences }) {
  const save = useSavePreferences();
  const [p, setP] = useState<Preferences>(prefs);
  const [restError, setRestError] = useState<string>();
  const set = <K extends keyof Preferences>(k: K, v: Preferences[K]) => setP((x) => ({ ...x, [k]: v }));

  const minutesFor = (d: DayOfWeek) => p.weekdayMinutes?.[d] ?? p.dailyStudyMinutes;
  const setDayMinutes = (d: DayOfWeek, v: string) => {
    const n = Math.max(0, Math.min(600, Number(v) || 0));
    set('weekdayMinutes', { ...(p.weekdayMinutes ?? {}), [d]: n });
  };
  const toggleRest = (d: DayOfWeek) => {
    if (p.restDays.includes(d)) {
      set('restDays', p.restDays.filter((x) => x !== d));
      setRestError(undefined);
    } else if (p.restDays.length >= 2) {
      setRestError('You can choose up to 2 rest days a week.');
    } else {
      set('restDays', [...p.restDays, d]);
    }
  };

  const onSubmit = async (e: FormEvent) => {
    e.preventDefault();
    try {
      await save.mutateAsync(p);
      toast.success('Learning preferences saved');
    } catch {
      /* shown below */
    }
  };
  const fe = save.error instanceof ApiError ? save.error.fieldErrors : {};

  return (
    <form className="stack" onSubmit={onSubmit} noValidate style={{ maxWidth: 640 }}>
      <h2 className="card-title">Learning preferences</h2>
      <TextField label="Usual study time per day (minutes)" type="number" min={5} max={600} inputMode="numeric"
        value={p.dailyStudyMinutes} onChange={(e) => set('dailyStudyMinutes', Number(e.target.value))} error={fe.dailyStudyMinutes} />

      <fieldset className="stack-sm" style={{ border: 0, padding: 0, margin: 0 }}>
        <legend className="field-label" style={{ marginBottom: 8 }}>Time per weekday and rest days</legend>
        {DAYS.map((d) => {
          const rest = p.restDays.includes(d);
          return (
            <div key={d} className="row" style={{ gap: 'var(--space-3)' }}>
              <span style={{ width: 100 }}>{DAY_LABEL[d]}</span>
              <input className="input" style={{ width: 110 }} type="number" min={0} max={600} inputMode="numeric"
                aria-label={`${DAY_LABEL[d]} minutes`} value={rest ? 0 : minutesFor(d)} disabled={rest}
                onChange={(e) => setDayMinutes(d, e.target.value)} />
              <label className="checkbox" style={{ alignItems: 'center' }}>
                <input type="checkbox" checked={rest} onChange={() => toggleRest(d)} />
                <span>Rest day</span>
              </label>
            </div>
          );
        })}
        {(restError || fe.restDays) && <span className="field-error" role="alert">{restError ?? fe.restDays}</span>}
      </fieldset>

      <ChoiceGroup<ExplanationStyle> legend="Explanation style" name="style" value={p.explanationStyle}
        onChange={(v) => set('explanationStyle', v)}
        options={[{ value: 'SIMPLE', label: 'Simple' }, { value: 'BALANCED', label: 'Balanced' }, { value: 'DETAILED', label: 'Detailed' }]} />
      <Switch label="Show me visuals and diagrams" checked={p.prefersVisuals} onCheckedChange={(v) => set('prefersVisuals', v)} />

      <div className="field">
        <label className="field-label" htmlFor="balance">College and skills balance: {p.sectionBalance}% College · {100 - p.sectionBalance}% Skills</label>
        <input id="balance" type="range" min={0} max={100} step={5} value={p.sectionBalance}
          onChange={(e) => set('sectionBalance', Number(e.target.value))} style={{ accentColor: 'var(--color-primary)', minHeight: 44 }} />
        <span className="field-hint">Before exams, College automatically gets priority.</span>
      </div>
      <Switch label="Pause skill suggestions" checked={p.skillsPaused} onCheckedChange={(v) => set('skillsPaused', v)} />

      <h3 style={{ marginTop: 'var(--space-4)' }}>Reminders</h3>
      <Switch label="In-app reminders" description="Shown inside the app only. Push and email reminders are coming later."
        checked={p.remindersEnabled} onCheckedChange={(v) => set('remindersEnabled', v)} />
      <div className="row">
        <TextField label="Quiet hours from" type="time" value={p.quietHours?.start ?? ''} error={fe['quietHours.start']}
          onChange={(e) => set('quietHours', { start: e.target.value || null, end: p.quietHours?.end ?? null })} />
        <TextField label="until" type="time" value={p.quietHours?.end ?? ''} error={fe['quietHours.end']}
          onChange={(e) => set('quietHours', { start: p.quietHours?.start ?? null, end: e.target.value || null })} />
      </div>

      {save.isError && !Object.keys(fe).length && <p className="field-error" role="alert">{errorMessage(save.error)}</p>}
      <div><Button type="submit" loading={save.isPending}>Save preferences</Button></div>
    </form>
  );
}
