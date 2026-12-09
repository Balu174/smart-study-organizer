import { useState, type FormEvent } from 'react';
import { useMutation } from '@tanstack/react-query';
import { Button, TextField, toast } from '@/design-system/components';
import { endpoints } from '@/lib/api/endpoints';
import { ApiError, errorMessage } from '@/lib/api/errors';

/** `onChanged` runs after a successful change (the forced-change screen uses it to continue into the app). */
export function SecuritySection({ onChanged, currentLabel = 'Current password' }: { onChanged?: () => void; currentLabel?: string } = {}) {
  const [currentPassword, setCurrent] = useState('');
  const [newPassword, setNew] = useState('');
  const [confirm, setConfirm] = useState('');
  const [mismatch, setMismatch] = useState<string>();
  const change = useMutation({
    mutationFn: endpoints.me.changePassword,
    onSuccess: () => {
      setCurrent('');
      setNew('');
      setConfirm('');
      toast.success('Password changed');
      onChanged?.();
    },
  });
  const fe = change.error instanceof ApiError ? change.error.fieldErrors : {};
  const onSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (newPassword !== confirm) {
      setMismatch('The two new passwords do not match.');
      return;
    }
    setMismatch(undefined);
    change.mutate({ currentPassword, newPassword });
  };
  const newError = fe.newPassword ?? fe.password;
  return (
    <form className="stack" onSubmit={onSubmit} noValidate style={{ maxWidth: 480 }}>
      <h2 className="card-title">Change password</h2>
      <TextField label={currentLabel} type="password" autoComplete="current-password" value={currentPassword}
        onChange={(e) => setCurrent(e.target.value)} error={fe.currentPassword} />
      <TextField label="New password" type="password" autoComplete="new-password" value={newPassword} maxLength={128}
        hint="At least 8 characters." onChange={(e) => setNew(e.target.value)} error={newError} />
      <TextField label="Repeat new password" type="password" autoComplete="new-password" value={confirm}
        onChange={(e) => setConfirm(e.target.value)} error={mismatch} />
      {change.isError && !Object.keys(fe).length && <p className="field-error" role="alert">{errorMessage(change.error)}</p>}
      <div><Button type="submit" loading={change.isPending}>Change password</Button></div>
    </form>
  );
}
