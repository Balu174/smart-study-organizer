import { describe, expect, it } from 'vitest';
import { http, HttpResponse } from 'msw';
import { screen } from '@testing-library/react';
import { server } from '@/test/server';
import { renderApp } from '@/test/render';

const summary = {
  streak: { current: 3, longest: 5, freezes: 1, qualifiedToday: true, restDayToday: false },
  xp: { today: 20, total: 140, practiceToday: 20, practiceCap: 300 },
  badges: [{ code: 'FIRST_PRACTICE', title: 'First practice', description: 'Finish a session', icon: 'star', earnedAt: '2026-01-02T10:00:00Z' }],
  missions: [{ lane: 'MUST', type: 'REVIEW', title: 'Do 3 reviews', target: 3, progress: 1, status: 'OPEN', xpReward: 15 }],
  weeklyGoal: { weekStart: '2026-01-05', targetMinutes: 120, targetItems: 5, progressMinutes: 30, progressItems: 2 },
  recentXp: [{ amount: 10, reason: 'SESSION_COMPLETED', domain: null, at: '2026-01-02T10:00:00Z' }],
};

describe('Rewards page', () => {
  it('shows real streak, XP, missions and badges', async () => {
    server.use(http.get('/api/motivation/summary', () => HttpResponse.json(summary)));
    renderApp('/app/rewards');
    expect(await screen.findByRole('heading', { name: 'Rewards' })).toBeInTheDocument();
    expect(await screen.findByText('Do 3 reviews')).toBeInTheDocument();
    expect(screen.getByText('First practice')).toBeInTheDocument();
    expect(screen.getByText(/Today counts/)).toBeInTheDocument();
  });

  it('shows an error with retry', async () => {
    server.use(http.get('/api/motivation/summary', () => HttpResponse.json({ status: 500, code: 'X', title: 'x' }, { status: 500 })));
    renderApp('/app/rewards');
    expect(await screen.findByRole('button', { name: /try again|retry/i })).toBeInTheDocument();
  });
});
