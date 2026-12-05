import { describe, expect, it } from 'vitest';
import { screen } from '@testing-library/react';
import { http } from 'msw';
import { problem, server } from '@/test/server';
import { renderApp } from '@/test/render';

describe('DashboardPage', () => {
  it('shows the next step from the server and honest empty lanes', async () => {
    renderApp('/app');
    expect(await screen.findByRole('heading', { name: 'Set up your college semester' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /start/i })).toHaveAttribute('href', '/app/college');
    expect(screen.getByText(/nothing urgent/i)).toBeInTheDocument();
    expect(screen.getByText(/no semester set up yet/i)).toBeInTheDocument();
    expect(screen.getByText(/no skill goal yet/i)).toBeInTheDocument();
    expect(screen.getByText(/0-day streak/i)).toBeInTheDocument();
  });

  it('shows an error with a retry button when the dashboard cannot load', async () => {
    server.use(http.get('/api/dashboard', () => problem(503, 'DATABASE_ERROR', 'The database is not reachable right now.')));
    renderApp('/app');
    expect(await screen.findByText('The database is not reachable right now.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /try again/i })).toBeInTheDocument();
  });
});
