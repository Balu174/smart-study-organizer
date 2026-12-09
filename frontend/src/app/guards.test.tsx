import { describe, expect, it } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { problem, server, testUser } from '@/test/server';
import { renderApp } from '@/test/render';

describe('route guards', () => {
  it('sends a signed-out visitor from /app to the sign-in page', async () => {
    server.use(http.get('/api/auth/me', () => problem(401, 'UNAUTHENTICATED', 'Please sign in.')));
    const { router } = renderApp('/app');
    await waitFor(() => expect(router.state.location.pathname).toBe('/login'));
    expect(await screen.findByRole('heading', { name: /welcome back/i })).toBeInTheDocument();
  });

  it('sends a user who has not finished onboarding to onboarding', async () => {
    server.use(http.get('/api/auth/me', () => HttpResponse.json({ ...testUser, onboardingCompleted: false })));
    const { router } = renderApp('/app/settings');
    await waitFor(() => expect(router.state.location.pathname).toBe('/app/onboarding'));
    expect(await screen.findByRole('heading', { name: /what brings you here/i })).toBeInTheDocument();
  });

  it('sends a signed-in user away from the sign-in page', async () => {
    const { router } = renderApp('/login');
    await waitFor(() => expect(router.state.location.pathname).toBe('/app'));
  });

  it('makes a user with a temporary password choose a new one before anything else', async () => {
    let mustChange = true;
    server.use(
      http.get('/api/auth/me', () => HttpResponse.json({ ...testUser, mustChangePassword: mustChange })),
      http.post('/api/me/password', () => { mustChange = false; return new HttpResponse(null, { status: 204 }); }),
    );
    const user = userEvent.setup();
    renderApp('/app/settings');
    expect(await screen.findByRole('heading', { name: /choose a new password/i })).toBeInTheDocument();
    await user.type(screen.getByLabelText('Temporary password'), 'orange kite sunday');
    await user.type(screen.getByLabelText('New password'), 'quiet harbour lamp');
    await user.type(screen.getByLabelText('Repeat new password'), 'quiet harbour lamp');
    await user.click(screen.getByRole('button', { name: 'Change password' }));
    await waitFor(() => expect(screen.queryByRole('heading', { name: /choose a new password/i })).not.toBeInTheDocument());
  });

  it('shows a friendly page for unknown addresses', async () => {
    renderApp('/app/does-not-exist');
    expect(await screen.findByRole('heading', { name: /page not found/i })).toBeInTheDocument();
  });
});
