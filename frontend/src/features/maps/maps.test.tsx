import { describe, expect, it } from 'vitest';
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { server } from '@/test/server';
import { renderApp } from '@/test/render';
import type { ConceptDetail, GapView, KnowledgeMap, ProgressData } from '@/lib/api/knowledge';
import { layered } from './layout';

const map: KnowledgeMap = {
  domain: 'SKILL', title: 'Skill Development Knowledge Map', scope: { kind: 'TRACK', id: 't1', title: 'Python' }, mode: 'PREREQUISITE_GRAPH',
  nodes: [
    { id: 'c1', title: 'Loops', unitNumber: null, unitTitle: null, state: 'DEMONSTRATED_UNDERSTANDING', stateLabel: 'Understood', score: 82,
      nextReviewAt: null, frontier: false, order: 0 },
    { id: 'c2', title: 'Nested loops', unitNumber: null, unitTitle: null, state: 'NOT_STARTED', stateLabel: 'Not started', score: 0,
      nextReviewAt: null, frontier: true, order: 1 },
  ],
  edges: [{ from: 'c1', to: 'c2', strength: 'REQUIRED', source: 'CURATED', confirmed: true, mine: false }],
  counts: { NOT_STARTED: 1, UPCOMING: 0, CURRENTLY_LEARNING: 0, NEEDS_PRACTICE: 0, NEEDS_REVISION: 0, DEMONSTRATED_UNDERSTANDING: 1, MASTERED: 0 },
  related: [],
};

const concept: ConceptDetail = {
  id: 'c2', title: 'Nested loops', summary: null, domain: 'SKILL', where: 'Python', subjectId: null, trackId: 't1', goalId: null,
  mastery: {
    state: 'NEEDS_PRACTICE', stateLabel: 'Needs practice', score: 41, gradedAttempts: 4, questionTypes: 2, applicationSuccesses: 0, daysWithEvidence: 1,
    lastEvidenceAt: null, demonstratedAt: null, masteredAt: null, nextReviewAt: null, reviewIntervalDays: null, lastErrorCategory: 'CONCEPTUAL',
    lastErrorText: 'This idea is not yet understood.', paceLevel: -1, paceChoice: 'SYSTEM', difficultyPreference: null, explanationStyle: null,
    nextStep: 'Practise with easier questions and hints, then try again.',
  },
  evidence: [{ type: 'STATE_CHANGE', outcome: 0, scoreBefore: 0.5, scoreAfter: 0.41, stateBefore: 'CURRENTLY_LEARNING', stateAfter: 'NEEDS_PRACTICE',
    explanation: 'Score 41% after 4 answers — more practice is needed.', at: '2026-12-08T10:00:00Z', questionType: 'MCQ' }],
  adaptations: [{ decision: 'DIAGNOSE_PREREQUISITE', reason: 'You missed this topic 3 times and a topic it builds on looks shaky.', applied: true,
    studentOverridden: false, at: '2026-12-08T10:00:00Z' }],
  prerequisites: [{ id: 'c1', title: 'Loops', strength: 'REQUIRED', source: 'CURATED', confirmed: true, mine: false, state: 'NEEDS_PRACTICE', score: 0.3 }],
  dependants: [], activeGap: null, resources: { status: 'COMING_LATER', message: 'Coming later: curated resources arrive in a later phase.' },
};

const gap = (over: Partial<GapView>): GapView => ({
  id: 'g1', status: 'IN_PROGRESS', step: 2, steps: ['Find', 'Diagnose', 'Confirm', 'Why', 'Learn', 'Check', 'Back'],
  target: { id: 'c2', title: 'Nested loops' }, suspected: [{ id: 'c1', title: 'Loops' }], diagnosticSessionId: 's1', reassessmentSessionId: null,
  findings: {}, ...over,
});

