import { expect, test, type Page } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';
import { mkdirSync } from 'node:fs';

// Phase 7: the remaining required flows from Part T.3 (8 progress persists, 10 sign out/in, 12 cross-user isolation in the
// browser, 13 streak/XP only for learning) and the responsive pass with screenshots.

const PASSWORD = 'blue river morning';
const uid = () => `${Date.now()}-${Math.floor(Math.random() * 1e6)}`;

async function a11y(page: Page) {
  const r = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze();
  const bad = r.violations.filter((v) => v.impact === 'serious' || v.impact === 'critical');
  expect(bad.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(' ')).join(', ')}`)).toEqual([]);
}

async function register(page: Page, name: string): Promise<string> {
  const email = `e2e7-${uid()}@example.com`;
  await page.goto('/register');
  await page.getByLabel(/what should we call you/i).fill(name);
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByLabel(/18 years or older/i).check();
  await page.getByLabel(/i have read and accept/i).check();
  await page.getByRole('button', { name: /create account/i }).click();
  await expect(page).toHaveURL(/\/app\/onboarding$/);
  await page.getByRole('button', { name: /skip setup/i }).click();
  await expect(page).toHaveURL(/\/app$/);
  return email;
}

async function signOut(page: Page, isMobile: boolean) {
  if (isMobile) {
    await page.getByRole('button', { name: 'More' }).click();
    await page.getByRole('dialog').getByRole('button', { name: /sign out/i }).click();
  } else {
    await page.getByRole('button', { name: /account menu/i }).click();
    await page.getByRole('menuitem', { name: /sign out/i }).click();
  }
  await expect(page).toHaveURL(/\/login$/);
}

async function signIn(page: Page, email: string) {
  await page.goto('/login');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page).toHaveURL(/\/app$/);
}

async function xpTotal(page: Page): Promise<number> {
  await page.goto('/app/rewards');
  const big = page.getByRole('region', { name: 'Experience points' }).locator('.big-number');
  await expect(big).toBeVisible();
  return Number((await big.innerText()).replace(/[^0-9]/g, ''));
}

/** Opens the curated "Variables & data types" lesson from the Python track and returns its URL. */
async function openVariablesLesson(page: Page): Promise<string> {
  await page.goto('/app/skills/explore');
  await page.getByRole('link', { name: /python fundamentals/i }).first().click();
  await expect(page.getByRole('heading', { name: /what you.ll learn/i })).toBeVisible();
  await page.getByRole('listitem').filter({ has: page.locator('.item-title', { hasText: /^Variables & data types$/ }) })
    .getByRole('link', { name: /learn this/i }).click();
  await expect(page.getByRole('heading', { level: 1, name: 'Variables & data types' })).toBeVisible();
  return page.url();
}

test('XP and streak come only from learning, and progress survives a reload and signing in again (T.3 flows 8, 10, 13)', async ({ page, isMobile }) => {
  const email = await register(page, 'Persistent Learner');
  expect(await xpTotal(page)).toBe(0);

  // Opening a lesson alone earns nothing.
  const lessonUrl = await openVariablesLesson(page);
  expect(await xpTotal(page)).toBe(0);
  await expect(page.getByText('Do one learning action today to keep it going')).toBeVisible();

  // Answering the lesson's check question is a learning action.
  await page.goto(lessonUrl);
  const check = page.locator('section.check').first();
  await check.getByRole('radio', { name: 'float' }).check();
  await check.getByRole('button', { name: 'Submit answer' }).click();
  await expect(check.getByText('Correct', { exact: true })).toBeVisible();
  const earned = await xpTotal(page);
  expect(earned).toBeGreaterThan(0);
  await expect(page.getByText('Today counts ✓')).toBeVisible();

  // Reload: same numbers, from the database.
  await page.reload();
  await expect(page.getByRole('region', { name: 'Experience points' }).locator('.big-number')).toHaveText(new RegExp(`^${earned}\\s*XP$`));
  await page.goto('/app/progress');
  await expect(page.getByRole('heading', { level: 1, name: /progress/i })).toBeVisible();

  // Sign out and in again: everything is still there.
  await signOut(page, isMobile);
  await signIn(page, email);
  expect(await xpTotal(page)).toBe(earned);
  await page.goto(lessonUrl);
  await expect(page.getByRole('heading', { level: 1, name: 'Variables & data types' })).toBeVisible();
});

test("another student's document address shows “Page not found” (T.3 flow 12)", async ({ page, browser, isMobile }) => {
  await register(page, 'Owner');
  await page.goto('/app/college/documents');
  await page.getByLabel('File', { exact: true }).setInputFiles({
    name: 'my-notes.txt', mimeType: 'text/plain', buffer: Buffer.from('My private notes for Unit 1\n'),
  });
  await page.getByLabel('What is it?').selectOption('NOTES');
  await page.getByRole('button', { name: 'Upload' }).click();
  await page.getByRole('link', { name: 'Read and check' }).click();
  await expect(page).toHaveURL(/\/app\/college\/documents\/[0-9a-f-]+\/review$/);
  const ownerUrl = new URL(page.url()).pathname;
  await expect(page.getByRole('heading', { name: 'Check the details' })).toBeVisible();   // the owner can open it
  await signOut(page, isMobile);

  // A second student in a fresh browser context opens the same address.
  const other = await browser.newContext(isMobile ? { viewport: { width: 412, height: 915 }, isMobile: true, hasTouch: true } : {});
  const p2 = await other.newPage();
  await register(p2, 'Curious');
  await p2.goto(ownerUrl);
  await expect(p2.getByRole('heading', { name: 'Page not found' })).toBeVisible();
  await expect(p2.getByText(/my-notes/)).toHaveCount(0);
  await expect(p2.getByText(/My private notes/)).toHaveCount(0);
  await other.close();
});

const VIEWPORTS = [
  { name: '360x800', width: 360, height: 800 },
  { name: '390x844', width: 390, height: 844 },
  { name: '768x1024', width: 768, height: 1024 },
  { name: '1280x800', width: 1280, height: 800 },
  { name: '1440x900', width: 1440, height: 900 },
];
const SCREENSHOT_SIZES = new Set(['360x800', '768x1024', '1440x900']);   // T.3 asks for these three

test('responsive pass: key pages at five widths, no sideways scrolling, screenshots saved', async ({ page, isMobile }) => {
  test.skip(isMobile, 'runs once, with explicit viewport sizes');
  test.setTimeout(240_000);
  await register(page, 'Responsive');
  const lessonUrl = new URL(await openVariablesLesson(page)).pathname;
  const pages: [string, string][] = [
    ['dashboard', '/app'], ['college', '/app/college'], ['skills', '/app/skills'], ['learn', '/app/learn'],
    ['lesson', lessonUrl], ['maps', '/app/maps/skills'], ['progress', '/app/progress'], ['rewards', '/app/rewards'],
    ['resources', '/app/resources'], ['settings', '/app/settings'], ['help', '/app/help'],
  ];
  mkdirSync('e2e/screenshots', { recursive: true });
  const problems: string[] = [];
  for (const vp of VIEWPORTS) {
    await page.setViewportSize({ width: vp.width, height: vp.height });
    for (const [name, url] of pages) {
      await page.goto(url);
      await expect(page.locator('h1').first()).toBeVisible();
      await page.waitForLoadState('networkidle');
      const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
      if (overflow > 1) problems.push(`${name} at ${vp.name}: ${overflow}px sideways scroll`);
      if (SCREENSHOT_SIZES.has(vp.name)) {
        await page.screenshot({ path: `e2e/screenshots/${vp.name}-${name}.png` });
      }
      if (vp.name === '360x800') await a11y(page);
    }
  }
  expect(problems).toEqual([]);
});
