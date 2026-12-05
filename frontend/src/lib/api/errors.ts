/** Every error the backend sends follows RFC 7807 ("problem details") plus our own "code" and "errors". */
export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  code?: string;
  traceId?: string;
  errors?: { field: string; message: string }[];
}

/** A failed API call, already translated into something the UI can show. */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: Record<string, string>;
  readonly traceId?: string;

  constructor(status: number, code: string, message: string, fieldErrors: Record<string, string> = {}, traceId?: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
    this.traceId = traceId;
  }

  static fromProblem(status: number, body: unknown): ApiError {
    const p = (body && typeof body === 'object' ? body : {}) as ProblemDetail;
    const fieldErrors: Record<string, string> = {};
    for (const e of p.errors ?? []) {
      if (e?.field && !(e.field in fieldErrors)) fieldErrors[e.field] = e.message;
    }
    const message = p.detail || p.title || defaultMessage(status);
    return new ApiError(status, p.code || codeFor(status), message, fieldErrors, p.traceId);
  }

  static network(): ApiError {
    return new ApiError(0, 'NETWORK_ERROR', 'We could not reach the server. Check your connection and try again.');
  }
}

function codeFor(status: number): string {
  if (status === 401) return 'UNAUTHENTICATED';
  if (status === 403) return 'FORBIDDEN';
  if (status === 404) return 'NOT_FOUND';
  if (status === 429) return 'RATE_LIMITED';
  if (status >= 500) return 'INTERNAL_ERROR';
  return 'ERROR';
}

function defaultMessage(status: number): string {
  if (status === 401) return 'Please sign in to continue.';
  if (status === 403) return 'You do not have access to this.';
  if (status === 404) return 'We could not find that.';
  if (status === 429) return 'Too many attempts. Please wait a little and try again.';
  if (status >= 500) return 'Something went wrong on our side. Please try again.';
  return 'Something went wrong. Please try again.';
}

/** A friendly message for any thrown value. */
export function errorMessage(err: unknown): string {
  if (err instanceof ApiError) return err.message;
  return 'Something went wrong. Please try again.';
}
