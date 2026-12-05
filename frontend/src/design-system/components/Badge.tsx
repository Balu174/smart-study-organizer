import type { ReactNode } from 'react';
import clsx from 'clsx';
import {
  BookOpen, CalendarClock, CheckCircle2, Circle, Clock, Dumbbell, FileQuestion, FlaskConical,
  RotateCcw, ShieldCheck, Sparkles, Star, Upload, Users, AlertTriangle, Hourglass,
} from 'lucide-react';

export type Tone = 'neutral' | 'primary' | 'college' | 'skills' | 'success' | 'attention' | 'error' | 'info';

export function Badge({ tone = 'neutral', icon, children, className }: {
  tone?: Tone;
  icon?: ReactNode;
  children: ReactNode;
  className?: string;
}) {
  return (
    <span className={clsx('badge', `tone-${tone}`, className)}>
      {icon}
      {children}
    </span>
  );
}

/** Knowledge states. Always colour + icon + label, never colour alone. */
export const KNOWLEDGE_STATES = {
  NOT_STARTED: { label: 'Not started', Icon: Circle, color: 'var(--state-not-started)' },
  UPCOMING: { label: 'Upcoming', Icon: CalendarClock, color: 'var(--state-upcoming)' },
  CURRENTLY_LEARNING: { label: 'Learning', Icon: BookOpen, color: 'var(--state-learning)' },
  NEEDS_PRACTICE: { label: 'Needs practice', Icon: Dumbbell, color: 'var(--state-needs-practice)' },
  NEEDS_REVISION: { label: 'Needs revision', Icon: RotateCcw, color: 'var(--state-needs-revision)' },
  DEMONSTRATED_UNDERSTANDING: { label: 'Understood', Icon: CheckCircle2, color: 'var(--state-demonstrated)' },
  MASTERED: { label: 'Mastered', Icon: Star, color: 'var(--state-mastered)' },
} as const;
export type KnowledgeState = keyof typeof KNOWLEDGE_STATES;

export function StatusChip({ state }: { state: KnowledgeState }) {
  const s = KNOWLEDGE_STATES[state] ?? KNOWLEDGE_STATES.NOT_STARTED;
  return (
    <span className="badge status-chip" style={{ ['--chip-color' as string]: s.color }}>
      <s.Icon aria-hidden="true" />
      {s.label}
    </span>
  );
}

export type VerificationStatus =
  | 'OFFICIALLY_VERIFIED' | 'STUDENT_CONFIRMED' | 'AI_EXTRACTED' | 'OUTDATED' | 'STUDENT_UPLOADED' | 'UNVERIFIED';

/** Where a piece of academic information came from and how far it can be trusted. */
export function VerificationBadge({ status, confirmations }: { status: VerificationStatus; confirmations?: number }) {
  switch (status) {
    case 'OFFICIALLY_VERIFIED':
      return <Badge tone="success" icon={<ShieldCheck aria-hidden="true" />}>Officially verified</Badge>;
    case 'STUDENT_CONFIRMED':
      return (
        <Badge tone="info" icon={<Users aria-hidden="true" />}>
          Student contributed{confirmations ? ` — confirmed by ${confirmations}` : ''}
        </Badge>
      );
    case 'AI_EXTRACTED':
      return <Badge tone="attention" icon={<Hourglass aria-hidden="true" />}>AI extracted — awaiting confirmation</Badge>;
    case 'OUTDATED':
      return <Badge tone="error" icon={<AlertTriangle aria-hidden="true" />}>Outdated</Badge>;
    case 'STUDENT_UPLOADED':
      return <Badge icon={<Upload aria-hidden="true" />}>Student uploaded</Badge>;
    default:
      return <Badge icon={<Clock aria-hidden="true" />}>Not verified</Badge>;
  }
}

export type QuestionOrigin = 'PREVIOUS_YEAR' | 'AI_GENERATED' | 'CURATED' | 'SAMPLE';

/** Where a question came from — students must always be able to tell real exam questions from generated ones. */
export function OriginBadge({ origin, year }: { origin: QuestionOrigin; year?: number }) {
  switch (origin) {
    case 'PREVIOUS_YEAR':
      return <Badge tone="college" icon={<FileQuestion aria-hidden="true" />}>Previous-year question{year ? ` (${year})` : ''}</Badge>;
    case 'AI_GENERATED':
      return <Badge tone="info" icon={<Sparkles aria-hidden="true" />}>AI-generated practice question</Badge>;
    case 'CURATED':
      return <Badge tone="skills" icon={<CheckCircle2 aria-hidden="true" />}>Curated question</Badge>;
    default:
      return <Badge tone="attention" icon={<FlaskConical aria-hidden="true" />}>Sample</Badge>;
  }
}

/** Marks something that is planned but not built. It is deliberately not clickable. */
export function ComingLaterBadge() {
  return (
    <span className="badge coming-later" aria-label="Coming later — not available yet">
      <Clock aria-hidden="true" />
      Coming later
    </span>
  );
}
