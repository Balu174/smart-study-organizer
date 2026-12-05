import { useState, type FormEvent } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AVATAR_PRESETS, Button, ChoiceGroup, CompanionAvatar, ErrorState, Skeleton, Switch, TextField, toast,
} from '@/design-system/components';
import { endpoints } from '@/lib/api/endpoints';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { queryKeys } from '@/lib/queryClient';
import type { CompanionSettings, Personality } from '@/lib/api/types';

const PERSONALITIES: { value: Personality; label: string; description: string }[] = [
  { value: 'FRIENDLY_COMPANION', label: 'Friendly companion', description: 'Warm and encouraging.' },
  { value: 'PROFESSIONAL_TUTOR', label: 'Professional tutor', description: 'Clear, structured and calm.' },
  { value: 'MOTIVATIONAL_COACH', label: 'Motivational coach', description: 'Energetic, celebrates progress.' },
  { value: 'STRICT_SUPPORTIVE_MENTOR', label: 'Strict but supportive', description: 'Direct, keeps you accountable.' },
  { value: 'BEGINNER_FRIENDLY_TEACHER', label: 'Beginner-friendly teacher', description: 'Patient, no jargon.' },
  { value: 'CURIOUS_EXPLORER', label: 'Curious explorer', description: 'Asks questions, connects ideas.' },
];

const COLOURS = ['blue', 'indigo', 'teal', 'sage', 'amber', 'rose'] as const;
const COLOUR_HEX: Record<(typeof COLOURS)[number], string> = {
  blue: '#3557D6', indigo: '#4C4FD8', teal: '#0E8A7E', sage: '#2F9E6E', amber: '#C47A12', rose: '#B5475A',
};

function CompanionForm({ initial }: { initial: CompanionSettings }) {
  const qc = useQueryClient();
  const [s, setS] = useState(initial);
  const set = <K extends keyof CompanionSettings>(k: K, v: CompanionSettings[K]) => setS((x) => ({ ...x, [k]: v }));
  const save = useMutation({
    mutationFn: endpoints.companion.updateSettings,
    onSuccess: (saved) => {
      qc.setQueryData(queryKeys.companion, saved);
      toast.success(`${saved.assistantName} is updated`);
    },
  });
  const fe = save.error instanceof ApiError ? save.error.fieldErrors : {};
  const onSubmit = (e: FormEvent) => {
    e.preventDefault();
    save.mutate({ ...s, assistantName: s.assistantName.trim() });
  };

  return (
    <form className="stack" onSubmit={onSubmit} noValidate style={{ maxWidth: 680 }}>
      <div className="row" style={{ gap: 'var(--space-4)' }}>
        <CompanionAvatar preset={s.avatarPreset} size={64} name={s.assistantName} />
        <div>
          <h2 className="card-title" style={{ margin: 0 }}>{s.assistantName || 'Your companion'}</h2>
          <span className="muted text-sm">Personality changes the tone only — never accuracy or safety.</span>
        </div>
      </div>
      <TextField label="Name" maxLength={30} value={s.assistantName} onChange={(e) => set('assistantName', e.target.value)} error={fe.assistantName} />
      <ChoiceGroup legend="Avatar" name="avatar" value={s.avatarPreset} onChange={(v) => set('avatarPreset', v)}
        options={AVATAR_PRESETS.map((a) => ({
          value: a,
          label: <span className="row" style={{ gap: 8 }}><CompanionAvatar preset={a} size={28} /><span style={{ textTransform: 'capitalize' }}>{a}</span></span>,
        }))} />
      <ChoiceGroup legend="Colour" name="colour" value={s.colorTheme} onChange={(v) => set('colorTheme', v)}
        options={COLOURS.map((c) => ({
          value: c,
          label: <span className="row" style={{ gap: 8 }}><span aria-hidden="true" style={{ width: 16, height: 16, borderRadius: 999, background: COLOUR_HEX[c] }} /><span style={{ textTransform: 'capitalize' }}>{c}</span></span>,
        }))} />
      <ChoiceGroup<Personality> legend="Personality" name="personality" variant="card" value={s.personality}
        onChange={(v) => set('personality', v)} options={PERSONALITIES} />
      <ChoiceGroup legend="Answer length" name="length" value={s.communicationStyle.length}
        onChange={(v) => set('communicationStyle', { ...s.communicationStyle, length: v })}
        options={[{ value: 'CONCISE', label: 'Short' }, { value: 'BALANCED', label: 'Balanced' }, { value: 'DETAILED', label: 'Detailed' }]} />
      <ChoiceGroup legend="Tone" name="tone" value={s.communicationStyle.tone}
        onChange={(v) => set('communicationStyle', { ...s.communicationStyle, tone: v })}
        options={[{ value: 'CASUAL', label: 'Casual' }, { value: 'NEUTRAL', label: 'Neutral' }, { value: 'FORMAL', label: 'Formal' }]} />
      <Switch label="Use emoji" checked={s.communicationStyle.emoji}
        onCheckedChange={(v) => set('communicationStyle', { ...s.communicationStyle, emoji: v })} />
      <ChoiceGroup legend="Where the companion button sits" name="position" value={s.position} onChange={(v) => set('position', v)}
        options={[{ value: 'BOTTOM_RIGHT', label: 'Bottom right' }, { value: 'BOTTOM_LEFT', label: 'Bottom left' }, { value: 'SIDE_PANEL', label: 'Side panel' }]} />
      <Switch label="Show the companion button" checked={s.visible} onCheckedChange={(v) => set('visible', v)}
        description="The companion chat itself arrives in a later update; these settings are saved for it now." />
      {save.isError && !Object.keys(fe).length && <p className="field-error" role="alert">{errorMessage(save.error)}</p>}
      <div><Button type="submit" loading={save.isPending}>Save companion</Button></div>
    </form>
  );
}

export function CompanionSection() {
  const q = useQuery({ queryKey: queryKeys.companion, queryFn: endpoints.companion.settings });
  if (q.isPending) return <Skeleton height={240} />;
  if (q.isError) return <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} />;
  return <CompanionForm initial={q.data} />;
}
