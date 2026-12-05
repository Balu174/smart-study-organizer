import { CalendarRange, FileUp, GraduationCap, PencilLine, Scale } from 'lucide-react';
import { ButtonLink, Card, ComingLaterBadge, ErrorState, PageSkeleton } from '@/design-system/components';
import { usePreferences } from '@/lib/preferences';
import { errorMessage } from '@/lib/api/errors';
import { DAYS } from '@/lib/api/types';

const DAY_SHORT: Record<string, string> = {
  MONDAY: 'Mon', TUESDAY: 'Tue', WEDNESDAY: 'Wed', THURSDAY: 'Thu', FRIDAY: 'Fri', SATURDAY: 'Sat', SUNDAY: 'Sun',
};

/**
 * Entry page for College Learning. Semester setup (syllabus upload / manual entry) is the next build phase;
 * until then this page offers the steps that already work and says plainly what is coming.
 */
export default function CollegeHomePage() {
  const prefs = usePreferences();
  if (prefs.isPending) return <PageSkeleton />;
  if (prefs.isError) return <div className="page"><ErrorState message={errorMessage(prefs.error)} onRetry={() => prefs.refetch()} /></div>;
  const p = prefs.data;
  const week = DAYS.map((d) => ({ d, rest: p.restDays.includes(d), min: p.weekdayMinutes?.[d] ?? p.dailyStudyMinutes }));

  return (
    <div className="page stack" style={{ gap: 'var(--space-6)' }}>
      <header className="page-header">
        <h1 className="row" style={{ gap: 12, color: 'var(--color-college-text)' }}>
          <GraduationCap size={30} aria-hidden="true" /> College Learning
        </h1>
        <p>Your syllabus, subjects, exams and an exam plan that fits your week.</p>
      </header>

      <Card section="college" aria-labelledby="setup-title">
        <div className="row-between">
          <h2 id="setup-title" className="card-title">Set up your semester</h2>
          <ComingLaterBadge />
        </div>
        <p className="muted">
          Soon you will add your programme and semester in two ways: upload your syllabus PDF (checked by you before anything
          is saved), or enter subjects and units by hand. This arrives in the next update of the app.
        </p>
        <div className="grid-2">
          <div className="row" style={{ alignItems: 'flex-start' }}>
            <FileUp size={20} aria-hidden="true" className="muted" />
            <div><strong>Upload syllabus</strong><div className="muted text-sm">PDF or text — you review every extracted item.</div></div>
          </div>
          <div className="row" style={{ alignItems: 'flex-start' }}>
            <PencilLine size={20} aria-hidden="true" className="muted" />
            <div><strong>Enter manually</strong><div className="muted text-sm">Type your subjects, units and exam dates.</div></div>
          </div>
        </div>
      </Card>

      <h2 style={{ fontSize: 'var(--text-xl)', margin: 0 }}>What you can do now</h2>
      <div className="grid-2">
        <Card aria-labelledby="week-title">
          <h3 id="week-title" className="row" style={{ gap: 8 }}><CalendarRange size={20} aria-hidden="true" />Your study week</h3>
          <p className="muted text-sm">Exam plans will be built around these times and rest days.</p>
          <ul className="row" style={{ listStyle: 'none', padding: 0, margin: '0 0 var(--space-4)', gap: 6 }}>
            {week.map(({ d, rest, min }) => (
              <li key={d} className="badge" style={{ flexDirection: 'column', borderRadius: 8, padding: '4px 8px', minWidth: 44 }}>
                <strong>{DAY_SHORT[d]}</strong>
                <span>{rest ? 'Rest' : `${min}m`}</span>
              </li>
            ))}
          </ul>
          <ButtonLink to="/app/settings?tab=study" variant="secondary">Adjust study time</ButtonLink>
        </Card>
        <Card aria-labelledby="balance-title">
          <h3 id="balance-title" className="row" style={{ gap: 8 }}><Scale size={20} aria-hidden="true" />College and skills balance</h3>
          <p className="muted text-sm">
            Right now {p.sectionBalance}% of your suggested time goes to College and {100 - p.sectionBalance}% to My Skills.
            Before exams, College automatically gets priority.
          </p>
          <ButtonLink to="/app/settings?tab=study" variant="secondary">Change balance</ButtonLink>
        </Card>
      </div>
    </div>
  );
}
