import { expect, test, type Page } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

const PASSWORD = 'blue river morning';

async function a11y(page: Page) {
  const r = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze();
  const bad = r.violations.filter((v) => v.impact === 'serious' || v.impact === 'critical');
  expect(bad.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(' ')).join(', ')}`)).toEqual([]);
}

test('resources, rewards, data export and account deletion', async ({ page }) => {
  const email = `e2e6-${Date.now()}-${Math.floor(Math.random() * 1e6)}@example.com`;
  await page.goto('/register');
  await page.getByLabel(/what should we call you/i).fill('Phase Six');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByLabel(/18 years or older/i).check();
  await page.getByLabel(/i have read and accept/i).check();
  await page.getByRole('button', { name: /create account/i }).click();
  await expect(page).toHaveURL(/\/app\/onboarding$/);
  await page.getByRole('radio', { name: /learning new skills/i }).check();
  await page.getByRole('button', { name: 'Continue' }).click();
  await page.getByRole('button', { name: /skip this step/i }).click();
  await page.getByRole('button', { name: 'Finish' }).click();
  await expect(page).toHaveURL(/\/app$/);

  // Rewards: a new student has no streak or XP, and nothing is faked.
  await page.goto('/app/rewards');
  await expect(page.getByRole('heading', { name: 'Rewards', level: 1 })).toBeVisible();
  await expect(page.getByText('No badges earned yet', { exact: false })).toBeVisible();
  await a11y(page);

  // Resources: empty state, add one, it is listed.
  await page.goto('/app/resources');
  await expect(page.getByRole('heading', { name: 'Resources', level: 1 })).toBeVisible();
  await a11y(page);
  await page.getByRole('button', { name: 'Add your first resource' }).click();
  await page.getByLabel('Title').fill('My trusted notes');
  await page.getByLabel('Web address').fill('https://example.org/notes');
  await page.getByRole('button', { name: 'Add resource' }).click();
  await expect(page.getByText('My trusted notes')).toBeVisible();

  // Settings: data export link and deletion with password.
  await page.goto('/app/settings?tab=privacy');
  await expect(page.getByRole('link', { name: /download/i })).toHaveAttribute('href', '/api/me/export');
  await page.getByRole('button', { name: /delete…/i }).click();
  await page.getByLabel(/confirm with your password/i).fill('wrong password here');
  await page.getByRole('button', { name: 'Delete everything' }).click();
  await expect(page.getByRole('dialog').getByText(/password/i).first()).toBeVisible();
  await page.getByLabel(/confirm with your password/i).fill(PASSWORD);
  await page.getByRole('button', { name: 'Delete everything' }).click();
  await expect(page).not.toHaveURL(/\/app/);
  await page.goto('/login');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByText(/don't match/i)).toBeVisible();
});
