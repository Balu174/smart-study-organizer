import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ExternalLink, Flag, Search, ThumbsDown, ThumbsUp } from 'lucide-react';
import { Alert, Badge, Button, EmptyState, ErrorState, Skeleton, toast } from '@/design-system/components';
import { errorMessage } from '@/lib/api/errors';
import { reportApi, resourcesApi, typeLabel, type Recommendation } from '@/lib/api/motivation';

/** "Why this?" — the reasons are written by the server in plain language. */
function Card({ rec, onChanged }: { rec: Recommendation; onChanged: () => void }) {
  const r = rec.resource;
  const rate = useMutation({
    mutationFn: (helpful: boolean) => resourcesApi.feedback(r.id, { helpful }),
    onSuccess: () => { toast.success('Thanks — this helps order the list.'); onChanged(); },
    onError: (e) => toast.error(errorMessage(e)),
  });
  const report = useMutation({
    mutationFn: () => reportApi.report({ targetType: 'RESOURCE', targetId: r.id, reason: 'This resource has a problem (broken link or wrong topic)' }),
    onSuccess: (d) => toast.success(d.message),
    onError: (e) => toast.error(errorMessage(e)),
  });
  return (
    <li className="resource-card">
      <div className="row-between">
        <strong>{r.title}</strong>
        <span className="row" style={{ gap: 6 }}>
          <Badge>{typeLabel(r.resourceType)}</Badge>
          {r.curated ? <Badge tone="info">Curated</Badge> : <Badge tone="skills">Yours</Badge>}
          {r.curated && r.reviewStatus !== 'REVIEWED' && <Badge tone="attention">Not yet reviewed</Badge>}
        </span>
      </div>
      {r.providerName && <div className="item-meta">{r.providerName}</div>}
      {r.description && <p style={{ margin: 0 }}>{r.description}</p>}
      <p className="item-meta" style={{ margin: 0 }}><strong>Why this?</strong> {rec.why.join(' · ')}</p>
      <div className="row" style={{ gap: 8 }}>
        {r.url && <a href={r.url} target="_blank" rel="noopener noreferrer" className="row" style={{ gap: 4 }}>Open <ExternalLink size={14} aria-hidden="true" /><span className="visually-hidden"> (opens in a new tab)</span></a>}
        <Button size="sm" variant={r.myHelpful === true ? 'primary' : 'secondary'} aria-pressed={r.myHelpful === true} loading={rate.isPending}
          icon={<ThumbsUp size={14} aria-hidden="true" />} onClick={() => rate.mutate(true)}>Helpful</Button>
        <Button size="sm" variant={r.myHelpful === false ? 'primary' : 'secondary'} aria-pressed={r.myHelpful === false} loading={rate.isPending}
          icon={<ThumbsDown size={14} aria-hidden="true" />} onClick={() => rate.mutate(false)}>Not helpful</Button>
        {r.curated && <Button size="sm" variant="ghost" loading={report.isPending} icon={<Flag size={14} aria-hidden="true" />} onClick={() => report.mutate()}>Report a problem</Button>}
      </div>
    </li>
  );
}

/** Recommended and linked resources for one topic or goal. The lesson and practice stay primary; this supplements them. */
export function RecommendedResources({ conceptId, goalId }: { conceptId?: string; goalId?: string }) {
  const qc = useQueryClient();
  const key = ['resource-recs', conceptId ?? null, goalId ?? null];
  const q = useQuery({ queryKey: key, queryFn: () => resourcesApi.recommendations({ conceptId, goalId }) });
  if (q.isPending) return <Skeleton height={60} />;
  if (q.isError) return <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} />;
  const { items, searchSuggestions } = q.data;
  return (
    <div className="stack">
      {items.length === 0 ? (
        <EmptyState title="No resources linked yet" message="Add your own on the Resources page and link them to this topic, and they will show up here with the reason they match." />
      ) : (
        <ul className="resource-list">{items.map((i) => <Card key={i.resource.id} rec={i} onChanged={() => qc.invalidateQueries({ queryKey: key })} />)}</ul>
      )}
      {searchSuggestions.length > 0 && (
        <Alert tone="info" title="Search ideas (not verified resources)">
          <ul style={{ margin: 0, paddingLeft: '1.2em' }}>
            {searchSuggestions.map((s) => (
              <li key={s.query}>
                <a href={s.searchUrl} target="_blank" rel="noopener noreferrer"><Search size={12} aria-hidden="true" /> Search: “{s.query}”<span className="visually-hidden"> (opens in a new tab)</span></a>
                {s.why ? <span className="item-meta"> — {s.why}</span> : null}
              </li>
            ))}
          </ul>
          <p className="item-meta" style={{ marginBottom: 0 }}>These are search suggestions from the AI, not checked pages. Look at the results yourself.</p>
        </Alert>
      )}
    </div>
  );
}
