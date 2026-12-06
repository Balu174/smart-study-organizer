import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { keepPreviousData, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, FileQuestion, Plus } from 'lucide-react';
import {
  Badge, Button, Card, ChipMultiSelect, ChoiceGroup, ComingLaterBadge, Dialog, EmptyState, SelectField,
  Tabs, TabsContent, TabsList, TabsTrigger, TextAreaField, TextField, toast,
} from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { college, collegeKeys, QUESTION_TYPES, type Question, type QuestionInput, type TopicSuggestions } from '@/lib/api/college';
import { Crumb, Loadable } from '../shared/ui';
import { humanize } from '../shared/format';
import '../shared/pages.css';

type Origin = QuestionInput['origin'];

function toInput(q: Question): QuestionInput {
  return {
    origin: q.origin === 'PREVIOUS_YEAR' ? 'PREVIOUS_YEAR' : 'STUDENT_ADDED', subjectId: q.subjectId ?? '', unitId: q.unitId ?? null,
    conceptIds: q.concepts.map((c) => c.id), questionType: q.questionType, marks: q.marks ?? null, examYear: q.examYear ?? null,
    examSession: q.examSession ?? null, stem: q.stem, modelAnswer: q.modelAnswer ?? null, difficulty: q.difficulty ?? null,
  };
}

/** Asks the AI for topic tags; the student ticks the ones that fit and saves them. Nothing is tagged automatically. */
function SuggestTopicsDialog({ question, onClose }: { question: Question; onClose: () => void }) {
  const qc = useQueryClient();
  const [result, setResult] = useState<TopicSuggestions | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [picked, setPicked] = useState<string[]>([]);
  const [busy, setBusy] = useState(true);
  useEffect(() => {
    let live = true;
    college.suggestTopics(question.id).then((r) => { if (live) { setResult(r); setPicked(r.suggestions.map((x) => x.conceptId)); } })
      .catch((e) => { if (live) setError(errorMessage(e)); })
      .finally(() => { if (live) setBusy(false); });
    return () => { live = false; };
  }, [question.id]);
  const save = async () => {
    setBusy(true);
    try {
      const ids = Array.from(new Set([...question.concepts.map((c) => c.id), ...picked]));
      await college.updateQuestion(question.id, question.version, { ...toInput(question), conceptIds: ids });
      await qc.invalidateQueries({ queryKey: ['college', 'questions'] });
      await qc.invalidateQueries({ queryKey: ['college', 'patterns'] });
      toast.success('Topics saved');
      onClose();
    } catch (e) {
      toast.error(errorMessage(e));
      setBusy(false);
    }
  };
  return (
    <Dialog open onOpenChange={(o) => !o && onClose()} title="Suggested topics">
      <div className="stack">
        {busy && !result && !error && <p role="status">Asking the AI…</p>}
        {error && <div role="alert" className="notice info">{error}</div>}
        {result && (
          <>
            <p className="muted text-sm" style={{ margin: 0 }}>{result.note}</p>
            {result.suggestions.length === 0 ? <p>The AI found no matching topic. You can tag the topics yourself with Edit.</p> : (
              <ChipMultiSelect legend="Tick the topics that fit this question" values={picked} onChange={setPicked}
                options={result.suggestions.map((x) => ({ value: x.conceptId, label: `${x.title} (${Math.round(x.confidence * 100)}% sure)` }))} />
            )}
          </>
        )}
        <div className="row">
          {result && result.suggestions.length > 0 && <Button onClick={save} disabled={busy || picked.length === 0}>Save selected topics</Button>}
          <Button variant="secondary" onClick={onClose}>Close</Button>
        </div>
      </div>
    </Dialog>
  );
}

