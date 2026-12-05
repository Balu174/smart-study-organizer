import { useState } from 'react';
import { ChoiceGroup, Switch, toast } from '@/design-system/components';
import { useSavePreferences } from '@/lib/preferences';
import { applyAppearance } from '@/lib/theme';
import { errorMessage } from '@/lib/api/errors';
import type { Preferences, TextScale, ThemePreference } from '@/lib/api/types';

/**
 * Appearance changes are applied and saved immediately, so the student sees the effect right away.
 * Local state keeps the controls instant; a failed save puts everything back.
 */
export function AppearanceSection({ prefs }: { prefs: Preferences }) {
  const save = useSavePreferences();
  const [current, setCurrent] = useState(prefs);
  const update = async (patch: Partial<Preferences>) => {
    const before = current;
    const next = { ...current, ...patch };
    setCurrent(next);
    applyAppearance(next);
    try {
      await save.mutateAsync(next);
    } catch (e) {
      setCurrent(before);
      applyAppearance(before);
      toast.error(errorMessage(e));
    }
  };
  return (
    <div className="stack" style={{ maxWidth: 560 }}>
      <h2 className="card-title">Appearance</h2>
      <ChoiceGroup<ThemePreference> legend="Theme" name="theme" value={current.theme} onChange={(v) => update({ theme: v })}
        options={[{ value: 'LIGHT', label: 'Light' }, { value: 'DARK', label: 'Dark' }, { value: 'SYSTEM', label: 'Same as my device' }]} />
      <ChoiceGroup<TextScale> legend="Text size" name="scale" value={current.textScale} onChange={(v) => update({ textScale: v })}
        options={[{ value: 'SM', label: 'Smaller' }, { value: 'MD', label: 'Normal' }, { value: 'LG', label: 'Larger' }]} />
      <Switch label="Reduce motion" description="Turns off animations and transitions."
        checked={current.reducedMotion} onCheckedChange={(v) => update({ reducedMotion: v })} />
      <Switch label="Serif font for lessons" description="Some people find long reading easier with a serif font."
        checked={current.serifLessons} onCheckedChange={(v) => update({ serifLessons: v })} />
    </div>
  );
}
