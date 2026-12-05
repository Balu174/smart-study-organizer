import { useState } from 'react';
import { useNavigate } from 'react-router';
import { useQueryClient } from '@tanstack/react-query';
import { GraduationCap, Layers, Sprout } from 'lucide-react';
import {
  Alert, Button, Card, ChipMultiSelect, ChoiceGroup, CompanionAvatar, Stepper, TextField,
} from '@/design-system/components';
import { endpoints } from '@/lib/api/endpoints';
import { ApiError, errorMessage } from '@/lib/api/errors';
import type { ExplanationStyle, OnboardingRequest, PrimaryIntent } from '@/lib/api/types';
import { queryKeys } from '@/lib/queryClient';
import { useMe } from '@/lib/auth';
import './onboarding.css';

const STEPS = ['What brings you here', 'Quick preferences', 'Meet your companion'];

const MINUTES = [
  { value: '15', label: '15 min' },
  { value: '30', label: '30 min' },
  { value: '45', label: '45 min' },
  { value: '60', label: '60 min' },
  { value: '90', label: '90+ min' },
];

const INTERESTS = [
  'Programming', 'Web development', 'Data science', 'AI and machine learning', 'Mathematics', 'Electronics',
  'Design', 'Writing', 'Languages', 'Business', 'Science', 'Music',
].map((v) => ({ value: v, label: v }));

/** Three short, skippable screens. Nothing here is required; everything can be changed in Settings. */
export default function OnboardingPage() {
  const navigate = useNavigate();
  const qc = useQueryClient();
  const { data: user } = useMe();
  const [step, setStep] = useState(0);
  const [intent, setIntent] = useState<PrimaryIntent | null>(null);
  const [minutes, setMinutes] = useState<string | null>(null);
  const [style, setStyle] = useState<ExplanationStyle | null>(null);
  const [visuals, setVisuals] = useState<'yes' | 'no' | null>(null);
  const [interests, setInterests] = useState<string[]>([]);
  const [assistantName, setAssistantName] = useState('Nova');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<unknown>(null);

  const finish = async (skipEverything = false) => {
    setSaving(true);
    setError(null);
    const body: OnboardingRequest = skipEverything ? {} : {
      primaryIntent: intent ?? undefined,
      dailyStudyMinutes: minutes ? Number(minutes) : undefined,
      explanationStyle: style ?? undefined,
      prefersVisuals: visuals === null ? undefined : visuals === 'yes',
      interests: interests.length ? interests : undefined,
      assistantName: assistantName.trim() && assistantName.trim() !== 'Nova' ? assistantName.trim() : undefined,
    };
    try {
      const updated = await endpoints.me.onboarding(body);
      qc.setQueryData(queryKeys.me, updated);
      await qc.invalidateQueries({ queryKey: queryKeys.preferences });
      await qc.invalidateQueries({ queryKey: queryKeys.companion });
      await qc.invalidateQueries({ queryKey: queryKeys.dashboard });
      navigate('/app', { replace: true });
    } catch (e) {
      setError(e);
      setSaving(false);
    }
  };

  const next = () => (step < STEPS.length - 1 ? setStep(step + 1) : finish());
  const skipAll = () => finish(true);
  // "Skip this step" forgets anything chosen on this screen, so skipping really means "no answer".
  const skipStep = () => {
    if (step === 0) setIntent(null);
    if (step === 1) {
      setMinutes(null);
      setStyle(null);
      setVisuals(null);
      setInterests([]);
    }
    setStep(step + 1);
  };
  const nameError = error instanceof ApiError ? error.fieldErrors.assistantName : undefined;

  return (
    <div className="onboarding">
      <a href="#main" className="skip-link">Skip to content</a>
      <main id="main" className="onboarding-main">
        <div className="row-between" style={{ marginBottom: 'var(--space-4)' }}>
          <span className="muted text-sm">Welcome{user ? `, ${user.displayName}` : ''}!</span>
          <Button variant="ghost" size="sm" onClick={skipAll} disabled={saving}>Skip setup</Button>
        </div>
        <Stepper steps={STEPS} current={step} />
        <Card>
          {step === 0 && (
            <div className="stack">
              <h1 className="onboarding-title">What brings you here?</h1>
              <ChoiceGroup<PrimaryIntent>
                legend="Choose one — you can use both sections either way."
                name="intent" value={intent} onChange={setIntent} variant="card"
                options={[
                  { value: 'COLLEGE', label: <span className="row" style={{ gap: 8 }}><GraduationCap size={20} aria-hidden="true" />College studies</span>, description: 'Syllabus, exams and subjects.' },
                  { value: 'SKILLS', label: <span className="row" style={{ gap: 8 }}><Sprout size={20} aria-hidden="true" />Learning new skills</span>, description: 'Programming, design, languages and more.' },
                  { value: 'BOTH', label: <span className="row" style={{ gap: 8 }}><Layers size={20} aria-hidden="true" />Both</span>, description: 'College and your own growth together.' },
                ]}
              />
            </div>
          )}
          {step === 1 && (
            <div className="stack">
              <h1 className="onboarding-title">Quick preferences</h1>
              <ChoiceGroup legend="How much time can you study on a normal day?" name="minutes" value={minutes} onChange={setMinutes} options={MINUTES} />
              <ChoiceGroup<ExplanationStyle> legend="How should explanations feel?" name="style" value={style} onChange={setStyle}
                options={[
                  { value: 'SIMPLE', label: 'Simple and short' },
                  { value: 'BALANCED', label: 'Balanced' },
                  { value: 'DETAILED', label: 'Detailed and deep' },
                ]} />
              <ChoiceGroup legend="Do diagrams and visuals help you?" name="visuals" value={visuals} onChange={setVisuals}
                options={[{ value: 'yes', label: 'Yes, show me visuals' }, { value: 'no', label: 'Text is fine' }]} />
              <ChipMultiSelect legend="What are you interested in? (optional)" values={interests} onChange={setInterests} options={INTERESTS} max={20} />
            </div>
          )}
          {step === 2 && (
            <div className="stack">
              <h1 className="onboarding-title">Meet your companion</h1>
              <div className="row" style={{ gap: 'var(--space-4)' }}>
                <CompanionAvatar preset="nova" size={72} name={assistantName || 'Nova'} />
                <p className="muted" style={{ margin: 0, flex: 1, minWidth: 200 }}>
                  Your companion will explain topics, quiz you and help you plan. Its answers are always labelled as AI.
                  You can change its look and personality any time in Settings.
                </p>
              </div>
              <TextField label="Companion name" maxLength={30} value={assistantName}
                onChange={(e) => setAssistantName(e.target.value)} error={nameError}
                hint="Keep “Nova” or choose your own name." />
            </div>
          )}
          {error !== null && !nameError && <div style={{ marginTop: 'var(--space-4)' }}><Alert tone="error" role="alert">{errorMessage(error)}</Alert></div>}
          <div className="row-between" style={{ marginTop: 'var(--space-6)' }}>
            <Button variant="ghost" onClick={() => setStep(step - 1)} disabled={step === 0 || saving}>Back</Button>
            <div className="row">
              {step < STEPS.length - 1 && <Button variant="secondary" onClick={skipStep} disabled={saving}>Skip this step</Button>}
              <Button onClick={next} loading={saving}>{step < STEPS.length - 1 ? 'Continue' : 'Finish'}</Button>
            </div>
          </div>
        </Card>
      </main>
    </div>
  );
}
