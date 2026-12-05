import { describe, expect, it } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { problem, server, testUser } from '@/test/server';
import { renderApp } from '@/test/render';

function signedOut() {
  server.use(http.get('/api/auth/me', () => problem(401, 'UNAUTHENTICATED', 'Please sign in.')));
}

describe('LoginPage', () => {
  it('asks for both fields before sending anything', async () => {
    signedOut();
    renderApp('/login');
    await userEvent.click(await screen.findByRole('button', { name: /sign in/i }));
    expect(screen.getByText('Enter your email address.')).toBeInTheDocument();
    expect(screen.getByText('Enter your password.')).toBeInTheDocument();
  });

  it('shows the server message when the password is wrong', async () => {
    signedOut();
    server.use(http.post('/api/auth/login', () => problem(401, 'LOGIN_FAILED', 'Email or password is not correct.')));
    renderApp('/login');
    await userEvent.type(await screen.findByLabelText('Email'), 'asha@example.com');
    await userEvent.type(screen.getByLabelText('Password'), 'wrong password');
    await userEvent.click(screen.getByRole('button', { name: /sign in/i }));
    expect(await screen.findByText('Email or password is not correct.')).toBeInTheDocument();
  });

  it('signs in with remember-me and opens the dashboard', async () => {
    signedOut();
    let body: Record<string, unknown> = {};
    server.use(http.post('/api/auth/login', async ({ request }) => {
      body = (await request.json()) as Record<string, unknown>;
      server.use(http.get('/api/auth/me', () => HttpResponse.json(testUser)));
      return HttpResponse.json(testUser);
    }));
    const { router } = renderApp('/login');
    await userEvent.type(await screen.findByLabelText('Email'), ' asha@example.com ');
    await userEvent.type(screen.getByLabelText('Password'), 'blue river morning');
    await userEvent.click(screen.getByLabelText(/keep me signed in/i));
    await userEvent.click(screen.getByRole('button', { name: /sign in/i }));
    await waitFor(() => expect(router.state.location.pathname).toBe('/app'));
    expect(body).toEqual({ email: 'asha@example.com', password: 'blue river morning', rememberMe: true });
    expect(await screen.findByRole('heading', { name: /asha/i, level: 1 })).toBeInTheDocument();
  });
});
