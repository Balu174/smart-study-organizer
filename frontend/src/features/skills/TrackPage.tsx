import { Link, useParams } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft } from 'lucide-react';
import { ButtonLink, Card } from '@/design-system/components';
import { skillKeys, skills } from '@/lib/api/skills';
import { Crumb, Loadable } from '../shared/ui';
import { humanize, minutesLabel } from '../shared/format';
import '../shared/pages.css';

export default function TrackPage() {
  const { id = '' } = useParams();
  const track = useQuery({ queryKey: skillKeys.track(id), queryFn: () => skills.track(id) });
  return (
    <div className="page stack">
      <Crumb><Link to="/app/skills/explore"><ArrowLeft size={16} aria-hidden="true" />Explore skills</Link></Crumb>
      <Loadable query={track}>
        {({ track: t, concepts, projects }) => {
          const total = concepts.reduce((s, c) => s + c.estimatedMinutes, 0);
          const names = new Map(concepts.map((c) => [c.id, c.title]));
          return (
            <>
              <header className="page-header row-between">
                <div>
                  <h1>{t.title}</h1>
                  <p>{t.description}</p>
                  {concepts.length > 0 && <p className="item-meta">{concepts.length} topics · about {minutesLabel(total)} of learning{t.level ? ` · ${humanize(t.level)}` : ''}</p>}
                </div>
                <ButtonLink to={`/app/skills/goals/new?track=${t.id}`}>Start this skill</ButtonLink>
              </header>
              {concepts.length === 0 ? (
                <div role="note" className="notice info">
                  This is a starter without ready-made topics. Start it, then add the topics you want on the “My topics” tab —
                  we schedule them into your week.
                </div>
              ) : (
              <Card aria-labelledby="topics-title">
                <h2 id="topics-title" className="card-title">What you’ll learn, in order</h2>
                <ol className="list">
                  {concepts.map((c) => (
                    <li key={c.id} className="list-row">
                      <div>
                        <div className="item-title">{c.title}</div>
                        {c.summary && <div className="item-meta">{c.summary}</div>}
                        <div className="item-meta">
                          About {minutesLabel(c.estimatedMinutes)}
                          {c.prerequisiteIds.length ? ` · after ${c.prerequisiteIds.map((p) => names.get(p)).filter(Boolean).join(', ')}` : ''}
                        </div>
                      </div>
                      <ButtonLink size="sm" variant="secondary" to={`/app/learn/${c.id}`}>Learn this</ButtonLink>
                    </li>
                  ))}
                </ol>
              </Card>
              )}
              {projects.length > 0 && (
                <Card aria-labelledby="projects-title">
                  <h2 id="projects-title" className="card-title">Projects you can build</h2>
                  <ul className="list">
                    {projects.map((p) => (
                      <li key={p.id} className="list-row">
                        <div>
                          <div className="item-title">{p.title}</div>
                          <div className="item-meta">{p.description}</div>
                          <div className="item-meta">{p.milestones.length} milestones</div>
                        </div>
                      </li>
                    ))}
                  </ul>
                </Card>
              )}
            </>
          );
        }}
      </Loadable>
    </div>
  );
}
