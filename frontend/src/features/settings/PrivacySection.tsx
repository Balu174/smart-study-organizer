import { useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { Download } from 'lucide-react';
import { Alert, Button, Dialog, TextField, toast } from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { accountApi } from '@/lib/api/motivation';
import { queryKeys } from '@/lib/queryClient';

function DeleteDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (o: boolean) => void }) {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string>();
  const del = useMutation({
    mutationFn: () => accountApi.deleteAccount(password),
    onSuccess: () => {
      qc.clear();
      qc.setQueryData(queryKeys.me, null);
      toast.success('Your account and data have been deleted.');
      navigate('/', { replace: true });
    },
    onError: (e) => setError(e instanceof ApiError && e.fieldErrors.password ? e.fieldErrors.password : errorMessage(e)),
  });
  return (
    <Dialog open={open} onOpenChange={onOpenChange} title="Delete my account"
      description="This permanently removes your account, learning data and uploaded files. It cannot be undone.">
      <form className="stack" onSubmit={(e) => { e.preventDefault(); setError(undefined); del.mutate(); }} noValidate>
        <Alert tone="attention">Download your data first if you want a copy.</Alert>
        <TextField label="Confirm with your password" type="password" autoComplete="current-password" value={password}
          onChange={(e) => setPassword(e.target.value)} error={error} required />
        <div className="row">
          <Button type="submit" variant="danger" loading={del.isPending} disabled={!password}>Delete everything</Button>
          <Button variant="ghost" onClick={() => onOpenChange(false)}>Keep my account</Button>
        </div>
      </form>
    </Dialog>
  );
}

export function PrivacySection() {
  const [open, setOpen] = useState(false);
  return (
    <div className="stack" style={{ maxWidth: 640 }}>
      <h2 className="card-title">Data and privacy</h2>
      <p>
        Read the <Link to="/privacy">privacy notice</Link> you accepted when you signed up. It explains what is stored and
        what is sent to an AI provider (only when one is connected).
      </p>
      <div className="row-between">
        <span><strong>Download my data</strong><div className="muted text-sm">A zip file with everything you have created, as readable JSON plus your uploaded files.</div></span>
        <a className="btn btn-secondary" href={accountApi.exportUrl} download><Download size={16} aria-hidden="true" /> Download</a>
      </div>
      <div className="row-between">
        <span><strong>Delete my account</strong><div className="muted text-sm">Removes your account, learning data and uploaded files.</div></span>
        <Button variant="danger" onClick={() => setOpen(true)}>Delete…</Button>
      </div>
      <DeleteDialog open={open} onOpenChange={setOpen} />
    </div>
  );
}
