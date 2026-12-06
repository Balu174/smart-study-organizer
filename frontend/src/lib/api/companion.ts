import { api, ensureCsrf, readCookie } from './client';
import { ApiError } from './errors';

export interface QuickLink { label: string; path: string }
export interface CompanionOverview { aiAvailable: boolean; greeting: string; notice?: string | null; links: QuickLink[]; chips: string[] }
export interface ChatAction { action: string; path?: string | null; label: string; conceptId?: string | null }
export interface ChatMessage { id: string; role: 'USER' | 'ASSISTANT' | 'SYSTEM_NOTE'; content: string; actions: ChatAction[]; createdAt: string }
export interface Conversation { id: string; domain: string; contextType: string; contextId?: string | null; title: string; updatedAt: string }
export interface PageContext { section?: string; path?: string; gradedAttemptActive?: boolean }

export const companionApi = {
  overview: () => api.get<CompanionOverview>('/api/companion/overview'),
  conversations: (contextType?: string, contextId?: string) =>
    api.get<Conversation[]>('/api/companion/conversations', { params: { contextType, contextId } }),
  create: (body: { domain?: string; contextType?: string; contextId?: string } = {}) =>
    api.post<Conversation>('/api/companion/conversations', body),
  messages: (id: string) => api.get<ChatMessage[]>(`/api/companion/conversations/${id}/messages`),
  remove: (id: string) => api.delete<void>(`/api/companion/conversations/${id}`),
};

/** Splits a text/event-stream buffer into complete events; returns the unparsed rest. */
export function parseSse(buffer: string): { events: { event: string; data: string }[]; rest: string } {
  const events: { event: string; data: string }[] = [];
  const parts = buffer.split(/\r?\n\r?\n/);
  const rest = parts.pop() ?? '';
  for (const part of parts) {
    let event = 'message';
    const data: string[] = [];
    for (const line of part.split(/\r?\n/)) {
      if (line.startsWith('event:')) event = line.slice(6).trim();
      else if (line.startsWith('data:')) data.push(line.slice(5).trimStart());
    }
    if (data.length) events.push({ event, data: data.join('\n') });
  }
  return { events, rest };
}

/**
 * Sends a message and streams the answer. `onText` receives each new piece; the saved message is returned.
 * Problems (AI not set up, budget used, network) become an ApiError with a friendly message.
 */
export async function streamMessage(
  conversationId: string, content: string, page: PageContext, onText: (piece: string) => void, signal?: AbortSignal,
): Promise<ChatMessage> {
  await ensureCsrf();
  const token = readCookie('XSRF-TOKEN');
  let res: Response;
  try {
    res = await fetch(`/api/companion/conversations/${conversationId}/messages`, {
      method: 'POST', credentials: 'include', signal,
      headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream', ...(token ? { 'X-XSRF-TOKEN': token } : {}) },
      body: JSON.stringify({ content, page }),
    });
  } catch {
    throw ApiError.network();
  }
  if (!res.ok) {
    let problem: unknown = null;
    try { problem = await res.json(); } catch { /* not JSON */ }
    throw ApiError.fromProblem(res.status, problem);
  }
  if (!res.body) throw ApiError.network();
  const reader = res.body.getReader();
  const decoder = new TextDecoder();
  let buffer = '';
  let done: ChatMessage | null = null;
  for (;;) {
    const { value, done: finished } = await reader.read();
    if (value) buffer += decoder.decode(value, { stream: !finished });
    const parsed = parseSse(buffer);
    buffer = parsed.rest;
    for (const e of parsed.events) {
      const json = JSON.parse(e.data) as Record<string, unknown>;
      if (e.event === 'delta') onText(String(json.text ?? ''));
      else if (e.event === 'done') done = json as unknown as ChatMessage;
      else if (e.event === 'error') {
        throw ApiError.fromProblem(json.code === 'AI_BUDGET_EXCEEDED' ? 429 : 503, { code: json.code, detail: json.message, title: 'AI problem' });
      }
    }
    if (finished) break;
  }
  if (!done) throw ApiError.network();
  return done;
}
