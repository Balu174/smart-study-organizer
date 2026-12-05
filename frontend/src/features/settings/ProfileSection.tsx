import { useState, type FormEvent } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Button, SelectField, TextField, toast } from '@/design-system/components';
import { endpoints } from '@/lib/api/endpoints';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { queryKeys } from '@/lib/queryClient';
import { timezoneOptions } from '@/lib/auth';
import type { User } from '@/lib/api/types';

export function ProfileSection({ user }: { user: User }) {
  const qc = useQueryClient();
  const [displayName, setDisplayName] = useState(user.displayName);
  const [timezone, setTimezone] = useState(user.timezone);
  const [zones] = useState(() => timezoneOptions(user.timezone));
  const save = useMutation({
    mutationFn: endpoints.me.updateProfile,
    onSuccess: (u) => {
      qc.setQueryData(queryKeys.me, u);
      qc.invalidateQueries({ queryKey: queryKeys.dashboard });
      toast.success('Profile saved');
    },
  });
  const fe = save.error instanceof ApiError ? save.error.fieldErrors : {};
  const onSubmit = (e: FormEvent) => {
    e.preventDefault();
    save.mutate({ displayName: displayName.trim(), timezone });
  };
  return (
    <form className="stack" onSubmit={onSubmit} noValidate style={{ maxWidth: 520 }}>
      <h2 className="card-title">Profile</h2>
      <TextField label="Display name" value={displayName} maxLength={60} onChange={(e) => setDisplayName(e.target.value)} error={fe.displayName} />
      <TextField label="Email" value={user.email} readOnly disabled hint="Your sign-in email cannot be changed yet." />
      <SelectField label="Timezone" value={timezone} onChange={(e) => setTimezone(e.target.value)} options={zones} error={fe.timezone}
        hint="Daily plans, streaks and exam countdowns use this timezone." />
      {save.isError && !Object.keys(fe).length && <p className="field-error" role="alert">{errorMessage(save.error)}</p>}
      <div><Button type="submit" loading={save.isPending}>Save profile</Button></div>
    </form>
  );
}
