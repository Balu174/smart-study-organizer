import { useState, type ReactNode } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Plus, Trash2 } from 'lucide-react';
import {
  Badge, Button, Card, EmptyState, ErrorState, IconButton, SelectField, TextAreaField, TextField, toast,
} from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import {
  college, collegeKeys, EVENT_TYPES, MARK_COMPONENTS, QUESTION_TYPES, SUBJECT_CATEGORIES,
  type Draft, type DraftEvent, type DraftExam, type DraftMarks, type DraftQuestion, type DraftSubject, type Extraction,
} from '@/lib/api/college';
import { Crumb, Loadable } from '../shared/ui';
import { NotFoundPage } from '@/app/RouteError';
import { humanize, todayIso } from '../shared/format';
import '../shared/pages.css';

const RUNNING = ['QUEUED', 'EXTRACTING_TEXT', 'AI_STRUCTURING'];
const EXAM_KINDS = ['INTERNAL', 'SEMESTER_END', 'PRACTICAL', 'OTHER'];
const EMPTY: Draft = { subjects: [], events: [], marks: [], exams: [], questions: [] };

/** Which parts of the form make sense for each document type (everything stays reachable). */
const SECTIONS: Record<string, (keyof Draft)[]> = {
  SYLLABUS: ['subjects', 'marks', 'exams'],
  ACADEMIC_CALENDAR: ['events', 'exams'],
  MARKS_DISTRIBUTION: ['marks'],
  EXAM_GUIDELINES: ['exams', 'marks'],
  PREVIOUS_YEAR_PAPER: ['questions'],
};

function Confidence({ value }: { value?: string }) {
  if (!value) return null;
  const tone = value === 'HIGH' ? 'success' : value === 'LOW' ? 'error' : 'attention';
  return <Badge tone={tone}>{humanize(value)} confidence</Badge>;
}

function DraftCard({ title, onRemove, children, confidence, excerpt }: {
  title: string; onRemove: () => void; children: ReactNode; confidence?: string; excerpt?: string;
}) {
  return (
    <div className="draft-card stack-sm">
      <div className="row-between">
        <div className="row"><strong>{title}</strong><Confidence value={confidence} /></div>
        <IconButton aria-label={`Remove ${title}`} onClick={onRemove}><Trash2 size={18} aria-hidden="true" /></IconButton>
      </div>
      {excerpt && <p className="item-meta">From the document: “{excerpt}”</p>}
      {children}
    </div>
  );
}

function num(v: string): number | null {
  return v === '' ? null : Number(v);
}

function list<T>(items: T[], i: number, patch: Partial<T>): T[] {
  return items.map((x, j) => (j === i ? { ...x, ...patch } : x));
}

function SubjectsEditor({ items, onChange }: { items: DraftSubject[]; onChange: (s: DraftSubject[]) => void }) {
  return (
    <div className="stack">
      {items.map((s, i) => (
        <DraftCard key={i} title={s.name || `Subject ${i + 1}`} confidence={s.confidence} excerpt={s.sourceExcerpt}
          onRemove={() => onChange(items.filter((_, j) => j !== i))}>
          <div className="grid-3">
            <TextField label="Subject name" value={s.name} onChange={(e) => onChange(list(items, i, { name: e.target.value }))} />
            <TextField label="Code" value={s.code ?? ''} onChange={(e) => onChange(list(items, i, { code: e.target.value || null }))} />
            <TextField label="Credits" type="number" min={0} value={s.credits ?? ''} onChange={(e) => onChange(list(items, i, { credits: num(e.target.value) }))} />
          </div>
          <SelectField label="Kind of subject" value={s.category ?? 'GENERAL'} onChange={(e) => onChange(list(items, i, { category: e.target.value }))}
            options={SUBJECT_CATEGORIES.map((c) => ({ value: c, label: humanize(c) }))} />
          {s.units.map((u, k) => (
            <fieldset key={k} className="choice-group">
              <legend className="field-label">Unit {u.number ?? k + 1}</legend>
              <div className="inline-form">
                <TextField label="Unit title" value={u.title}
                  onChange={(e) => onChange(list(items, i, { units: list(s.units, k, { title: e.target.value }) }))} />
                <IconButton aria-label={`Remove unit ${u.number ?? k + 1}`} onClick={() => onChange(list(items, i, { units: s.units.filter((_, j) => j !== k) }))}>
                  <Trash2 size={18} aria-hidden="true" />
                </IconButton>
              </div>
              <TextAreaField label="Topics (one per line)" rows={4} value={u.topics.join('\n')}
                onChange={(e) => onChange(list(items, i, { units: list(s.units, k, { topics: e.target.value.split('\n') }) }))} />
            </fieldset>
          ))}
          <div>
            <Button variant="secondary" size="sm" icon={<Plus size={16} aria-hidden="true" />}
              onClick={() => onChange(list(items, i, { units: [...s.units, { number: s.units.length + 1, title: '', topics: [] }] }))}>
              Add unit
            </Button>
          </div>
        </DraftCard>
      ))}
      <div><Button variant="secondary" icon={<Plus size={18} aria-hidden="true" />}
        onClick={() => onChange([...items, { name: '', code: null, credits: null, category: 'GENERAL', units: [] }])}>Add subject</Button></div>
    </div>
  );
}

