import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Lock, Plus, Trash2 } from 'lucide-react';
import { ButtonLink,
  Button, Card, EmptyState, IconButton, SelectField, StatusChip, TextField, toast, type KnowledgeState,
} from '@/design-system/components';
import { errorMessage } from '@/lib/api/errors';
import {
  college, collegeKeys, MARK_COMPONENTS, type MarksComponentInput, type SubjectDetail, type Topic, type Unit,
} from '@/lib/api/college';
import { Crumb, Loadable, SourceBadge } from '../shared/ui';
import { humanize } from '../shared/format';
import { ConnectionsCard } from './ConnectionsCard';
import '../shared/pages.css';

function TopicRow({ topic, all, subject, onChanged }: { topic: Topic; all: Topic[]; subject: SubjectDetail; onChanged: (s: SubjectDetail) => void }) {
  const [pick, setPick] = useState('');
  const names = new Map(all.map((t) => [t.id, t.title]));
  const graph = subject.mapMode === 'PREREQUISITE_GRAPH';
  const run = async (fn: () => Promise<SubjectDetail | void>, ok: string) => {
    try {
      const s = await fn();
      if (s) onChanged(s);
      toast.success(ok);
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  return (
    <li className="list-row" style={{ alignItems: 'flex-start' }}>
      <div className="stack-sm" style={{ flex: '1 1 260px' }}>
        <div className="row"><span className="item-title">{topic.title}</span><StatusChip state={topic.state as KnowledgeState} /></div>
        {topic.summary && <div className="item-meta">{topic.summary}</div>}
        <div><ButtonLink size="sm" variant="secondary" to={`/app/learn/${topic.id}`}>Learn this topic</ButtonLink></div>
        <div className="item-meta">About {topic.estimatedMinutes} min · {humanize(topic.kind)}</div>
        {graph && topic.prerequisiteIds.length > 0 && (
          <div className="item-meta">
            Needs first: {topic.prerequisiteIds.map((p) => (
              <span key={p} className="row" style={{ display: 'inline-flex', gap: 4, marginRight: 8 }}>
                {names.get(p) ?? 'another topic'}
                {subject.editable && (
                  <Button variant="ghost" size="sm" onClick={() => run(() => college.removePrerequisite(topic.id, p), 'Link removed')}>
                    Remove<span className="visually-hidden"> {names.get(p)} as a prerequisite</span>
                  </Button>
                )}
              </span>
            ))}
          </div>
        )}
        {graph && subject.editable && (
          <div className="inline-form">
            <SelectField label={`Add a prerequisite for ${topic.title}`} value={pick} onChange={(e) => setPick(e.target.value)}
              options={[{ value: '', label: 'Choose a topic to learn first…' },
                ...all.filter((t) => t.id !== topic.id && !topic.prerequisiteIds.includes(t.id)).map((t) => ({ value: t.id, label: t.title }))]} />
            <Button variant="secondary" disabled={!pick}
              onClick={() => run(async () => { const s = await college.addPrerequisite(topic.id, pick); setPick(''); return s; }, 'Prerequisite added')}>
              Link
            </Button>
          </div>
        )}
      </div>
      {subject.editable && (
        <IconButton aria-label={`Delete topic ${topic.title}`} onClick={() => run(async () => { await college.deleteTopic(topic.id); return college.subject(subject.id); }, 'Topic deleted')}>
          <Trash2 size={18} aria-hidden="true" />
        </IconButton>
      )}
    </li>
  );
}

function UnitCard({ unit, subject, onChanged }: { unit: Unit; subject: SubjectDetail; onChanged: (s: SubjectDetail) => void }) {
  const [title, setTitle] = useState('');
  const [minutes, setMinutes] = useState(45);
  const all = subject.units.flatMap((u) => u.topics);
  const addTopic = async () => {
    try {
      onChanged(await college.addTopic(unit.id, { title, estimatedMinutes: minutes }));
      setTitle('');
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  const deleteUnit = async () => {
    try {
      await college.deleteUnit(unit.id);
      onChanged(await college.subject(subject.id));
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  return (
    <Card aria-labelledby={`u-${unit.id}`}>
      <div className="row-between">
        <h2 id={`u-${unit.id}`} className="card-title">Unit {unit.number}: {unit.title}</h2>
        {subject.editable && <Button variant="ghost" size="sm" onClick={deleteUnit}>Delete unit</Button>}
      </div>
      {unit.topics.length === 0 ? <p className="muted text-sm">No topics yet.</p> : (
        <ul className="list">
          {unit.topics.map((t) => <TopicRow key={t.id} topic={t} all={all} subject={subject} onChanged={onChanged} />)}
        </ul>
      )}
      {subject.editable && (
        <div className="inline-form" style={{ marginTop: 'var(--space-3)' }}>
          <TextField label={`New topic in unit ${unit.number}`} value={title} onChange={(e) => setTitle(e.target.value)} />
          <TextField label="Minutes to learn" type="number" min={5} max={600} value={minutes} onChange={(e) => setMinutes(Number(e.target.value))} />
          <Button variant="secondary" disabled={!title.trim()} onClick={addTopic} icon={<Plus size={18} aria-hidden="true" />}>Add topic</Button>
        </div>
      )}
    </Card>
  );
}

function MarksCard({ subjectId }: { subjectId: string }) {
  const qc = useQueryClient();
  const marks = useQuery({ queryKey: collegeKeys.marks(subjectId), queryFn: () => college.marks(subjectId) });
  const [rows, setRows] = useState<MarksComponentInput[] | null>(null);
  const current = rows ?? (marks.data ?? []).map(({ component, label, maxMarks, weightPercent }) => ({ component, label, maxMarks, weightPercent }));
  const total = current.reduce((s, r) => s + Number(r.weightPercent ?? 0), 0);
  const save = async () => {
    try {
      await college.saveMarks(subjectId, current);
      setRows(null);
      await qc.invalidateQueries({ queryKey: collegeKeys.marks(subjectId) });
      toast.success('Marks distribution saved');
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  const update = (i: number, patch: Partial<MarksComponentInput>) => setRows(current.map((r, j) => (j === i ? { ...r, ...patch } : r)));
  return (
    <Card aria-labelledby="marks-title">
      <h2 id="marks-title" className="card-title">Marks distribution</h2>
      <Loadable query={marks}>
        {(list) => (
          <div className="stack">
            {list.some((m) => m.sample) && <p className="item-meta">SAMPLE DATA — not a real curriculum</p>}
            {current.length === 0 && <p className="muted text-sm">How are marks split between internals, assignments and the final exam? Add the parts below.</p>}
            {current.map((r, i) => (
              <div key={i} className="inline-form">
                <SelectField label="Part" value={r.component} onChange={(e) => update(i, { component: e.target.value })}
                  options={MARK_COMPONENTS.map((c) => ({ value: c, label: humanize(c) }))} />
                <TextField label="Label" value={r.label ?? ''} onChange={(e) => update(i, { label: e.target.value })} />
                <TextField label="Max marks" type="number" min={1} value={r.maxMarks} onChange={(e) => update(i, { maxMarks: Number(e.target.value) })} />
                <TextField label="Weight %" type="number" min={0} max={100} value={r.weightPercent ?? ''}
                  onChange={(e) => update(i, { weightPercent: e.target.value === '' ? null : Number(e.target.value) })} />
                <IconButton aria-label={`Remove ${r.label || humanize(r.component)}`} onClick={() => setRows(current.filter((_, j) => j !== i))}>
                  <Trash2 size={18} aria-hidden="true" />
                </IconButton>
              </div>
            ))}
            <p className="item-meta" aria-live="polite">Weights add up to {total}%{total > 100 ? ' — that is more than 100%.' : '.'}</p>
            <div className="row">
              <Button variant="secondary" onClick={() => setRows([...current, { component: 'OTHER', label: '', maxMarks: 10, weightPercent: null }])}>Add a part</Button>
              <Button onClick={save} disabled={rows === null || total > 100}>Save</Button>
            </div>
          </div>
        )}
      </Loadable>
    </Card>
  );
}

export default function SubjectPage() {
  const { id = '' } = useParams();
  const qc = useQueryClient();
  const navigate = useNavigate();
  const subject = useQuery({ queryKey: collegeKeys.subject(id), queryFn: () => college.subject(id) });
  const [unitTitle, setUnitTitle] = useState('');
  const onChanged = (s: SubjectDetail) => {
    qc.setQueryData(collegeKeys.subject(id), s);
    qc.invalidateQueries({ queryKey: collegeKeys.subjects });
  };
  const addUnit = async () => {
    try {
      onChanged(await college.addUnit(id, { title: unitTitle }));
      setUnitTitle('');
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  const remove = async () => {
    if (!window.confirm('Delete this subject with its units and topics?')) return;
    try {
      await college.deleteSubject(id);
      await qc.invalidateQueries({ queryKey: ['college'] });
      navigate('/app/college');
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  return (
    <div className="page stack">
      <Crumb><Link to="/app/college"><ArrowLeft size={16} aria-hidden="true" />College Learning</Link></Crumb>
      <Loadable query={subject}>
        {(s) => (
          <>
            <header className="page-header">
              <h1>{s.name}</h1>
              <div className="row">
                <SourceBadge status={s.verificationStatus} sample={s.sample} confirmations={s.confirmationsCount} />
                <span className="item-meta">{s.code ? `${s.code} · ` : ''}{humanize(s.category)} · {s.mapMode === 'COVERAGE' ? 'Coverage map' : 'Prerequisite map'}</span>
              </div>
              {!s.editable && (
                <p className="row text-sm" style={{ marginTop: 8, gap: 6 }}><Lock size={16} aria-hidden="true" />
                  This syllabus is shared with other students, so it can’t be edited here. Upload or enter your own if yours differs.</p>
              )}
            </header>
            {s.units.length === 0 && (
              <EmptyState title="No units yet" message={s.editable ? 'Add the units from your syllabus, then the topics in each unit.' : 'This subject has no units yet.'} />
            )}
            {s.units.map((u) => <UnitCard key={u.id} unit={u} subject={s} onChanged={onChanged} />)}
            {s.editable && (
              <Card aria-label="Add a unit">
                <div className="inline-form">
                  <TextField label="New unit title" value={unitTitle} onChange={(e) => setUnitTitle(e.target.value)} />
                  <Button disabled={!unitTitle.trim()} onClick={addUnit} icon={<Plus size={18} aria-hidden="true" />}>Add unit</Button>
                </div>
              </Card>
            )}
            <MarksCard subjectId={s.id} />
            <ConnectionsCard subjectId={s.id} />
            {s.editable && <div><Button variant="danger" onClick={remove}>Delete subject</Button></div>}
          </>
        )}
      </Loadable>
    </div>
  );
}
