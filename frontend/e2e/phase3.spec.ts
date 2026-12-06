import { expect, test, type Page } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

const PASSWORD = 'blue river morning';
const uid = () => `${Date.now()}-${Math.floor(Math.random() * 1e6)}`;

async function expectNoSeriousA11yViolations(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze();
  const serious = results.violations.filter((v) => v.impact === 'serious' || v.impact === 'critical');
  expect(serious.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(' ')).join(', ')}`)).toEqual([]);
}

async function registerAndSkip(page: Page, name: string) {
  await page.goto('/register');
  await page.getByLabel(/what should we call you/i).fill(name);
  await page.getByLabel('Email').fill(`e2e-${uid()}@example.com`);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByLabel(/18 years or older/i).check();
  await page.getByLabel(/i have read and accept/i).check();
  await page.getByRole('button', { name: /create account/i }).click();
  await expect(page).toHaveURL(/\/app\/onboarding$/);
  await page.getByRole('button', { name: /skip setup/i }).click();
  await expect(page).toHaveURL(/\/app$/);
}

test('companion without AI: honest greeting, links that work, keyboard shortcut, no dead chat box', async ({ page }) => {
  await registerAndSkip(page, 'Companion Student');
  await page.getByRole('button', { name: /open nova/i }).click();
  const panel = page.getByRole('dialog', { name: /nova/i });
  await expect(panel).toBeVisible();
  await expect(panel.getByText(/template message — not written by ai/i)).toBeVisible();
  await expect(panel.getByText(/AI tutor not connected/i)).toBeVisible();
  await expect(panel.getByRole('textbox')).toHaveCount(0);
  await expectNoSeriousA11yViolations(page);
  await page.keyboard.press('Escape');
  await expect(panel).toBeHidden();
  await page.keyboard.press('Alt+k');
  await expect(panel).toBeVisible();
  await panel.getByRole('button', { name: 'My exams and study plans' }).click();
  await expect(page).toHaveURL(/\/app\/college\/exams$/);
  await expect(panel).toBeHidden();
});

test('companion chat streams an answer in the browser (streaming client checked with a mocked event stream)', async ({ page }) => {
  await registerAndSkip(page, 'Stream Student');
  // The real backend has no AI key here, so the overview and the stream are answered by the test.
  await page.route('**/api/companion/overview', (route) => route.fulfill({ json: {
    aiAvailable: true, greeting: 'Hi, I am Nova.', notice: null, links: [], chips: ['Quiz me'],
  } }));
  await page.route('**/api/companion/conversations', (route) => route.request().method() === 'POST'
    ? route.fulfill({ status: 201, json: { id: '11111111-1111-1111-1111-111111111111', domain: 'GENERAL', contextType: 'GENERAL', title: 'New chat', updatedAt: '2026-12-06T10:00:00Z' } })
    : route.fulfill({ json: [] }));
  await page.route('**/api/companion/conversations/*/messages', (route) => route.fulfill({
    status: 200, contentType: 'text/event-stream',
    body: 'event:delta\ndata:{"text":"A ledger groups "}\n\nevent:delta\ndata:{"text":"entries by **account**."}\n\n'
      + 'event:done\ndata:{"id":"m1","role":"ASSISTANT","content":"A ledger groups entries by **account**.","actions":[{"action":"OPEN_PAGE","path":"/app/college/questions","label":"Open question bank"}],"createdAt":"2026-12-06T10:00:01Z"}\n\n',
  }));
  await page.getByRole('button', { name: /open nova/i }).click();
  const panel = page.getByRole('dialog', { name: /nova/i });
  await panel.getByLabel(/message to nova/i).fill('What is a ledger?');
  await panel.getByRole('button', { name: 'Send' }).click();
  await expect(panel.getByText('What is a ledger?')).toBeVisible();
  await expect(panel.locator('strong', { hasText: 'account' })).toBeVisible();
  await expect(panel.getByText('AI', { exact: true })).toBeVisible();
  await panel.getByRole('button', { name: 'Open question bank' }).click();
  await expect(page).toHaveURL(/\/app\/college\/questions$/);
});

test('companion fits a 360 px wide screen', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 700 });
  await registerAndSkip(page, 'Small Screen');
  await page.getByRole('button', { name: /open nova/i }).click();
  const panel = page.getByRole('dialog', { name: /nova/i });
  const box = await panel.boundingBox();
  expect(box && box.x >= 0 && box.x + box.width <= 360).toBeTruthy();
  const scrollW = await page.evaluate(() => document.documentElement.scrollWidth);
  expect(scrollW).toBeLessThanOrEqual(360);
});
