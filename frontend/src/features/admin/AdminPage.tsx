import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Alert, Badge, Button, Card, EmptyState, ErrorState, PageSkeleton, SelectField, TextField, toast } from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { RESOURCE_TYPES, adminApi, typeLabel } from '@/lib/api/motivation';
import '@/features/shared/pages.css';

function useInvalidate() {
  const qc = useQueryClient();
  return () => qc.invalidateQueries({ queryKey: ['admin'] });
}
const onErr = (e: unknown) => toast.error(errorMessage(e));

function Overview() {
  const q = useQuery({ queryKey: ['admin', 'overview'], queryFn: adminApi.overview });
  if (q.isPending) return <PageSkeleton label="Loading overview…" />;
  if (q.isError) return <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} />;
  const o = q.data;
  return (
    <Card aria-label="Overview">
      <h2 className="h3">Overview</h2>
      <p>{o.users.total} users ({o.users.students} students, {o.users.admins} admins) · {o.users.newThisWeek} new this week</p>
      <p>Needs attention: {o.openReports} open reports · {o.pendingShareRequests} share requests · {o.pendingCatalog} catalogue entries · {o.resourcesNeedingReview} resources to review</p>
      <h3 className="h4">AI usage</h3>
      {!o.aiConfigured && <Alert tone="info">No AI key is configured on the server, so AI features are switched off.</Alert>}
      <p>{o.aiUsageTotals.requests} requests in the last 30 days · about ${o.aiUsageTotals.costUsd.toFixed(2)}</p>
      {o.aiUsageByDay.length > 0 && (
        <table className="table">
          <caption className="visually-hidden">AI usage by day and feature</caption>
          <thead><tr><th scope="col">Day</th><th scope="col">Feature</th><th scope="col">Requests</th><th scope="col">Failures</th><th scope="col">Cost (USD)</th></tr></thead>
          <tbody>{o.aiUsageByDay.slice(0, 20).map((r, i) => (
            <tr key={i}><td>{r.day}</td><td>{r.feature}</td><td>{r.requests}</td><td>{r.failures}</td><td>{r.costUsd.toFixed(3)}</td></tr>
          ))}</tbody>
        </table>
      )}
    </Card>
  );
}

function Catalog() {
  const inv = useInvalidate();
  const q = useQuery({ queryKey: ['admin', 'catalog'], queryFn: adminApi.catalog });
  const decide = useMutation({
    mutationFn: (a: { kind: string; id: string; d: 'VERIFY' | 'REMOVE' }) => adminApi.decideCatalog(a.kind, a.id, a.d),
    onSuccess: () => { inv(); toast.success('Done.'); }, onError: onErr,
  });
  return (
    <Card aria-label="Catalogue queue">
      <h2 className="h3">Catalogue entries waiting for verification</h2>
      {q.isPending ? <PageSkeleton /> : q.isError ? <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} /> :
        q.data.length === 0 ? <EmptyState title="Nothing waiting" message="Student-added institutions, programmes and regulations appear here to be verified." /> : (
          <ul className="list">{q.data.map((c) => (
            <li key={c.kind + c.id} className="list-row">
              <span><strong>{c.name}</strong> <Badge>{c.kind}</Badge><br /><span className="item-meta">{c.detail}</span></span>
              <span className="row">
                <Button size="sm" variant="secondary" loading={decide.isPending} onClick={() => decide.mutate({ kind: c.kind, id: c.id, d: 'VERIFY' })}>Verify</Button>
                <Button size="sm" variant="danger" loading={decide.isPending} onClick={() => decide.mutate({ kind: c.kind, id: c.id, d: 'REMOVE' })}>Remove</Button>
              </span>
            </li>))}
          </ul>)}
    </Card>
  );
}

