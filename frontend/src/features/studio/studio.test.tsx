import { describe, expect, it } from 'vitest';
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { server } from '@/test/server';
import { renderApp } from '@/test/render';
import type { LessonResponse, PracticeSession, StudyQuestion } from '@/lib/api/studio';
import { describeCorrect, categoryLabel } from './questionHelpers';

const mcq: StudyQuestion = {
  id: 'q1', type: 'MCQ', stem: 'What is the type of `3.0`?', marks: 1, application: false, hintCount: 1,
  options: [{ id: 'a', text: 'int' }, { id: 'b', text: 'float' }],
};

const lesson: LessonResponse = {
  status: 'READY', concept: { id: 'c1', title: 'Variables & data types', where: 'Python Fundamentals', summary: 's', kind: 'PROCEDURAL', domain: 'SKILL' },
  prerequisites: [], aiAvailable: false, hasPractice: true, lessonId: 'l1', origin: 'CURATED', level: 'BEGINNER', style: 'BALANCED', mode: 'NORMAL',
  aiGenerated: false, label: 'Written and reviewed by the app’s authors.',
  blocks: [
    { type: 'HOOK', text: 'Where does a program keep values?', short: 'Where?' },
    { type: 'EXPLANATION', markdown: 'A **variable** is a name.\n\n| Value | Type |\n|---|---|\n| 19 | int |' },
    { type: 'CHECK_QUESTION', questionId: 'q1', question: mcq },
    { type: 'SUMMARY', points: ['Variables are names.'] },
  ],
};

const session = (over: Partial<PracticeSession> = {}): PracticeSession => ({
  id: 's1', type: 'LESSON_CHECK', status: 'ACTIVE', conceptId: 'c1', startedAt: '2026-12-06T10:00:00Z', feedbackDeferred: false, graded: false,
  questions: [mcq], answered: 0, codeRunnerAvailable: false, aiFeedbackAvailable: false, ...over,
});

