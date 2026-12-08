import { useState } from 'react';
import { RecommendedResources } from '@/features/resources/RecommendedResources';
import { Link, useNavigate, useParams } from 'react-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft } from 'lucide-react';
import { Alert, Button, ButtonLink, Card, ChoiceGroup, SelectField, StatusChip } from '@/design-system/components';
import { errorMessage } from '@/lib/api/errors';
import { knowledgeApi, type ConceptDetail, type PaceChoice } from '@/lib/api/knowledge';
import { Crumb, Loadable } from '../shared/ui';
import '../shared/pages.css';
import './maps.css';

const DECISION_LABEL: Record<string, string> = {
  STEP_UP: 'Stepped up', STEP_DOWN: 'Stepped down', ALTERNATIVE_EXPLANATION: 'Different explanation',
  DIAGNOSE_PREREQUISITE: 'Check what it builds on', SHORTEN_REVIEW: 'Earlier review',
  PACE_SLOWER: 'You chose: go slower', PACE_FASTER: 'You chose: go faster', PACE_SYSTEM: 'You chose: let the system decide',
};

/** One topic: where you stand, why, what adapted, what it builds on, and your own pace choice. */
export default function ConceptPage() {
  const { id = '' } = useParams();
  const concept = useQuery({ queryKey: ['concept', id], queryFn: () => knowledgeApi.concept(id) });
  return (
    <div className="page stack">
      <Crumb><Link to="/app/maps"><ArrowLeft size={16} aria-hidden="true" />Knowledge Maps</Link></Crumb>
      <Loadable query={concept} label="Loading the topic…">{(c) => <ConceptView key={c.id} c={c} />}</Loadable>
    </div>
  );
}

function ConceptView({ c }: { c: ConceptDetail }) {
  const qc = useQueryClient();
  const nav = useNavigate();
  const m = c.mastery;
  const stuck = useMutation({ mutationFn: () => knowledgeApi.diagnose(c.id), onSuccess: (g) => nav(`/app/gaps/${g.id}`) });
  const diagnoseSuggested = c.adaptations.some((a) => a.decision === 'DIAGNOSE_PREREQUISITE');
  const due = m.nextReviewAt ? new Date(m.nextReviewAt) : null;
  return (
    <>
      <header className="page-header">
        <h1>{c.title}</h1>
        <p className="item-meta">{c.domain === 'ACADEMIC' ? 'College' : 'Skills'}{c.where ? ` · ${c.where}` : ''}</p>
      </header>
      <Card>
        <div className="row-wrap">
          <StatusChip state={m.state} />
          <span className="item-meta">Mastery score {m.score}% · {m.gradedAttempts} answers · {m.daysWithEvidence} days of practice</span>
        </div>
        <p>{m.nextStep}</p>
        {m.lastErrorText && <p className="item-meta">Last mistake: {m.lastErrorText}</p>}
        {due && <p className="item-meta">Next review: {due.toLocaleDateString()}{m.reviewIntervalDays ? ` (every ${m.reviewIntervalDays} days)` : ''}</p>}
        <div className="row-wrap">
          <ButtonLink to={`/app/learn/${c.id}`}>Open the lesson</ButtonLink>
          <ButtonLink variant="secondary" to={`/app/learn/${c.id}/practice${m.state === 'NEEDS_REVISION' ? '?type=RETENTION_CHECK' : ''}`}>
            {m.state === 'NEEDS_REVISION' ? 'Take a retention check' : 'Practise'}</ButtonLink>
          {c.activeGap
            ? <ButtonLink variant="secondary" to={`/app/gaps/${c.activeGap}`}>Continue your gap check</ButtonLink>
            : c.prerequisites.length > 0 && (
              <Button variant={diagnoseSuggested ? 'primary' : 'secondary'} loading={stuck.isPending} onClick={() => stuck.mutate()}>I'm stuck</Button>
            )}
        </div>
        {stuck.isError && <p className="field-error" role="alert">{errorMessage(stuck.error)}</p>}
      </Card>

      <Card>
        <h2 className="h3">Why this status?</h2>
        {c.evidence.length === 0 ? <p className="item-meta">No evidence yet. Answer a few questions and the reasons appear here.</p> : (
          <ul className="why-list">
            {c.evidence.map((e, i) => (
              <li key={i}><span>{e.explanation}</span><br />
                <span className="item-meta">{new Date(e.at).toLocaleString()}{e.stateBefore !== e.stateAfter ? ` · ${e.stateBefore.replaceAll('_', ' ').toLowerCase()} → ${e.stateAfter.replaceAll('_', ' ').toLowerCase()}` : ''}</span></li>
            ))}
          </ul>
        )}
      </Card>

      {c.adaptations.length > 0 && (
        <Card>
          <h2 className="h3">Adapted for you · Why?</h2>
          <ul className="why-list">
            {c.adaptations.map((a, i) => (
              <li key={i}><span className="item-title">{DECISION_LABEL[a.decision] ?? a.decision}</span>
                {!a.applied && <span className="item-meta"> (not applied — your choice wins)</span>}<br /><span>{a.reason}</span></li>
            ))}
          </ul>
        </Card>
      )}

      <PaceCard c={c} onSaved={(d) => qc.setQueryData(['concept', c.id], d)} />
      <PrerequisitesCard c={c} />
      <Card>
        <h2 className="h3">Resources</h2>
        <RecommendedResources conceptId={c.id} />
      </Card>
    </>
  );
}

