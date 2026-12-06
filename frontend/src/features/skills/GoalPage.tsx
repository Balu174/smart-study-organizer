import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowDown, ArrowLeft, ArrowUp, Check, Pencil, Plus, RefreshCw, Trash2 } from 'lucide-react';
import {
  Badge, Button, ButtonLink, Card, Checkbox, ComingLaterBadge, Dialog, EmptyState, IconButton, ProgressBar, SelectField,
  StatusChip, Tabs, TabsContent, TabsList, TabsTrigger, TextAreaField, TextField, toast, type KnowledgeState,
} from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import {
  skillKeys, skills, type ConceptInput, type Goal, type GoalConcept, type GoalInput, type GoalStatus, type RoadmapItem, type SkillRoadmap,
} from '@/lib/api/skills';
import { Crumb, Loadable } from '../shared/ui';
import { formatDate, formatDay, humanize, minutesLabel } from '../shared/format';
import { GoalFields } from './NewGoalPage';
import { AiProposalDialog } from './AiProposalDialog';
import '../shared/pages.css';

function useInvalidate(goalId: string) {
  const qc = useQueryClient();
  return () => Promise.all([
    qc.invalidateQueries({ queryKey: skillKeys.goal(goalId) }),
    qc.invalidateQueries({ queryKey: skillKeys.goals }),
    qc.invalidateQueries({ queryKey: skillKeys.roadmap(goalId) }),
    qc.invalidateQueries({ queryKey: ['skills', 'projects'] }),
  ]);
}

// ------------------------------------------------------------------ roadmap

function ItemRow({ item, onChanged }: { item: RoadmapItem; onChanged: () => Promise<unknown> }) {
  const [busy, setBusy] = useState(false);
  // Shown straight away; replaced by the server's answer, or rolled back if saving fails.
  const [optimistic, setOptimistic] = useState<string | null>(null);
  const status = optimistic ?? item.status;
  const done = status === 'DONE';
  const set = async (next: string) => {
    setBusy(true);
    setOptimistic(next);
    try {
      await skills.updateItem(item.id, next);
      await onChanged();
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setOptimistic(null);
      setBusy(false);
    }
  };
  return (
    <li className={`list-row${done ? ' is-done' : ''}`}>
      <div className="row" style={{ flex: '1 1 260px', alignItems: 'flex-start' }}>
        <Checkbox label={<span className="visually-hidden">Mark “{item.title}” as done</span>} checked={done} disabled={busy}
          onChange={(e) => set(e.target.checked ? 'DONE' : (item.status === 'MISSED' ? 'SKIPPED' : 'PENDING'))} />
        <div>
          <div className="item-title">{item.title}</div>
          <div className="item-meta">
            {humanize(item.activityType)} · {minutesLabel(item.minutes)}
            {status !== 'PENDING' && ` · ${humanize(status)}`}
            {item.reason ? ` · ${item.reason}` : ''}
          </div>
        </div>
      </div>
      <div className="row">
        {item.conceptId && status === 'PENDING' && <ButtonLink size="sm" variant="secondary" to={`/app/learn/${item.conceptId}`}>Learn</ButtonLink>}
        {status === 'PENDING' && <Button variant="ghost" size="sm" disabled={busy} onClick={() => set('SKIPPED')}>Skip</Button>}
      </div>
    </li>
  );
}

