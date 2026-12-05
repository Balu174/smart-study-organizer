import { useQuery } from '@tanstack/react-query';
import { Card, ComingLaterBadge, ErrorState, PageSkeleton } from '@/design-system/components';
import { endpoints } from '@/lib/api/endpoints';
import { errorMessage } from '@/lib/api/errors';
import { queryKeys } from '@/lib/queryClient';
import type { ComingLaterItem } from '@/lib/api/types';

/** The honest list of planned features. Nothing on this page is clickable or pretends to work. */
export default function ComingLaterPage() {
  const q = useQuery({ queryKey: queryKeys.comingLater, queryFn: endpoints.system.comingLater, staleTime: Infinity });
  if (q.isPending) return <PageSkeleton />;
  if (q.isError) return <div className="page"><ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} /></div>;
  const byArea = q.data.reduce<Record<string, ComingLaterItem[]>>((acc, i) => {
    (acc[i.area] ??= []).push(i);
    return acc;
  }, {});
  return (
    <div className="page stack" style={{ gap: 'var(--space-6)' }}>
      <header className="page-header">
        <h1>Coming later</h1>
        <p>Ideas we plan to build on top of what exists today. None of these work yet.</p>
      </header>
      {Object.entries(byArea).map(([area, items]) => (
        <section key={area} aria-labelledby={`area-${area}`} className="stack-sm">
          <h2 id={`area-${area}`} style={{ fontSize: 'var(--text-lg)' }}>{area}</h2>
          <div className="grid-2">
            {items.map((i) => (
              <Card key={i.title} as="article">
                <div className="row-between" style={{ alignItems: 'flex-start' }}>
                  <h3 style={{ fontSize: 'var(--text-md)' }}>{i.title}</h3>
                  <ComingLaterBadge />
                </div>
                <p className="muted text-sm">{i.description}</p>
                <p className="text-sm" style={{ margin: 0 }}><span className="muted">Builds on:</span> {i.buildsOn.join(' · ')}</p>
              </Card>
            ))}
          </div>
        </section>
      ))}
    </div>
  );
}
