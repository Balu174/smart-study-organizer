import type { CSSProperties, ReactNode } from 'react';
import { AlertTriangle, CheckCircle2, Info, XCircle, CloudOff } from 'lucide-react';
import clsx from 'clsx';
import { Button } from './Button';

export function Skeleton({ width = '100%', height = 16, style, className }: {
  width?: number | string;
  height?: number | string;
  style?: CSSProperties;
  className?: string;
}) {
  return <div className={clsx('skeleton', className)} style={{ width, height, ...style }} aria-hidden="true" />;
}

/** Shown while a page loads; announced politely to screen readers. */
export function PageSkeleton({ label = 'Loading…' }: { label?: string }) {
  return (
    <div className="page stack" role="status" aria-live="polite">
      <span className="visually-hidden">{label}</span>
      <Skeleton width="40%" height={32} />
      <Skeleton height={120} />
      <div className="grid-2">
        <Skeleton height={160} />
        <Skeleton height={160} />
      </div>
    </div>
  );
}

/** "Nothing here yet" — always explains what to do next. */
export function EmptyState({ icon, title, message, action }: {
  icon?: ReactNode;
  title: string;
  message: ReactNode;
  action?: ReactNode;
}) {
  return (
    <div className="state-box">
      {icon && <div className="state-icon" aria-hidden="true">{icon}</div>}
      <h3>{title}</h3>
      <p>{message}</p>
      {action}
    </div>
  );
}

/** Something failed: a plain message and a Retry button, never a stack trace. */
export function ErrorState({ title = 'Something went wrong', message, onRetry }: {
  title?: string;
  message?: ReactNode;
  onRetry?: () => void;
}) {
  return (
    <div className="state-box" role="alert">
      <div className="state-icon" aria-hidden="true"><CloudOff size={24} /></div>
      <h3>{title}</h3>
      <p>{message ?? 'We could not load this. Check your connection and try again.'}</p>
      {onRetry && <Button variant="secondary" onClick={onRetry}>Try again</Button>}
    </div>
  );
}

const ALERT_ICONS = { info: Info, success: CheckCircle2, attention: AlertTriangle, error: XCircle };

export function Alert({ tone = 'info', title, children, role }: {
  tone?: keyof typeof ALERT_ICONS;
  title?: ReactNode;
  children?: ReactNode;
  role?: 'alert' | 'status';
}) {
  const Icon = ALERT_ICONS[tone];
  return (
    <div className={clsx('alert', `tone-${tone}`)} role={role}>
      <Icon size={18} aria-hidden="true" />
      <div>
        {title && <strong style={{ display: 'block', color: 'var(--color-text)' }}>{title}</strong>}
        {children && <div className="alert-body">{children}</div>}
      </div>
    </div>
  );
}
