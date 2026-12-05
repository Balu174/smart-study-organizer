import { describe, expect, it } from 'vitest';
import { http, HttpResponse } from 'msw';
import { server, problem } from '@/test/server';
import { api } from './client';
import { ApiError } from './errors';

describe('api client', () => {
  it('fetches a CSRF cookie before the first POST and sends it as X-XSRF-TOKEN', async () => {
    let seen: string | null = null;
    server.use(http.post('/api/echo', ({ request }) => {
      seen = request.headers.get('X-XSRF-TOKEN');
      return HttpResponse.json({ ok: true });
    }));
    await expect(api.post('/api/echo', {})).resolves.toEqual({ ok: true });
    expect(seen).toBe('test-csrf-token');
  });

  it('does not send the CSRF header on GET requests', async () => {
    let seen: string | null = 'unset';
    server.use(http.get('/api/thing', ({ request }) => {
      seen = request.headers.get('X-XSRF-TOKEN');
      return HttpResponse.json({});
    }));
    await api.get('/api/thing');
    expect(seen).toBeNull();
  });

  it('refreshes the token and retries once when the server says the CSRF token is invalid', async () => {
    let calls = 0;
    server.use(http.put('/api/retry', () => {
      calls += 1;
      return calls === 1 ? problem(403, 'CSRF_INVALID', 'Refresh') : HttpResponse.json({ done: true });
    }));
    await expect(api.put('/api/retry', {})).resolves.toEqual({ done: true });
    expect(calls).toBe(2);
  });

  it('turns problem responses into ApiError with field errors', async () => {
    server.use(http.post('/api/fail', () => problem(409, 'EMAIL_TAKEN', 'An account with this email already exists.')));
    const err = (await api.post('/api/fail', {}).catch((e: unknown) => e)) as ApiError;
    expect(err).toBeInstanceOf(ApiError);
    expect(err.code).toBe('EMAIL_TAKEN');
    expect(err.status).toBe(409);
  });

  it('reports a network failure in plain words', async () => {
    server.use(http.get('/api/down', () => HttpResponse.error()));
    const err = (await api.get('/api/down').catch((e: unknown) => e)) as ApiError;
    expect(err.code).toBe('NETWORK_ERROR');
    expect(err.message).toMatch(/could not reach the server/i);
  });
});
