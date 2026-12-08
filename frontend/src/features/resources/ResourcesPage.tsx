import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ExternalLink, Link2, Pencil, Plus, Trash2 } from 'lucide-react';
import {
  Badge, Button, ButtonLink, Card, ChipMultiSelect, Dialog, EmptyState, ErrorState, PageSkeleton, SelectField, TextAreaField, TextField, toast,
} from '@/design-system/components';
import { api } from '@/lib/api/client';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { RESOURCE_TYPES, resourcesApi, typeLabel, type Resource, type ResourceInput } from '@/lib/api/motivation';
import '@/features/shared/pages.css';
import './resources.css';

const LEVELS = [['', 'Not set'], ['BEGINNER', 'Beginner'], ['INTERMEDIATE', 'Intermediate'], ['ADVANCED', 'Advanced']] as const;
const STYLES = [['VISUAL', 'Visual'], ['STEP_BY_STEP', 'Step by step'], ['EXAMPLES', 'Examples'], ['CONCISE', 'Concise'], ['THEORY', 'In depth']] as const;

interface Doc { id: string; originalFilename: string; docType: string }
interface Option { type: string; id: string; label: string }

function useLinkTargets() {
  return useQuery({
    queryKey: ['resource-link-targets'],
    queryFn: async (): Promise<Option[]> => {
      const out: Option[] = [];
      const goals = await api.get<{ id: string; title: string }[]>('/api/skills/goals').catch(() => []);
      goals.forEach((g) => out.push({ type: 'GOAL', id: g.id, label: `Goal: ${g.title}` }));
      const tracks = await api.get<{ id: string; title: string }[]>('/api/skills/tracks').catch(() => []);
      tracks.forEach((t) => out.push({ type: 'SKILL_TRACK', id: t.id, label: `Skill track: ${t.title}` }));
      const subjects = await api.get<{ id: string; name: string }[]>('/api/academic/subjects').catch(() => []);
      subjects.forEach((s) => out.push({ type: 'SUBJECT', id: s.id, label: `Subject: ${s.name}` }));
      return out;
    },
  });
}

function ResourceForm({ initial, onDone }: { initial?: Resource; onDone: () => void }) {
  const qc = useQueryClient();
  const docs = useQuery({ queryKey: ['docs-for-resources'], queryFn: () => api.get<Doc[]>('/api/academic/documents') });
  const [v, setV] = useState<ResourceInput>({
    resourceType: initial?.resourceType ?? 'WEBSITE', title: initial?.title ?? '', url: initial?.url ?? '', documentId: initial?.documentId ?? '',
    providerName: initial?.providerName ?? '', description: initial?.description ?? '', level: initial?.level ?? '', language: initial?.language ?? 'en',
    teachingStyle: initial?.teachingStyle ?? [],
  });
  const [errs, setErrs] = useState<Record<string, string>>({});
  const save = useMutation({
    mutationFn: () => {
      const body = { ...v, url: v.url || undefined, documentId: v.documentId || undefined, level: v.level || undefined };
      return initial ? resourcesApi.update(initial.id, body) : resourcesApi.create(body);
    },
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['resources'] }); toast.success('Saved.'); onDone(); },
    onError: (e) => { setErrs(e instanceof ApiError ? e.fieldErrors : {}); toast.error(errorMessage(e)); },
  });
  const set = <K extends keyof ResourceInput>(k: K, val: ResourceInput[K]) => setV((p) => ({ ...p, [k]: val }));
  return (
    <form className="stack" onSubmit={(e) => { e.preventDefault(); setErrs({}); save.mutate(); }} noValidate>
      <TextField label="Title" value={v.title} onChange={(e) => set('title', e.target.value)} error={errs.title} required maxLength={200} />
      <SelectField label="Type" value={v.resourceType} onChange={(e) => set('resourceType', e.target.value)} options={RESOURCE_TYPES.map(([k, l]) => ({ value: k, label: l }))} error={errs.resourceType} />
      <TextField label="Web address" hint="Starts with https://. Or choose an uploaded file below." value={v.url ?? ''} onChange={(e) => set('url', e.target.value)} error={errs.url} inputMode="url" />
      <SelectField label="Or an uploaded file" hint="Upload files on the College › Documents page first." value={v.documentId ?? ''} onChange={(e) => set('documentId', e.target.value)}
        options={[{ value: '', label: 'None' }, ...(docs.data ?? []).map((d) => ({ value: d.id, label: d.originalFilename }))]} />
      <TextField label="Where it comes from (optional)" value={v.providerName ?? ''} onChange={(e) => set('providerName', e.target.value)} maxLength={120} />
      <TextAreaField label="Notes (optional)" value={v.description ?? ''} onChange={(e) => set('description', e.target.value)} maxLength={2000} />
      <SelectField label="Level" value={v.level ?? ''} onChange={(e) => set('level', e.target.value)} options={LEVELS.map(([k, l]) => ({ value: k, label: l }))} error={errs.level} />
      <ChipMultiSelect legend="How it teaches (optional)" values={v.teachingStyle ?? []} onChange={(x) => set('teachingStyle', x)} options={STYLES.map(([k, l]) => ({ value: k, label: l }))} />
      <div className="row"><Button type="submit" loading={save.isPending}>{initial ? 'Save changes' : 'Add resource'}</Button><Button variant="ghost" onClick={onDone}>Cancel</Button></div>
    </form>
  );
}

