import { useQuery } from '@tanstack/react-query';
import { BookOpen, GraduationCap, Sprout } from 'lucide-react';
import { ButtonLink, Card, EmptyState } from '@/design-system/components';
import { skillKeys, skills } from '@/lib/api/skills';
import { studioApi } from '@/lib/api/studio';
import { Loadable } from '../shared/ui';
import { humanize } from '../shared/format';
import '../shared/pages.css';
import './studio.css';

const TYPE_LABEL: Record<string, string> = {
  LESSON_CHECK: 'Lesson check', PRACTICE: 'Practice', QUIZ: 'Quick quiz', DIAGNOSTIC: 'Find my gaps', RETENTION_CHECK: 'Retention check',
  MOCK_EXAM: 'Mock exam', PYQ_PRACTICE: 'Previous-year practice',
};

export default function LearnHomePage() {
  const recent = useQuery({ queryKey: ['sessions'], queryFn: studioApi.recent });
  const tracks = useQuery({ queryKey: skillKeys.tracks(), queryFn: () => skills.tracks() });
  return (
    <div className="page stack">
      <header className="page-header">
        <h1>Learn</h1>
        <p>Lessons, practice and quizzes. Start from a topic in your subjects or skills, or pick up where you left off.</p>
      </header>

      <Card aria-labelledby="recent-title">
        <h2 id="recent-title" className="card-title">Pick up where you left off</h2>
        <Loadable query={recent}>
          {(rows) => rows.length === 0 ? (
            <EmptyState icon={<BookOpen aria-hidden="true" />} title="Nothing started yet" message="Open a topic and try its lesson, or start practising." />
          ) : (
            <ul className="list">
              {rows.slice(0, 6).map((s) => (
                <li key={s.id} className="list-row">
                  <div>
                    <div className="item-title">{TYPE_LABEL[s.type] ?? humanize(s.type)}</div>
                    <div className="item-meta">
                      {new Date(s.startedAt).toLocaleDateString()} · {s.questionCount} questions
                      {s.status === 'COMPLETED' && s.maxScore ? ` · ${s.score} of ${s.maxScore} marks` : ` · ${humanize(s.status)}`}
                    </div>
                  </div>
                  <ButtonLink size="sm" variant="secondary" to={`/app/learn/session/${s.id}`}>{s.status === 'ACTIVE' ? 'Continue' : 'See results'}</ButtonLink>
                </li>
              ))}
            </ul>
          )}
        </Loadable>
      </Card>

      <Card aria-labelledby="skills-title">
        <h2 id="skills-title" className="card-title"><Sprout size={18} aria-hidden="true" /> Skills with ready-made lessons</h2>
        <Loadable query={tracks}>
          {(rows) => (
            <ul className="list">
              {rows.filter((t) => t.curated && t.conceptCount > 0).map((t) => (
                <li key={t.id} className="list-row">
                  <div><div className="item-title">{t.title}</div><div className="item-meta">{t.conceptCount} topics</div></div>
                  <ButtonLink size="sm" variant="secondary" to={`/app/skills/tracks/${t.id}`}>Open topics</ButtonLink>
                </li>
              ))}
            </ul>
          )}
        </Loadable>
        <p className="text-sm text-muted">Topics without a written lesson can still be practised; an AI-written lesson is available when AI is set up.</p>
      </Card>

      <Card aria-labelledby="college-title">
        <h2 id="college-title" className="card-title"><GraduationCap size={18} aria-hidden="true" /> Your college subjects</h2>
        <p>Open a subject, then choose “Learn this topic” on any topic. Mock exams start from your exams page.</p>
        <div className="row-wrap">
          <ButtonLink variant="secondary" to="/app/college">College Learning</ButtonLink>
          <ButtonLink variant="secondary" to="/app/college/exams">Exams and mock exams</ButtonLink>
        </div>
      </Card>
    </div>
  );
}