function EventsEditor({ items, onChange }: { items: DraftEvent[]; onChange: (s: DraftEvent[]) => void }) {
  return (
    <div className="stack">
      {items.map((ev, i) => (
        <DraftCard key={i} title={ev.title || `Date ${i + 1}`} confidence={ev.confidence} excerpt={ev.sourceExcerpt}
          onRemove={() => onChange(items.filter((_, j) => j !== i))}>
          <div className="grid-2">
            <SelectField label="What is it?" value={ev.eventType} onChange={(e) => onChange(list(items, i, { eventType: e.target.value }))}
              options={EVENT_TYPES.map((t) => ({ value: t, label: humanize(t) }))} />
            <TextField label="Title" value={ev.title} onChange={(e) => onChange(list(items, i, { title: e.target.value }))} />
          </div>
          <div className="grid-3">
            <TextField label="Date" type="date" value={ev.startDate} onChange={(e) => onChange(list(items, i, { startDate: e.target.value }))} />
            <TextField label="Until (optional)" type="date" value={ev.endDate ?? ''} onChange={(e) => onChange(list(items, i, { endDate: e.target.value || null }))} />
            <TextField label="Subject (optional)" value={ev.subjectName ?? ''} onChange={(e) => onChange(list(items, i, { subjectName: e.target.value || null }))} />
          </div>
        </DraftCard>
      ))}
      <div><Button variant="secondary" icon={<Plus size={18} aria-hidden="true" />}
        onClick={() => onChange([...items, { eventType: 'OTHER', title: '', startDate: todayIso(), endDate: null, subjectName: null }])}>Add a date</Button></div>
    </div>
  );
}

function MarksEditor({ items, onChange }: { items: DraftMarks[]; onChange: (s: DraftMarks[]) => void }) {
  return (
    <div className="stack">
      {items.map((m, i) => (
        <DraftCard key={i} title={m.subjectName || `Marks ${i + 1}`} confidence={m.confidence} excerpt={m.sourceExcerpt}
          onRemove={() => onChange(items.filter((_, j) => j !== i))}>
          <TextField label="Subject name" value={m.subjectName} onChange={(e) => onChange(list(items, i, { subjectName: e.target.value }))} />
          {m.components.map((c, k) => (
            <div key={k} className="inline-form">
              <SelectField label="Part" value={c.component}
                onChange={(e) => onChange(list(items, i, { components: list(m.components, k, { component: e.target.value }) }))}
                options={MARK_COMPONENTS.map((x) => ({ value: x, label: humanize(x) }))} />
              <TextField label="Max marks" type="number" min={1} value={c.maxMarks}
                onChange={(e) => onChange(list(items, i, { components: list(m.components, k, { maxMarks: Number(e.target.value) }) }))} />
              <TextField label="Weight %" type="number" min={0} max={100} value={c.weightPercent ?? ''}
                onChange={(e) => onChange(list(items, i, { components: list(m.components, k, { weightPercent: num(e.target.value) }) }))} />
              <IconButton aria-label="Remove this part" onClick={() => onChange(list(items, i, { components: m.components.filter((_, j) => j !== k) }))}>
                <Trash2 size={18} aria-hidden="true" />
              </IconButton>
            </div>
          ))}
          <div><Button variant="secondary" size="sm"
            onClick={() => onChange(list(items, i, { components: [...m.components, { component: 'OTHER', label: '', maxMarks: 10, weightPercent: null }] }))}>
            Add a part</Button></div>
        </DraftCard>
      ))}
      <div><Button variant="secondary" icon={<Plus size={18} aria-hidden="true" />}
        onClick={() => onChange([...items, { subjectName: '', components: [] }])}>Add marks for a subject</Button></div>
    </div>
  );
}

