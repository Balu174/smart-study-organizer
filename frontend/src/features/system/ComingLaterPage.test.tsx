import { describe, expect, it } from 'vitest';
import { screen, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { server } from '@/test/server';
import { renderApp } from '@/test/render';

describe('ComingLaterPage', () => {
  it('lists planned items grouped by area, each clearly labelled and not clickable', async () => {
    server.use(http.get('/api/system/coming-later', () => HttpResponse.json([
      { area: 'AI Companion', title: 'Voice conversations', description: 'Talk to your companion.', buildsOn: ['AI tutor'] },
      { area: 'Platform', title: 'Offline lessons', description: 'Download lessons.', buildsOn: ['Lesson blocks'] },
    ])));
    renderApp('/app/coming-later');
    const voice = (await screen.findByRole('heading', { name: 'Voice conversations' })).closest('article')!;
    expect(within(voice).getByLabelText(/coming later/i)).toBeInTheDocument();
    expect(within(voice).queryByRole('button')).toBeNull();
    expect(within(voice).queryByRole('link')).toBeNull();
    expect(screen.getByRole('heading', { name: 'Platform' })).toBeInTheDocument();
  });
});
