import { useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router';
import { Alert, Button, Card } from '@/design-system/components';
import { useLogout } from '@/lib/auth';
import { queryKeys } from '@/lib/queryClient';
import { SecuritySection } from '@/features/settings/SecuritySection';

/**
 * Shown instead of the app while the account has a temporary password set by an administrator (R-05).
 * The student types the temporary password once more and chooses their own; then the app opens normally.
 */
export default function ForcedPasswordChange() {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const logout = useLogout();
  return (
    <main id="main" className="page stack" style={{ maxWidth: 560, margin: '0 auto', paddingTop: 'var(--space-6)' }}>
      <Card className="stack">
        <h1 style={{ fontSize: 'var(--text-2xl)' }}>Choose a new password</h1>
        <Alert tone="info">
          An administrator gave you a temporary password. Please choose your own password now — nobody else should know it.
        </Alert>
        <SecuritySection currentLabel="Temporary password" onChanged={() => qc.invalidateQueries({ queryKey: queryKeys.me })} />
        <div>
          <Button variant="ghost" loading={logout.isPending}
            onClick={async () => { await logout.mutateAsync().catch(() => undefined); navigate('/login', { replace: true }); }}>
            Sign out instead
          </Button>
        </div>
      </Card>
    </main>
  );
}
