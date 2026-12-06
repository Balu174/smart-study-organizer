import { useState } from 'react';
import { Link } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, CalendarDays, ChevronLeft, ChevronRight, Plus, Trash2 } from 'lucide-react';
import {
  Button, Dialog, EmptyState, IconButton, SelectField, TextAreaField, TextField, toast,
} from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { college, collegeKeys, EVENT_TYPES, type CalendarItem, type EventInput } from '@/lib/api/college';
import { Crumb, Loadable } from '../shared/ui';
import { formatDay, humanize, todayIso } from '../shared/format';
import '../shared/pages.css';

const MONTH_FMT = new Intl.DateTimeFormat('en-IN', { month: 'long', year: 'numeric' });

function monthRange(offset: number) {
  const now = new Date();
  const first = new Date(now.getFullYear(), now.getMonth() + offset, 1);
  const last = new Date(first.getFullYear(), first.getMonth() + 1, 0);
  const iso = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  return { from: iso(first), to: iso(last), label: MONTH_FMT.format(first) };
}

function EventDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (o: boolean) => void }) {
  const qc = useQueryClient();
  const subjects = useQuery({ queryKey: collegeKeys.subjects, queryFn: college.subjects, enabled: open });
  const [form, setForm] = useState<EventInput>({ eventType: 'ASSIGNMENT_DUE', title: '', startDate: todayIso(), endDate: null, subjectId: null, notes: '' });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const submit = async () => {
    setErrors({});
    try {
      await college.addEvent({ ...form, endDate: form.endDate || null, subjectId: form.subjectId || null, notes: form.notes || null });
      await qc.invalidateQueries({ queryKey: ['college', 'calendar'] });
      toast.success('Added to your calendar');
      onOpenChange(false);
    } catch (e) {
      if (e instanceof ApiError) setErrors(e.fieldErrors);
      toast.error(errorMessage(e));
    }
  };
  return (
    <Dialog open={open} onOpenChange={onOpenChange} title="Add a date" description="Exams are added on the Exams page so they get a plan.">
      <div className="stack">
        <SelectField label="What is it?" value={form.eventType} onChange={(e) => setForm({ ...form, eventType: e.target.value })}
          options={EVENT_TYPES.filter((t) => !t.endsWith('_EXAM')).map((t) => ({ value: t, label: humanize(t) }))} />
        <TextField label="Title" value={form.title} error={errors.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
        <div className="grid-2">
          <TextField label="Date" type="date" value={form.startDate} error={errors.startDate} onChange={(e) => setForm({ ...form, startDate: e.target.value })} />
          <TextField label="Until (optional)" type="date" value={form.endDate ?? ''} error={errors.endDate} onChange={(e) => setForm({ ...form, endDate: e.target.value })} />
        </div>
        <SelectField label="Subject (optional)" value={form.subjectId ?? ''} onChange={(e) => setForm({ ...form, subjectId: e.target.value })}
          options={[{ value: '', label: 'None' }, ...(subjects.data ?? []).map((s) => ({ value: s.id, label: s.name }))]} />
        <TextAreaField label="Notes (optional)" value={form.notes ?? ''} onChange={(e) => setForm({ ...form, notes: e.target.value })} />
        <div><Button onClick={submit}>Add</Button></div>
      </div>
    </Dialog>
  );
}

export default function CalendarPage() {
  const qc = useQueryClient();
  const [offset, setOffset] = useState(0);
  const [adding, setAdding] = useState(false);
  const range = monthRange(offset);
  const items = useQuery({ queryKey: collegeKeys.calendar(range.from, range.to), queryFn: () => college.calendar(range.from, range.to) });

  const remove = async (i: CalendarItem) => {
    try {
      await college.deleteEvent(i.id);
      await qc.invalidateQueries({ queryKey: ['college', 'calendar'] });
      toast.success('Removed');
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  const byDay = (list: CalendarItem[]) => {
    const m = new Map<string, CalendarItem[]>();
    list.forEach((i) => m.set(i.startDate, [...(m.get(i.startDate) ?? []), i]));
    return [...m.entries()].sort(([a], [b]) => a.localeCompare(b));
  };

  return (
    <div className="page stack">
      <Crumb><Link to="/app/college"><ArrowLeft size={16} aria-hidden="true" />College Learning</Link></Crumb>
      <header className="page-header row-between">
        <div><h1>Academic calendar</h1><p>Exams, deadlines and holidays. Every date shows where it came from.</p></div>
        <Button icon={<Plus size={18} aria-hidden="true" />} onClick={() => setAdding(true)}>Add a date</Button>
      </header>
      <div className="row-between">
        <IconButton aria-label="Previous month" onClick={() => setOffset(offset - 1)}><ChevronLeft aria-hidden="true" /></IconButton>
        <h2 style={{ margin: 0, fontSize: 'var(--text-xl)' }} aria-live="polite">{range.label}</h2>
        <IconButton aria-label="Next month" onClick={() => setOffset(offset + 1)}><ChevronRight aria-hidden="true" /></IconButton>
      </div>
      <Loadable query={items}>
        {(list) => list.length === 0 ? (
          <EmptyState icon={<CalendarDays aria-hidden="true" />} title="Nothing this month"
            message="Add a date, or upload your academic calendar to add many dates at once."
            action={<Link to="/app/college/documents">Upload a calendar</Link>} />
        ) : (
          <div className="stack">
            {byDay(list).map(([day, entries]) => (
              <section key={day} className="day-block" aria-label={formatDay(day)}>
                <div className="day-head"><h3>{formatDay(day)}</h3></div>
                <ul className="list">
                  {entries.map((i) => (
                    <li key={`${i.kind}-${i.id}`} className="list-row">
                      <div>
                        <div className="item-title">{i.title}</div>
                        <div className="item-meta">
                          {i.kind === 'EXAM' ? 'Exam' : humanize(i.eventType)}{i.subjectName ? ` · ${i.subjectName}` : ''}
                          {i.endDate && i.endDate !== i.startDate ? ` · until ${formatDay(i.endDate)}` : ''} · {i.source}
                        </div>
                      </div>
                      {i.kind === 'EXAM' ? (
                        <Link to={`/app/college/exams/${i.examId ?? i.id}/plan`}>Open plan</Link>
                      ) : (
                        <IconButton aria-label={`Remove ${i.title}`} onClick={() => remove(i)}><Trash2 size={18} aria-hidden="true" /></IconButton>
                      )}
                    </li>
                  ))}
                </ul>
              </section>
            ))}
          </div>
        )}
      </Loadable>
      {adding && <EventDialog open={adding} onOpenChange={setAdding} />}
    </div>
  );
}
