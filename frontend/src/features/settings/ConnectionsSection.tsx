import { useQuery } from '@tanstack/react-query';
import { Badge, ErrorState, Skeleton } from '@/design-system/components';
import { endpoints } from '@/lib/api/endpoints';
import { errorMessage } from '@/lib/api/errors';
import { queryKeys } from '@/lib/queryClient';
import type { SystemStatus } from '@/lib/api/types';

const GOOD = new Set(['UP', 'CONFIGURED', 'WRITABLE']);

function StatusRow({ name, status, explain }: { name: string; status: string; explain: string }) {
  const good = GOOD.has(status);
  const label = status === 'NOT_CONFIGURED' ? 'Not connected' : status === 'NOT_WRITABLE' ? 'Not writable' : good ? 'Working' : 'Unavailable';
  return (
    <li className="row-between" style={{ padding: 'var(--space-3) 0', borderBottom: '1px solid var(--color-border)' }}>
      <span><strong>{name}</strong><div className="muted text-sm">{explain}</div></span>
      <Badge tone={good ? 'success' : status === 'NOT_CONFIGURED' ? 'neutral' : 'error'}>{label}</Badge>
    </li>
  );
}

/** Read-only view of GET /api/system/status. Shared by Settings › Connections and the Help page. */
export function ConnectionsView({ status }: { status: SystemStatus }) {
  return (
    <ul style={{ listStyle: 'none', padding: 0, margin: 0 }}>
      <StatusRow name="Database" status={status.database.status} explain="Stores your account and learning progress." />
      <StatusRow name="AI provider" status={status.ai.status}
        explain={status.ai.status === 'CONFIGURED' ? 'AI tutor and companion features can be used.' : 'AI features are off. Everything else works; the README explains how to connect an AI provider.'} />
      <StatusRow name="Code runner" status={status.codeRunner.status}
        explain={status.codeRunner.status === 'CONFIGURED' ? 'Programming exercises can run code.' : 'Running code is off; programming exercises will be checked without running.'} />
      <StatusRow name="File storage" status={status.storage.status} explain="Where uploaded documents are kept." />
      {status.demoData && <li className="muted text-sm" style={{ paddingTop: 'var(--space-3)' }}>Demo data is loaded on this installation (clearly labelled SAMPLE DATA).</li>}
    </ul>
  );
}

export function ConnectionsSection() {
  const q = useQuery({ queryKey: queryKeys.systemStatus, queryFn: endpoints.system.status });
  return (
    <div className="stack" style={{ maxWidth: 640 }}>
      <h2 className="card-title">Connections</h2>
      <p className="muted" style={{ margin: 0 }}>These are set up by whoever runs this app (in its .env file), not in the browser.</p>
      {q.isPending ? <Skeleton height={200} /> : q.isError ? <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} /> : <ConnectionsView status={q.data} />}
    </div>
  );
}
