import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router';
import { Card, ErrorState, Skeleton } from '@/design-system/components';
import { endpoints } from '@/lib/api/endpoints';
import { errorMessage } from '@/lib/api/errors';
import { queryKeys } from '@/lib/queryClient';
import { ConnectionsView } from '../settings/ConnectionsSection';

export default function HelpPage() {
  const q = useQuery({ queryKey: queryKeys.systemStatus, queryFn: endpoints.system.status });
  return (
    <div className="page stack" style={{ gap: 'var(--space-6)' }}>
      <header className="page-header"><h1>Help and status</h1><p>How the app works, and whether its parts are connected.</p></header>
      <div className="grid-2">
        <Card>
          <h2 className="card-title">How it works</h2>
          <ul className="stack-sm" style={{ paddingLeft: 20, margin: 0 }}>
            <li><strong>College Learning</strong> organises your syllabus, exams and an exam plan.</li>
            <li><strong>My Skills</strong> is for anything you want to learn on your own.</li>
            <li>The <strong>dashboard</strong> suggests one clear next step and explains why.</li>
            <li>Progress only moves when you <em>show</em> understanding in practice — not just by opening a lesson.</li>
            <li>Anything AI-made is labelled, and academic facts show where they came from.</li>
          </ul>
        </Card>
        <Card>
          <h2 className="card-title">Connection status</h2>
          {q.isPending ? <Skeleton height={180} /> : q.isError ? <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} /> : <ConnectionsView status={q.data} />}
        </Card>
      </div>
      <p className="muted">Looking for something that is not here yet? See <Link to="/app/coming-later">what is coming later</Link>.</p>
    </div>
  );
}
