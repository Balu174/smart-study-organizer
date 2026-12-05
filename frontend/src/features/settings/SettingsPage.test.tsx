import { describe, expect, it } from 'vitest';
import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { problem, server } from '@/test/server';
import { renderApp } from '@/test/render';

describe('SettingsPage', () => {
  it('allows at most two rest days', async () => {
    renderApp('/app/settings?tab=study');
    const restBoxes = await screen.findAllByRole('checkbox', { name: /rest day/i });
    await userEvent.click(restBoxes[0]!); // Monday (Sunday is already a rest day)
    await userEvent.click(restBoxes[1]!); // Tuesday would be the third
    expect(screen.getByText('You can choose up to 2 rest days a week.')).toBeInTheDocument();
    expect(restBoxes[1]).not.toBeChecked();
  });

  it('saves learning preferences and shows field errors from the server', async () => {
    server.use(http.put('/api/me/preferences', () =>
      problem(400, 'VALIDATION_FAILED', 'Some fields need attention.', [{ field: 'dailyStudyMinutes', message: 'At least 5 minutes a day.' }])));
    renderApp('/app/settings?tab=study');
    const minutes = await screen.findByLabelText(/usual study time per day/i);
    await userEvent.clear(minutes);
    await userEvent.type(minutes, '2');
    await userEvent.click(screen.getByRole('button', { name: /save preferences/i }));
    expect(await screen.findByText('At least 5 minutes a day.')).toBeInTheDocument();
  });

  it('applies the dark theme immediately and saves it', async () => {
    let saved: Record<string, unknown> = {};
    server.use(http.put('/api/me/preferences', async ({ request }) => {
      saved = (await request.json()) as Record<string, unknown>;
      return HttpResponse.json(saved);
    }));
    renderApp('/app/settings?tab=appearance');
    await userEvent.click(await screen.findByRole('radio', { name: 'Dark' }));
    expect(document.documentElement.dataset.theme).toBe('dark');
    await waitFor(() => expect(saved.theme).toBe('DARK'));
  });

  it('shows connection status honestly', async () => {
    renderApp('/app/settings?tab=connections');
    expect(await screen.findByText('AI provider')).toBeInTheDocument();
    expect(screen.getAllByText('Not connected').length).toBe(2);
    expect(screen.getAllByText('Working').length).toBe(2);
  });
});
