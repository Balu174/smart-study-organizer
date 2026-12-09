import { describe, expect, it } from 'vitest';
import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { renderApp } from '@/test/render';

describe('mobile bottom navigation', () => {
  it('shows Home, College, Skills, Progress, Companion and a More button; the rest is under More', async () => {
    const user = userEvent.setup();
    renderApp('/app');
    const nav = await screen.findByRole('navigation', { name: 'Main navigation' });
    for (const name of ['Home', 'College', 'Skills', 'Progress']) {
      expect(within(nav).getByRole('link', { name })).toBeInTheDocument();
    }
    expect(within(nav).getByRole('button', { name: 'Companion' })).toBeInTheDocument();
    await user.click(within(nav).getByRole('button', { name: 'More' }));
    const sheet = await screen.findByRole('dialog');
    expect(within(sheet).getByRole('link', { name: /Resources/ })).toBeInTheDocument();
    expect(within(sheet).getByRole('link', { name: /Settings/ })).toBeInTheDocument();
    expect(within(sheet).queryByRole('link', { name: /Progress/ })).toBeNull();
  });
});
