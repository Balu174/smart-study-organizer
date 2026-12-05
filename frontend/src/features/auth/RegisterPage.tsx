import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router';
import { Alert, Button, Card, Checkbox, SelectField, TextField } from '@/design-system/components';
import { detectTimezone, timezoneOptions, useRegister } from '@/lib/auth';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { PublicLayout } from '../public/PublicLayout';

export default function RegisterPage() {
  const register = useRegister();
  const navigate = useNavigate();
  const [form, setForm] = useState({ displayName: '', email: '', password: '', ageConfirmed18Plus: false, acceptPrivacyNotice: false });
  const [clientErrors, setClientErrors] = useState<Record<string, string>>({});
  const [timezone, setTimezone] = useState(detectTimezone);
  const [zones] = useState(() => timezoneOptions(timezone));
  const set = <K extends keyof typeof form>(k: K, v: (typeof form)[K]) => setForm((f) => ({ ...f, [k]: v }));

  const onSubmit = async (e: FormEvent) => {
    e.preventDefault();
    const m: Record<string, string> = {};
    if (!form.displayName.trim()) m.displayName = 'Tell us what to call you.';
    if (!form.email.trim()) m.email = 'Enter your email address.';
    if (form.password.length < 8) m.password = 'Password must be at least 8 characters.';
    if (!form.ageConfirmed18Plus) m.ageConfirmed18Plus = 'You must be 18 or older to use this app.';
    if (!form.acceptPrivacyNotice) m.acceptPrivacyNotice = 'Please read and accept the privacy notice.';
    setClientErrors(m);
    if (Object.keys(m).length) return;
    try {
      await register.mutateAsync({ ...form, email: form.email.trim(), displayName: form.displayName.trim(), timezone });
      navigate('/app/onboarding', { replace: true });
    } catch {
      /* shown below */
    }
  };

  const err = register.error;
  const serverField = err instanceof ApiError ? err.fieldErrors : {};
  const errors: Record<string, string> = { ...serverField, ...clientErrors };
  if (err instanceof ApiError && err.code === 'EMAIL_TAKEN') errors.email = err.message;
  const showBanner = err && !Object.keys(errors).length;

  return (
    <PublicLayout actions={<Link to="/login">Sign in</Link>}>
      <Card className="auth-card">
        <h1 style={{ fontSize: 'var(--text-2xl)' }}>Create your account</h1>
        <p className="muted">It takes a minute. You can change everything later.</p>
        <form className="stack" onSubmit={onSubmit} noValidate>
          {showBanner && <Alert tone="error" role="alert">{errorMessage(err)}</Alert>}
          <TextField label="What should we call you?" autoComplete="nickname" maxLength={60} value={form.displayName}
            onChange={(e) => set('displayName', e.target.value)} error={errors.displayName} required />
          <TextField label="Email" type="email" autoComplete="email" value={form.email}
            onChange={(e) => set('email', e.target.value)} error={errors.email} required />
          <TextField label="Password" type="password" autoComplete="new-password" value={form.password}
            hint="At least 8 characters. A short sentence you will remember works well." maxLength={128}
            onChange={(e) => set('password', e.target.value)} error={errors.password} required />
          <SelectField label="Timezone" hint="Detected from this device. Used for your daily plan and exam countdowns."
            value={timezone} onChange={(e) => setTimezone(e.target.value)} options={zones} error={errors.timezone} />
          <Checkbox label="I am 18 years or older." checked={form.ageConfirmed18Plus}
            onChange={(e) => set('ageConfirmed18Plus', e.target.checked)} error={errors.ageConfirmed18Plus} />
          <Checkbox
            label={<>I have read and accept the <Link to="/privacy" target="_blank" rel="noopener">privacy notice</Link>.</>}
            checked={form.acceptPrivacyNotice}
            onChange={(e) => set('acceptPrivacyNotice', e.target.checked)} error={errors.acceptPrivacyNotice} />
          <Button type="submit" block size="lg" loading={register.isPending}>Create account</Button>
        </form>
      </Card>
    </PublicLayout>
  );
}
