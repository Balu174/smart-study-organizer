import { useEffect, useState } from 'react';
import { Trash2 } from 'lucide-react';
import { Alert, Button, Dialog, IconButton, TextField, toast } from '@/design-system/components';
import { errorMessage } from '@/lib/api/errors';
import { skills, type RoadmapProposal } from '@/lib/api/skills';

/**
 * The AI proposes topics for a custom goal. Nothing is saved until the student has reviewed the list
 * (rename, change minutes, remove) and presses "Use these topics".
 */
export function AiProposalDialog({ goalId, onClose, onAccepted }: { goalId: string; onClose: () => void; onAccepted: () => void }) {
  const [proposal, setProposal] = useState<RoadmapProposal | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    let live = true;
    skills.proposeRoadmap(goalId).then((p) => live && setProposal(p)).catch((e) => live && setError(errorMessage(e)));
    return () => { live = false; };
  }, [goalId]);

  const rename = (index: number, title: string) => setProposal((p) => {
    if (!p) return p;
    const old = p.concepts[index].title;
    return { ...p, concepts: p.concepts.map((c, i) => ({ ...c, title: i === index ? title : c.title, prerequisites: c.prerequisites.map((x) => (x === old ? title : x)) })) };
  });
  const remove = (index: number) => setProposal((p) => {
    if (!p) return p;
    const gone = p.concepts[index].title;
    return { ...p, concepts: p.concepts.filter((_, i) => i !== index).map((c) => ({ ...c, prerequisites: c.prerequisites.filter((x) => x !== gone) })) };
  });
  const minutes = (index: number, value: number) => setProposal((p) => p && ({ ...p, concepts: p.concepts.map((c, i) => (i === index ? { ...c, estimatedMinutes: value } : c)) }));

  const accept = async () => {
    if (!proposal) return;
    setSaving(true);
    try {
      await skills.acceptProposal(goalId, proposal);
      toast.success('Roadmap ready');
      onAccepted();
    } catch (e) {
      setError(errorMessage(e));
      setSaving(false);
    }
  };

  return (
    <Dialog open onOpenChange={(o) => !o && onClose()} title="Topics proposed by AI"
      description="Check this list and change anything you like. It is only saved when you press “Use these topics”.">
      <div className="stack">
        {!proposal && !error && <p role="status">Asking the AI for a learning path…</p>}
        {error && <Alert tone="info" title="Couldn't use the AI proposal" role="alert">{error}</Alert>}
        {proposal && (
          <>
            <ol className="stack-sm" style={{ paddingLeft: '1.25rem' }}>
              {proposal.concepts.map((c, i) => (
                <li key={i}>
                  <div className="row" style={{ alignItems: 'flex-end' }}>
                    <TextField label={`Topic ${i + 1}`} value={c.title} maxLength={200} onChange={(e) => rename(i, e.target.value)} />
                    <TextField label="Minutes" type="number" min={5} max={600} value={c.estimatedMinutes ?? 45} style={{ width: 90 }}
                      onChange={(e) => minutes(i, Number(e.target.value))} />
                    <IconButton aria-label={`Remove ${c.title}`} onClick={() => remove(i)}><Trash2 size={16} aria-hidden="true" /></IconButton>
                  </div>
                  {c.summary && <p className="muted text-sm" style={{ margin: 0 }}>{c.summary}</p>}
                  {c.prerequisites.length > 0 && <p className="muted text-sm" style={{ margin: 0 }}>Needs first: {c.prerequisites.join(', ')}</p>}
                </li>
              ))}
            </ol>
            {proposal.projects.length > 0 && (
              <div>
                <h3 className="text-sm">Project ideas (not saved — pick one later)</h3>
                <ul>{proposal.projects.map((p) => <li key={p.title}><strong>{p.title}</strong>{p.description ? ` — ${p.description}` : ''}</li>)}</ul>
              </div>
            )}
            <p className="muted text-sm">Made by AI — it may miss things or order them differently than your course does.</p>
          </>
        )}
        <div className="row">
          {proposal && <Button onClick={accept} loading={saving} disabled={proposal.concepts.length < 3}>Use these topics</Button>}
          <Button variant="secondary" onClick={onClose}>Cancel</Button>
        </div>
      </div>
    </Dialog>
  );
}