function QuestionDialog({ open, onOpenChange, question, defaultSubjectId }: {
  open: boolean; onOpenChange: (o: boolean) => void; question?: Question; defaultSubjectId?: string;
}) {
  const qc = useQueryClient();
  const subjects = useQuery({ queryKey: collegeKeys.subjects, queryFn: college.subjects, enabled: open });
  const [form, setForm] = useState<QuestionInput>(() => question ? {
    origin: question.origin === 'PREVIOUS_YEAR' ? 'PREVIOUS_YEAR' : 'STUDENT_ADDED', subjectId: question.subjectId ?? '',
    unitId: question.unitId ?? null, conceptIds: question.concepts.map((c) => c.id), questionType: question.questionType,
    marks: question.marks ?? null, examYear: question.examYear ?? null, examSession: question.examSession ?? null,
    stem: question.stem, modelAnswer: question.modelAnswer ?? null, difficulty: question.difficulty ?? null,
  } : {
    origin: 'PREVIOUS_YEAR', subjectId: defaultSubjectId ?? '', unitId: null, conceptIds: [], questionType: 'SHORT_ANSWER',
    marks: null, examYear: null, examSession: null, stem: '', modelAnswer: null, difficulty: null,
  });
  const subject = useQuery({
    queryKey: collegeKeys.subject(form.subjectId), queryFn: () => college.subject(form.subjectId), enabled: open && !!form.subjectId,
  });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  const set = (patch: Partial<QuestionInput>) => setForm({ ...form, ...patch });
  const topics = (subject.data?.units ?? []).filter((u) => !form.unitId || u.id === form.unitId).flatMap((u) => u.topics);

  const submit = async () => {
    setErrors({});
    setSaving(true);
    try {
      const body = { ...form, unitId: form.unitId || null, modelAnswer: form.modelAnswer || null, examSession: form.examSession || null };
      if (body.origin !== 'PREVIOUS_YEAR') { body.examYear = null; body.examSession = null; }
      if (question) await college.updateQuestion(question.id, question.version, body);
      else await college.addQuestion(body);
      await qc.invalidateQueries({ queryKey: ['college', 'questions'] });
      await qc.invalidateQueries({ queryKey: ['college', 'patterns'] });
      toast.success(question ? 'Question updated' : 'Question added');
      onOpenChange(false);
    } catch (e) {
      if (e instanceof ApiError) setErrors(e.fieldErrors);
      toast.error(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange} title={question ? 'Edit question' : 'Add a question'}>
      <div className="stack">
        <ChoiceGroup<Origin> legend="Where is it from?" name="origin" value={form.origin} onChange={(origin) => set({ origin })}
          options={[{ value: 'PREVIOUS_YEAR', label: 'A past exam paper' }, { value: 'STUDENT_ADDED', label: 'My own practice question' }]} />
        <SelectField label="Subject" value={form.subjectId} error={errors.subjectId}
          onChange={(e) => set({ subjectId: e.target.value, unitId: null, conceptIds: [] })}
          options={[{ value: '', label: subjects.isPending ? 'Loading…' : 'Choose…' }, ...(subjects.data ?? []).map((s) => ({ value: s.id, label: s.name }))]} />
        {subject.data && subject.data.units.length > 0 && (
          <SelectField label="Unit (optional)" value={form.unitId ?? ''} error={errors.unitId} onChange={(e) => set({ unitId: e.target.value || null, conceptIds: [] })}
            options={[{ value: '', label: 'Not sure' }, ...subject.data.units.map((u) => ({ value: u.id, label: `Unit ${u.number}: ${u.title}` }))]} />
        )}
        <TextAreaField label="Question" rows={4} value={form.stem} error={errors.stem} onChange={(e) => set({ stem: e.target.value })} />
        <div className="grid-3">
          <SelectField label="Type" value={form.questionType} onChange={(e) => set({ questionType: e.target.value })}
            options={QUESTION_TYPES.map((t) => ({ value: t, label: humanize(t) }))} />
          <TextField label="Marks" type="number" min={1} max={100} value={form.marks ?? ''} error={errors.marks}
            onChange={(e) => set({ marks: e.target.value ? Number(e.target.value) : null })} />
          <SelectField label="Difficulty (optional)" value={String(form.difficulty ?? '')} onChange={(e) => set({ difficulty: e.target.value ? Number(e.target.value) : null })}
            options={[{ value: '', label: 'Not set' }, ...[1, 2, 3, 4, 5].map((d) => ({ value: String(d), label: `${d} of 5` }))]} />
        </div>
        {form.origin === 'PREVIOUS_YEAR' && (
          <div className="grid-2">
            <TextField label="Exam year" type="number" min={1990} max={new Date().getFullYear()} value={form.examYear ?? ''} error={errors.examYear}
              onChange={(e) => set({ examYear: e.target.value ? Number(e.target.value) : null })} />
            <TextField label="Session (optional)" placeholder="e.g. April/May" value={form.examSession ?? ''} error={errors.examSession}
              onChange={(e) => set({ examSession: e.target.value })} />
          </div>
        )}
        {topics.length > 0 && (
          <ChipMultiSelect legend="Which topics does it test? (optional)" values={form.conceptIds ?? []} onChange={(conceptIds) => set({ conceptIds })}
            options={topics.map((t) => ({ value: t.id, label: t.title }))} max={10} />
        )}
        <TextAreaField label="Model answer or notes (optional)" rows={3} value={form.modelAnswer ?? ''} onChange={(e) => set({ modelAnswer: e.target.value })} />
        <div className="row"><Button onClick={submit} loading={saving}>{question ? 'Save changes' : 'Add question'}</Button></div>
      </div>
    </Dialog>
  );
}

function QuestionList({ subjectId }: { subjectId: string }) {
  const qc = useQueryClient();
  const [type, setType] = useState('');
  const [origin, setOrigin] = useState('');
  const [year, setYear] = useState('');
  const [q, setQ] = useState('');
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<Question | null>(null);
  const [suggesting, setSuggesting] = useState<Question | null>(null);
  const [adding, setAdding] = useState(false);
  const filters = { subjectId: subjectId || undefined, type: type || undefined, origin: origin || undefined, year: year || undefined, q: q || undefined, page, size: 20 };
  const result = useQuery({ queryKey: collegeKeys.questions(filters), queryFn: () => college.questions(filters), placeholderData: keepPreviousData });
  const reset = (fn: () => void) => { fn(); setPage(0); };

  const remove = async (question: Question) => {
    if (!window.confirm('Delete this question?')) return;
    try {
      await college.deleteQuestion(question.id);
      await qc.invalidateQueries({ queryKey: ['college', 'questions'] });
      await qc.invalidateQueries({ queryKey: ['college', 'patterns'] });
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  return (
    <div className="stack">
      <div className="row-between">
        <div className="grid-3" style={{ flex: 1 }}>
          <SelectField label="Type" value={type} onChange={(e) => reset(() => setType(e.target.value))}
            options={[{ value: '', label: 'Any type' }, ...QUESTION_TYPES.map((t) => ({ value: t, label: humanize(t) }))]} />
          <SelectField label="Source" value={origin} onChange={(e) => reset(() => setOrigin(e.target.value))}
            options={[{ value: '', label: 'Any source' }, { value: 'PREVIOUS_YEAR', label: 'Past papers' }, { value: 'STUDENT_ADDED', label: 'Added by you' }, { value: 'CURATED', label: 'Curated' }]} />
          <TextField label="Year" type="number" value={year} onChange={(e) => reset(() => setYear(e.target.value))} />
        </div>
      </div>
      <div className="inline-form">
        <TextField label="Search the question text" type="search" value={q} onChange={(e) => reset(() => setQ(e.target.value))} />
        <Button icon={<Plus size={18} aria-hidden="true" />} onClick={() => setAdding(true)}>Add question</Button>
      </div>
      <Loadable query={result}>
        {(p) => p.items.length === 0 ? (
          <EmptyState icon={<FileQuestion aria-hidden="true" />} title="No questions found"
            message="Add questions from your past papers, or upload a past paper on the Documents page."
            action={<Button onClick={() => setAdding(true)}>Add a question</Button>} />
        ) : (
          <div className="stack">
            <p className="item-meta" aria-live="polite">{p.totalItems} question{p.totalItems === 1 ? '' : 's'}</p>
            <ul className="list">
              {p.items.map((x) => (
                <li key={x.id} className="list-row" style={{ alignItems: 'flex-start' }}>
                  <div className="stack-sm" style={{ flex: '1 1 300px' }}>
                    <div className="row">
                      <Badge tone={x.origin === 'PREVIOUS_YEAR' ? 'info' : x.origin === 'AI_GENERATED' ? 'attention' : 'neutral'}>{x.originLabel}</Badge>
                      {x.marks ? <span className="item-meta">{x.marks} marks</span> : null}
                      <span className="item-meta">{humanize(x.questionType)}</span>
                    </div>
                    <p style={{ margin: 0, whiteSpace: 'pre-wrap' }}>{x.stem}</p>
                    <div className="item-meta">
                      {x.subjectName}{x.unitNumber ? ` · Unit ${x.unitNumber}` : ''}
                      {x.concepts.length ? ` · ${x.concepts.map((c) => c.title).join(', ')}` : ''}
                      {x.sourceDocumentName ? ` · from ${x.sourceDocumentName}` : ''}
                    </div>
                  </div>
                  {x.editable && (
                    <div className="row">
                      <Button variant="secondary" size="sm" onClick={() => setEditing(x)}>Edit</Button>
                      {x.subjectId && <Button variant="ghost" size="sm" onClick={() => setSuggesting(x)}>Suggest topics (AI)</Button>}
                      <Button variant="ghost" size="sm" onClick={() => remove(x)}>Delete</Button>
                    </div>
                  )}
                </li>
              ))}
            </ul>
            {p.totalPages > 1 && (
              <nav aria-label="Pages" className="row">
                <Button variant="secondary" size="sm" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</Button>
                <span className="item-meta">Page {p.page + 1} of {p.totalPages}</span>
                <Button variant="secondary" size="sm" disabled={page + 1 >= p.totalPages} onClick={() => setPage(page + 1)}>Next</Button>
              </nav>
            )}
          </div>
        )}
      </Loadable>
      {adding && <QuestionDialog open onOpenChange={setAdding} defaultSubjectId={subjectId} />}
      {editing && <QuestionDialog open onOpenChange={(o) => !o && setEditing(null)} question={editing} />}
      {suggesting && <SuggestTopicsDialog question={suggesting} onClose={() => setSuggesting(null)} />}
    </div>
  );
}

function PatternsView({ subjectId }: { subjectId: string }) {
  const patterns = useQuery({ queryKey: collegeKeys.patterns(subjectId), queryFn: () => college.patterns(subjectId), enabled: !!subjectId });
  if (!subjectId) return <p className="muted">Choose a subject above to see how often each unit came up in the papers you added.</p>;
  return (
    <Loadable query={patterns}>
      {(p) => (
        <div className="stack">
          <div role="note" className="notice info">{p.note}</div>
          {p.totalPapers === 0 ? (
            <EmptyState title="No past papers yet" message="Add past-paper questions with their exam year to see patterns." />
          ) : (
            <>
              <p className="item-meta">Based on {p.totalPapers} paper{p.totalPapers === 1 ? '' : 's'}: {p.papers.map((x) => `${x.year}${x.session ? ` ${x.session}` : ''}`).join(', ')}</p>
              {([['By unit', p.units], ['By topic', p.concepts]] as const).map(([title, rows]) => rows.length > 0 && (
                <Card key={title} aria-label={title}>
                  <h3 className="card-title">{title}</h3>
                  <table className="simple">
                    <thead><tr><th scope="col">{title === 'By unit' ? 'Unit' : 'Topic'}</th><th scope="col">Papers</th><th scope="col">Questions</th><th scope="col">Marks</th></tr></thead>
                    <tbody>
                      {rows.map((r) => (
                        <tr key={r.id}><th scope="row">{r.label}<div className="item-meta">{r.text}</div></th><td>{r.papers}</td><td>{r.questions}</td><td>{r.marks}</td></tr>
                      ))}
                    </tbody>
                  </table>
                </Card>
              ))}
              {p.questionsWithoutUnit > 0 && <p className="item-meta">{p.questionsWithoutUnit} question(s) have no unit yet, so they are not counted above.</p>}
            </>
          )}
        </div>
      )}
    </Loadable>
  );
}

export default function QuestionsPage() {
  const subjects = useQuery({ queryKey: collegeKeys.subjects, queryFn: college.subjects });
  const [subjectId, setSubjectId] = useState('');
  return (
    <div className="page stack">
      <Crumb><Link to="/app/college"><ArrowLeft size={16} aria-hidden="true" />College Learning</Link></Crumb>
      <header className="page-header">
        <h1>Question bank</h1>
        <p>Past-paper questions and your own practice questions, linked to units and topics.</p>
      </header>
      <SelectField label="Subject" value={subjectId} onChange={(e) => setSubjectId(e.target.value)}
        options={[{ value: '', label: 'All subjects' }, ...(subjects.data ?? []).map((s) => ({ value: s.id, label: s.name }))]} />
      <Tabs defaultValue="questions">
        <TabsList aria-label="Question bank views">
          <TabsTrigger value="questions">Questions</TabsTrigger>
          <TabsTrigger value="patterns">Past-paper patterns</TabsTrigger>
        </TabsList>
        <TabsContent value="questions"><QuestionList key={subjectId} subjectId={subjectId} /></TabsContent>
        <TabsContent value="patterns"><PatternsView subjectId={subjectId} /></TabsContent>
      </Tabs>
      <Card aria-label="AI help with questions">
        <div className="row-between">
          <div>
            <div className="item-title">AI practice questions</div>
            <p className="muted text-sm" style={{ margin: 0 }}>Topic suggestions are on each question (needs the AI tutor to be set up). You can always tag topics yourself.</p>
          </div>
          <ComingLaterBadge />
        </div>
      </Card>
    </div>
  );
}
