import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, CheckCircle2, Circle, Send } from 'lucide-react';
import { Badge, Button, Card, Checkbox, ProgressBar, TextAreaField, TextField, toast } from '@/design-system/components';
import { ApiError, errorMessage } from '@/lib/api/errors';
import { skillKeys, skills, type Milestone, type Project } from '@/lib/api/skills';
import { Crumb, Loadable } from '../shared/ui';
import { formatDate, humanize, minutesLabel } from '../shared/format';
import '../shared/pages.css';

function MilestoneCard({ project, m, onChanged }: { project: Project; m: Milestone; onChanged: () => void }) {
  const [checked, setChecked] = useState<number[]>(m.checkedItems);
  const [description, setDescription] = useState(m.submission?.description ?? '');
  const [link, setLink] = useState(m.submission?.link ?? '');
  const [text, setText] = useState(m.submission?.text ?? '');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState<string | null>(null);
  const readOnly = project.status === 'ARCHIVED';
  const done = m.status === 'COMPLETED';

  const submit = async () => {
    setErrors({});
    setBusy('submit');
    try {
      await skills.submit(project.id, m.id, { description: description || null, link: link || null, text: text || null });
      onChanged();
      toast.success('Your work is saved with this milestone');
    } catch (e) {
      if (e instanceof ApiError) setErrors(e.fieldErrors);
      toast.error(errorMessage(e));
    } finally {
      setBusy(null);
    }
  };
  const check = async () => {
    setBusy('check');
    try {
      const r = await skills.selfCheck(project.id, m.id, checked);
      onChanged();
      toast.success(r.message);
    } catch (e) {
      toast.error(errorMessage(e));
    } finally {
      setBusy(null);
    }
  };

  return (
    <Card as="article" aria-labelledby={`m-${m.id}`}>
      <div className="row-between">
        <h2 id={`m-${m.id}`} className="card-title row" style={{ gap: 8, margin: 0 }}>
          {done ? <CheckCircle2 size={20} aria-hidden="true" /> : <Circle size={20} aria-hidden="true" />}
          {m.orderIndex + 1}. {m.title}
        </h2>
        <Badge tone={done ? 'success' : m.status === 'SUBMITTED' ? 'info' : 'neutral'}>{humanize(m.status)}</Badge>
      </div>
      {m.description && <p className="text-sm">{m.description}</p>}
      <p className="item-meta">About {minutesLabel(m.minutes)}{m.completedAt ? ` · completed ${formatDate(m.completedAt)}` : ''}</p>

      <div className="stack">
        <fieldset className="choice-group">
          <legend className="field-label">Self-check — tick what is true about your work</legend>
          {m.checklist.map((c, i) => (
            <Checkbox key={i} label={c} checked={checked.includes(i)} disabled={readOnly}
              onChange={(e) => setChecked(e.target.checked ? [...checked, i] : checked.filter((x) => x !== i))} />
          ))}
        </fieldset>
        {!readOnly && (
          <div className="row">
            <Button variant="secondary" onClick={check} loading={busy === 'check'} disabled={busy !== null}>Save self-check</Button>
            <span className="item-meta">{checked.length} of {m.checklist.length} ticked{done ? '' : ' — tick all to complete the milestone'}</span>
          </div>
        )}
        <details>
          <summary>Your work{m.submittedAt ? ` (saved ${formatDate(m.submittedAt)})` : ''}</summary>
          <div className="stack" style={{ marginTop: 'var(--space-3)' }}>
            <TextAreaField label="What did you do?" rows={2} value={description} error={errors.description} disabled={readOnly}
              onChange={(e) => setDescription(e.target.value)} />
            <TextField label="Link (optional)" type="url" placeholder="https://" value={link} error={errors.link} disabled={readOnly}
              onChange={(e) => setLink(e.target.value)} />
            <TextAreaField label="Paste text or code (optional)" rows={5} value={text} error={errors.text} disabled={readOnly}
              style={{ fontFamily: 'var(--font-mono, monospace)' }} onChange={(e) => setText(e.target.value)} />
            {!readOnly && <div><Button onClick={submit} loading={busy === 'submit'} disabled={busy !== null} icon={<Send size={16} aria-hidden="true" />}>Save my work</Button></div>}
            <p className="item-meta">Automatic feedback on your work is not available yet; the self-check is how a milestone is completed for now.</p>
          </div>
        </details>
      </div>
    </Card>
  );
}

export default function ProjectPage() {
  const { id = '' } = useParams();
  const qc = useQueryClient();
  const navigate = useNavigate();
  const project = useQuery({ queryKey: skillKeys.project(id), queryFn: () => skills.project(id) });
  const refresh = () => {
    void qc.invalidateQueries({ queryKey: skillKeys.project(id) });
    void qc.invalidateQueries({ queryKey: ['skills'] });
  };
  const setStatus = async (status: string) => {
    try {
      await skills.setProjectStatus(id, status);
      refresh();
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };
  const remove = async (p: Project) => {
    if (!window.confirm(`Delete “${p.title}” and the work saved with it?`)) return;
    try {
      await skills.deleteProject(p.id);
      await qc.invalidateQueries({ queryKey: ['skills'] });
      navigate(p.goalId ? `/app/skills/goals/${p.goalId}` : '/app/skills');
    } catch (e) {
      toast.error(errorMessage(e));
    }
  };

  return (
    <div className="page stack">
      <Loadable query={project}>
        {(p) => (
          <>
            <Crumb>
              <Link to={p.goalId ? `/app/skills/goals/${p.goalId}` : '/app/skills'}><ArrowLeft size={16} aria-hidden="true" />Back to the goal</Link>
            </Crumb>
            <header className="page-header">
              <div className="row-between">
                <h1 style={{ margin: 0 }}>{p.title}</h1>
                {p.status !== 'ACTIVE' && <Badge tone={p.status === 'COMPLETED' ? 'success' : 'neutral'}>{humanize(p.status)}</Badge>}
              </div>
              {p.description && <p>{p.description}</p>}
              <ProgressBar value={p.milestones.length ? (100 * p.completedMilestones) / p.milestones.length : 0} label="Milestones completed" />
              <p className="item-meta" style={{ marginTop: 4 }}>{p.completedMilestones} of {p.milestones.length} milestones completed</p>
              <div className="row">
                {p.status === 'ARCHIVED'
                  ? <Button variant="secondary" size="sm" onClick={() => setStatus('ACTIVE')}>Restore</Button>
                  : <Button variant="ghost" size="sm" onClick={() => setStatus('ARCHIVED')}>Archive</Button>}
                <Button variant="ghost" size="sm" onClick={() => remove(p)}>Delete</Button>
              </div>
            </header>
            {p.milestones.map((m) => <MilestoneCard key={`${m.id}-${m.status}`} project={p} m={m} onChanged={refresh} />)}
          </>
        )}
      </Loadable>
    </div>
  );
}