function LinkEditor({ r }: { r: Resource }) {
  const qc = useQueryClient();
  const targets = useLinkTargets();
  const [pick, setPick] = useState('');
  const refresh = () => qc.invalidateQueries({ queryKey: ['resources'] });
  const add = useMutation({
    mutationFn: () => { const [type, id] = pick.split('|'); return resourcesApi.link(r.id, type, id); },
    onSuccess: () => { setPick(''); refresh(); }, onError: (e) => toast.error(errorMessage(e)),
  });
  const del = useMutation({ mutationFn: (id: string) => resourcesApi.unlink(r.id, id), onSuccess: refresh, onError: (e) => toast.error(errorMessage(e)) });
  return (
    <div className="stack-sm">
      <div className="row" style={{ gap: 6 }}>
        <Link2 size={14} aria-hidden="true" />
        {r.links.length === 0 ? <span className="item-meta">Not linked to anything yet.</span> : r.links.map((l) => (
          <Badge key={l.id}>{l.targetTitle ?? l.targetType}
            <button type="button" className="chip-x" aria-label={`Remove link to ${l.targetTitle ?? l.targetType}`} onClick={() => del.mutate(l.id)}>×</button>
          </Badge>
        ))}
      </div>
      <div className="row">
        <SelectField label="Link to" value={pick} onChange={(e) => setPick(e.target.value)}
          options={[{ value: '', label: 'Choose a goal, track or subject…' }, ...(targets.data ?? []).map((t) => ({ value: `${t.type}|${t.id}`, label: t.label }))]} />
        <Button size="sm" variant="secondary" disabled={!pick} loading={add.isPending} onClick={() => add.mutate()}>Link</Button>
      </div>
      <p className="item-meta" style={{ margin: 0 }}>To link a single topic, open it in Knowledge Maps; its Resources section shows what matches.</p>
    </div>
  );
}