function Shares() {
  const inv = useInvalidate();
  const q = useQuery({ queryKey: ['admin', 'shares'], queryFn: adminApi.shareRequests });
  const decide = useMutation({
    mutationFn: (a: { id: string; d: string }) => adminApi.decideShare(a.id, a.d),
    onSuccess: () => { inv(); toast.success('Done.'); }, onError: onErr,
  });
  return (
    <Card aria-label="Share requests">
      <h2 className="h3">Share requests</h2>
      {q.isPending ? <PageSkeleton /> : q.isError ? <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} /> :
        q.data.length === 0 ? <EmptyState title="No share requests" message="When a student asks to share a curriculum with others it shows up here." /> : (
          <ul className="list">{q.data.map((s) => (
            <li key={s.id} className="list-row">
              <span>Curriculum {String(s.curriculumId ?? '').slice(0, 8)} <Badge>{String(s.status ?? '')}</Badge></span>
              <span className="row">
                <Button size="sm" variant="secondary" loading={decide.isPending} onClick={() => decide.mutate({ id: s.id, d: 'APPROVED_SHARED' })}>Approve for sharing</Button>
                <Button size="sm" variant="danger" loading={decide.isPending} onClick={() => decide.mutate({ id: s.id, d: 'REJECTED' })}>Reject</Button>
              </span>
            </li>))}
          </ul>)}
    </Card>
  );
}

function Reports() {
  const inv = useInvalidate();
  const q = useQuery({ queryKey: ['admin', 'reports'], queryFn: () => adminApi.reports('OPEN') });
  const resolve = useMutation({
    mutationFn: (a: { id: string; s: 'RESOLVED' | 'DISMISSED' }) => adminApi.resolveReport(a.id, a.s),
    onSuccess: () => { inv(); toast.success('Done.'); }, onError: onErr,
  });
  return (
    <Card aria-label="Content reports">
      <h2 className="h3">Content reports</h2>
      {q.isPending ? <PageSkeleton /> : q.isError ? <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} /> :
        q.data.length === 0 ? <EmptyState title="No open reports" message="Reports from students about lessons, questions or resources appear here." /> : (
          <ul className="list">{q.data.map((r) => (
            <li key={r.id} className="list-row">
              <span><strong>{r.targetTitle ?? r.targetType}</strong> <Badge>{r.targetType}</Badge><br />{r.reason}{r.details ? ` — ${r.details}` : ''}</span>
              <span className="row">
                <Button size="sm" variant="secondary" loading={resolve.isPending} onClick={() => resolve.mutate({ id: r.id, s: 'RESOLVED' })}>Resolve</Button>
                <Button size="sm" variant="ghost" loading={resolve.isPending} onClick={() => resolve.mutate({ id: r.id, s: 'DISMISSED' })}>Dismiss</Button>
              </span>
            </li>))}
          </ul>)}
    </Card>
  );
}

