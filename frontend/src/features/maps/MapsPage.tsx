import { useState } from 'react';
import { Link, useParams, useSearchParams } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { Network } from 'lucide-react';
import { ButtonLink, Card, ChoiceGroup, EmptyState, SelectField, StatusChip, KNOWLEDGE_STATES } from '@/design-system/components';
import { knowledgeApi, type Domain, type KnowledgeMap, type MapScope } from '@/lib/api/knowledge';
import { Loadable } from '../shared/ui';
import { layered, NODE_H, NODE_W } from './layout';
import '../shared/pages.css';
import './maps.css';

type View = 'graph' | 'list';

/** The two knowledge maps: College Academic and Skill Development. Separate pages, separate records, never merged. */
export default function MapsPage() {
  const { journey = 'college' } = useParams();
  const domain: Domain = journey === 'skills' ? 'SKILL' : 'ACADEMIC';
  return (
    <div className="page stack">
      <header className="page-header">
        <h1>Knowledge Maps</h1>
        <p className="item-meta">See what each topic builds on and where you stand. College and skills are kept on separate maps.</p>
      </header>
      <nav className="map-tabs" aria-label="Choose a map">
        <Link to="/app/maps/college" aria-current={domain === 'ACADEMIC' ? 'page' : undefined}>College Academic Knowledge Map</Link>
        <Link to="/app/maps/skills" aria-current={domain === 'SKILL' ? 'page' : undefined}>Skill Development Knowledge Map</Link>
      </nav>
      <ScopedMap key={domain} domain={domain} />
    </div>
  );
}

function ScopedMap({ domain }: { domain: Domain }) {
  const [sp, setSp] = useSearchParams();
  const scopes = useQuery({ queryKey: ['map-scopes', domain], queryFn: () => knowledgeApi.scopes(domain) });
  return (
    <Loadable query={scopes} label="Loading maps…">
      {(list) => {
        if (list.length === 0) {
          return (
            <EmptyState icon={<Network />} title="Nothing to map yet"
              message={domain === 'ACADEMIC' ? 'Add your subjects and their topics first.' : 'Start a skill goal or a skill track first.'}
              action={<ButtonLink to={domain === 'ACADEMIC' ? '/app/college' : '/app/skills'}>
                {domain === 'ACADEMIC' ? 'Go to College Learning' : 'Go to My Skills'}</ButtonLink>} />
          );
        }
        const wanted = sp.get('scope');
        const scope = list.find((s) => `${s.kind}:${s.id}` === wanted) ?? list[0];
        return (
          <>
            <SelectField label={domain === 'ACADEMIC' ? 'Subject' : 'Skill track or goal'} value={`${scope.kind}:${scope.id}`}
              onChange={(e) => setSp({ scope: e.target.value }, { replace: true })}
              options={list.map((s) => ({ value: `${s.kind}:${s.id}`, label: s.title }))} />
            <MapView domain={domain} scope={scope} />
          </>
        );
      }}
    </Loadable>
  );
}

function MapView({ domain, scope }: { domain: Domain; scope: MapScope }) {
  const [view, setView] = useState<View>(() =>
    typeof window !== 'undefined' && window.matchMedia?.('(max-width: 767px)').matches ? 'list' : 'graph');
  const map = useQuery({ queryKey: ['knowledge-map', domain, scope.kind, scope.id], queryFn: () => knowledgeApi.map(domain, scope) });
  return (
    <Loadable query={map} label="Loading the map…">
      {(m) => m.nodes.length === 0 ? (
        <EmptyState icon={<Network />} title="No topics here yet" message="Topics appear once the syllabus or track has them."
          action={<ButtonLink to={domain === 'ACADEMIC' ? '/app/college' : '/app/skills'}>Add topics</ButtonLink>} />
      ) : (
        <div className="stack">
          <Legend m={m} />
          {m.mode === 'COVERAGE' ? <Coverage m={m} /> : (
            <>
              <ChoiceGroup legend="View" name="map-view" value={view} onChange={setView}
                options={[{ value: 'graph', label: 'Graph' }, { value: 'list', label: 'List' }]} />
              {view === 'graph' ? <Graph m={m} /> : <ListView m={m} />}
            </>
          )}
          {m.related.length > 0 && (
            <Card>
              <h2 className="h3">Related in your other journey</h2>
              <p className="item-meta">Links only — progress there is tracked separately.</p>
              <ul className="list">
                {m.related.map((r) => (
                  <li key={r.id} className="list-row"><span><span className="item-title">{r.title}</span><br />
                    <span className="item-meta">{r.rationale}</span></span></li>
                ))}
              </ul>
            </Card>
          )}
        </div>
      )}
    </Loadable>
  );
}

