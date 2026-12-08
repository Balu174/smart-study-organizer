import { describe, expect, it } from 'vitest';
import { http, HttpResponse } from 'msw';
import { screen } from '@testing-library/react';
import { server } from '@/test/server';
import { renderApp } from '@/test/render';

const res = {
  id: 'r1', resourceType: 'VIDEO', title: 'Recursion explained', url: 'https://example.org/v', documentId: null, providerName: 'Example', description: null,
  language: 'en', level: 'BEGINNER', teachingStyle: [], curated: false, mine: true, reviewStatus: 'NONE', links: [], myHelpful: null, myClarity: null,
  helpfulCount: 0, notHelpfulCount: 0, version: 1,
};

describe('Resources page', () => {
  it('lists my resources', async () => {
    server.use(http.get('/api/resources', () => HttpResponse.json([res])));
    renderApp('/app/resources');
    expect(await screen.findByText('Recursion explained')).toBeInTheDocument();
    expect(screen.getByText('Not linked to anything yet.')).toBeInTheDocument();
  });
  it('shows an empty state with a next action', async () => {
    server.use(http.get('/api/resources', () => HttpResponse.json([])));
    renderApp('/app/resources');
    expect(await screen.findByRole('button', { name: 'Add your first resource' })).toBeInTheDocument();
  });
});
