import { describe, expect, it } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { problem, server, testUser } from '@/test/server';
import { renderApp } from '@/test/render';

async function fill() {
  await userEvent.type(await screen.findByLabelText(/what should we call you/i), 'Asha');
  await userEvent.type(screen.getByLabelText('Email'), 'asha@example.com');
  await userEvent.type(screen.getByLabelText('Password'), 'blue river morning');
}

describe('RegisterPage', () => {
  it('requires the 18+ and privacy confirmations', async () => {
    server.use(http.get('/api/auth/me', () => problem(401, 'UNAUTHENTICATED', 'Please sign in.')));
    renderApp('/register');
    await fill();
    await userEvent.click(screen.getByRole('button', { name: /create account/i }));
    expect(screen.getByText('You must be 18 or older to use this app.')).toBeInTheDocument();
    expect(screen.getByText('Please read and accept the privacy notice.')).toBeInTheDocument();
  });

  it('shows a friendly message next to the email when it is already used', async () => {
    server.use(
      http.get('/api/auth/me', () => problem(401, 'UNAUTHENTICATED', 'Please sign in.')),
      http.post('/api/auth/register', () => problem(409, 'EMAIL_TAKEN', 'An account with this email already exists. Try signing in.')),
    );
    renderApp('/register');
    await fill();
    await userEvent.click(screen.getByLabelText(/18 years or older/i));
    await userEvent.click(screen.getByLabelText(/i have read and accept/i));
    await userEvent.click(screen.getByRole('button', { name: /create account/i }));
    expect(await screen.findByText(/already exists/i)).toBeInTheDocument();
    expect(screen.getByLabelText('Email')).toHaveAttribute('aria-invalid', 'true');
  });

  it('creates the account with the detected timezone and opens onboarding', async () => {
    let body: Record<string, unknown> = {};
    server.use(
      http.get('/api/auth/me', () => problem(401, 'UNAUTHENTICATED', 'Please sign in.')),
      http.post('/api/auth/register', async ({ request }) => {
        body = (await request.json()) as Record<string, unknown>;
        const created = { ...testUser, onboardingCompleted: false };
        server.use(http.get('/api/auth/me', () => HttpResponse.json(created)));
        return HttpResponse.json(created, { status: 201 });
      }),
    );
    const { router } = renderApp('/register');
    await fill();
    await userEvent.click(screen.getByLabelText(/18 years or older/i));
    await userEvent.click(screen.getByLabelText(/i have read and accept/i));
    await userEvent.click(screen.getByRole('button', { name: /create account/i }));
    await waitFor(() => expect(router.state.location.pathname).toBe('/app/onboarding'));
    expect(body).toMatchObject({ email: 'asha@example.com', displayName: 'Asha', ageConfirmed18Plus: true, acceptPrivacyNotice: true });
    expect(typeof body.timezone).toBe('string');
    expect((body.timezone as string).length).toBeGreaterThan(0);
  });
});
