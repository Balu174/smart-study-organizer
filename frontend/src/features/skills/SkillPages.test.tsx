import { describe, expect, it } from 'vitest';
import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { server } from '@/test/server';
import { renderApp } from '@/test/render';
import type { Goal, SkillRoadmap } from '@/lib/api/skills';

const goal: Goal = {
  id: 'g1', title: 'Python basics', currentLevel: 'NONE', weeklyMinutes: 180, skillTrackId: 't1', skillTrackTitle: 'Python foundations',
  status: 'ACTIVE', hasRoadmap: false, doneSessions: 0, totalSessions: 0, createdAt: '2026-12-01T10:00:00Z',
};

const roadmap: SkillRoadmap = {
  id: 'r1', goalId: 'g1', goalTitle: 'Python basics', generatedBy: 'RULES', planVersion: 1, weeklyMinutes: 180,
  projectedCompletionDate: '2027-02-01', projectionReason: "At 180 minutes a week this takes about 8 weeks, so you'd finish around 1 Feb 2027.",
  notes: [], doneSessions: 0, totalSessions: 1, version: 0,
  weeks: [{ weekStart: '2026-11-30', current: true, plannedMinutes: 45, items: [
    { id: 'i1', activityType: 'LEARN', title: 'Variables & data types', minutes: 45, status: 'PENDING' },
  ] }],
};

describe('My Skill Development', () => {
  it('shows an empty state that leads to exploring skills', async () => {
    renderApp('/app/skills');
    expect(await screen.findByText('No skill goals yet')).toBeInTheDocument();
    expect(screen.getAllByRole('link', { name: /explore skills/i })[0]).toHaveAttribute('href', '/app/skills/explore');
  });

  it('builds a roadmap from the learning path and lets the student tick a session done', async () => {
    let built = false;
    let patched: unknown = null;
    server.use(
      http.get('/api/skills/goals/g1', () => HttpResponse.json(goal)),
      http.get('/api/skills/tracks/t1', () => HttpResponse.json({
        track: { id: 't1', title: 'Python foundations', category: 'PROGRAMMING', curated: true, conceptCount: 1, projectCount: 0 },
        concepts: [{ id: 'c1', title: 'Variables & data types', kind: 'PROCEDURAL', estimatedMinutes: 40, difficulty: 1, orderIndex: 0, prerequisiteIds: [] }],
        projects: [],
      })),
      http.get('/api/skills/goals/g1/roadmap', () => (built ? HttpResponse.json(roadmap)
        : HttpResponse.json({ status: 404, code: 'NOT_FOUND', detail: 'Not found' }, { status: 404 }))),
      http.post('/api/skills/goals/g1/roadmap', async ({ request }) => {
        expect(await request.json()).toEqual({ mode: 'TRACK' });
        built = true;
        return HttpResponse.json(roadmap);
      }),
      http.patch('/api/roadmaps/items/i1', async ({ request }) => { patched = await request.json(); return HttpResponse.json({}); }),
    );
    const user = userEvent.setup();
    renderApp('/app/skills/goals/g1');
    expect(await screen.findByRole('heading', { name: 'Build your roadmap' })).toBeInTheDocument();
    // The placement check is not available yet and says so (AI proposals are available).
    expect(screen.getAllByLabelText('Coming later — not available yet')).toHaveLength(1);

    await user.click(await screen.findByRole('button', { name: 'Use the learning path' }));
    expect(await screen.findByText(/takes about 8 weeks/)).toBeInTheDocument();
    await user.click(screen.getByRole('checkbox', { name: /mark “variables & data types” as done/i }));
    await expect.poll(() => patched).toEqual({ status: 'DONE' });
  });
});
