import { Link, useParams } from 'react-router';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft } from 'lucide-react';
import { Alert, Button, ButtonLink, Card, Stepper } from '@/design-system/components';
import { errorMessage } from '@/lib/api/errors';
import { knowledgeApi, type GapView } from '@/lib/api/knowledge';
import { Crumb, Loadable } from '../shared/ui';
import '../shared/pages.css';
import './maps.css';

/** The 7-step knowledge-gap check (M.14). Every step is saved, so the student can leave and resume. */
export default function GapPage() {
  const { id = '' } = useParams();
  const gap = useQuery({ queryKey: ['gap', id], queryFn: () => knowledgeApi.gap(id) });
  return (
    <div className="page stack">
      <Loadable query={gap} label="Loading the gap check…">{(g) => <GapFlow g={g} />}</Loadable>
    </div>
  );
}

function GapFlow({ g }: { g: GapView }) {
  const qc = useQueryClient();
  const advance = useMutation({
    mutationFn: () => knowledgeApi.advanceGap(g.id),
    onSuccess: (next) => {
      qc.setQueryData(['gap', g.id], next);
      qc.invalidateQueries({ queryKey: ['concept'] });
    },
  });
  const back = `/app/gaps/${g.id}`;
  const f = g.findings;
  return (
    <>
      <Crumb><Link to={`/app/concepts/${g.target.id}`}><ArrowLeft size={16} aria-hidden="true" />{g.target.title}</Link></Crumb>
      <header className="page-header">
        <h1>Gap check: {g.target.title}</h1>
        <p className="item-meta">Finding out whether an earlier topic is making this one hard.</p>
      </header>
      <Stepper steps={g.steps} current={g.step - 1} />
      {f.results && (
        <Card>
          <h2 className="h3">Diagnostic results</h2>
          <ul className="list">
            {f.results.map((r) => (
              <li key={r.conceptId} className="list-row"><span className="item-title">{r.title}</span>
                <span>{r.score}% · {r.passed ? 'Solid' : 'Needs work'}</span></li>
            ))}
          </ul>
        </Card>
      )}
      <Card>
        {g.step === 2 && g.diagnosticSessionId && (
          <>
            <h2 className="h3">Step 2: a short diagnostic</h2>
            <p>A few questions on what “{g.target.title}” builds on: {g.suspected.map((s) => s.title).join(', ')}.</p>
            <div className="row-wrap">
              <ButtonLink to={`/app/learn/session/${g.diagnosticSessionId}?returnTo=${encodeURIComponent(back)}`}>Answer the questions</ButtonLink>
              <Button variant="secondary" loading={advance.isPending} onClick={() => advance.mutate()}>I've answered them — show what you found</Button>
            </div>
          </>
        )}
        {(g.step === 3 || g.step === 4) && g.gap && (
          <>
            <h2 className="h3">Gap found: {g.gap.title}</h2>
            <p>{f.why}</p>
            <Button loading={advance.isPending} onClick={() => advance.mutate()}>Next: learn it</Button>
          </>
        )}
        {g.step === 5 && g.gap && (
          <>
            <h2 className="h3">Step 5: learn and practise “{g.gap.title}”</h2>
            {f.reassessFailed && <Alert tone="info" title="Not quite yet">You scored {f.reassessmentScore}% on the check. Review the lesson once more, then try again.</Alert>}
            <div className="row-wrap">
              <ButtonLink to={`/app/learn/${g.gap.id}`}>Open the lesson</ButtonLink>
              <ButtonLink variant="secondary" to={`/app/learn/${g.gap.id}/practice`}>Practise it</ButtonLink>
            </div>
            <Button variant="secondary" loading={advance.isPending} onClick={() => advance.mutate()}>I'm ready — check me with new questions</Button>
          </>
        )}
        {g.step === 6 && g.reassessmentSessionId && (
          <>
            <h2 className="h3">Step 6: check again</h2>
            <div className="row-wrap">
              <ButtonLink to={`/app/learn/session/${g.reassessmentSessionId}?returnTo=${encodeURIComponent(back)}`}>Answer the check questions</ButtonLink>
              <Button variant="secondary" loading={advance.isPending} onClick={() => advance.mutate()}>I've answered them — see the result</Button>
            </div>
          </>
        )}
        {g.step === 7 && (
          <>
            <h2 className="h3">{g.status === 'RESOLVED' ? `Gap closed: ${g.gap?.title ?? ''}` : 'No prerequisite gap'}</h2>
            <p>{g.status === 'RESOLVED' ? `You scored ${f.reassessmentScore}% on new questions. Time to go back.` : f.conclusion}</p>
            <div className="notice info" role="status">
              <ButtonLink to={`/app/learn/${g.target.id}`}>Back to {g.target.title}</ButtonLink>
            </div>
          </>
        )}
        {advance.isError && <p className="field-error" role="alert">{errorMessage(advance.error)}</p>}
      </Card>
    </>
  );
}