function CuratedResources() {
  const inv = useInvalidate();
  const q = useQuery({ queryKey: ['admin', 'resources'], queryFn: adminApi.resources });
  const [f, setF] = useState({ title: '', url: '', resourceType: 'WEBSITE', providerName: '', description: '' });
  const review = useMutation({
    mutationFn: (a: { id: string; s: string }) => adminApi.reviewResource(a.id, a.s),
    onSuccess: () => { inv(); toast.success('Saved.'); }, onError: onErr,
  });
  const create = useMutation({
    mutationFn: () => adminApi.createResource({ ...f }, []),
    onSuccess: () => { inv(); setF({ title: '', url: '', resourceType: 'WEBSITE', providerName: '', description: '' }); toast.success('Added (status: needs review).'); },
    onError: onErr,
  });
  return (
    <Card aria-label="Curated resources">
      <h2 className="h3">Curated resources</h2>
      <p className="item-meta">Only add pages you have actually opened and checked. New entries start as “needs review”.</p>
      {q.isPending ? <PageSkeleton /> : q.isError ? <ErrorState message={errorMessage(q.error)} onRetry={() => q.refetch()} /> : (
        <ul className="list">{q.data.map((r) => (
          <li key={r.id} className="list-row">
            <span><a href={r.url} target="_blank" rel="noopener noreferrer">{r.title}<span className="visually-hidden"> (opens in a new tab)</span></a> <Badge>{typeLabel(r.resourceType)}</Badge>{' '}
              <Badge tone={r.reviewStatus === 'REVIEWED' ? 'success' : 'attention'}>{r.reviewStatus.replace(/_/g, ' ').toLowerCase()}</Badge>
              <br /><span className="item-meta">{r.helpful} helpful · {r.notHelpful} not helpful{r.authorNote ? ` · ${r.authorNote}` : ''}</span></span>
            <span className="row">
              <Button size="sm" variant="secondary" loading={review.isPending} onClick={() => review.mutate({ id: r.id, s: 'REVIEWED' })}>Mark reviewed</Button>
              <Button size="sm" variant="danger" loading={review.isPending} onClick={() => review.mutate({ id: r.id, s: 'REJECTED' })}>Reject</Button>
            </span>
          </li>))}
        </ul>)}
      <form className="stack" onSubmit={(e) => { e.preventDefault(); create.mutate(); }}>
        <h3 className="h4">Add a curated resource</h3>
        <TextField label="Title" required value={f.title} onChange={(e) => setF({ ...f, title: e.target.value })} />
        <TextField label="Web address" required inputMode="url" value={f.url} onChange={(e) => setF({ ...f, url: e.target.value })} />
        <SelectField label="Type" value={f.resourceType} onChange={(e) => setF({ ...f, resourceType: e.target.value })} options={RESOURCE_TYPES.map(([k, l]) => ({ value: k, label: l }))} />
        <TextField label="Source" value={f.providerName} onChange={(e) => setF({ ...f, providerName: e.target.value })} />
        <Button type="submit" loading={create.isPending}>Add</Button>
      </form>
    </Card>
  );
}

function PasswordReset() {
  const [email, setEmail] = useState('');
  const [temporaryPassword, setTemp] = useState('');
  const reset = useMutation({
    mutationFn: () => adminApi.resetPassword(email.trim(), temporaryPassword),
    onSuccess: () => {
      toast.success(`Temporary password set for ${email.trim()}. They must choose a new one when they sign in.`);
      setEmail('');
      setTemp('');
    },
  });
  const fe = reset.error instanceof ApiError ? reset.error.fieldErrors : {};
  return (
    <Card aria-label="Password reset">
      <h2 className="h3">Reset a student's password</h2>
      <p className="item-meta">
        For a student who forgot their password. Give them the temporary password in person (never by e-mail or chat);
        they must choose a new one right after signing in with it. Their open sessions are signed out.
      </p>
      <form className="stack" style={{ maxWidth: 480 }} noValidate onSubmit={(e) => { e.preventDefault(); reset.mutate(); }}>
        <TextField label="Student's e-mail" type="email" autoComplete="off" value={email} error={fe.email}
          onChange={(e) => setEmail(e.target.value)} />
        <TextField label="Temporary password" type="text" autoComplete="off" value={temporaryPassword} maxLength={128}
          hint="At least 8 characters; not a common password." error={fe.temporaryPassword}
          onChange={(e) => setTemp(e.target.value)} />
        {reset.isError && !Object.keys(fe).length && <p className="field-error" role="alert">{errorMessage(reset.error)}</p>}
        <div><Button type="submit" loading={reset.isPending}>Set temporary password</Button></div>
      </form>
    </Card>
  );
}

export default function AdminPage() {
  return (
    <div className="page stack" style={{ gap: 'var(--space-5)' }}>
      <header className="page-header"><h1>Admin console</h1><p>Moderation and usage. Student answers and private notes are never shown here.</p></header>
      <Overview /><Catalog /><Shares /><Reports /><CuratedResources /><PasswordReset />
    </div>
  );
}
