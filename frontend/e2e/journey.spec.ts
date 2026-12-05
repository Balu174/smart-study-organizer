import { expect, test, type Page } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

const PASSWORD = 'blue river morning';

function uniqueEmail() {
  return `e2e-${Date.now()}-${Math.floor(Math.random() * 1e6)}@example.com`;
}

async function expectNoSeriousA11yViolations(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze();
  const serious = results.violations.filter((v) => v.impact === 'serious' || v.impact === 'critical');
  expect(serious.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(' ')).join(', ')}`)).toEqual([]);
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

test('register → onboarding → dashboard → sign out → sign in', async ({ page, isMobile }) => {
  const email = uniqueEmail();

  await page.goto('/');
  await expect(page.getByRole('heading', { name: /one student\. two learning journeys\./i })).toBeVisible();
  await expectNoSeriousA11yViolations(page);
  await page.getByRole('link', { name: /create a free account/i }).click();

  await expect(page).toHaveURL(/\/register$/);
  await page.getByLabel(/what should we call you/i).fill('Playwright Student');
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByLabel(/18 years or older/i).check();
  await page.getByLabel(/i have read and accept/i).check();
  await expectNoSeriousA11yViolations(page);
  await page.getByRole('button', { name: /create account/i }).click();

  // Onboarding: answer step 1, skip step 2, rename the companion on step 3.
  await expect(page).toHaveURL(/\/app\/onboarding$/);
  await page.getByRole('radio', { name: /learning new skills/i }).check();
  await page.getByRole('button', { name: 'Continue' }).click();
  await page.getByRole('button', { name: /skip this step/i }).click();
  await page.getByLabel(/companion name/i).fill('Mira');
  await page.getByRole('button', { name: 'Finish' }).click();

  // Dashboard with a real next step chosen by the backend from the answer "Learning new skills".
  await expect(page).toHaveURL(/\/app$/);
  await expect(page.getByRole('heading', { level: 1, name: /playwright student/i })).toBeVisible();
  await expect(page.getByRole('heading', { name: 'Create your first skill goal' })).toBeVisible();
  await expectNoSeriousA11yViolations(page);

  // The companion name chosen during onboarding was saved on the server.
  await page.goto('/app/settings?tab=companion');
  await expect(page.getByLabel('Name', { exact: true })).toHaveValue('Mira');

  await signOut(page, isMobile);

  // Protected pages now redirect to sign-in.
  await page.goto('/app');
  await expect(page).toHaveURL(/\/login$/);

  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Password').fill('wrong password here');
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByText(/don't match/i)).toBeVisible();

  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page).toHaveURL(/\/app$/);
  await expect(page.getByRole('heading', { level: 1, name: /playwright student/i })).toBeVisible();
});

test('mobile layout uses bottom navigation; desktop uses the sidebar', async ({ page, isMobile }) => {
  await page.goto('/register');
  await page.getByLabel(/what should we call you/i).fill('Layout Check');
  await page.getByLabel('Email').fill(uniqueEmail());
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByLabel(/18 years or older/i).check();
  await page.getByLabel(/i have read and accept/i).check();
  await page.getByRole('button', { name: /create account/i }).click();
  await page.getByRole('button', { name: /skip setup/i }).click();
  await expect(page).toHaveURL(/\/app$/);

  const bottomNav = page.locator('nav.bottom-nav');
  const sidebar = page.locator('aside.sidebar');
  if (isMobile) {
    await expect(bottomNav).toBeVisible();
    await expect(sidebar).toBeHidden();
    await bottomNav.getByRole('link', { name: 'Skills' }).click();
  } else {
    await expect(sidebar).toBeVisible();
    await expect(bottomNav).toBeHidden();
    await sidebar.getByRole('link', { name: 'My Skills' }).click();
  }
  await expect(page.getByRole('heading', { level: 1, name: /my skill development/i })).toBeVisible();
  // No horizontal scrolling on any page width.
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
  expect(overflow).toBeLessThanOrEqual(0);
});

test('dark theme can be switched on and stays after reload', async ({ page }) => {
  await page.goto('/register');
  await page.getByLabel(/what should we call you/i).fill('Theme Check');
  await page.getByLabel('Email').fill(uniqueEmail());
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByLabel(/18 years or older/i).check();
  await page.getByLabel(/i have read and accept/i).check();
  await page.getByRole('button', { name: /create account/i }).click();
  await page.getByRole('button', { name: /skip setup/i }).click();
  await page.goto('/app/settings?tab=appearance');
  await page.getByRole('radio', { name: 'Dark' }).check();
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');
  await page.waitForResponse((r) => r.url().endsWith('/api/me/preferences') && r.request().method() === 'PUT');
  await page.reload();
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark');
  await expectNoSeriousA11yViolations(page);
});