function PaceCard({ c, onSaved }: { c: ConceptDetail; onSaved: (d: ConceptDetail) => void }) {
  const [pace, setPace] = useState<PaceChoice>(c.mastery.paceChoice);
  const [difficulty, setDifficulty] = useState(c.mastery.difficultyPreference ?? '');
  const [style, setStyle] = useState(c.mastery.explanationStyle ?? '');
  const save = useMutation({
    mutationFn: () => knowledgeApi.pace(c.id, { pace, difficultyPreference: difficulty || null, explanationStyle: style || null }),
    onSuccess: onSaved,
  });
  return (
    <Card>
      <h2 className="h3">Your pace</h2>
      <ChoiceGroup legend="How fast should this topic go?" name="pace" value={pace} onChange={setPace}
        options={[{ value: 'SLOWER', label: 'Go slower' }, { value: 'SYSTEM', label: 'Let the system decide' }, { value: 'FASTER', label: 'Go faster' }]} />
      <div className="inline-form">
        <SelectField label="Question difficulty" value={difficulty} onChange={(e) => setDifficulty(e.target.value)}
          options={[{ value: '', label: 'Let the system decide' }, { value: 'EASIER', label: 'Easier' }, { value: 'HARDER', label: 'Harder' }]} />
        <SelectField label="Explanation style" value={style} onChange={(e) => setStyle(e.target.value)}
          options={[{ value: '', label: 'No preference' }, { value: 'VISUAL', label: 'Visual' }, { value: 'STEP_BY_STEP', label: 'Step by step' },
            { value: 'ANALOGY', label: 'Analogies' }, { value: 'CONCISE', label: 'Short and direct' }]} />
      </div>
      {save.isError && <p className="field-error" role="alert">{errorMessage(save.error)}</p>}
      {save.isSuccess && <p role="status" className="item-meta">Saved. Your choice is used from now on.</p>}
      <Button loading={save.isPending} onClick={() => save.mutate()}>Save my choice</Button>
    </Card>
  );
}

function PrerequisitesCard({ c }: { c: ConceptDetail }) {
  const qc = useQueryClient();
  const scope = c.domain === 'ACADEMIC' ? (c.subjectId ? { kind: 'SUBJECT', id: c.subjectId } : null)
    : c.trackId ? { kind: 'TRACK', id: c.trackId } : c.goalId ? { kind: 'GOAL', id: c.goalId } : null;
  const map = useQuery({
    queryKey: ['knowledge-map', c.domain, scope?.kind, scope?.id],
    queryFn: () => knowledgeApi.map(c.domain, scope!),
    enabled: !!scope,
  });
  const [pick, setPick] = useState('');
  const [strength, setStrength] = useState('REQUIRED');
  const refresh = () => {
    qc.invalidateQueries({ queryKey: ['concept', c.id] });
    qc.invalidateQueries({ queryKey: ['knowledge-map'] });
  };
  const add = useMutation({ mutationFn: () => knowledgeApi.addPrerequisite(c.id, pick, strength), onSuccess: () => { setPick(''); refresh(); } });
  const remove = useMutation({ mutationFn: (pid: string) => knowledgeApi.removePrerequisite(c.id, pid), onSuccess: refresh });
  const confirm = useMutation({ mutationFn: (pid: string) => knowledgeApi.confirmPrerequisite(c.id, pid), onSuccess: refresh });
  const existing = new Set(c.prerequisites.map((p) => p.id));
  const options = (map.data?.nodes ?? []).filter((n) => n.id !== c.id && !existing.has(n.id));
  return (
    <Card>
      <h2 className="h3">What it builds on</h2>
      {c.prerequisites.length === 0 ? <p className="item-meta">No prerequisites recorded.</p> : (
        <ul className="list">
          {c.prerequisites.map((p) => (
            <li key={p.id} className="list-row">
              <span><Link className="item-title" to={`/app/concepts/${p.id}`}>{p.title}</Link><br />
                <span className="item-meta">{p.strength === 'REQUIRED' ? 'Required' : 'Helpful'} · {p.mine ? 'added by you' : p.source === 'CURATED' ? 'curated' : 'suggested'}
                  {!p.confirmed && ' · not confirmed'} · score {Math.round(Number(p.score) * 100)}%</span></span>
              <span className="row-wrap">
                <StatusChip state={p.state} />
                {p.mine && !p.confirmed && <Button size="sm" variant="secondary" onClick={() => confirm.mutate(p.id)}>Confirm</Button>}
                {p.mine && <Button size="sm" variant="ghost" onClick={() => remove.mutate(p.id)}>Remove<span className="visually-hidden"> {p.title}</span></Button>}
              </span>
            </li>
          ))}
        </ul>
      )}
      {c.dependants.length > 0 && (
        <p className="item-meta">Builds towards: {c.dependants.map((d) => d.title).join(', ')}</p>
      )}
      {options.length > 0 && (
        <div className="inline-form">
          <SelectField label="Add a topic this one builds on" value={pick} onChange={(e) => setPick(e.target.value)}
            options={[{ value: '', label: 'Choose a topic' }, ...options.map((n) => ({ value: n.id, label: n.title }))]} />
          <SelectField label="How much it is needed" value={strength} onChange={(e) => setStrength(e.target.value)}
            options={[{ value: 'REQUIRED', label: 'Required' }, { value: 'HELPFUL', label: 'Helpful' }]} />
          <Button variant="secondary" disabled={!pick} loading={add.isPending} onClick={() => add.mutate()}>Add link</Button>
        </div>
      )}
      {(add.isError || remove.isError || confirm.isError) && (
        <Alert tone="error" role="alert">{errorMessage(add.error ?? remove.error ?? confirm.error)}</Alert>
      )}
    </Card>
  );
}
