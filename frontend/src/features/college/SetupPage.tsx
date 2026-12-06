import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Building2, Plus, Search } from 'lucide-react';
import {
  Badge, Button, ButtonLink, Card, Checkbox, EmptyState, SelectField, Stepper, TextField, toast,
} from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { college, collegeKeys, type AcademicProfile, type Institution, type ProfileInput } from '@/lib/api/college';
import { Crumb, Loadable, SampleBadge, SourceBadge } from '../shared/ui';
import '../shared/pages.css';

const INSTITUTION_TYPES = [
  { value: 'UNIVERSITY', label: 'University' },
  { value: 'AFFILIATED_COLLEGE', label: 'College (affiliated to a university)' },
  { value: 'AUTONOMOUS_COLLEGE', label: 'Autonomous college' },
  { value: 'BOARD', label: 'Board' },
];

function currentAcademicYear(): string {
  const d = new Date();
  const start = d.getMonth() >= 5 ? d.getFullYear() : d.getFullYear() - 1;
  return `${start}-${String((start + 1) % 100).padStart(2, '0')}`;
}

/** Type-ahead search over the shared catalogue, with "Add a missing college" when it isn't there. */
function InstitutionPicker({ value, onChange }: { value: Institution | null; onChange: (i: Institution | null) => void }) {
  const [text, setText] = useState('');
  const [debounced, setDebounced] = useState('');
  const [adding, setAdding] = useState(false);
  const [form, setForm] = useState({ name: '', type: 'AFFILIATED_COLLEGE', city: '', state: '' });
  const [errors, setErrors] = useState<Record<string, string>>({});
  useEffect(() => {
    const t = setTimeout(() => setDebounced(text.trim()), 250);
    return () => clearTimeout(t);
  }, [text]);
  const results = useQuery({
    queryKey: ['catalog', 'institutions', debounced],
    queryFn: () => college.catalog.institutions(debounced),
    enabled: debounced.length >= 2,
  });
  const add = useMutation({ mutationFn: college.catalog.addInstitution });

  const submitNew = async () => {
    setErrors({});
    try {
      const created = await add.mutateAsync({ name: form.name, type: form.type, city: form.city || undefined, state: form.state || undefined });
      onChange(created);
      setAdding(false);
      toast.success('Added. It is marked "Student added — not verified yet".');
    } catch (e) {
      if (e instanceof ApiError) setErrors(e.fieldErrors);
      toast.error(errorMessage(e));
    }
  };

  if (value) {
    return (
      <div className="list-row">
        <div>
          <div className="item-title">{value.name}</div>
          <div className="item-meta">
            {[value.city, value.state].filter(Boolean).join(', ')}
            {value.parentUniversityName ? ` · affiliated to ${value.parentUniversityName}` : ''}
          </div>
        </div>
        <div className="row">
          {value.sample ? <SampleBadge /> : !value.verified && <Badge tone="info">Student added — not verified yet</Badge>}
          <Button variant="ghost" onClick={() => onChange(null)}>Change</Button>
        </div>
      </div>
    );
  }

  return (
    <div className="stack-sm">
      <TextField label="Search for your college or university" value={text} onChange={(e) => setText(e.target.value)}
        hint="Type at least 2 letters, e.g. the city or a word from the name." autoComplete="off" />
      {debounced.length >= 2 && (
        <div className="picker-results" aria-live="polite">
          {results.isPending && <p className="muted text-sm">Searching…</p>}
          {results.isError && <p className="text-sm">{errorMessage(results.error)}</p>}
          {results.data && results.data.length === 0 && <p className="muted text-sm">No match for “{debounced}”.</p>}
          {results.data && results.data.length > 0 && (
            <ul className="list" aria-label="Search results">
              {results.data.map((i) => (
                <li key={i.id}>
                  <button type="button" className="list-row" style={{ width: '100%', cursor: 'pointer', textAlign: 'left' }}
                    onClick={() => onChange(i)}>
                    <span>
                      <span className="item-title">{i.name}</span>
                      <span className="item-meta" style={{ display: 'block' }}>
                        {[i.city, i.state].filter(Boolean).join(', ')}
                      </span>
                    </span>
                    {i.sample ? <Badge tone="attention">SAMPLE</Badge> : !i.verified && <Badge tone="info">Not verified yet</Badge>}
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
      {!adding ? (
        <div>
          <Button variant="secondary" icon={<Plus size={18} aria-hidden="true" />}
            onClick={() => { setAdding(true); setForm((f) => ({ ...f, name: text })); }}>
            Can’t find it? Add a missing college
          </Button>
        </div>
      ) : (
        <Card aria-label="Add a missing college">
          <h3 className="row" style={{ gap: 8 }}><Building2 size={20} aria-hidden="true" />Add a missing college</h3>
          <p className="muted text-sm">It will be visible to other students as “Student added — not verified yet” until an admin checks it.</p>
          <div className="stack">
            <TextField label="Name" value={form.name} error={errors.name} onChange={(e) => setForm({ ...form, name: e.target.value })} />
            <SelectField label="Type" value={form.type} options={INSTITUTION_TYPES} onChange={(e) => setForm({ ...form, type: e.target.value })} />
            <div className="grid-2">
              <TextField label="City (optional)" value={form.city} onChange={(e) => setForm({ ...form, city: e.target.value })} />
              <TextField label="State (optional)" value={form.state} onChange={(e) => setForm({ ...form, state: e.target.value })} />
            </div>
            <div className="row">
              <Button onClick={submitNew} loading={add.isPending}>Add college</Button>
              <Button variant="ghost" onClick={() => setAdding(false)}>Cancel</Button>
            </div>
          </div>
        </Card>
      )}
    </div>
  );
}

function ProfileForm({ existing, onSaved }: { existing: AcademicProfile | null; onSaved: () => void }) {
  const qc = useQueryClient();
  const [institution, setInstitution] = useState<Institution | null>(existing ? {
    id: existing.institutionId, name: existing.institutionName, type: existing.institutionType, verified: existing.catalogueVerified,
    addedByMe: false, sample: existing.sample,
  } : null);
  const [programmeId, setProgrammeId] = useState(existing?.programmeId ?? '');
  const [regulationId, setRegulationId] = useState(existing?.regulationId ?? '');
  const [year, setYear] = useState(existing?.currentYear ?? 1);
  const [semester, setSemester] = useState(existing?.currentSemester ?? 1);
  const [academicYear, setAcademicYear] = useState(existing?.academicYear ?? currentAcademicYear());
  const [newProgramme, setNewProgramme] = useState<{ name: string; level: string; semesters: number } | null>(null);
  const [newRegulation, setNewRegulation] = useState<string | null>(null);
  const [errors, setErrors] = useState<Record<string, string>>({});

  const programmes = useQuery({
    queryKey: ['catalog', 'programmes', institution?.id],
    queryFn: () => college.catalog.programmes(institution!.id),
    enabled: !!institution?.id,
  });
  const regulations = useQuery({
    queryKey: ['catalog', 'regulations', programmeId],
    queryFn: () => college.catalog.regulations(programmeId),
    enabled: !!programmeId,
  });
  const save = useMutation({ mutationFn: (p: ProfileInput) => college.saveProfile(p, existing?.version) });

  const addProgramme = async () => {
    if (!newProgramme || !institution) return;
    try {
      const p = await college.catalog.addProgramme({ institutionId: institution.id, name: newProgramme.name, level: newProgramme.level,
        durationSemesters: newProgramme.semesters });
      await programmes.refetch();
      setProgrammeId(p.id);
      setNewProgramme(null);
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  const addRegulation = async () => {
    if (!newRegulation || !programmeId) return;
    try {
      const r = await college.catalog.addRegulation({ programmeId, code: newRegulation });
      await regulations.refetch();
      setRegulationId(r.id);
      setNewRegulation(null);
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  const submit = async () => {
    setErrors({});
    if (!institution) {
      setErrors({ institutionId: 'Choose your college or university.' });
      return;
    }
    try {
      await save.mutateAsync({ institutionId: institution.id, programmeId, regulationId: regulationId || null, currentYear: year,
        currentSemester: semester, academicYear });
      await qc.invalidateQueries({ queryKey: ['college'] });
      toast.success('Profile saved');
      onSaved();
    } catch (e) {
      if (e instanceof ApiError) setErrors(e.fieldErrors);
      toast.error(errorMessage(e));
    }
  };

  return (
    <div className="stack">
      <Card aria-labelledby="college-step">
        <h2 id="college-step" className="card-title">1. Your college</h2>
        <InstitutionPicker value={institution} onChange={(i) => { setInstitution(i); setProgrammeId(''); setRegulationId(''); }} />
        {errors.institutionId && <p className="field-error" role="alert">{errors.institutionId}</p>}
      </Card>

      {institution && (
        <Card aria-labelledby="programme-step">
          <h2 id="programme-step" className="card-title">2. Programme and regulation</h2>
          <div className="stack">
            <SelectField label="Programme" value={programmeId} error={errors.programmeId}
              onChange={(e) => { setProgrammeId(e.target.value); setRegulationId(''); }}
              options={[{ value: '', label: programmes.isPending ? 'Loading…' : 'Choose…' },
                ...(programmes.data ?? []).map((p) => ({ value: p.id, label: `${p.name} (${p.level}, ${p.durationSemesters} semesters)${p.verified ? '' : ' — not verified yet'}` }))]} />
            {newProgramme ? (
              <div className="inline-form">
                <TextField label="Programme name" value={newProgramme.name} placeholder="e.g. B.Com"
                  onChange={(e) => setNewProgramme({ ...newProgramme, name: e.target.value })} />
                <SelectField label="Level" value={newProgramme.level} onChange={(e) => setNewProgramme({ ...newProgramme, level: e.target.value })}
                  options={[{ value: 'UG', label: 'UG' }, { value: 'PG', label: 'PG' }, { value: 'DIPLOMA', label: 'Diploma' }]} />
                <TextField label="Semesters" type="number" min={1} max={16} value={newProgramme.semesters}
                  onChange={(e) => setNewProgramme({ ...newProgramme, semesters: Number(e.target.value) })} />
                <Button onClick={addProgramme}>Add</Button>
                <Button variant="ghost" onClick={() => setNewProgramme(null)}>Cancel</Button>
              </div>
            ) : (
              <div><Button variant="ghost" icon={<Plus size={18} aria-hidden="true" />} onClick={() => setNewProgramme({ name: '', level: 'UG', semesters: 6 })}>Programme missing? Add it</Button></div>
            )}
            {programmeId && (
              <>
                <SelectField label="Regulation / scheme (optional)" value={regulationId}
                  hint="The rule set your syllabus follows, e.g. R2023 or CBCS 2022. Leave it if you’re not sure."
                  onChange={(e) => setRegulationId(e.target.value)}
                  options={[{ value: '', label: 'I’m not sure' }, ...(regulations.data ?? []).map((r) => ({ value: r.id, label: r.code }))]} />
                {newRegulation !== null ? (
                  <div className="inline-form">
                    <TextField label="Regulation code" value={newRegulation} onChange={(e) => setNewRegulation(e.target.value)} />
                    <Button onClick={addRegulation}>Add</Button>
                    <Button variant="ghost" onClick={() => setNewRegulation(null)}>Cancel</Button>
                  </div>
                ) : (
                  <div><Button variant="ghost" icon={<Plus size={18} aria-hidden="true" />} onClick={() => setNewRegulation('')}>Regulation missing? Add it</Button></div>
                )}
              </>
            )}
          </div>
        </Card>
      )}

      {programmeId && (
        <Card aria-labelledby="semester-step">
          <h2 id="semester-step" className="card-title">3. Where you are now</h2>
          <div className="grid-3">
            <TextField label="Year" type="number" min={1} max={8} value={year} error={errors.currentYear} onChange={(e) => setYear(Number(e.target.value))} />
            <TextField label="Semester" type="number" min={1} max={16} value={semester} error={errors.currentSemester} onChange={(e) => setSemester(Number(e.target.value))} />
            <TextField label="Academic year" value={academicYear} error={errors.academicYear} hint="Format: 2026-27"
              onChange={(e) => setAcademicYear(e.target.value)} />
          </div>
          <div className="row" style={{ marginTop: 'var(--space-4)' }}>
            <Button onClick={submit} loading={save.isPending}>Save and find my syllabus</Button>
          </div>
        </Card>
      )}
    </div>
  );
}

/** Syllabi other students already added for the same college, programme, semester and year, or start your own. */
function Matches({ profile }: { profile: AcademicProfile }) {
  const navigate = useNavigate();
  const qc = useQueryClient();
  const matches = useQuery({ queryKey: collegeKeys.matches, queryFn: college.matches });
  const mine = useQuery({ queryKey: collegeKeys.curricula, queryFn: college.myCurricula });
  const [confirmReg, setConfirmReg] = useState<Record<string, boolean>>({});
  const [busy, setBusy] = useState<string | null>(null);

  const use = async (id: string, needsConfirm: boolean) => {
    setBusy(id);
    try {
      await college.useCurriculum(id, needsConfirm ? !!confirmReg[id] : false);
      await qc.invalidateQueries({ queryKey: ['college'] });
      toast.success('Syllabus added to your semester');
      navigate('/app/college');
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setBusy(null);
    }
  };
  const createOwn = async () => {
    setBusy('own');
    try {
      await college.createOwnCurriculum();
      await qc.invalidateQueries({ queryKey: ['college'] });
      navigate('/app/college?add=subject');
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setBusy(null);
    }
  };

  const using = new Set((mine.data ?? []).map((c) => c.id));
  return (
    <Card aria-labelledby="syllabus-step">
      <h2 id="syllabus-step" className="card-title">4. Your syllabus</h2>
      <p className="muted text-sm">
        {profile.institutionName} · {profile.programmeName} · Semester {profile.currentSemester} · {profile.academicYear}
      </p>
      <Loadable query={matches} label="Looking for your syllabus…">
        {(list) => list.length === 0 ? (
          <EmptyState icon={<Search aria-hidden="true" />} title="No syllabus found yet"
            message="Nobody has added this semester’s syllabus yet. Upload your syllabus document or type it in yourself." />
        ) : (
          <ul className="list" aria-label="Matching syllabi">
            {list.map(({ curriculum: c, matchKind }) => {
              const needs = matchKind === 'NEEDS_REGULATION_CONFIRMATION';
              return (
                <li key={c.id} className="list-row" style={{ alignItems: 'flex-start' }}>
                  <div className="stack-sm" style={{ flex: '1 1 260px' }}>
                    <div className="row"><span className="item-title">Semester {c.semesterNo} · {c.academicYear}{c.regulationCode ? ` · ${c.regulationCode}` : ''}</span>
                      <SourceBadge status={c.verificationStatus} sample={c.sample} confirmations={c.confirmationsCount} /></div>
                    <div className="item-meta">{c.subjectCount} subjects: {c.subjectNames.slice(0, 6).join(', ')}{c.subjectNames.length > 6 ? '…' : ''}</div>
                    {needs && !using.has(c.id) && (
                      <Checkbox label={`${c.regulationCode ?? 'This regulation'} is my regulation`} checked={!!confirmReg[c.id]}
                        onChange={(e) => setConfirmReg({ ...confirmReg, [c.id]: e.target.checked })} />
                    )}
                  </div>
                  {using.has(c.id) ? <Badge tone="success">In use</Badge> : (
                    <Button onClick={() => use(c.id, needs)} loading={busy === c.id} disabled={needs && !confirmReg[c.id]}>Use this syllabus</Button>
                  )}
                </li>
              );
            })}
          </ul>
        )}
      </Loadable>
      <div className="row" style={{ marginTop: 'var(--space-4)' }}>
        <ButtonLink to="/app/college/documents" variant="secondary">Upload my syllabus</ButtonLink>
        <Button variant="secondary" onClick={createOwn} loading={busy === 'own'}>Enter it myself</Button>
      </div>
    </Card>
  );
}

export default function SetupPage() {
  const profile = useQuery({ queryKey: collegeKeys.profile, queryFn: college.profile });
  const [editing, setEditing] = useState(false);
  return (
    <div className="page stack">
      <Crumb><Link to="/app/college"><ArrowLeft size={16} aria-hidden="true" />College Learning</Link></Crumb>
      <header className="page-header">
        <h1>Set up your semester</h1>
        <p>Tell us where you study. Your college details are shared; everything you upload stays private.</p>
      </header>
      <Loadable query={profile}>
        {(p) => (
          <>
            <Stepper steps={['College', 'Programme', 'Semester', 'Syllabus']} current={p ? 3 : 0} />
            {!p || editing ? (
              <ProfileForm existing={p} onSaved={() => setEditing(false)} />
            ) : (
              <>
                <Card aria-label="Your profile">
                  <div className="row-between">
                    <div>
                      <div className="item-title">{p.institutionName}</div>
                      <div className="item-meta">{p.programmeName}{p.regulationCode ? ` · ${p.regulationCode}` : ''} · Year {p.currentYear}, semester {p.currentSemester} · {p.academicYear}</div>
                    </div>
                    <div className="row">{p.sample && <SampleBadge />}<Button variant="secondary" onClick={() => setEditing(true)}>Edit</Button></div>
                  </div>
                </Card>
                <Matches profile={p} />
              </>
            )}
          </>
        )}
      </Loadable>
    </div>
  );
}
