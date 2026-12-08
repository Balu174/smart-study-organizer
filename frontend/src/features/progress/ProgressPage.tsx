import { useSearchParams } from 'react-router';
import { useQuery } from '@tanstack/react-query';
import { LineChart } from 'lucide-react';
import { ButtonLink, Card, EmptyState, ProgressBar, StatusChip, Tabs, TabsContent, TabsList, TabsTrigger, KNOWLEDGE_STATES } from '@/design-system/components';
import { knowledgeApi, type Domain, type ProgressData } from '@/lib/api/knowledge';
import { Loadable } from '../shared/ui';
import '../shared/pages.css';

const TYPE_LABEL: Record<string, string> = {
  MCQ: 'Multiple choice', MULTI_SELECT: 'Multi-select', TRUE_FALSE: 'True / false', FILL_BLANK: 'Fill in the blank', NUMERICAL: 'Numerical',
  SHORT_ANSWER: 'Short answer', LONG_ANSWER: 'Long answer', CODE: 'Coding', JOURNAL_ENTRY: 'Journal entry', ORDERING: 'Ordering',
};

/** Learning progress (M.20): College and Skills on separate tabs, never combined into one number. Every chart has a table. */
export default function ProgressPage() {
  const [sp, setSp] = useSearchParams();
  const tab = sp.get('tab') === 'skills' ? 'skills' : 'college';
  return (
    <div className="page stack">
      <header className="page-header">
        <h1>Progress</h1>
        <p className="item-meta">How your learning is going, from your own answers. College and skills are tracked separately.</p>
      </header>
      <Tabs value={tab} onValueChange={(v) => setSp({ tab: v }, { replace: true })}>
        <TabsList aria-label="Journey">
          <TabsTrigger value="college">College</TabsTrigger>
          <TabsTrigger value="skills">Skills</TabsTrigger>
        </TabsList>
        <TabsContent value="college"><Section domain="ACADEMIC" /></TabsContent>
        <TabsContent value="skills"><Section domain="SKILL" /></TabsContent>
      </Tabs>
    </div>
  );
}

function Section({ domain }: { domain: Domain }) {
  const q = useQuery({ queryKey: ['progress', domain], queryFn: () => knowledgeApi.progress(domain) });
  return <Loadable query={q} label="Loading your progress…">{(p) => <ProgressView p={p} />}</Loadable>;
}

