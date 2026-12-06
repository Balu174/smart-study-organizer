import { Link } from 'react-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Sprout } from 'lucide-react';
import { Alert, Badge, Button, Card, toast } from '@/design-system/components';
import { api } from '@/lib/api/client';
import { errorMessage } from '@/lib/api/errors';

interface Connection { id: string; source: 'CURATED' | 'AI_SUGGESTED'; relation: string; rationale: string; trackId: string; trackTitle: string }

const RELATION: Record<string, string> = { APPLIES: 'Puts this into practice', RELATED: 'Related', BUILDS_ON: 'Builds on this' };

/** "Connect your learning": optional pointers from a college subject to skill tracks. They never change progress in either section. */
export function ConnectionsCard({ subjectId }: { subjectId: string }) {
  const qc = useQueryClient();
  const key = ['connections', subjectId];
  const list = useQuery({ queryKey: key, queryFn: () => api.get<Connection[]>('/api/connections', { params: { subjectId } }) });
  const suggest = useMutation({
    mutationFn: () => api.post<Connection[]>('/api/connections/suggest', { subjectId }),
    onSuccess: (data) => qc.setQueryData(key, data),
    onError: (e) => toast.error(errorMessage(e)),
  });
  const dismiss = useMutation({
    mutationFn: (id: string) => api.delete<void>(`/api/connections/${id}`),
    onSuccess: () => qc.invalidateQueries({ queryKey: key }),
    onError: (e) => toast.error(errorMessage(e)),
  });
  if (list.isPending || list.isError) return null;   // optional extra: stays out of the way while loading or on error
  return (
    <Card section="skills" aria-label="Connect your learning">
      <div className="row-between">
        <h2 className="card-title" style={{ margin: 0 }}><Sprout size={18} aria-hidden="true" /> Connect your learning</h2>
        <Button variant="secondary" size="sm" loading={suggest.isPending} onClick={() => suggest.mutate()}>Suggest more (AI)</Button>
      </div>
      <p className="muted text-sm">Optional ideas for skills that go well with this subject. Your college and skill progress stay separate.</p>
      {list.data.length === 0 ? <p className="muted">No connections for this subject yet.</p> : (
        <ul className="stack-sm" style={{ listStyle: 'none', padding: 0, margin: 0 }}>
          {list.data.map((c) => (
            <li key={c.id} className="row-between">
              <div>
                <Link to={`/app/skills/tracks/${c.trackId}`}><strong>{c.trackTitle}</strong></Link>{' '}
                <Badge tone={c.source === 'AI_SUGGESTED' ? 'attention' : 'neutral'}>{c.source === 'AI_SUGGESTED' ? 'AI suggestion' : 'Curated'}</Badge>
                <div className="item-meta">{RELATION[c.relation] ?? c.relation}: {c.rationale}</div>
              </div>
              {c.source === 'AI_SUGGESTED' && <Button variant="ghost" size="sm" onClick={() => dismiss.mutate(c.id)}>Dismiss</Button>}
            </li>
          ))}
        </ul>
      )}
      {suggest.isError && <Alert tone="info" title="AI suggestions are not available">{errorMessage(suggest.error)}</Alert>}
    </Card>
  );
}
