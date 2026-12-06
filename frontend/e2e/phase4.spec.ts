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

/** The "Learn this" link on the row whose title is exactly `title` (other rows may mention it as a prerequisite). */
const learnLink = (page: Page, title: string) =>
  page.getByRole('listitem').filter({ has: page.locator('.item-title', { hasText: new RegExp(`^${title.replace(/[.*+?^${}()|[\]\\]/g, '\\$&')}$`) }) })
    .getByRole('link', { name: /learn this/i });

async function openPythonTrack(page: Page) {
  await page.goto('/app/skills/explore');
  await page.getByRole('link', { name: /python fundamentals/i }).first().click();
  await expect(page.getByRole('heading', { name: /what you.ll learn/i })).toBeVisible();
}

test('curated lesson, inline check, practice session and results — with no AI connected', async ({ page }) => {
  await registerAndSkip(page, 'Studio Student');
  await openPythonTrack(page);
  await learnLink(page, 'Variables & data types').click();
  await expect(page.getByRole('heading', { level: 1, name: 'Variables & data types' })).toBeVisible();
  await expect(page.getByText('Written and reviewed by the app').first()).toBeHidden();   // the label is only shown for AI lessons
  await expect(page.getByText(/where does a program keep things like that/i)).toBeVisible();
  await expect(page.getByText(/needs an AI connection/i)).toBeVisible();
  await expect(page.getByRole('button', { name: 'Explain simpler' })).toBeDisabled();
  await expectNoSeriousA11yViolations(page);

  // inline check question: right answer shows feedback with the reason
  const check = page.locator('section.check').first();
  await check.getByRole('radio', { name: 'float' }).check();
  await check.getByRole('button', { name: 'Submit answer' }).click();
  await expect(check.getByText('Correct', { exact: true })).toBeVisible();
  await expect(check.getByText(/decimal point/i)).toBeVisible();

  // practice session on this topic
  await page.getByRole('link', { name: 'Practise this topic' }).click();
  await page.getByRole('button', { name: 'Start' }).click();
  await expect(page).toHaveURL(/\/app\/learn\/session\//);
  await expect(page.getByRole('heading', { level: 1, name: 'Practice' })).toBeVisible();
  await expect(page.getByText(/Question 1 of/)).toBeVisible();
  await expect(page.getByRole('button', { name: /^Hint/ })).toBeVisible();
  await expectNoSeriousA11yViolations(page);
  await page.getByRole('button', { name: 'Finish now' }).click();
  await expect(page.getByRole('heading', { name: 'Your result' })).toBeVisible();
  await expect(page.getByText(/unanswered questions count as zero/i).first()).toBeVisible();
  await expectNoSeriousA11yViolations(page);
});

test('a topic without a written lesson says "AI lessons need setup" and offers practice, never a fake lesson', async ({ page }) => {
  await registerAndSkip(page, 'No Lesson Student');
  await openPythonTrack(page);
  await learnLink(page, 'Dictionaries').click();
  await expect(page.getByText('AI lessons need setup', { exact: true })).toBeVisible();
  await expect(page.getByRole('link', { name: 'Practise this topic' })).toBeVisible();
  await expect(page.getByText('Check your understanding')).toHaveCount(0);
  await expectNoSeriousA11yViolations(page);
});

test('lesson fits a 360 px phone screen without sideways scrolling', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 740 });
  await registerAndSkip(page, 'Phone Student');
  await openPythonTrack(page);
  await learnLink(page, 'Operators & expressions').click();
  await expect(page.getByRole('heading', { level: 1, name: 'Operators & expressions' })).toBeVisible();
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
  expect(overflow).toBeLessThanOrEqual(1);
  await expectNoSeriousA11yViolations(page);
});
