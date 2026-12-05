import { BookOpenCheck, GraduationCap, Sprout } from 'lucide-react';
import { ButtonLink, Card } from '@/design-system/components';
import { useMe } from '@/lib/auth';
import { PublicLayout } from './PublicLayout';
import './landing.css';

function HeroArt() {
  // An original, simple line illustration: two paths meeting at one companion.
  return (
    <svg className="hero-art" viewBox="0 0 400 300" role="img" aria-label="Two learning paths meeting at a companion">
      <path d="M30 260 C 120 240, 140 160, 200 150" fill="none" stroke="var(--color-college)" strokeWidth="6" strokeLinecap="round" />
      <path d="M370 260 C 280 240, 260 160, 200 150" fill="none" stroke="var(--color-skills)" strokeWidth="6" strokeLinecap="round" />
      <circle cx="30" cy="260" r="12" fill="var(--color-college)" />
      <circle cx="370" cy="260" r="12" fill="var(--color-skills)" />
      <circle cx="200" cy="110" r="44" fill="var(--color-primary)" />
      <circle cx="186" cy="104" r="5" fill="var(--color-surface)" />
      <circle cx="214" cy="104" r="5" fill="var(--color-surface)" />
      <path d="M186 122 q14 10 28 0" stroke="var(--color-surface)" strokeWidth="4" fill="none" strokeLinecap="round" />
      <path d="M200 40 v14 M160 56 l9 9 M240 56 l-9 9" stroke="var(--color-primary)" strokeWidth="4" strokeLinecap="round" />
    </svg>
  );
}

const VALUES = [
  { Icon: GraduationCap, color: 'var(--color-college)', title: 'Understand your syllabus',
    text: 'Turn your curriculum into subjects, units and topics, see how ideas connect, and prepare for exams with a plan that fits your days.' },
  { Icon: BookOpenCheck, color: 'var(--color-primary)', title: 'Learn by doing',
    text: 'Short lessons, practice with honest feedback, and progress that reflects what you have actually shown you understand.' },
  { Icon: Sprout, color: 'var(--color-skills)', title: 'Grow your own skills',
    text: 'Pick a skill you care about — programming, design, languages — and follow a roadmap at your own pace, alongside college.' },
];

export default function LandingPage() {
  const { data: user } = useMe();
  const actions = user ? (
    <ButtonLink to="/app">Open my dashboard</ButtonLink>
  ) : (
    <>
      <ButtonLink to="/login" variant="ghost">Sign in</ButtonLink>
      <ButtonLink to="/register">Sign up</ButtonLink>
    </>
  );
  return (
    <PublicLayout actions={actions}>
      <section className="hero">
        <div>
          <h1>One student. Two learning journeys.</h1>
          <p className="hero-lead">
            College learning and your own skill development in one calm place, with a personal AI companion
            that helps you understand — not just memorise.
          </p>
          <div className="row">
            {user ? <ButtonLink to="/app" size="lg">Continue learning</ButtonLink> : (
              <>
                <ButtonLink to="/register" size="lg">Create a free account</ButtonLink>
                <ButtonLink to="/login" size="lg" variant="secondary">I already have an account</ButtonLink>
              </>
            )}
          </div>
        </div>
        <HeroArt />
      </section>
      <section className="values" aria-label="What you can do">
        <div className="grid-3">
          {VALUES.map(({ Icon, color, title, text }) => (
            <Card key={title}>
              <div className="value-icon" style={{ color, background: `color-mix(in srgb, ${color} 12%, var(--color-surface))` }}>
                <Icon size={22} aria-hidden="true" />
              </div>
              <h2 className="card-title">{title}</h2>
              <p className="muted" style={{ margin: 0 }}>{text}</p>
            </Card>
          ))}
        </div>
      </section>
    </PublicLayout>
  );
}
