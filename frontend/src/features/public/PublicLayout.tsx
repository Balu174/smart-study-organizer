import type { ReactNode } from 'react';
import { Link } from 'react-router';

export function PublicLayout({ children, actions }: { children: ReactNode; actions?: ReactNode }) {
  return (
    <div className="public-shell">
      <a href="#main" className="skip-link">Skip to content</a>
      <header className="public-header">
        <Link to="/" className="brand" style={{ padding: 0, display: 'flex', alignItems: 'center', gap: 8, fontWeight: 600, color: 'var(--color-text)', textDecoration: 'none' }}>
          <img src="/favicon.svg" alt="" width={28} height={28} />
          Smart Study
        </Link>
        <div className="row">{actions}</div>
      </header>
      <main id="main" tabIndex={-1} style={{ flex: 1 }}>{children}</main>
      <footer className="muted text-sm" style={{ textAlign: 'center', padding: 'var(--space-6)' }}>
        <Link to="/privacy">Privacy notice</Link>
      </footer>
    </div>
  );
}
