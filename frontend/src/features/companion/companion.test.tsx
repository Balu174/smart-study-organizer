import { beforeEach, describe, expect, it } from 'vitest';
import { useCompanionUi } from './companionStore';
import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { server } from '@/test/server';
import { renderApp } from '@/test/render';
import { parseSse } from '@/lib/api/companion';
import { actionPath } from './actions';
import { Markdown } from './Markdown';

describe('parseSse', () => {
  it('returns complete events and keeps the unfinished rest', () => {
    const r = parseSse('event:delta\ndata:{"text":"Hi"}\n\nevent:done\ndata:{"id":"1"}\n\nevent:delta\ndata:{"te');
    expect(r.events.map((e) => e.event)).toEqual(['delta', 'done']);
    expect(JSON.parse(r.events[0].data).text).toBe('Hi');
    expect(r.rest).toBe('event:delta\ndata:{"te');
  });
});

describe('actionPath', () => {
  it('maps suggestions to pages and ignores unknown actions', () => {
    expect(actionPath({ action: 'OPEN_PAGE', path: '/app/college/exams', label: 'x' })).toBe('/app/college/exams');
    expect(actionPath({ action: 'OPEN_LESSON', conceptId: 'abc', label: 'x' })).toBe('/app/learn/abc');
    expect(actionPath({ action: 'DELETE_ALL', label: 'x' })).toBeNull();
    expect(actionPath({ action: 'OPEN_LESSON', label: 'x' })).toBeNull();
  });
});

describe('Markdown', () => {
  it('renders formatting but never injects HTML', () => {
    const { container } = render(<Markdown text={'**Bold** and `code`\n\n- one\n- two\n\n<img src=x onerror=alert(1)> <script>alert(1)</script>'} />);
    expect(screen.getByText('Bold').tagName).toBe('STRONG');
    expect(screen.getAllByRole('listitem')).toHaveLength(2);
    expect(container.querySelector('img')).toBeNull();
    expect(container.querySelector('script')).toBeNull();
    expect(container.textContent).toContain('<script>alert(1)</script>');
  });
});

describe('CompanionPanel', () => {
  beforeEach(() => useCompanionUi.setState({ open: false, gradedAttemptActive: false, context: null }));

  it('without AI shows a labelled template greeting, an honest notice and quick links, but no chat box', async () => {
    server.use(http.get('/api/companion/overview', () => HttpResponse.json({
      aiAvailable: false, greeting: 'Hi, I\'m Nova. Here\'s where you can pick up your studies.',
      notice: 'The AI tutor isn\'t set up yet — see README › Configure AI.',
      links: [{ label: 'My exams and study plans', path: '/app/college/exams' }], chips: [],
    })));
    renderApp('/app');
    await userEvent.click(await screen.findByRole('button', { name: /open nova/i }));
    expect(await screen.findByText(/template message — not written by ai/i)).toBeInTheDocument();
    expect(screen.getByText(/isn.t set up yet/i)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'My exams and study plans' })).toBeInTheDocument();
    expect(screen.queryByRole('textbox', { name: /message to nova/i })).toBeNull();
  });

  it('with AI shows quick-action chips and a message box, and the keyboard shortcut closes the panel', async () => {
    server.use(http.get('/api/companion/overview', () => HttpResponse.json({
      aiAvailable: true, greeting: 'Hi', notice: null, links: [], chips: ['Quiz me', 'Give me a hint'],
    })));
    renderApp('/app');
    await userEvent.click(await screen.findByRole('button', { name: /open nova/i }));
    expect(await screen.findByRole('textbox', { name: /message to nova/i })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Quiz me' })).toBeInTheDocument();
    expect(screen.getByText(/ai can make mistakes/i)).toBeInTheDocument();
    await userEvent.keyboard('{Escape}');
    expect(screen.queryByRole('dialog', { name: /nova/i })).toBeNull();
    await userEvent.keyboard('{Alt>}k{/Alt}');
    expect(await screen.findByRole('dialog', { name: /nova/i })).toBeInTheDocument();
  });
});
