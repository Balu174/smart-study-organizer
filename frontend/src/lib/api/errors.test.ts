import { describe, expect, it } from 'vitest';
import { ApiError } from './errors';

describe('ApiError.fromProblem', () => {
  it('keeps the code, the detail and the first message for each field', () => {
    const e = ApiError.fromProblem(400, {
      status: 400, code: 'VALIDATION_FAILED', detail: 'Some fields need attention.', traceId: 'abc',
      errors: [{ field: 'email', message: 'Enter your email address.' }, { field: 'email', message: 'second' },
        { field: 'password', message: 'Too short.' }],
    });
    expect(e.status).toBe(400);
    expect(e.code).toBe('VALIDATION_FAILED');
    expect(e.message).toBe('Some fields need attention.');
    expect(e.fieldErrors).toEqual({ email: 'Enter your email address.', password: 'Too short.' });
    expect(e.traceId).toBe('abc');
  });

  it('falls back to a friendly message when the body is not a problem document', () => {
    const e = ApiError.fromProblem(502, '<html>Bad gateway</html>');
    expect(e.code).toBe('INTERNAL_ERROR');
    expect(e.message).toMatch(/something went wrong on our side/i);
    expect(ApiError.fromProblem(429, null).code).toBe('RATE_LIMITED');
  });
});