function ExamsEditor({ items, onChange }: { items: DraftExam[]; onChange: (s: DraftExam[]) => void }) {
  return (
    <div className="stack">
      {items.map((x, i) => (
        <DraftCard key={i} title={x.name || `Exam ${i + 1}`} confidence={x.confidence} excerpt={x.sourceExcerpt}
          onRemove={() => onChange(items.filter((_, j) => j !== i))}>
          <div className="grid-3">
            <TextField label="Exam name" value={x.name} onChange={(e) => onChange(list(items, i, { name: e.target.value }))} />
            <SelectField label="Type" value={x.examKind} onChange={(e) => onChange(list(items, i, { examKind: e.target.value }))}
              options={EXAM_KINDS.map((k) => ({ value: k, label: humanize(k) }))} />
            <TextField label="Subject name" value={x.subjectName} onChange={(e) => onChange(list(items, i, { subjectName: e.target.value }))} />
          </div>
          <div className="grid-3">
            <TextField label="Date" type="date" value={x.examDate} onChange={(e) => onChange(list(items, i, { examDate: e.target.value }))} />
            <TextField label="Length (minutes)" type="number" min={5} value={x.durationMinutes ?? ''}
              onChange={(e) => onChange(list(items, i, { durationMinutes: num(e.target.value) }))} />
            <TextField label="Total marks" type="number" min={1} value={x.totalMarks ?? ''}
              onChange={(e) => onChange(list(items, i, { totalMarks: num(e.target.value) }))} />
          </div>
          <TextField label="Unit numbers in this exam (comma separated)" value={(x.unitNumbers ?? []).join(', ')}
            onChange={(e) => onChange(list(items, i, {
              unitNumbers: e.target.value.split(',').map((v) => Number(v.trim())).filter((n) => Number.isInteger(n) && n > 0),
            }))} />
        </DraftCard>
      ))}
      <div><Button variant="secondary" icon={<Plus size={18} aria-hidden="true" />}
        onClick={() => onChange([...items, { name: '', examKind: 'INTERNAL', subjectName: '', examDate: todayIso(), durationMinutes: 60, totalMarks: null, unitNumbers: [] }])}>
        Add an exam</Button></div>
    </div>
  );
}

function QuestionsEditor({ items, onChange }: { items: DraftQuestion[]; onChange: (s: DraftQuestion[]) => void }) {
  return (
    <div className="stack">
      {items.map((q, i) => (
        <DraftCard key={i} title={`Question ${i + 1}`} confidence={q.confidence} excerpt={q.sourceExcerpt}
          onRemove={() => onChange(items.filter((_, j) => j !== i))}>
          <TextAreaField label="Question" rows={3} value={q.stem} onChange={(e) => onChange(list(items, i, { stem: e.target.value }))} />
          <div className="grid-3">
            <TextField label="Subject name" value={q.subjectName} onChange={(e) => onChange(list(items, i, { subjectName: e.target.value }))} />
            <TextField label="Unit number" type="number" min={1} value={q.unitNumber ?? ''} onChange={(e) => onChange(list(items, i, { unitNumber: num(e.target.value) }))} />
            <SelectField label="Type" value={q.questionType} onChange={(e) => onChange(list(items, i, { questionType: e.target.value }))}
              options={QUESTION_TYPES.map((t) => ({ value: t, label: humanize(t) }))} />
          </div>
          <div className="grid-3">
            <TextField label="Marks" type="number" min={1} value={q.marks ?? ''} onChange={(e) => onChange(list(items, i, { marks: num(e.target.value) }))} />
            <TextField label="Exam year" type="number" min={1990} value={q.examYear ?? ''} onChange={(e) => onChange(list(items, i, { examYear: num(e.target.value) }))} />
            <TextField label="Session (optional)" placeholder="e.g. April" value={q.examSession ?? ''}
              onChange={(e) => onChange(list(items, i, { examSession: e.target.value || null }))} />
          </div>
        </DraftCard>
      ))}
      <div><Button variant="secondary" icon={<Plus size={18} aria-hidden="true" />}
        onClick={() => onChange([...items, { subjectName: '', unitNumber: null, stem: '', questionType: 'SHORT_ANSWER', marks: null, examYear: null, examSession: null }])}>
        Add a question</Button></div>
    </div>
  );
}

