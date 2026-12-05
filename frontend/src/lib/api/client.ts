import axios, { AxiosError, type AxiosRequestConfig, type InternalAxiosRequestConfig } from 'axios';
import { ApiError } from './errors';

const CSRF_COOKIE = 'XSRF-TOKEN';
const CSRF_HEADER = 'X-XSRF-TOKEN';
const SAFE_METHODS = new Set(['get', 'head', 'options']);

/**
 * One HTTP client for the whole app.
 * - Sends the session cookie (withCredentials).
 * - Adds the CSRF header to every POST/PUT/PATCH/DELETE (the token comes from the XSRF-TOKEN cookie).
 * - Turns every failure into an ApiError with a friendly message and per-field errors.
 * In development the Vite proxy forwards /api to Spring Boot, so baseURL stays empty (same origin).
 */
export const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '',
  withCredentials: true,
  headers: { Accept: 'application/json' },
  timeout: 60_000,
  // We set the CSRF header ourselves (below) so it works the same in every browser.
  xsrfCookieName: undefined,
  xsrfHeaderName: undefined,
});

export function readCookie(name: string): string | null {
  if (typeof document === 'undefined') return null;
  const match = document.cookie.split('; ').find((c) => c.startsWith(`${name}=`));
  return match ? decodeURIComponent(match.slice(name.length + 1)) : null;
}

let csrfPromise: Promise<void> | null = null;

/** Asks the backend for a CSRF cookie (only when we do not have one yet). */
export function ensureCsrf(force = false): Promise<void> {
  if (!force && readCookie(CSRF_COOKIE)) return Promise.resolve();
  if (!csrfPromise) {
    csrfPromise = http
      .get('/api/auth/csrf')
      .then(() => undefined)
      .finally(() => {
        csrfPromise = null;
      });
  }
  return csrfPromise;
}

http.interceptors.request.use(async (config: InternalAxiosRequestConfig) => {
  const method = (config.method ?? 'get').toLowerCase();
  if (!SAFE_METHODS.has(method) && !config.url?.endsWith('/api/auth/csrf')) {
    await ensureCsrf();
    const token = readCookie(CSRF_COOKIE);
    if (token) config.headers.set(CSRF_HEADER, token);
  }
  return config;
});

type RetriableConfig = AxiosRequestConfig & { _csrfRetried?: boolean };

http.interceptors.response.use(
  (r) => r,
  async (error: AxiosError) => {
    const config = error.config as RetriableConfig | undefined;
    const status = error.response?.status;
    const body = error.response?.data as { code?: string } | undefined;
    // An expired or rotated CSRF token: fetch a fresh one and retry the request once.
    if (status === 403 && body?.code === 'CSRF_INVALID' && config && !config._csrfRetried) {
      config._csrfRetried = true;
      await ensureCsrf(true);
      return http.request(config);
    }
    if (!error.response) throw ApiError.network();
    if (status === 401) onUnauthenticated?.();
    throw ApiError.fromProblem(status ?? 0, error.response.data);
  },
);

let onUnauthenticated: (() => void) | undefined;
/** Lets the app react when the session ends (for example after 8 hours of inactivity). */
export function setUnauthenticatedHandler(fn: (() => void) | undefined) {
  onUnauthenticated = fn;
}

export const api = {
  get: <T>(url: string, config?: AxiosRequestConfig) => http.get<T>(url, config).then((r) => r.data),
  post: <T>(url: string, body?: unknown, config?: AxiosRequestConfig) => http.post<T>(url, body, config).then((r) => r.data),
  put: <T>(url: string, body?: unknown, config?: AxiosRequestConfig) => http.put<T>(url, body, config).then((r) => r.data),
  patch: <T>(url: string, body?: unknown, config?: AxiosRequestConfig) => http.patch<T>(url, body, config).then((r) => r.data),
  delete: <T>(url: string, config?: AxiosRequestConfig) => http.delete<T>(url, config).then((r) => r.data),
};