function Legend({ m }: { m: KnowledgeMap }) {
  return (
    <Card>
      <h2 className="visually-hidden">Summary</h2>
      <ul className="map-legend" aria-label="Topics by state">
        {(Object.keys(KNOWLEDGE_STATES) as (keyof typeof KNOWLEDGE_STATES)[]).map((s) => (
          <li key={s}><StatusChip state={s} /> <span className="item-meta">{m.counts[s] ?? 0}</span></li>
        ))}
      </ul>
      <p className="item-meta">“Next to learn” marks topics whose required prerequisites you already understand. Dashed links are suggestions you have not confirmed.</p>
    </Card>
  );
}

function titleOf(m: KnowledgeMap, id: string) {
  return m.nodes.find((n) => n.id === id)?.title ?? '';
}

function ListView({ m }: { m: KnowledgeMap }) {
  return (
    <ol className="list" aria-label={`${m.scope.title} topics`}>
      {m.nodes.map((n) => {
        const pre = m.edges.filter((e) => e.to === n.id);
        return (
          <li key={n.id} className="list-row">
            <span>
              <Link className="item-title" to={`/app/concepts/${n.id}`}>{n.title}</Link>
              {n.frontier && <span className="badge next-badge"> Next to learn</span>}
              <br />
              <span className="item-meta">
                {n.unitNumber != null && `Unit ${n.unitNumber} · `}Score {n.score}%
                {pre.length > 0 && ` · Builds on: ${pre.map((e) => titleOf(m, e.from) + (e.strength === 'HELPFUL' ? ' (helpful)' : '')
                  + (e.confirmed ? '' : ' (suggested)')).join(', ')}`}
              </span>
            </span>
            <StatusChip state={n.state} />
          </li>
        );
      })}
    </ol>
  );
}

function Graph({ m }: { m: KnowledgeMap }) {
  const { placed, width, height } = layered(m.nodes, m.edges);
  const pos = new Map(placed.map((p) => [p.node.id, p]));
  return (
    <div className="map-graph-wrap">
      <p className="visually-hidden">The same information is available in the List view.</p>
      <div className="map-graph" style={{ width, height }}>
        <svg width={width} height={height} aria-hidden="true" className="map-edges">
          {m.edges.map((e) => {
            const a = pos.get(e.from);
            const b = pos.get(e.to);
            if (!a || !b) return null;
            const x1 = a.x + NODE_W;
            const y1 = a.y + NODE_H / 2;
            const x2 = b.x;
            const y2 = b.y + NODE_H / 2;
            return (
              <path key={`${e.from}-${e.to}`} d={`M${x1},${y1} C${x1 + 32},${y1} ${x2 - 32},${y2} ${x2},${y2}`}
                className={`map-edge${e.strength === 'HELPFUL' ? ' helpful' : ''}${e.confirmed ? '' : ' unconfirmed'}`} />
            );
          })}
        </svg>
        {placed.map(({ node, x, y }) => (
          <Link key={node.id} to={`/app/concepts/${node.id}`} className="map-node" style={{ left: x, top: y, width: NODE_W, height: NODE_H,
            ['--chip-color' as string]: KNOWLEDGE_STATES[node.state]?.color }}>
            <span className="map-node-title">{node.title}</span>
            <StatusChip state={node.state} />
            {node.frontier && <span className="item-meta">Next to learn</span>}
          </Link>
        ))}
      </div>
    </div>
  );
}

function Coverage({ m }: { m: KnowledgeMap }) {
  const yes = (v: boolean | undefined) => (v ? 'Yes' : 'Not yet');
  return (
    <Card>
      <h2 className="h3">Coverage board</h2>
      <p className="item-meta">This subject is theory-heavy, so it is tracked by coverage rather than a prerequisite graph.</p>
      <div className="table-wrap">
        <table className="simple">
          <thead><tr><th scope="col">Topic</th><th scope="col">Learned</th><th scope="col">Practised (structured answers)</th>
            <th scope="col">Revised</th><th scope="col">Last reviewed</th></tr></thead>
          <tbody>
            {m.nodes.map((n) => (
              <tr key={n.id}>
                <th scope="row"><Link to={`/app/concepts/${n.id}`}>{n.title}</Link></th>
                <td>{yes(n.coverage?.learned)}</td><td>{yes(n.coverage?.practised)}</td><td>{yes(n.coverage?.revised)}</td>
                <td>{n.coverage?.lastReviewed ? new Date(n.coverage.lastReviewed).toLocaleDateString() : '—'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </Card>
  );
}
