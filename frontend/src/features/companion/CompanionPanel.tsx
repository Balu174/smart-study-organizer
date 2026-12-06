import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { MessageCircle, Plus, Send, Trash2, X } from 'lucide-react';
import clsx from 'clsx';
import { Alert, Button, CompanionAvatar, IconButton, Skeleton } from '@/design-system/components';
import { endpoints } from '@/lib/api/endpoints';
import { companionApi, streamMessage, type ChatAction, type ChatMessage, type Conversation } from '@/lib/api/companion';
import { errorMessage } from '@/lib/api/errors';
import { queryKeys } from '@/lib/queryClient';
import { Markdown } from './Markdown';
import { actionPath } from './actions';
import { useCompanionUi } from './companionStore';
import './companion.css';

const SHORTCUT_LABEL = 'Alt + K';

function sectionOf(path: string) {
  if (path.startsWith('/app/college')) return 'college';
  if (path.startsWith('/app/skills')) return 'skills';
  if (path.startsWith('/app/learn')) return 'studio';
  return 'app';
}

/** The floating launcher and the chat panel (side panel on desktop, bottom sheet on phones). */
export function CompanionPanel() {
  const { open, setOpen, toggle, gradedAttemptActive, context } = useCompanionUi();
  const settings = useQuery({ queryKey: queryKeys.companion, queryFn: endpoints.companion.settings });
  const overview = useQuery({ queryKey: ['companion-overview'], queryFn: companionApi.overview, enabled: open });
  const location = useLocation();
  const navigate = useNavigate();
  const qc = useQueryClient();
  const launcherRef = useRef<HTMLButtonElement>(null);
  const inputRef = useRef<HTMLTextAreaElement>(null);
  const endRef = useRef<HTMLDivElement>(null);
  const localId = useRef(0);
  const [conv, setConv] = useState<Conversation | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [pending, setPending] = useState<string | null>(null);   // streamed text of the answer being written
  const [sending, setSending] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [draft, setDraft] = useState('');
  const [showHistory, setShowHistory] = useState(false);
  const history = useQuery({ queryKey: ['companion-conversations'], queryFn: () => companionApi.conversations(), enabled: open && showHistory });

  // Alt+K opens and closes the companion from anywhere.
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.altKey && !e.ctrlKey && !e.metaKey && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        toggle();
      } else if (e.key === 'Escape' && useCompanionUi.getState().open) {
        setOpen(false);
        launcherRef.current?.focus();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [toggle, setOpen]);

  useEffect(() => { if (open) inputRef.current?.focus(); }, [open, overview.data?.aiAvailable]);
  useEffect(() => { endRef.current?.scrollIntoView?.({ block: 'end' }); }, [messages, pending]);

  const aiOn = overview.data?.aiAvailable === true;
  const name = settings.data?.assistantName ?? 'Your companion';
  const position = settings.data?.position ?? 'BOTTOM_RIGHT';

  const ensureConversation = useCallback(async () => {
    if (conv) return conv;
    const created = await companionApi.create(context ? { contextType: context.type, contextId: context.id } : {});
    setConv(created);
    return created;
  }, [conv, context]);

  const send = async (text: string) => {
    const content = text.trim();
    if (!content || sending) return;
    setError(null);
    setSending(true);
    setDraft('');
    const optimistic: ChatMessage = { id: `local-${++localId.current}`, role: 'USER', content, actions: [], createdAt: '' };
    setMessages((m) => [...m, optimistic]);
    setPending('');
    try {
      const c = await ensureConversation();
      const answer = await streamMessage(c.id, content, { section: sectionOf(location.pathname), path: location.pathname, gradedAttemptActive },
        (piece) => setPending((p) => (p ?? '') + piece));
      setMessages((m) => [...m, answer]);
      void qc.invalidateQueries({ queryKey: ['companion-conversations'] });
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setPending(null);
      setSending(false);
    }
  };

  const onSubmit = (e: FormEvent) => { e.preventDefault(); void send(draft); };

  const openConversation = async (c: Conversation) => {
    setConv(c);
    setShowHistory(false);
    setError(null);
    setMessages(await companionApi.messages(c.id));
  };

  const newChat = () => { setConv(null); setMessages([]); setPending(null); setError(null); setShowHistory(false); };

  const removeConversation = async (c: Conversation) => {
    await companionApi.remove(c.id);
    if (conv?.id === c.id) newChat();
    void history.refetch();
  };

  const runAction = (a: ChatAction) => {
    const path = actionPath(a);
    if (!path) return;
    setOpen(false);
    navigate(path);
  };

  if (settings.data && !settings.data.visible && !open) return null;

  return (
    <>
      {!open && (
        <button ref={launcherRef} type="button" className={clsx('companion-launcher', position === 'BOTTOM_LEFT' && 'left')}
          onClick={() => setOpen(true)} aria-label={`Open ${name}, your study companion (${SHORTCUT_LABEL})`} title={`${name} (${SHORTCUT_LABEL})`}>
          <CompanionAvatar preset={settings.data?.avatarPreset ?? 'nova'} size={44} />
        </button>
      )}
      {open && (
        <aside className={clsx('companion-panel', position === 'BOTTOM_LEFT' && 'left', position === 'SIDE_PANEL' && 'docked')}
          role="dialog" aria-label={`${name}, your study companion`} aria-modal="false">
          <header className="companion-head">
            <CompanionAvatar preset={settings.data?.avatarPreset ?? 'nova'} size={36} />
            <div className="companion-title">
              <strong>{name}</strong>
              <span className="muted text-sm">{aiOn ? 'AI study companion' : 'Companion'}</span>
            </div>
            <span className="spacer" />
            {aiOn && <IconButton aria-label="Start a new chat" onClick={newChat}><Plus size={18} aria-hidden="true" /></IconButton>}
            {aiOn && <IconButton aria-label="Past chats" aria-pressed={showHistory} onClick={() => setShowHistory((v) => !v)}><MessageCircle size={18} aria-hidden="true" /></IconButton>}
            <IconButton aria-label="Close companion" onClick={() => { setOpen(false); launcherRef.current?.focus(); }}><X size={18} aria-hidden="true" /></IconButton>
          </header>

          {overview.isPending ? (
            <div className="companion-body" aria-busy="true"><Skeleton height={20} /><Skeleton height={60} /></div>
          ) : overview.isError ? (
            <div className="companion-body">
              <Alert tone="error" title="The companion could not load">{errorMessage(overview.error)}</Alert>
              <Button variant="secondary" onClick={() => void overview.refetch()}>Try again</Button>
            </div>
          ) : !aiOn ? (
            <div className="companion-body">
              <div className="companion-bubble assistant">
                <p>{overview.data.greeting}</p>
                <p className="muted text-sm">Template message — not written by AI.</p>
              </div>
              <Alert tone="info" title="AI tutor not connected">
                {overview.data.notice} Plans, practice, notes and everything else still work.
              </Alert>
              <h3 className="text-sm" style={{ margin: 0 }}>Quick links</h3>
              <ul className="companion-links">
                {overview.data.links.map((l) => (
                  <li key={l.path}><Button variant="secondary" block onClick={() => { setOpen(false); navigate(l.path); }}>{l.label}</Button></li>
                ))}
              </ul>
            </div>
          ) : showHistory ? (
            <div className="companion-body">
              <h3 className="text-sm" style={{ margin: 0 }}>Past chats</h3>
              {history.isPending ? <Skeleton height={40} /> : history.isError ? (
                <Alert tone="error" title="Could not load your chats">{errorMessage(history.error)}</Alert>
              ) : history.data.length === 0 ? (
                <p className="muted">No chats yet. Ask {name} anything about your studies.</p>
              ) : (
                <ul className="companion-links">
                  {history.data.map((c) => (
                    <li key={c.id} className="row" style={{ gap: 8, flexWrap: 'nowrap' }}>
                      <Button variant="secondary" block onClick={() => void openConversation(c)}>{c.title}</Button>
                      <IconButton aria-label={`Delete chat ${c.title}`} onClick={() => void removeConversation(c)}><Trash2 size={16} aria-hidden="true" /></IconButton>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          ) : (
            <>
              <div className="companion-body" role="log" aria-live="polite" aria-label="Conversation">
                {messages.length === 0 && pending === null && (
                  <div className="companion-bubble assistant">
                    <p>{overview.data.greeting}</p>
                    <span className="ai-label">Template greeting</span>
                  </div>
                )}
                {messages.map((m) => (
                  <div key={m.id} className={clsx('companion-bubble', m.role === 'USER' ? 'user' : 'assistant')}>
                    {m.role === 'USER' ? <p>{m.content}</p> : (<><Markdown text={m.content} /><span className="ai-label">AI</span></>)}
                    {m.actions.length > 0 && (
                      <div className="companion-actions">
                        {m.actions.map((a, n) => actionPath(a) && (
                          <Button key={n} size="sm" variant="secondary" onClick={() => runAction(a)}>{a.label}</Button>
                        ))}
                      </div>
                    )}
                  </div>
                ))}
                {pending !== null && (
                  <div className="companion-bubble assistant" aria-busy="true">
                    {pending ? <Markdown text={pending} /> : <span className="muted">Thinking…</span>}
                    <span className="ai-label">AI</span>
                  </div>
                )}
                {error && <Alert tone="error" title="That didn't work" role="alert">{error}</Alert>}
                <div ref={endRef} />
              </div>
              {messages.length === 0 && (
                <div className="companion-chips" aria-label="Quick actions">
                  {overview.data.chips.map((c) => <button key={c} type="button" className="chip" onClick={() => void send(c)}>{c}</button>)}
                </div>
              )}
              {gradedAttemptActive && <p className="companion-note">A graded attempt is running, so {name} will give hints only.</p>}
              <form className="companion-input" onSubmit={onSubmit}>
                <label className="visually-hidden" htmlFor="companion-text">Message to {name}</label>
                <textarea id="companion-text" ref={inputRef} rows={2} maxLength={4000} value={draft} placeholder={`Ask ${name}…`}
                  onChange={(e) => setDraft(e.target.value)}
                  onKeyDown={(e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); void send(draft); } }} />
                <Button type="submit" disabled={sending || !draft.trim()} icon={<Send size={16} aria-hidden="true" />}>Send</Button>
              </form>
              <p className="companion-foot muted text-sm">AI can make mistakes — check important facts. Shortcut: {SHORTCUT_LABEL}</p>
            </>
          )}
        </aside>
      )}
    </>
  );
}
