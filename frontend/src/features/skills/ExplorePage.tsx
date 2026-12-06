import { useEffect, useState } from 'react';
import { Link } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { ArrowLeft, Compass, PenLine } from 'lucide-react';
import { Badge, ButtonLink, Card, ChoiceGroup, EmptyState, TextField } from '@/design-system/components';
import { SKILL_CATEGORIES, skillKeys, skills } from '@/lib/api/skills';
import { Crumb, Loadable } from '../shared/ui';
import { humanize } from '../shared/format';
import '../shared/pages.css';

const CATEGORY_LABEL = new Map(SKILL_CATEGORIES.map((c) => [c.value, c.label]));

export default function ExplorePage() {
  const [category, setCategory] = useState('');
  const [text, setText] = useState('');
  const [search, setSearch] = useState('');
  useEffect(() => {
    const t = setTimeout(() => setSearch(text.trim()), 300);
    return () => clearTimeout(t);
  }, [text]);
  const tracks = useQuery({
    queryKey: skillKeys.tracks(category, search), queryFn: () => skills.tracks(category || undefined, search || undefined),
  });

  return (
    <div className="page stack">
      <Crumb><Link to="/app/skills"><ArrowLeft size={16} aria-hidden="true" />My Skill Development</Link></Crumb>
      <header className="page-header">
        <h1>Explore skills</h1>
        <p>Start from a ready-made learning path, or set up your own subject.</p>
      </header>
      <TextField label="Search skills" type="search" placeholder="e.g. Python, Excel, public speaking" value={text} onChange={(e) => setText(e.target.value)} />
      <ChoiceGroup legend="Category" name="category" value={category} onChange={setCategory}
        options={[{ value: '', label: 'All' }, ...SKILL_CATEGORIES]} />
      <Loadable query={tracks}>
        {(list) => list.length === 0 ? (
          <EmptyState icon={<Compass aria-hidden="true" />} title="No learning path found"
            message="Try another word or category — or set up your own subject and add the topics yourself."
            action={<ButtonLink to="/app/skills/goals/new">Add my own subject</ButtonLink>} />
        ) : (
          <div className="grid-2">
            {list.map((t) => (
              <Card key={t.id} as="article" aria-labelledby={`t-${t.id}`}>
                <div className="row-between">
                  <h2 id={`t-${t.id}`} className="card-title" style={{ margin: 0 }}><Link to={`/app/skills/tracks/${t.id}`}>{t.title}</Link></h2>
                  {t.level && <Badge>{humanize(t.level)}</Badge>}
                </div>
                <p className="item-meta">
                  {CATEGORY_LABEL.get(t.category) ?? humanize(t.category)} · {t.conceptCount > 0
                    ? `${t.conceptCount} topics · ${t.projectCount} project${t.projectCount === 1 ? '' : 's'}`
                    : 'Starter — you choose the topics'}
                </p>
                {t.description && <p className="text-sm" style={{ margin: 0 }}>{t.description}</p>}
              </Card>
            ))}
          </div>
        )}
      </Loadable>
      <Card aria-labelledby="own-title">
        <h2 id="own-title" className="card-title row" style={{ gap: 8 }}><PenLine size={20} aria-hidden="true" />Can’t find your skill?</h2>
        <p className="muted text-sm">Set up your own subject: you add the topics, and we schedule them into your week.</p>
        <ButtonLink to="/app/skills/goals/new" variant="secondary">Add my own subject</ButtonLink>
      </Card>
    </div>
  );
}