describe('Lessons', () => {
  it('shows a curated lesson with a table, a check question and the honest "no AI" note', async () => {
    let answered: unknown = null;
    server.use(
      http.get('/api/studio/concepts/c1/lesson', () => HttpResponse.json(lesson)),
      http.post('/api/practice/sessions', () => HttpResponse.json(session(), { status: 201 })),
      http.post('/api/practice/sessions/s1/answers', async ({ request }) => {
        answered = await request.json();
        return HttpResponse.json({ status: 'GRADED', correct: true, score: 1, maxScore: 1, errorCategory: 'NONE', aiEstimate: false, hintsUsed: 0,
          solutionViewed: false, feedback: { message: 'Correct.' }, explanation: 'A decimal point makes it a float.', correctAnswer: { correct: ['b'] } });
      }),
    );
    renderApp('/app/learn/c1');
    expect(await screen.findByRole('heading', { name: 'Variables & data types' })).toBeInTheDocument();
    expect(screen.getByText('Where does a program keep values?')).toBeInTheDocument();
    expect(screen.getByRole('columnheader', { name: 'Type' })).toBeInTheDocument();
    expect(screen.getByText(/needs an AI connection/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Explain simpler' })).toBeDisabled();
    expect(screen.queryByText(/AI-written lesson/i)).not.toBeInTheDocument();
    const user = userEvent.setup();
    await user.click(await screen.findByRole('radio', { name: 'float' }));
    await user.click(screen.getByRole('button', { name: 'Submit answer' }));
    expect(await screen.findByText('Correct', { exact: true })).toBeInTheDocument();
    expect(answered).toMatchObject({ questionId: 'q1', response: { selected: ['b'] } });
    expect(screen.getByText('A decimal point makes it a float.')).toBeInTheDocument();
  });

  it('says "AI lessons need setup" without inventing a lesson and still offers practice', async () => {
    server.use(http.get('/api/studio/concepts/c2/lesson', () => HttpResponse.json({
      status: 'AI_SETUP_NEEDED', concept: { id: 'c2', title: 'Dictionaries', where: 'Python Fundamentals', summary: '', kind: 'PROCEDURAL', domain: 'SKILL' },
      prerequisites: [], aiAvailable: false, hasPractice: true, message: 'AI lessons need setup. There is no written lesson for this topic yet, and we will not make one up.',
    })));
    renderApp('/app/learn/c2');
    expect(await screen.findByText('AI lessons need setup', { exact: true })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Practise this topic' })).toHaveAttribute('href', '/app/learn/c2/practice');
    expect(screen.queryByText('Check your understanding')).not.toBeInTheDocument();
  });

  it('labels AI lessons and polls the job until the lesson is ready', async () => {
    let polls = 0;
    server.use(
      http.get('/api/studio/concepts/c3/lesson', () => HttpResponse.json({
        status: 'GENERATING', jobId: 'j1', concept: { ...lesson.concept, id: 'c3', title: 'Loops' }, prerequisites: [], aiAvailable: true, hasPractice: false,
      }, { status: 202 })),
      http.get('/api/studio/lesson-jobs/j1', () => (++polls < 2
        ? HttpResponse.json({ status: 'GENERATING', jobId: 'j1', concept: { ...lesson.concept, id: 'c3', title: 'Loops' }, prerequisites: [], aiAvailable: true, hasPractice: false })
        : HttpResponse.json({ ...lesson, concept: { ...lesson.concept, id: 'c3', title: 'Loops' }, aiAvailable: true, aiGenerated: true, origin: 'AI',
            label: 'AI-written lesson for you — it can contain mistakes.', blocks: [{ type: 'EXPLANATION', markdown: 'Loops repeat.' }] }))),
    );
    renderApp('/app/learn/c3');
    expect(await screen.findByText('Writing your lesson…', { selector: 'h2' })).toBeInTheDocument();
    expect(await screen.findByText('Loops repeat.', {}, { timeout: 6000 })).toBeInTheDocument();
    expect(screen.getByText('AI-written lesson')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Explain simpler' })).toBeEnabled();
  }, 10000);
});

describe('Practice sessions', () => {
  it('keeps hints off and feedback hidden in a mock exam, then shows results when finished', async () => {
    let completed = false;
    const exam = session({ id: 's2', type: 'MOCK_EXAM', feedbackDeferred: true, graded: true, timeLimitMinutes: 30, deadline: '2999-01-01T00:00:00Z' });
    server.use(
      http.get('/api/practice/sessions/s2', () => HttpResponse.json(completed ? { ...exam, status: 'COMPLETED' } : exam)),
      http.post('/api/practice/sessions/s2/answers', () => HttpResponse.json({ status: 'SAVED', message: 'Answer saved.' })),
      http.post('/api/practice/sessions/s2/complete', () => {
        completed = true;
        return HttpResponse.json(results);
      }),
      http.get('/api/practice/sessions/s2/results', () => HttpResponse.json(results)),
    );
    const results = {
      sessionId: 's2', type: 'MOCK_EXAM', conceptId: 'c1', score: 1, maxScore: 1, percent: 100, answered: 1, questionCount: 1, hasAiEstimate: false,
      items: [{ questionId: 'q1', type: 'MCQ', stem: 'What is the type of `3.0`?', marks: 1, answered: true, correct: true, score: 1, explanation: 'Decimal point.' }],
      byConcept: [{ conceptId: 'c1', title: 'Variables', score: 1, max: 1, percent: 100 }], errorCategories: {}, nextSteps: [{ kind: 'PRACTICE', label: 'Try a harder set on Variables', conceptId: 'c1' }],
    };
    renderApp('/app/learn/session/s2');
    expect(await screen.findByRole('heading', { name: 'Mock exam' })).toBeInTheDocument();
    expect(screen.getByRole('timer')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /hint/i })).not.toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /show solution/i })).not.toBeInTheDocument();
    const user = userEvent.setup();
    await user.click(screen.getByRole('radio', { name: 'float' }));
    await user.click(screen.getByRole('button', { name: 'Submit answer' }));
    expect(await screen.findByText('Answer saved')).toBeInTheDocument();
    expect(screen.queryByText('Decimal point.')).not.toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Finish and see results' }));
    expect(await screen.findByText('Your result')).toBeInTheDocument();
    await waitFor(() => expect(screen.getByText('(100%)')).toBeInTheDocument());
    expect(screen.getByRole('link', { name: 'Practise' })).toHaveAttribute('href', '/app/learn/c1/practice');
  });

  it('asks for a self-evaluation when AI cannot mark a written answer', async () => {
    const written: StudyQuestion = { id: 'w1', type: 'SHORT_ANSWER', stem: 'Explain a variable.', marks: 5, application: false, hintCount: 0, hasRubric: true };
    let second: unknown = null;
    let calls = 0;
    server.use(
      http.get('/api/practice/sessions/s3', () => HttpResponse.json(session({ id: 's3', questions: [written] }))),
      http.get('/api/practice/drafts/w1', () => HttpResponse.json({ content: '' })),
      http.put('/api/practice/drafts/w1', () => new HttpResponse(null, { status: 204 })),
      http.post('/api/practice/sessions/s3/answers', async ({ request }) => {
        calls++;
        if (calls === 1) {
          return HttpResponse.json({ status: 'SELF_EVALUATION_NEEDED', reason: 'AI marking is not connected.',
            selfEvaluation: { modelAnswer: 'A variable is a name for a value.', marks: 5, criteria: [{ id: 'c1', text: 'A name for a value', marks: 3 }, { id: 'c2', text: 'An example', marks: 2 }] } });
        }
        second = await request.json();
        return HttpResponse.json({ status: 'GRADED', correct: false, score: 4, maxScore: 5, errorCategory: 'NEEDS_PRACTICE', aiEstimate: false, feedbackSource: 'SELF',
          hintsUsed: 0, solutionViewed: false, feedback: { note: 'You scored this answer yourself.', criterionScores: { c1: 3, c2: 1 } }, correctAnswer: { modelAnswer: 'A variable is a name for a value.', criteria: [] } });
      }),
    );
    renderApp('/app/learn/session/s3');
    const user = userEvent.setup();
    await user.type(await screen.findByRole('textbox', { name: /your answer/i }), 'A name for a value.');
    await user.click(screen.getByRole('button', { name: 'Check my answer' }));
    expect(await screen.findByText('Score your own answer')).toBeInTheDocument();
    expect(screen.getByText('A variable is a name for a value.')).toBeInTheDocument();
    await user.type(screen.getByRole('spinbutton', { name: /A name for a value/ }), '3');
    await user.type(screen.getByRole('spinbutton', { name: /An example/ }), '1');
    await user.click(screen.getByRole('button', { name: 'Save my score' }));
    expect(await screen.findByText('Scored by you')).toBeInTheDocument();
    expect(second).toMatchObject({ questionId: 'w1', response: { criterionScores: { c1: 3, c2: 1 } } });
  });

  it('puts ordering items in the right order with buttons, not only drag and drop', async () => {
    const ordering: StudyQuestion = { id: 'o1', type: 'ORDERING', stem: 'Order the steps.', marks: 1, application: false, hintCount: 0,
      options: [{ id: 'x', text: 'Second' }, { id: 'y', text: 'First' }] };
    let sent: unknown = null;
    server.use(
      http.get('/api/practice/sessions/s4', () => HttpResponse.json(session({ id: 's4', questions: [ordering] }))),
      http.post('/api/practice/sessions/s4/answers', async ({ request }) => {
        sent = await request.json();
        return HttpResponse.json({ status: 'GRADED', correct: true, score: 1, maxScore: 1, errorCategory: 'NONE', aiEstimate: false, hintsUsed: 0, solutionViewed: false, feedback: {} });
      }),
    );
    renderApp('/app/learn/session/s4');
    const user = userEvent.setup();
    await user.click(await screen.findByRole('button', { name: 'Move “First” up' }));
    await user.click(screen.getByRole('button', { name: 'Submit answer' }));
    await screen.findByText('Correct', { exact: true });
    expect(sent).toMatchObject({ response: { order: ['y', 'x'] } });
  });
});

describe('Helpers', () => {
  it('words the correct answer for the screen', () => {
    expect(describeCorrect({ type: 'MCQ', options: [{ id: 'a', text: 'int' }] }, { correct: ['a'] })).toBe('int');
    expect(describeCorrect({ type: 'NUMERICAL' }, { value: 130 })).toBe('130');
    expect(describeCorrect({ type: 'TRUE_FALSE' }, { correct: false })).toBe('False');
    expect(categoryLabel('FORGOTTEN')).toBe('Something you knew before');
    const row = within(document.body);
    expect(row).toBeTruthy();
  });
});