export default function ResourcesPage() {
  const qc = useQueryClient();
  const [q, setQ] = useState('');
  const [type, setType] = useState('');
  const [edit, setEdit] = useState<Resource | 'new' | null>(null);
  const [view, setView] = useState<'all' | 'type' | 'target'>('all');
  const list = useQuery({ queryKey: ['resources', q, type], queryFn: () => resourcesApi.list({ q: q || undefined, type: type || undefined }) });
  const del = useMutation({
    mutationFn: (id: string) => resourcesApi.remove(id),
    onSuccess: () => { qc.invalidateQueries({ queryKey: ['resources'] }); toast.success('Removed.'); },
    onError: (e) => toast.error(errorMessage(e)),
  });

  if (list.isPending) return <PageSkeleton label="Loading your resources…" />;
  if (list.isError) return <div className="page"><ErrorState message={errorMessage(list.error)} onRetry={() => list.refetch()} /></div>;

  const items = list.data;
  const groups: [string, Resource[]][] = view === 'type'
    ? Object.entries(items.reduce<Record<string, Resource[]>>((m, r) => ((m[typeLabel(r.resourceType)] ??= []).push(r), m), {}))
    : view === 'target'
      ? Object.entries(items.reduce<Record<string, Resource[]>>((m, r) => {
        (r.links.length ? r.links.map((l) => l.targetTitle ?? l.targetType) : ['Not linked yet']).forEach((k) => (m[k] ??= []).push(r));
        return m;
      }, {}))
      : [['All resources', items]];

  return (
    <div className="page stack" style={{ gap: 'var(--space-5)' }}>
      <header className="page-header row-between">
        <div><h1>Resources</h1><p>Keep links and files you find useful, link them to what you are learning, and rate what helped.</p></div>
        <Button icon={<Plus size={16} aria-hidden="true" />} onClick={() => setEdit('new')}>Add a resource</Button>
      </header>

      <Card>
        <div className="row" style={{ alignItems: 'flex-end' }}>
          <TextField label="Search" type="search" value={q} onChange={(e) => setQ(e.target.value)} placeholder="Title, notes or source" />
          <SelectField label="Type" value={type} onChange={(e) => setType(e.target.value)} options={[{ value: '', label: 'All types' }, ...RESOURCE_TYPES.map(([k, l]) => ({ value: k, label: l }))]} />
          <SelectField label="Group by" value={view} onChange={(e) => setView(e.target.value as typeof view)}
            options={[{ value: 'all', label: 'No grouping' }, { value: 'type', label: 'Type' }, { value: 'target', label: 'Subject, goal or topic' }]} />
        </div>
      </Card>

      {items.length === 0 ? (
        <Card><EmptyState title={q || type ? 'Nothing matches' : 'No resources yet'}
          message={q || type ? 'Try a different search or type.' : 'Add a website, video, PDF or note you trust, then link it to a subject or goal. Recommended resources for each topic appear on its topic page.'}
          action={<Button onClick={() => setEdit('new')}>Add your first resource</Button>} /></Card>
      ) : groups.map(([name, rs]) => (
        <section key={name} aria-label={name} className="stack-sm">
          {view !== 'all' && <h2 className="h3">{name}</h2>}
          <ul className="resource-list">
            {rs.map((r) => (
              <li key={`${name}-${r.id}`} className="resource-card">
                <div className="row-between">
                  <strong>{r.title}</strong>
                  <span className="row" style={{ gap: 6 }}><Badge>{typeLabel(r.resourceType)}</Badge>{r.level && <Badge tone="info">{r.level.charAt(0) + r.level.slice(1).toLowerCase()}</Badge>}</span>
                </div>
                {r.providerName && <div className="item-meta">{r.providerName}</div>}
                {r.description && <p style={{ margin: 0 }}>{r.description}</p>}
                <div className="row" style={{ gap: 8 }}>
                  {r.url && <a href={r.url} target="_blank" rel="noopener noreferrer" className="row" style={{ gap: 4 }}>Open <ExternalLink size={14} aria-hidden="true" /><span className="visually-hidden"> (opens in a new tab)</span></a>}
                  {r.documentId && <a href={`/api/academic/documents/${r.documentId}/download`}>Download file</a>}
                  <Button size="sm" variant="secondary" icon={<Pencil size={14} aria-hidden="true" />} onClick={() => setEdit(r)}>Edit</Button>
                  <Button size="sm" variant="ghost" loading={del.isPending} icon={<Trash2 size={14} aria-hidden="true" />}
                    onClick={() => { if (window.confirm(`Remove "${r.title}"? Uploaded files stay in Documents.`)) del.mutate(r.id); }}>Remove</Button>
                </div>
                <LinkEditor r={r} />
              </li>
            ))}
          </ul>
        </section>
      ))}

      <Dialog open={edit !== null} onOpenChange={(o) => !o && setEdit(null)} title={edit === 'new' ? 'Add a resource' : 'Edit resource'}>
        {edit !== null && <ResourceForm initial={edit === 'new' ? undefined : edit} onDone={() => setEdit(null)} />}
      </Dialog>
      <p className="item-meta">Recommendations for a topic use your ratings and other students' helpfulness ratings — never view counts. <ButtonLink to="/app/maps" variant="ghost" size="sm">Open Knowledge Maps</ButtonLink></p>
    </div>
  );
}
