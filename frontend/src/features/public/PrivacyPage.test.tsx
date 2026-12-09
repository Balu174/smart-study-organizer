import { describe, expect, it } from 'vitest';
import { screen } from '@testing-library/react';
import { renderApp } from '@/test/render';

describe('privacy page', () => {
  it('shows the pilot organiser fields, marked as not filled in', async () => {
    renderApp('/privacy');
    expect(await screen.findByTestId('organiser-name')).toHaveTextContent('fill in');
    expect(screen.getByTestId('organiser-contact')).toHaveTextContent('fill in');
    expect(screen.getByRole('note')).toHaveTextContent(/not filled in yet/i);
  });
});
