import { describe, expect, it } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { server, testUser } from '@/test/server';
import { renderApp } from '@/test/render';

function newUser() {
  server.use(http.get('/api/auth/me', () => HttpResponse.json({ ...testUser, onboardingCompleted: false, primaryIntent: null })));
}

describe('OnboardingPage', () => {
  it('can be skipped entirely: sends no answers and opens the dashboard', async () => {
    newUser();
    let body: unknown;
    server.use(http.post('/api/me/onboarding', async ({ request }) => {
      body = await request.json();
      server.use(http.get('/api/auth/me', () => HttpResponse.json(testUser)));
      return HttpResponse.json(testUser);
    }));
    const { router } = renderApp('/app/onboarding');
    await userEvent.click(await screen.findByRole('button', { name: /skip setup/i }));
    await waitFor(() => expect(router.state.location.pathname).toBe('/app'));
    expect(body).toEqual({});
  });

  it('sends the chosen answers after three steps', async () => {
    newUser();
    let body: Record<string, unknown> = {};
    server.use(http.post('/api/me/onboarding', async ({ request }) => {
      body = (await request.json()) as Record<string, unknown>;
      server.use(http.get('/api/auth/me', () => HttpResponse.json(testUser)));
      return HttpResponse.json(testUser);
    }));
    const { router } = renderApp('/app/onboarding');
    await userEvent.click(await screen.findByRole('radio', { name: /both/i }));
    await userEvent.click(screen.getByRole('button', { name: /continue/i }));
    await userEvent.click(await screen.findByRole('radio', { name: '30 min' }));
    await userEvent.click(screen.getByRole('radio', { name: /simple and short/i }));
    await userEvent.click(screen.getByRole('checkbox', { name: 'Programming' }));
    await userEvent.click(screen.getByRole('button', { name: /continue/i }));
    const name = await screen.findByLabelText(/companion name/i);
    await userEvent.clear(name);
    await userEvent.type(name, 'Mira');
    await userEvent.click(screen.getByRole('button', { name: /finish/i }));
    await waitFor(() => expect(router.state.location.pathname).toBe('/app'));
    expect(body).toEqual({
      primaryIntent: 'BOTH', dailyStudyMinutes: 30, explanationStyle: 'SIMPLE', interests: ['Programming'], assistantName: 'Mira',
    });
  });

  it('"Skip this step" forgets what was chosen on that step', async () => {
    newUser();
    let body: Record<string, unknown> = {};
    server.use(http.post('/api/me/onboarding', async ({ request }) => {
      body = (await request.json()) as Record<string, unknown>;
      return HttpResponse.json(testUser);
    }));
    renderApp('/app/onboarding');
    await userEvent.click(await screen.findByRole('radio', { name: /college studies/i }));
    await userEvent.click(screen.getByRole('button', { name: /skip this step/i }));
    await userEvent.click(await screen.findByRole('button', { name: /skip this step/i }));
    await userEvent.click(await screen.findByRole('button', { name: /finish/i }));
    await waitFor(() => expect(body).toEqual({}));
  });
});