const LABELS: Record<keyof Draft, string> = {
  subjects: 'Subjects, units and topics', events: 'Calendar dates', marks: 'Marks distribution', exams: 'Exams', questions: 'Past-paper questions',
};

/** Drops blank topic lines before saving, since the textarea keeps them while typing. */
function clean(d: Draft): Draft {
  return { ...d, subjects: d.subjects.map((s) => ({ ...s, units: s.units.map((u) => ({ ...u, topics: u.topics.map((t) => t.trim()).filter(Boolean) })) })) };
}

function Editor({ job, onSaved }: { job: Extraction; onSaved: (e: Extraction) => void }) {
  const qc = useQueryClient();
  const navigate = useNavigate();
  const [draft, setDraft] = useState<Draft>({ ...EMPTY, ...job.draft });
  const [dirty, setDirty] = useState(false);
  const [busy, setBusy] = useState<string | null>(null);
  const primary = SECTIONS[job.docType] ?? ['subjects', 'events', 'marks', 'exams', 'questions'];
  const others = (Object.keys(LABELS) as (keyof Draft)[]).filter((k) => !primary.includes(k));
  const [shown, setShown] = useState<(keyof Draft)[]>(() => [...primary, ...others.filter((k) => draft[k].length > 0)]);
  const total = (Object.keys(LABELS) as (keyof Draft)[]).reduce((s, k) => s + draft[k].length, 0);

  const update = <K extends keyof Draft>(k: K, v: Draft[K]) => {
    setDraft({ ...draft, [k]: v });
    setDirty(true);
  };
  const handle = async (e: unknown) => {
    if (e instanceof ApiError && e.code === 'CONFLICT_VERSION') {
      toast.error('This draft was changed in another tab. Reloading it.');
      await qc.invalidateQueries({ queryKey: collegeKeys.extraction(job.documentId) });
    } else {
      toast.error(errorMessage(e));
    }
  };
  const save = async () => {
    setBusy('save');
    try {
      const saved = await college.saveDraft(job.documentId, job.version, clean(draft));
      onSaved(saved);
      setDirty(false);
      toast.success('Draft saved');
      return saved;
    } catch (e) {
      await handle(e);
      return null;
    } finally {
      setBusy(null);
    }
  };
  const confirm = async () => {
    const saved = dirty ? await save() : job;
    if (!saved) return;
    setBusy('confirm');
    try {
      const r = await college.confirmDraft(job.documentId, saved.version);
      await qc.invalidateQueries({ queryKey: ['college'] });
      const parts = [
        r.subjects && `${r.subjects} subjects`, r.topics && `${r.topics} topics`, r.events && `${r.events} dates`,
        r.marksSubjects && `marks for ${r.marksSubjects} subjects`, r.exams && `${r.exams} exams`, r.examsUpdated && `${r.examsUpdated} exams updated`,
        r.questions && `${r.questions} questions`,
      ].filter(Boolean);
      toast.success(parts.length ? `Saved: ${parts.join(', ')}` : 'Confirmed');
      navigate('/app/college');
    } catch (e) {
      await handle(e);
    } finally {
      setBusy(null);
    }
  };
  const reject = async () => {
    if (!window.confirm('Discard this draft? The document stays; nothing from it is added.')) return;
    setBusy('reject');
    try {
      await college.rejectDraft(job.documentId);
      await qc.invalidateQueries({ queryKey: ['college', 'documents'] });
      navigate('/app/college/documents');
    } catch (e) {
      await handle(e);
    } finally {
      setBusy(null);
    }
  };

  return (
    <div className="review-layout">
      <div className="stack">
        {shown.map((k) => (
          <Card key={k} aria-labelledby={`sec-${k}`}>
            <h2 id={`sec-${k}`} className="card-title">{LABELS[k]}</h2>
            {k === 'subjects' && <SubjectsEditor items={draft.subjects} onChange={(v) => update('subjects', v)} />}
            {k === 'events' && <EventsEditor items={draft.events} onChange={(v) => update('events', v)} />}
            {k === 'marks' && <MarksEditor items={draft.marks} onChange={(v) => update('marks', v)} />}
            {k === 'exams' && <ExamsEditor items={draft.exams} onChange={(v) => update('exams', v)} />}
            {k === 'questions' && <QuestionsEditor items={draft.questions} onChange={(v) => update('questions', v)} />}
          </Card>
        ))}
        {(Object.keys(LABELS) as (keyof Draft)[]).filter((k) => !shown.includes(k)).length > 0 && (
          <div className="row">
            <span className="text-sm muted">Also in this document:</span>
            {(Object.keys(LABELS) as (keyof Draft)[]).filter((k) => !shown.includes(k)).map((k) => (
              <Button key={k} variant="ghost" size="sm" onClick={() => setShown([...shown, k])}>{LABELS[k]}</Button>
            ))}
          </div>
        )}
        <div className="row" style={{ position: 'sticky', bottom: 0, background: 'var(--color-surface)', padding: 'var(--space-3) 0' }}>
          <Button onClick={confirm} loading={busy === 'confirm'} disabled={total === 0 || busy !== null}>Confirm and save {total} item{total === 1 ? '' : 's'}</Button>
          <Button variant="secondary" onClick={save} loading={busy === 'save'} disabled={!dirty || busy !== null}>Save draft</Button>
          <Button variant="ghost" onClick={reject} disabled={busy !== null}>Discard</Button>
        </div>
      </div>
      <aside aria-labelledby="source-title" className="stack-sm">
        <h2 id="source-title" className="card-title">Text from your file</h2>
        {job.sourceText
          ? <pre className="source-text" tabIndex={0}>{job.sourceText}</pre>
          : <p className="muted text-sm">No text could be read from this file. Open it alongside this page and type the details in.</p>}
      </aside>
    </div>
  );
}