function RoadmapView({ goal, roadmap, onChanged }: { goal: Goal; roadmap: SkillRoadmap; onChanged: () => Promise<unknown> }) {
  const [busy, setBusy] = useState(false);
  const reschedule = async () => {
    setBusy(true);
    try {
      await skills.reschedule(goal.id);
      await onChanged();
      toast.success('Roadmap rescheduled');
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };
  const pct = roadmap.totalSessions ? (100 * roadmap.doneSessions) / roadmap.totalSessions : 0;
  return (
    <div className="stack">
      {roadmap.lastChange && <div role="status" className="notice info">{roadmap.lastChange}</div>}
      <Card aria-label="Roadmap summary">
        <ProgressBar value={pct} label="Roadmap sessions done" />
        <p className="item-meta" style={{ marginTop: 4 }}>{roadmap.doneSessions} of {roadmap.totalSessions} sessions done · {roadmap.weeklyMinutes} min a week</p>
        {roadmap.projectionReason && <p className="text-sm" style={{ marginBottom: 0 }}>{roadmap.projectionReason}</p>}
        {roadmap.notes.filter((n) => n !== roadmap.projectionReason).map((n) => <p key={n} className="item-meta">{n}</p>)}
        <div className="row" style={{ marginTop: 'var(--space-3)' }}>
          <Button variant="secondary" size="sm" onClick={reschedule} loading={busy} icon={<RefreshCw size={16} aria-hidden="true" />}>Reschedule from today</Button>
          <span className="item-meta">Built {roadmap.generatedBy === 'MANUAL' ? 'from your topics' : 'from the learning path'}</span>
        </div>
      </Card>
      {roadmap.weeks.length === 0 ? (
        <EmptyState title="Everything is scheduled and done" message="Add topics or a project to keep going, or mark this goal complete." />
      ) : roadmap.weeks.map((w) => (
        <section key={w.weekStart} className="day-block" aria-label={`Week of ${formatDay(w.weekStart)}`}>
          <div className="day-head row-between">
            <h3>Week of {formatDay(w.weekStart)}{w.current &&  <Badge tone="info">This week</Badge>}</h3>
            <span className="item-meta">{minutesLabel(w.plannedMinutes)} planned</span>
          </div>
          <ul className="list">{w.items.map((i) => <ItemRow key={i.id} item={i} onChanged={onChanged} />)}</ul>
        </section>
      ))}
    </div>
  );
}

/** Whether the goal's learning path has ready-made topics (category starters have none). */
function useTrackHasTopics(goal: Goal) {
  const track = useQuery({ queryKey: skillKeys.track(goal.skillTrackId ?? ''), queryFn: () => skills.track(goal.skillTrackId!), enabled: !!goal.skillTrackId });
  return !!track.data && track.data.concepts.length > 0;
}

function BuildOptions({ goal, rebuild, onBuilt }: { goal: Goal; rebuild: boolean; onBuilt: () => void }) {
  const [busy, setBusy] = useState<string | null>(null);
  const [aiOpen, setAiOpen] = useState(false);
  const fromTrack = useTrackHasTopics(goal);
  const build = async (mode: 'TRACK' | 'MANUAL') => {
    setBusy(mode);
    try {
      await skills.buildRoadmap(goal.id, mode);
      onBuilt();
      toast.success('Roadmap ready');
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setBusy(null);
    }
  };
  return (
    <Card aria-labelledby="build-title">
      <h2 id="build-title" className="card-title">{rebuild ? 'Rebuild the roadmap' : 'Build your roadmap'}</h2>
      <p className="muted text-sm">Topics are put in a sensible order and spread over your {goal.weeklyMinutes} minutes a week. Sessions you finished are kept.</p>
      <div className="stack-sm">
        {fromTrack && (
          <div className="row-between">
            <span>From the learning path “{goal.skillTrackTitle}”</span>
            <Button onClick={() => build('TRACK')} loading={busy === 'TRACK'} disabled={busy !== null}>Use the learning path</Button>
          </div>
        )}
        <div className="row-between">
          <span>From the topics you added (My topics tab)</span>
          <Button variant={fromTrack ? 'secondary' : 'primary'} onClick={() => build('MANUAL')} loading={busy === 'MANUAL'} disabled={busy !== null}>
            Use my topics
          </Button>
        </div>
        <div className="row-between">
          <span>Let AI propose topics for your goal (you review them first)</span>
          <Button variant="secondary" onClick={() => setAiOpen(true)} disabled={busy !== null}>Ask AI</Button>
        </div>
        {aiOpen && <AiProposalDialog goalId={goal.id} onClose={() => setAiOpen(false)} onAccepted={() => { setAiOpen(false); onBuilt(); }} />}
        <div className="row-between">
          <span>A short placement check to skip what you already know</span>
          <ComingLaterBadge />
        </div>
      </div>
    </Card>
  );
}

function RoadmapTab({ goal }: { goal: Goal }) {
  const invalidate = useInvalidate(goal.id);
  const roadmap = useQuery({
    queryKey: skillKeys.roadmap(goal.id),
    queryFn: async () => {
      try {
        return await skills.roadmap(goal.id);
      } catch (e) {
        if (e instanceof ApiError && e.status === 404) return null;
        throw e;
      }
    },
  });
  const [rebuild, setRebuild] = useState(false);
  if (goal.status !== 'ACTIVE') {
    return <p className="muted">This goal is {humanize(goal.status).toLowerCase()}. Resume it to work on its roadmap.</p>;
  }
  return (
    <Loadable query={roadmap}>
      {(r) => !r ? <BuildOptions goal={goal} rebuild={false} onBuilt={invalidate} /> : (
        <div className="stack">
          <RoadmapView goal={goal} roadmap={r} onChanged={invalidate} />
          {rebuild ? <BuildOptions goal={goal} rebuild onBuilt={() => { setRebuild(false); void invalidate(); }} />
            : <div><Button variant="ghost" onClick={() => setRebuild(true)}>Rebuild the roadmap another way</Button></div>}
        </div>
      )}
    </Loadable>
  );
}

// ------------------------------------------------------------------ topics (builder)

function ConceptDialog({ goalId, concept, all, onClose, onSaved }: {
  goalId: string; concept?: GoalConcept; all: GoalConcept[]; onClose: () => void; onSaved: (list: GoalConcept[]) => void;
}) {
  const [form, setForm] = useState<ConceptInput>(concept
    ? { title: concept.title, summary: concept.summary ?? '', kind: concept.kind, estimatedMinutes: concept.estimatedMinutes, prerequisiteIds: concept.prerequisiteIds }
    : { title: '', summary: '', kind: 'CONCEPTUAL', estimatedMinutes: 45, prerequisiteIds: [] });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  const pre = form.prerequisiteIds ?? [];
  const submit = async () => {
    setErrors({});
    setSaving(true);
    try {
      const body = { ...form, summary: form.summary || null };
      onSaved(concept ? await skills.updateConcept(goalId, concept.id, body) : await skills.addConcept(goalId, body));
      onClose();
    } catch (e) {
      if (e instanceof ApiError) setErrors(e.fieldErrors);
      toast.error(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };
  const others = all.filter((c) => c.id !== concept?.id);
  return (
    <Dialog open onOpenChange={(o) => !o && onClose()} title={concept ? 'Edit topic' : 'Add a topic'}>
      <div className="stack">
        <TextField label="Topic" value={form.title} error={errors.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
        <TextAreaField label="Notes (optional)" rows={2} value={form.summary ?? ''} onChange={(e) => setForm({ ...form, summary: e.target.value })} />
        <div className="grid-2">
          <SelectField label="Kind" value={form.kind} onChange={(e) => setForm({ ...form, kind: e.target.value })}
            options={[{ value: 'CONCEPTUAL', label: 'Understanding an idea' }, { value: 'PROCEDURAL', label: 'A skill to practise' }, { value: 'THEORY', label: 'Reading and theory' }]} />
          <TextField label="Minutes to learn" type="number" min={5} max={600} value={form.estimatedMinutes ?? ''} error={errors.estimatedMinutes}
            onChange={(e) => setForm({ ...form, estimatedMinutes: Number(e.target.value) })} />
        </div>
        {others.length > 0 && (
          <fieldset className="choice-group">
            <legend className="field-label">Learn these first (optional)</legend>
            {errors.prerequisiteIds && <p className="field-error" role="alert">{errors.prerequisiteIds}</p>}
            {others.map((c) => (
              <Checkbox key={c.id} label={c.title} checked={pre.includes(c.id)}
                onChange={(e) => setForm({ ...form, prerequisiteIds: e.target.checked ? [...pre, c.id] : pre.filter((x) => x !== c.id) })} />
            ))}
          </fieldset>
        )}
        <div className="row"><Button onClick={submit} loading={saving}>{concept ? 'Save' : 'Add topic'}</Button></div>
      </div>
    </Dialog>
  );
}

function TopicsTab({ goal }: { goal: Goal }) {
  const qc = useQueryClient();
  const fromTrack = useTrackHasTopics(goal);
  const concepts = useQuery({ queryKey: skillKeys.concepts(goal.id), queryFn: () => skills.concepts(goal.id) });
  const [editing, setEditing] = useState<GoalConcept | 'new' | null>(null);
  const [changed, setChanged] = useState(false);
  const saved = (list: GoalConcept[]) => {
    qc.setQueryData(skillKeys.concepts(goal.id), list);
    setChanged(true);
  };
  const run = async (fn: () => Promise<GoalConcept[]>) => {
    try {
      saved(await fn());
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  const move = (list: GoalConcept[], i: number, d: number) => {
    const ids = list.map((c) => c.id);
    [ids[i], ids[i + d]] = [ids[i + d], ids[i]];
    void run(() => skills.reorder(goal.id, ids));
  };
  return (
    <Loadable query={concepts}>
      {(list) => (
        <div className="stack">
          <p className="muted text-sm">
            {fromTrack
              ? 'Your goal uses the learning path’s topics. Topics you add here are used when you build the roadmap from your own topics.'
              : 'Add the topics you want to learn, in the order you want to learn them. Up to 60 topics.'}
          </p>
          {changed && <div role="status" className="notice info">Your topics changed. Use “Reschedule from today” or rebuild on the Roadmap tab to include them.</div>}
          {list.length === 0 ? (
            <EmptyState title="No topics yet" message="Add your first topic — for example “Variables and data types”."
              action={<Button onClick={() => setEditing('new')}>Add a topic</Button>} />
          ) : (
            <ol className="list">
              {list.map((c, i) => (
                <li key={c.id} className="list-row">
                  <div style={{ flex: '1 1 240px' }}>
                    <div className="row"><span className="item-title">{c.title}</span><StatusChip state={c.state as KnowledgeState} /></div>
                    <div className="item-meta">
                      {minutesLabel(c.estimatedMinutes)}
                      {c.prerequisiteIds.length ? ` · after ${c.prerequisiteIds.map((p) => list.find((x) => x.id === p)?.title).filter(Boolean).join(', ')}` : ''}
                    </div>
                  </div>
                  <div className="row">
                    <IconButton aria-label={`Move ${c.title} up`} disabled={i === 0} onClick={() => move(list, i, -1)}><ArrowUp size={18} aria-hidden="true" /></IconButton>
                    <IconButton aria-label={`Move ${c.title} down`} disabled={i === list.length - 1} onClick={() => move(list, i, 1)}><ArrowDown size={18} aria-hidden="true" /></IconButton>
                    <IconButton aria-label={`Edit ${c.title}`} onClick={() => setEditing(c)}><Pencil size={18} aria-hidden="true" /></IconButton>
                    <IconButton aria-label={`Delete ${c.title}`} onClick={() => run(() => skills.deleteConcept(goal.id, c.id))}><Trash2 size={18} aria-hidden="true" /></IconButton>
                  </div>
                </li>
              ))}
            </ol>
          )}
          {list.length > 0 && list.length < 60 && (
            <div><Button variant="secondary" icon={<Plus size={18} aria-hidden="true" />} onClick={() => setEditing('new')}>Add a topic</Button></div>
          )}
          {editing && (
            <ConceptDialog goalId={goal.id} concept={editing === 'new' ? undefined : editing} all={list} onClose={() => setEditing(null)} onSaved={saved} />
          )}
        </div>
      )}
    </Loadable>
  );
}

// ------------------------------------------------------------------ projects

function ProjectsTab({ goal }: { goal: Goal }) {
  const navigate = useNavigate();
  const invalidate = useInvalidate(goal.id);
  const projects = useQuery({ queryKey: skillKeys.projects(goal.id), queryFn: () => skills.projects(goal.id) });
  const track = useQuery({ queryKey: skillKeys.track(goal.skillTrackId ?? ''), queryFn: () => skills.track(goal.skillTrackId!), enabled: !!goal.skillTrackId });
  const [custom, setCustom] = useState(false);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [milestones, setMilestones] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});

  const create = async (body: Parameters<typeof skills.createProject>[0]) => {
    setErrors({});
    try {
      const p = await skills.createProject({ goalId: goal.id, ...body });
      await invalidate();
      toast.success('Project added to your roadmap');
      navigate(`/app/skills/projects/${p.id}`);
    } catch (e) {
      if (e instanceof ApiError) setErrors(e.fieldErrors);
      toast.error(errorMessage(e));
    }
  };
  const taken = new Set((projects.data ?? []).map((p) => p.templateKey).filter(Boolean));

  return (
    <div className="stack">
      <Loadable query={projects}>
        {(list) => list.length === 0 ? <p className="muted">No projects yet. Projects turn what you learn into something you can show.</p> : (
          <ul className="list">
            {list.map((p) => (
              <li key={p.id} className="list-row">
                <div>
                  <div className="item-title"><Link to={`/app/skills/projects/${p.id}`}>{p.title}</Link></div>
                  <div className="item-meta">{p.completedMilestones} of {p.milestones.length} milestones done{p.status !== 'ACTIVE' ? ` · ${humanize(p.status)}` : ''}</div>
                </div>
              </li>
            ))}
          </ul>
        )}
      </Loadable>
      {projects.data && track.data && track.data.projects.filter((t) => !taken.has(t.key)).length > 0 && (
        <Card aria-labelledby="tpl-title">
          <h3 id="tpl-title" className="card-title">Projects from the learning path</h3>
          <ul className="list">
            {track.data.projects.filter((t) => !taken.has(t.key)).map((t) => (
              <li key={t.key} className="list-row">
                <div><div className="item-title">{t.title}</div><div className="item-meta">{t.description} · {t.milestones.length} milestones</div></div>
                <Button variant="secondary" size="sm" onClick={() => create({ templateKey: t.key })}>Start</Button>
              </li>
            ))}
          </ul>
        </Card>
      )}
      {custom ? (
        <Card aria-labelledby="custom-title">
          <h3 id="custom-title" className="card-title">Your own project</h3>
          <div className="stack">
            <TextField label="Project title" value={title} error={errors.title} onChange={(e) => setTitle(e.target.value)} />
            <TextAreaField label="What will you build? (optional)" rows={2} value={description} onChange={(e) => setDescription(e.target.value)} />
            <TextAreaField label="Milestones (one per line, up to 10)" rows={4} value={milestones} error={errors.milestones}
              hint="Each milestone becomes a step with a self-check." onChange={(e) => setMilestones(e.target.value)} />
            <div className="row">
              <Button onClick={() => create({
                title, description: description || null,
                milestones: milestones.split('\n').map((m) => m.trim()).filter(Boolean).slice(0, 10).map((m) => ({ title: m, checklist: [`I finished: ${m}`], minutes: 60 })),
              })}>Create project</Button>
              <Button variant="ghost" onClick={() => setCustom(false)}>Cancel</Button>
            </div>
          </div>
        </Card>
      ) : <div><Button variant="secondary" icon={<Plus size={18} aria-hidden="true" />} onClick={() => setCustom(true)}>Plan my own project</Button></div>}
    </div>
  );
}

// ------------------------------------------------------------------ page

function EditGoalDialog({ goal, onClose }: { goal: Goal; onClose: () => void }) {
  const invalidate = useInvalidate(goal.id);
  const [form, setForm] = useState<GoalInput>({
    title: goal.title, motivation: goal.motivation ?? '', desiredOutcome: goal.desiredOutcome ?? '', currentLevel: goal.currentLevel,
    weeklyMinutes: goal.weeklyMinutes, targetDate: goal.targetDate ?? null, skillTrackId: goal.skillTrackId ?? null, status: goal.status,
  });
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [saving, setSaving] = useState(false);
  const submit = async () => {
    setErrors({});
    setSaving(true);
    try {
      const r = await skills.updateGoal(goal.id, { ...form, motivation: form.motivation || null, desiredOutcome: form.desiredOutcome || null });
      await invalidate();
      toast.success(r.rescheduleNote ?? 'Goal saved');
      onClose();
    } catch (e) {
      if (e instanceof ApiError) setErrors(e.fieldErrors);
      toast.error(errorMessage(e));
    } finally {
      setSaving(false);
    }
  };
  return (
    <Dialog open onOpenChange={(o) => !o && onClose()} title="Edit goal" description="Changing your weekly time or target date reschedules the roadmap.">
      <GoalFields form={form} set={(p) => setForm({ ...form, ...p })} errors={errors} />
      <div className="row" style={{ marginTop: 'var(--space-4)' }}><Button onClick={submit} loading={saving}>Save</Button></div>
    </Dialog>
  );
}

export default function GoalPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const invalidate = useInvalidate(id);
  const goal = useQuery({ queryKey: skillKeys.goal(id), queryFn: () => skills.goal(id) });
  const [editing, setEditing] = useState(false);

  const setStatus = async (g: Goal, status: GoalStatus) => {
    try {
      const r = await skills.updateGoal(g.id, {
        title: g.title, motivation: g.motivation ?? null, desiredOutcome: g.desiredOutcome ?? null, currentLevel: g.currentLevel,
        weeklyMinutes: g.weeklyMinutes, targetDate: g.targetDate ?? null, skillTrackId: g.skillTrackId ?? null, status,
      });
      await invalidate();
      toast.success(r.rescheduleNote ?? `Goal ${status === 'ACTIVE' ? 'resumed' : humanize(status).toLowerCase()}`);
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  const remove = async (g: Goal) => {
    if (!window.confirm(`Delete “${g.title}” with its roadmap and projects?`)) return;
    try {
      await skills.deleteGoal(g.id);
      await invalidate();
      navigate('/app/skills');
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  return (
    <div className="page stack">
      <Crumb><Link to="/app/skills"><ArrowLeft size={16} aria-hidden="true" />My Skill Development</Link></Crumb>
      <Loadable query={goal}>
        {(g) => (
          <>
            <header className="page-header">
              <div className="row-between">
                <h1 style={{ margin: 0 }}>{g.title}</h1>
                {g.status !== 'ACTIVE' && <Badge>{humanize(g.status)}</Badge>}
              </div>
              <p className="item-meta">
                {g.weeklyMinutes} min a week{g.targetDate ? ` · target ${formatDate(g.targetDate)}` : ''}
                {g.skillTrackTitle ? ` · learning path: ${g.skillTrackTitle}` : ' · your own subject'}
              </p>
              {g.motivation && <p className="text-sm">Why: {g.motivation}</p>}
              <div className="row">
                <Button variant="secondary" size="sm" icon={<Pencil size={16} aria-hidden="true" />} onClick={() => setEditing(true)}>Edit</Button>
                {g.status === 'ACTIVE' && <Button variant="ghost" size="sm" onClick={() => setStatus(g, 'PAUSED')}>Pause</Button>}
                {g.status !== 'ACTIVE' && <Button variant="ghost" size="sm" onClick={() => setStatus(g, 'ACTIVE')}>Resume</Button>}
                {g.status !== 'COMPLETED' && <Button variant="ghost" size="sm" icon={<Check size={16} aria-hidden="true" />} onClick={() => setStatus(g, 'COMPLETED')}>Mark complete</Button>}
                {g.status !== 'ARCHIVED' && <Button variant="ghost" size="sm" onClick={() => setStatus(g, 'ARCHIVED')}>Archive</Button>}
                <Button variant="ghost" size="sm" onClick={() => remove(g)}>Delete</Button>
              </div>
            </header>
            <Tabs defaultValue="roadmap">
              <TabsList aria-label="Goal views">
                <TabsTrigger value="roadmap">Roadmap</TabsTrigger>
                <TabsTrigger value="topics">My topics</TabsTrigger>
                <TabsTrigger value="projects">Projects</TabsTrigger>
              </TabsList>
              <TabsContent value="roadmap"><RoadmapTab goal={g} /></TabsContent>
              <TabsContent value="topics"><TopicsTab goal={g} /></TabsContent>
              <TabsContent value="projects"><ProjectsTab goal={g} /></TabsContent>
            </Tabs>
            {editing && <EditGoalDialog goal={g} onClose={() => setEditing(false)} />}
          </>
        )}
      </Loadable>
      <p className="item-meta"><ButtonLink to="/app/skills/explore" variant="ghost" size="sm">Explore other skills</ButtonLink></p>
    </div>
  );
}
