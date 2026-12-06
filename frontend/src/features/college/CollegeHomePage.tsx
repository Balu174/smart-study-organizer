import { useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { BookOpen, CalendarDays, CalendarRange, FileQuestion, FileUp, GraduationCap, Plus, School, Target } from 'lucide-react';
import {
  Button, ButtonLink, Card, Dialog, EmptyState, ProgressBar, SelectField, TextField, toast,
} from '@/design-system/components';
import { usePreferences } from '@/lib/preferences';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { DAYS } from '@/lib/api/types';
import { college, collegeKeys, SUBJECT_CATEGORIES } from '@/lib/api/college';
import { Loadable, SampleBadge } from '../shared/ui';
import { formatDay, humanize } from '../shared/format';
import '../shared/pages.css';

const DAY_SHORT: Record<string, string> = {
  MONDAY: 'Mon', TUESDAY: 'Tue', WEDNESDAY: 'Wed', THURSDAY: 'Thu', FRIDAY: 'Fri', SATURDAY: 'Sat', SUNDAY: 'Sun',
};

/** Adds a subject to the student's own (editable) syllabus, creating that syllabus first if needed. */
export function AddSubjectDialog({ open, onOpenChange }: { open: boolean; onOpenChange: (o: boolean) => void }) {
  const qc = useQueryClient();
  const [name, setName] = useState('');
  const [code, setCode] = useState('');
  const [category, setCategory] = useState('GENERAL');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const add = useMutation({
    mutationFn: async () => {
      const mine = await college.myCurricula();
      const own = mine.find((c) => c.mine && c.visibility === 'PRIVATE') ?? (await college.createOwnCurriculum());
      return college.addSubject(own.id, { name, code: code || null, category });
    },
  });
  const submit = async () => {
    setErrors({});
    try {
      await add.mutateAsync();
      await qc.invalidateQueries({ queryKey: ['college'] });
      toast.success(`${name} added`);
      setName('');
      setCode('');
      onOpenChange(false);
    } catch (e) {
      if (e instanceof ApiError) setErrors(e.fieldErrors);
      toast.error(errorMessage(e));
    }
  };
  return (
    <Dialog open={open} onOpenChange={onOpenChange} title="Add a subject"
      description="Type the subject as it appears in your syllabus. You can add units and topics next.">
      <div className="stack">
        <TextField label="Subject name" value={name} error={errors.name} onChange={(e) => setName(e.target.value)} />
        <TextField label="Subject code (optional)" value={code} error={errors.code} onChange={(e) => setCode(e.target.value)} />
        <SelectField label="Kind of subject" value={category} onChange={(e) => setCategory(e.target.value)}
          hint="Calculation and step-by-step subjects get a prerequisite map; theory subjects get a coverage map."
          options={SUBJECT_CATEGORIES.map((c) => ({ value: c, label: humanize(c) }))} />
        <div className="row"><Button onClick={submit} loading={add.isPending}>Add subject</Button></div>
      </div>
    </Dialog>
  );
}

function StudyWeek() {
  const prefs = usePreferences();
  if (!prefs.data) return null;
  const p = prefs.data;
  const week = DAYS.map((d) => ({ d, rest: p.restDays.includes(d), min: p.weekdayMinutes?.[d] ?? p.dailyStudyMinutes }));
  return (
    <Card aria-labelledby="week-title">
      <h3 id="week-title" className="row" style={{ gap: 8 }}><CalendarRange size={20} aria-hidden="true" />Your study week</h3>
      <p className="muted text-sm">Exam plans are built around these times and rest days.</p>
      <ul className="row" style={{ listStyle: 'none', padding: 0, margin: '0 0 var(--space-4)', gap: 6 }}>
        {week.map(({ d, rest, min }) => (
          <li key={d} className="badge" style={{ flexDirection: 'column', borderRadius: 8, padding: '4px 8px', minWidth: 44 }}>
            <strong>{DAY_SHORT[d]}</strong>
            <span>{rest ? 'Rest' : `${min}m`}</span>
          </li>
        ))}
      </ul>
      <ButtonLink to="/app/settings?tab=study" variant="secondary">Adjust study time</ButtonLink>
    </Card>
  );
}

export default function CollegeHomePage() {
  const [params, setParams] = useSearchParams();
  const profile = useQuery({ queryKey: collegeKeys.profile, queryFn: college.profile });
  const subjects = useQuery({ queryKey: collegeKeys.subjects, queryFn: college.subjects, enabled: !!profile.data });
  const exams = useQuery({ queryKey: collegeKeys.exams, queryFn: () => college.exams(), enabled: !!profile.data });
  const [adding, setAdding] = useState(params.get('add') === 'subject');
  const setAddOpen = (o: boolean) => {
    setAdding(o);
    if (!o && params.has('add')) setParams({}, { replace: true });
  };

  return (
    <div className="page stack" style={{ gap: 'var(--space-6)' }}>
      <header className="page-header">
        <h1 className="row" style={{ gap: 12, color: 'var(--color-college-text)' }}>
          <GraduationCap size={30} aria-hidden="true" /> College Learning
        </h1>
        <p>Your syllabus, subjects, exams and an exam plan that fits your week.</p>
      </header>

      <Loadable query={profile}>
        {(p) => !p ? (
          <Card section="college" aria-labelledby="setup-title">
            <h2 id="setup-title" className="card-title">Set up your semester</h2>
            <p className="muted">Choose your college, programme and semester. Then use a syllabus other students added, upload yours, or type it in.</p>
            <div className="row">
              <ButtonLink to="/app/college/setup" icon={<School size={18} aria-hidden="true" />}>Set up my semester</ButtonLink>
            </div>
          </Card>
        ) : (
          <>
            <Card section="college" aria-label="Your semester">
              <div className="row-between">
                <div>
                  <div className="item-title">{p.institutionName}</div>
                  <div className="item-meta">{p.programmeName}{p.regulationCode ? ` · ${p.regulationCode}` : ''} · Semester {p.currentSemester} · {p.academicYear}</div>
                </div>
                <div className="row">{p.sample && <SampleBadge />}<ButtonLink to="/app/college/setup" variant="ghost">Change</ButtonLink></div>
              </div>
            </Card>

            <nav aria-label="College tools" className="grid-3">
              <ButtonLink to="/app/college/exams" variant="secondary" icon={<Target size={18} aria-hidden="true" />}>Exams and plans</ButtonLink>
              <ButtonLink to="/app/college/calendar" variant="secondary" icon={<CalendarDays size={18} aria-hidden="true" />}>Academic calendar</ButtonLink>
              <ButtonLink to="/app/college/documents" variant="secondary" icon={<FileUp size={18} aria-hidden="true" />}>Documents</ButtonLink>
              <ButtonLink to="/app/college/questions" variant="secondary" icon={<FileQuestion size={18} aria-hidden="true" />}>Question bank</ButtonLink>
            </nav>

            <section aria-labelledby="exams-title" className="stack-sm">
              <h2 id="exams-title" style={{ fontSize: 'var(--text-xl)', margin: 0 }}>Coming up</h2>
              <Loadable query={exams}>
                {(list) => list.length === 0 ? (
                  <EmptyState icon={<Target aria-hidden="true" />} title="No exams added yet"
                    message="Add your next internal or semester exam to get a day-by-day plan."
                    action={<ButtonLink to="/app/college/exams?add=1">Add an exam</ButtonLink>} />
                ) : (
                  <ul className="list">
                    {list.slice(0, 4).map((e) => (
                      <li key={e.id} className="list-row">
                        <div>
                          <div className="item-title">{e.name} — {e.subjectName}</div>
                          <div className="item-meta">{formatDay(e.examDate)} · {e.daysLeft === 0 ? 'today' : `${e.daysLeft} days left`}{e.sample ? ' · SAMPLE' : ''}</div>
                        </div>
                        <ButtonLink to={`/app/college/exams/${e.id}/plan`} variant="secondary" size="sm">Open plan</ButtonLink>
                      </li>
                    ))}
                  </ul>
                )}
              </Loadable>
            </section>

            <section aria-labelledby="subjects-title" className="stack-sm">
              <div className="row-between">
                <h2 id="subjects-title" style={{ fontSize: 'var(--text-xl)', margin: 0 }}>Subjects</h2>
                <Button variant="secondary" icon={<Plus size={18} aria-hidden="true" />} onClick={() => setAddOpen(true)}>Add subject</Button>
              </div>
              <Loadable query={subjects}>
                {(list) => list.length === 0 ? (
                  <EmptyState icon={<BookOpen aria-hidden="true" />} title="No subjects yet"
                    message="Use a syllabus other students added, upload your syllabus, or add subjects yourself."
                    action={<div className="row"><ButtonLink to="/app/college/setup">Find my syllabus</ButtonLink>
                      <Button variant="secondary" onClick={() => setAddOpen(true)}>Add a subject</Button></div>} />
                ) : (
                  <div className="grid-2">
                    {list.map((s) => (
                      <Card key={s.id} as="article" aria-labelledby={`s-${s.id}`}>
                        <h3 id={`s-${s.id}`} style={{ marginBottom: 4 }}><Link to={`/app/college/subjects/${s.id}`}>{s.name}</Link></h3>
                        <p className="item-meta">{s.code ? `${s.code} · ` : ''}{s.unitCount} units · {s.topicCount} topics · {s.mapMode === 'COVERAGE' ? 'Coverage map' : 'Prerequisite map'}</p>
                        <ProgressBar value={s.topicCount ? (100 * s.topicsUnderstood) / s.topicCount : 0} label={`${s.name}: topics understood`} />
                        <p className="item-meta" style={{ marginTop: 4 }}>{s.topicsUnderstood} of {s.topicCount} topics understood</p>
                      </Card>
                    ))}
                  </div>
                )}
              </Loadable>
            </section>
            <StudyWeek />
          </>
        )}
      </Loadable>
      <AddSubjectDialog open={adding} onOpenChange={setAddOpen} />
    </div>
  );
}