describe('Knowledge maps', () => {
  it('lays prerequisites to the left of what builds on them', () => {
    const { placed } = layered(map.nodes, map.edges);
    const x = Object.fromEntries(placed.map((p) => [p.node.id, p.x]));
    expect(x.c1).toBeLessThan(x.c2);
  });

  it('shows the skill map as a list with states in words and the next topic', async () => {
    server.use(
      http.get('/api/knowledge-map/scopes', () => HttpResponse.json([{ id: 't1', title: 'Python', kind: 'TRACK' }])),
      http.get('/api/knowledge-map', () => HttpResponse.json(map)),
    );
    renderApp('/app/maps/skills');
    await userEvent.click(await screen.findByRole('radio', { name: 'List' }));
    const list = await screen.findByRole('list', { name: 'Python topics' });
    expect(within(list).getByText('Nested loops')).toBeInTheDocument();
    expect(within(list).getByText(/Builds on: Loops/)).toBeInTheDocument();
    expect(within(list).getByText('Next to learn')).toBeInTheDocument();
    expect(within(list).getAllByText('Understood').length).toBeGreaterThan(0);
  });
});

describe('Concept detail and gap check', () => {
  it('explains the status and starts a gap check from "I\'m stuck"', async () => {
    let diagnosed = false;
    server.use(
      http.get('/api/concepts/c2', () => HttpResponse.json(concept)),
      http.get('/api/knowledge-map', () => HttpResponse.json(map)),
      http.post('/api/gaps/diagnose', () => {
        diagnosed = true;
        return HttpResponse.json(gap({}), { status: 201 });
      }),
      http.get('/api/gaps/g1', () => HttpResponse.json(gap({}))),
    );
    renderApp('/app/concepts/c2');
    expect(await screen.findByText('Score 41% after 4 answers — more practice is needed.')).toBeInTheDocument();
    expect(screen.getByText('Adapted for you · Why?')).toBeInTheDocument();
    expect(screen.getByText('Coming later: curated resources arrive in a later phase.')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: "I'm stuck" }));
    expect(await screen.findByRole('heading', { name: 'Gap check: Nested loops' })).toBeInTheDocument();
    expect(diagnosed).toBe(true);
    expect(screen.getByRole('link', { name: 'Answer the questions' })).toHaveAttribute('href', '/app/learn/session/s1?returnTo=%2Fapp%2Fgaps%2Fg1');
  });

  it('ends with a "Back to" banner once the gap is closed', async () => {
    server.use(http.get('/api/gaps/g1', () => HttpResponse.json(gap({ status: 'RESOLVED', step: 7, gap: { id: 'c1', title: 'Loops', summary: null },
      findings: { reassessmentScore: 100 } }))));
    renderApp('/app/gaps/g1');
    expect(await screen.findByRole('link', { name: 'Back to Nested loops' })).toHaveAttribute('href', '/app/learn/c2');
  });
});

describe('Progress page', () => {
  it('shows separate tabs and tables for every chart', async () => {
    const p: ProgressData = {
      domain: 'SKILL', states: { ...map.counts }, masteryTrend: [{ week: '2026-12-07', averageScore: 64, answers: 9 }],
      retention: { checks: 2, passed: 1, passRate: 50 }, gaps: { found: 1, resolved: 1, noGap: 0, open: 0 },
      accuracyByType: [{ type: 'MCQ', answered: 9, correct: 6, averageScore: 67 }], writtenCriteria: [],
      planAdherence: { plannedMinutes: 0, doneMinutes: 0, plannedSessions: 0, doneSessions: 0, missedSessions: 0 },
      insights: ['You understand Loops but struggle to apply it — try 3 guided application exercises.'],
    };
    server.use(http.get('/api/progress', ({ request }) => HttpResponse.json(
      new URL(request.url).searchParams.get('domain') === 'SKILL' ? p
        : { ...p, domain: 'ACADEMIC', states: { ...p.states, DEMONSTRATED_UNDERSTANDING: 0, NOT_STARTED: 0 }, accuracyByType: [], readinessHistory: [] })));
    renderApp('/app/progress?tab=skills');
    expect(await screen.findByText(/struggle to apply it/)).toBeInTheDocument();
    expect(screen.getAllByRole('cell', { name: '9' })).toHaveLength(2);
    expect(screen.getByText('1 of 2 passed (50%).')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('tab', { name: 'College' }));
    await waitFor(() => expect(screen.getByText('No progress yet')).toBeInTheDocument());
  });
});
