import { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { studioApi } from '@/lib/api/studio';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Plus, Target } from 'lucide-react';
import {
  Button, ButtonLink, Checkbox, Dialog, EmptyState, SelectField, Switch, TextField, toast,
} from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { college, collegeKeys, type Exam, type ExamInput } from '@/lib/api/college';
import { Crumb, Loadable, SampleBadge } from '../shared/ui';
import { addDaysIso, formatDay, humanize, todayIso } from '../shared/format';
import '../shared/pages.css';

const KINDS = ['INTERNAL', 'SEMESTER_END', 'PRACTICAL', 'OTHER'];

/** Add or edit an exam: name, subject, date, length, marks and which units it covers. */
export function ExamDialog({ open, onOpenChange, exam }: { open: boolean; onOpenChange: (o: boolean) => void; exam?: Exam }) {
  const qc = useQueryClient();
  const subjects = useQuery({ queryKey: collegeKeys.subjects, queryFn: college.subjects, enabled: open });
  const [form, setForm] = useState<ExamInput>(() => exam ? {
    name: exam.name, examKind: exam.examKind, subjectId: exam.subjectId, examDate: exam.examDate, startTime: exam.startTime ?? null,
    durationMinutes: exam.durationMinutes ?? null, totalMarks: exam.totalMarks ?? null, unitIds: exam.portions.unitIds,
  } : { name: '', examKind: 'INTERNAL', subjectId: '', examDate: addDaysIso(todayIso(), 14), durationMinutes: 60, totalMarks: null, unitIds: [] });
  const subject = useQuery({
    queryKey: collegeKeys.subject(form.subjectId), queryFn: () => college.subject(form.subjectId), enabled: open && !!form.subjectId,
  });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  const set = (patch: Partial<ExamInput>) => setForm({ ...form, ...patch });
  const units = form.unitIds ?? [];

  const submit = async () => {
    setErrors({});
    setSaving(true);
    try {
      if (exam) await college.updateExam(exam.id, exam.version, form);
      else await college.createExam(form);
      await qc.invalidateQueries({ queryKey: ['college'] });
      toast.success(exam ? 'Exam updated. Your plan adjusts if needed.' : 'Exam added');
      onOpenChange(false);
    } catch (e) {
      if (e instanceof ApiError) setErrors(e.fieldErrors);
      toast.error(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange} title={exam ? 'Edit exam' : 'Add an exam'}>
      <div className="stack">
        <TextField label="Exam name" placeholder="e.g. Internal test 1" value={form.name} error={errors.name} onChange={(e) => set({ name: e.target.value })} />
        <div className="grid-2">
          <SelectField label="Type" value={form.examKind} onChange={(e) => set({ examKind: e.target.value })}
            options={KINDS.map((k) => ({ value: k, label: humanize(k) }))} />
          <SelectField label="Subject" value={form.subjectId} error={errors.subjectId} onChange={(e) => set({ subjectId: e.target.value, unitIds: [] })}
            options={[{ value: '', label: subjects.isPending ? 'Loading…' : 'Choose…' }, ...(subjects.data ?? []).map((s) => ({ value: s.id, label: s.name }))]} />
        </div>
        <div className="grid-3">
          <TextField label="Date" type="date" value={form.examDate} error={errors.examDate} onChange={(e) => set({ examDate: e.target.value })} />
          <TextField label="Length (minutes)" type="number" min={5} max={600} value={form.durationMinutes ?? ''}
            error={errors.durationMinutes} onChange={(e) => set({ durationMinutes: e.target.value ? Number(e.target.value) : null })} />
          <TextField label="Total marks" type="number" min={1} value={form.totalMarks ?? ''} error={errors.totalMarks}
            onChange={(e) => set({ totalMarks: e.target.value ? Number(e.target.value) : null })} />
        </div>
        {subject.data && subject.data.units.length > 0 && (
          <fieldset className="choice-group">
            <legend className="field-label">Which units are in this exam? (leave all unticked if you don’t know yet)</legend>
            {subject.data.units.map((u) => (
              <Checkbox key={u.id} label={`Unit ${u.number}: ${u.title}`} checked={units.includes(u.id)}
                onChange={(e) => set({ unitIds: e.target.checked ? [...units, u.id] : units.filter((x) => x !== u.id) })} />
            ))}
          </fieldset>
        )}
        <div className="row"><Button onClick={submit} loading={saving}>{exam ? 'Save changes' : 'Add exam'}</Button></div>
      </div>
    </Dialog>
  );
}

export default function ExamsPage() {
  const [params, setParams] = useSearchParams();
  const qc = useQueryClient();
  const [includePast, setIncludePast] = useState(false);
  const [adding, setAdding] = useState(params.get('add') === '1');
  const [editing, setEditing] = useState<Exam | null>(null);
  const exams = useQuery({ queryKey: [...collegeKeys.exams, includePast], queryFn: () => college.exams(includePast) });

  const setStatus = async (e: Exam, status: string) => {
    try {
      await college.setExamStatus(e.id, status);
      await qc.invalidateQueries({ queryKey: ['college'] });
    } catch (err) {
      toast.error(errorMessage(err));
    }
  };
  const remove = async (e: Exam) => {
    if (!window.confirm(`Delete ${e.name}? Its plan is deleted too.`)) return;
    try {
      await college.deleteExam(e.id);
      await qc.invalidateQueries({ queryKey: ['college'] });
    } catch (err) {
      toast.error(errorMessage(err));
    }
  };

  return (
    <div className="page stack">
      <Crumb><Link to="/app/college"><ArrowLeft size={16} aria-hidden="true" />College Learning</Link></Crumb>
      <header className="page-header row-between">
        <div>
          <h1>Exams and plans</h1>
          <p>Each exam gets a day-by-day plan that fits your study time and adjusts when things change.</p>
        </div>
        <Button icon={<Plus size={18} aria-hidden="true" />} onClick={() => setAdding(true)}>Add exam</Button>
      </header>
      <Switch label="Show past and cancelled exams" checked={includePast} onCheckedChange={setIncludePast} />
      <Loadable query={exams}>
        {(list) => list.length === 0 ? (
          <EmptyState icon={<Target aria-hidden="true" />} title="No exams yet" message="Add your next exam to get a plan."
            action={<Button onClick={() => setAdding(true)}>Add an exam</Button>} />
        ) : (
          <ul className="list">
            {list.map((e) => (
              <li key={e.id} className="list-row" style={{ alignItems: 'flex-start' }}>
                <div className="stack-sm" style={{ flex: '1 1 260px' }}>
                  <div className="row"><span className="item-title">{e.name} — {e.subjectName}</span>{e.sample && <SampleBadge />}</div>
                  <div className="item-meta">
                    {formatDay(e.examDate)} · {e.status === 'UPCOMING' ? (e.daysLeft === 0 ? 'today' : `${e.daysLeft} days left`) : humanize(e.status)}
                    {e.durationMinutes ? ` · ${e.durationMinutes} min` : ''}{e.totalMarks ? ` · ${e.totalMarks} marks` : ''}
                  </div>
                  <div className="item-meta">Portions: {e.portions.labels.length ? e.portions.labels.join(', ') : 'not set (the whole subject is assumed)'}</div>
                </div>
                <div className="row">
                  {e.status === 'UPCOMING' && <ButtonLink to={`/app/college/exams/${e.id}/plan`} size="sm">Open plan</ButtonLink>}
                  {e.status === 'UPCOMING' && <MockExamButton examId={e.id} />}
                  <Button variant="secondary" size="sm" onClick={() => setEditing(e)}>Edit</Button>
                  {e.status === 'UPCOMING'
                    ? <Button variant="ghost" size="sm" onClick={() => setStatus(e, 'DONE')}>Mark as done</Button>
                    : <Button variant="ghost" size="sm" onClick={() => setStatus(e, 'UPCOMING')}>Mark as upcoming</Button>}
                  <Button variant="ghost" size="sm" onClick={() => remove(e)}>Delete</Button>
                </div>
              </li>
            ))}
          </ul>
        )}
      </Loadable>
      {adding && <ExamDialog open={adding} onOpenChange={(o) => { setAdding(o); if (!o) setParams({}, { replace: true }); }} />}
      {editing && <ExamDialog open onOpenChange={(o) => !o && setEditing(null)} exam={editing} />}
    </div>
  );
}

/** Starts a timed mock exam from this exam's pattern, using the questions in your bank for its subject. */
function MockExamButton({ examId }: { examId: string }) {
  const nav = useNavigate();
  const [busy, setBusy] = useState(false);
  return (
    <Button variant="secondary" size="sm" loading={busy} onClick={async () => {
      setBusy(true);
      try {
        const s = await studioApi.start({ type: 'MOCK_EXAM', examId });
        nav(`/app/learn/session/${s.id}`);
      } catch (err) {
        toast.error(errorMessage(err));
        setBusy(false);
      }
    }}>Mock exam</Button>
  );
}