function ProgressView({ p }: { p: ProgressData }) {
  const total = Object.values(p.states).reduce((a, b) => a + b, 0);
  const college = p.domain === 'ACADEMIC';
  if (total === 0 && p.accuracyByType.length === 0) {
    return (
      <EmptyState icon={<LineChart />} title="No progress yet"
        message="Open a lesson or answer some practice questions and your progress appears here."
        action={<ButtonLink to="/app/learn">Go to Learn</ButtonLink>} />
    );
  }
  const plan = p.planAdherence;
  return (
    <div className="stack">
      <Card>
        <h2 className="h3">Insights</h2>
        <ul>{p.insights.map((t) => <li key={t}>{t}</li>)}</ul>
      </Card>

      <Card>
        <h2 className="h3">Topics by state</h2>
        <div className="table-wrap">
          <table className="simple">
            <caption className="visually-hidden">Number of {college ? 'college' : 'skill'} topics in each state</caption>
            <thead><tr><th scope="col">State</th><th scope="col">Topics</th><th scope="col">Share</th></tr></thead>
            <tbody>
              {(Object.keys(KNOWLEDGE_STATES) as (keyof typeof KNOWLEDGE_STATES)[]).map((s) => (
                <tr key={s}>
                  <th scope="row"><StatusChip state={s} /></th>
                  <td>{p.states[s] ?? 0}</td>
                  <td style={{ minWidth: 140 }}>
                    <ProgressBar value={total ? Math.round(100 * (p.states[s] ?? 0) / total) : 0} label={`${KNOWLEDGE_STATES[s].label} share`}
                      color={KNOWLEDGE_STATES[s].color} />
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </Card>

      <Card>
        <h2 className="h3">Mastery trend</h2>
        <p className="item-meta">Average topic score after your answers, by week (last 8 weeks).</p>
        {p.masteryTrend.length === 0 ? <p className="item-meta">No answers in the last 8 weeks.</p> : (
          <table className="simple">
            <thead><tr><th scope="col">Week of</th><th scope="col">Average score</th><th scope="col">Answers</th></tr></thead>
            <tbody>{p.masteryTrend.map((w) => (
              <tr key={w.week}><th scope="row">{w.week}</th>
                <td style={{ minWidth: 140 }}><ProgressBar value={w.averageScore} label={`Week of ${w.week}`} /> {w.averageScore}%</td>
                <td>{w.answers}</td></tr>
            ))}</tbody>
          </table>
        )}
      </Card>

      <div className="grid-2">
        <Card>
          <h2 className="h3">Retention checks</h2>
          <p>{p.retention.checks === 0 ? 'No retention checks yet.' : `${p.retention.passed} of ${p.retention.checks} passed (${p.retention.passRate}%).`}</p>
        </Card>
        <Card>
          <h2 className="h3">Knowledge gaps</h2>
          <p>{p.gaps.found} found · {p.gaps.resolved} resolved · {p.gaps.noGap} with no gap · {p.gaps.open} open</p>
        </Card>
      </div>

      {college && (
        <Card>
          <h2 className="h3">Exam readiness history</h2>
          <p className="item-meta">Estimated readiness is a guide based on your practice, not a prediction of your marks. Shown next to mastery, never merged.</p>
          {(p.readinessHistory ?? []).length === 0 ? <p className="item-meta">Open an exam plan to start recording readiness.</p>
            : p.readinessHistory!.map((e) => (
              <div key={e.examId} className="table-wrap">
                <table className="simple">
                  <caption>{e.title}</caption>
                  <thead><tr><th scope="col">Day</th><th scope="col">Estimated readiness</th><th scope="col">Mastery</th></tr></thead>
                  <tbody>{e.points.map((pt) => <tr key={pt.day}><th scope="row">{pt.day}</th><td>{pt.readiness}%</td><td>{pt.mastery}%</td></tr>)}</tbody>
                </table>
              </div>
            ))}
        </Card>
      )}

      <Card>
        <h2 className="h3">Practice accuracy by question type</h2>
        {p.accuracyByType.length === 0 ? <p className="item-meta">No answers yet.</p> : (
          <table className="simple">
            <thead><tr><th scope="col">Type</th><th scope="col">Answered</th><th scope="col">Correct</th><th scope="col">Average score</th></tr></thead>
            <tbody>{p.accuracyByType.map((t) => (
              <tr key={t.type}><th scope="row">{TYPE_LABEL[t.type] ?? t.type}</th><td>{t.answered}</td><td>{t.correct}</td>
                <td style={{ minWidth: 140 }}><ProgressBar value={t.averageScore} label={`${TYPE_LABEL[t.type] ?? t.type} average`} /> {t.averageScore}%</td></tr>
            ))}</tbody>
          </table>
        )}
      </Card>

      <Card>
        <h2 className="h3">Written answers: strengths and weaknesses</h2>
        {p.writtenCriteria.length === 0 ? <p className="item-meta">No marked written answers yet.</p> : (
          <table className="simple">
            <thead><tr><th scope="col">Criterion</th><th scope="col">Average</th><th scope="col">Answers</th></tr></thead>
            <tbody>{p.writtenCriteria.map((c) => <tr key={c.criterion}><th scope="row">{c.criterion}</th><td>{c.averageScore}%</td><td>{c.answers}</td></tr>)}</tbody>
          </table>
        )}
      </Card>

      <Card>
        <h2 className="h3">Time on plan (last 14 days)</h2>
        {plan.plannedSessions === 0 ? <p className="item-meta">No planned sessions in the last two weeks.</p> : (
          <>
            <ProgressBar value={plan.plannedMinutes ? Math.round(100 * plan.doneMinutes / plan.plannedMinutes) : 0} label="Planned minutes done" />
            <p>{plan.doneMinutes} of {plan.plannedMinutes} planned minutes done · {plan.doneSessions} of {plan.plannedSessions} sessions · {plan.missedSessions} missed or skipped</p>
          </>
        )}
      </Card>
    </div>
  );
}
