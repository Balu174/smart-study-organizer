import { useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router';
import { useMutation, useQuery } from '@tanstack/react-query';
import { ArrowLeft } from 'lucide-react';
import { Button, Card, ChoiceGroup, ErrorState, PageSkeleton } from '@/design-system/components';
import { errorMessage } from '@/lib/api/errors';
import { studioApi, type SessionType } from '@/lib/api/studio';
import { Crumb } from '../shared/ui';
import '../shared/pages.css';
import './studio.css';

const OPTIONS: { value: SessionType; label: string; description: string }[] = [
  { value: 'PRACTICE', label: 'Practice', description: 'Questions picked for your level, with hints and solutions.' },
  { value: 'QUIZ', label: 'Quick quiz', description: 'A graded set. The AI tutor gives hints only while it runs.' },
  { value: 'DIAGNOSTIC', label: 'Find my gaps', description: 'Questions on this topic and what it builds on, to see what to review.' },
  { value: 'RETENTION_CHECK', label: 'Retention check', description: 'A short set to see if you still remember it.' },
];

/** Choose a kind of practice for one topic, then open the session. */
export default function PracticeStartPage() {
  const { conceptId = '' } = useParams();
  const [sp] = useSearchParams();
  const nav = useNavigate();
  const initial = (sp.get('mode') === 'gap' ? 'DIAGNOSTIC' : (sp.get('type') as SessionType)) || 'PRACTICE';
  const [type, setType] = useState<SessionType>(OPTIONS.some((o) => o.value === initial) ? initial : 'PRACTICE');
  const lesson = useQuery({ queryKey: ['lesson-head', conceptId], queryFn: () => studioApi.lesson(conceptId) });
  const start = useMutation({
    mutationFn: () => studioApi.start({ type, conceptId }),
    onSuccess: (s) => nav(`/app/learn/session/${s.id}`),
  });
  if (lesson.isPending) return <div className="page"><PageSkeleton /></div>;
  if (lesson.isError) return <div className="page"><ErrorState message={errorMessage(lesson.error)} onRetry={() => lesson.refetch()} /></div>;
  return (
    <div className="page stack">
      <Crumb><Link to={`/app/learn/${conceptId}`}><ArrowLeft size={16} aria-hidden="true" />Back to the lesson</Link></Crumb>
      <header className="page-header"><h1>Practise: {lesson.data.concept.title}</h1><p className="item-meta">{lesson.data.concept.where}</p></header>
      <Card>
        <ChoiceGroup legend="What kind of practice?" name="practice-type" value={type} onChange={setType} variant="card"
          options={OPTIONS.map((o) => ({ value: o.value, label: o.label, description: o.description }))} />
        {start.isError && <p className="field-error" role="alert">{errorMessage(start.error)}</p>}
        <Button loading={start.isPending} onClick={() => start.mutate()}>Start</Button>
      </Card>
    </div>
  );
}