export default function ReviewPage() {
  const { id = '' } = useParams();
  const qc = useQueryClient();
  const doc = useQuery({ queryKey: [...collegeKeys.documents, id], queryFn: () => college.document(id) });
  const job = useQuery({
    queryKey: collegeKeys.extraction(id),
    queryFn: async () => {
      try {
        return await college.extraction(id);
      } catch (e) {
        // First visit for this document: nothing has been read yet, so start reading it now.
        if (e instanceof ApiError && e.status === 404) return college.extract(id);
        throw e;
      }
    },
    refetchInterval: (q) => (q.state.data && RUNNING.includes(q.state.data.status) ? 1500 : false),
    enabled: doc.isSuccess,   // never start reading a document that is missing or belongs to someone else
  });
  const [starting, setStarting] = useState(false);

  const start = async () => {
    setStarting(true);
    try {
      qc.setQueryData(collegeKeys.extraction(id), await college.extract(id));
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setStarting(false);
    }
  };

  if (doc.error instanceof ApiError && doc.error.status === 404) return <NotFoundPage />;
  if (doc.isError) return <ErrorState message={errorMessage(doc.error)} onRetry={() => doc.refetch()} />;

  return (
    <div className="page stack">
      <Crumb><Link to="/app/college/documents"><ArrowLeft size={16} aria-hidden="true" />Documents</Link></Crumb>
      <header className="page-header">
        <h1>Check the details</h1>
        <p>{doc.data ? `${doc.data.originalFilename} · ${humanize(doc.data.docType)}` : 'Your document'}. Nothing is saved to your syllabus or calendar until you confirm.</p>
      </header>
      <Loadable query={job} label="Loading the document">
        {(j) => {
          if (RUNNING.includes(j.status)) {
            return <div role="status" className="notice info">Reading your document… this usually takes a few seconds.</div>;
          }
          if (j.status === 'CONFIRMED') {
            return <EmptyState title="Already confirmed" message="The details from this document were saved. Upload a newer version to change them."
              action={<Link to="/app/college">Go to College Learning</Link>} />;
          }
          if (j.status === 'FAILED' || j.status === 'CANCELLED') {
            return (
              <div className="stack">
                <div role="alert" className="notice">{j.errorMessage ?? (j.status === 'CANCELLED' ? 'This draft was discarded.' : 'We couldn’t read this document.')}</div>
                <div className="row">
                  <Button onClick={start} loading={starting}>Try again</Button>
                  <Link to="/app/college?add=subject">Enter the details yourself</Link>
                </div>
              </div>
            );
          }
          return (
            <div className="stack">
              {j.notes.map((n) => <div key={n} role="note" className="notice info">{n}</div>)}
              <Editor key={j.version} job={j} onSaved={(e) => qc.setQueryData(collegeKeys.extraction(id), e)} />
            </div>
          );
        }}
      </Loadable>
    </div>
  );
}
