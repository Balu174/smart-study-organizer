import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';
import { Alert, Button, Card, Checkbox, TextField } from '@/design-system/components';
import { useLogin } from '@/lib/auth';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { PublicLayout } from '../public/PublicLayout';

export default function LoginPage() {
  const login = useLogin();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [rememberMe, setRememberMe] = useState(false);
  const [missing, setMissing] = useState<Record<string, string>>({});

  const onSubmit = async (e: FormEvent) => {
    e.preventDefault();
    const m: Record<string, string> = {};
    if (!email.trim()) m.email = 'Enter your email address.';
    if (!password) m.password = 'Enter your password.';
    setMissing(m);
    if (Object.keys(m).length) return;
    try {
      const user = await login.mutateAsync({ email: email.trim(), password, rememberMe });
      const from = (location.state as { from?: string } | null)?.from;
      navigate(user.onboardingCompleted ? (from && from.startsWith('/app') ? from : '/app') : '/app/onboarding', { replace: true });
    } catch {
      /* shown below */
    }
  };

  const err = login.error;
  const fieldErrors = { ...(err instanceof ApiError ? err.fieldErrors : {}), ...missing };

  return (
    <PublicLayout actions={<Link to="/register">Create an account</Link>}>
      <Card className="auth-card">
        <h1 style={{ fontSize: 'var(--text-2xl)' }}>Welcome back</h1>
        <p className="muted">Sign in to continue learning.</p>
        <form className="stack" onSubmit={onSubmit} noValidate>
          {err && !Object.keys(fieldErrors).length && (
            <Alert tone="error" role="alert">{errorMessage(err)}</Alert>
          )}
          <TextField label="Email" type="email" autoComplete="email" value={email}
            onChange={(e) => setEmail(e.target.value)} error={fieldErrors.email} required />
          <TextField label="Password" type="password" autoComplete="current-password" value={password}
            onChange={(e) => setPassword(e.target.value)} error={fieldErrors.password} required />
          <Checkbox label="Keep me signed in for 30 days" checked={rememberMe} onChange={(e) => setRememberMe(e.target.checked)} />
          <Button type="submit" block size="lg" loading={login.isPending}>Sign in</Button>
          <p className="muted text-sm" style={{ margin: 0 }}>
            Forgot your password? Ask the administrator of this app to reset it. Self-service reset by email is coming later.
          </p>
        </form>
      </Card>
    </PublicLayout>
  );
}
