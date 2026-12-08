import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { expect, test, type Page } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

const PASSWORD = 'blue river morning';
const uid = () => `${Date.now()}-${Math.floor(Math.random() * 1e6)}`;

interface SeedQuestion { key: string; concept: string; type: string; stem: string; answerKey: Record<string, unknown>; options?: { id: string }[] }
const seed: { questions: SeedQuestion[] } = JSON.parse(readFileSync(
  fileURLToPath(new URL('../../backend/src/main/resources/seed/studio-content.json', import.meta.url)), 'utf8'));

async function expectNoSeriousA11yViolations(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa']).analyze();
  const serious = results.violations.filter((v) => v.impact === 'serious' || v.impact === 'critical');
  expect(serious.map((v) => `${v.id}: ${v.nodes.map((n) => n.target.join(' ')).join(', ')}`)).toEqual([]);
}

async function registerAndSkip(page: Page) {
  await page.goto('/register');
  await page.getByLabel(/what should we call you/i).fill('Gap Student');
  await page.getByLabel('Email').fill(`e2e-${uid()}@example.com`);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByLabel(/18 years or older/i).check();
  await page.getByLabel(/i have read and accept/i).check();
  await page.getByRole('button', { name: /create account/i }).click();
  await expect(page).toHaveURL(/\/app\/onboarding$/);
  await page.getByRole('button', { name: /skip setup/i }).click();
  await expect(page).toHaveURL(/\/app$/);
}

/** A response built from the seeded answer key: right, or deliberately wrong. */
function response(q: SeedQuestion, right: boolean): unknown {
  const k = q.answerKey as Record<string, unknown>;
  switch (q.type) {
    case 'MCQ': case 'MULTI_SELECT': {
      const correct = k.correct as string[];
      return { selected: right ? correct : [q.options!.find((o) => !correct.includes(o.id))!.id] };
    }
    case 'TRUE_FALSE': return { selected: right ? k.correct : !k.correct };
    case 'NUMERICAL': return { value: right ? String(k.value) : '987654' };
    case 'FILL_BLANK': return { blanks: (k.accepted as string[][]).map((a) => (right ? a[0] : 'zzz')) };
    case 'ORDERING': { const o = [...(k.order as string[])]; return { order: right ? o : o.reverse() }; }
    default: throw new Error(`Unexpected type ${q.type}`);
  }
}

/** Answers every question of a session through the API: questions on `wrongConcept` wrong, the rest right. */
async function answerSession(page: Page, sessionId: string, wrongConcept: string | null) {
  const csrf = (await page.context().cookies()).find((c) => c.name === 'XSRF-TOKEN')?.value ?? '';
  const s = await (await page.request.get(`/api/practice/sessions/${sessionId}`)).json();
  for (const q of s.questions as { id: string; stem: string }[]) {
    const sq = seed.questions.find((x) => x.stem === q.stem);
    expect(sq, `seeded question for "${q.stem}"`).toBeTruthy();
    const r = await page.request.post(`/api/practice/sessions/${sessionId}/answers`, {
      headers: { 'X-XSRF-TOKEN': csrf }, data: { questionId: q.id, response: response(sq!, sq!.concept !== wrongConcept), timeSpentMs: 20000 },
    });
    expect(r.status()).toBe(200);
  }
}

test('gap check: Nested loops → finds Loops, teaches it, re-checks, returns', async ({ page }) => {
  await registerAndSkip(page);
  await page.goto('/app/maps/skills');
  await expect(page.getByRole('heading', { name: 'Knowledge Maps' })).toBeVisible();
  // A new student has no skill scopes yet: the empty state offers a next step.
  await expect(page.getByRole('link', { name: 'Go to My Skills' })).toBeVisible();

  // Open Nested loops from the track, then its topic page.
  await page.goto('/app/skills/explore');
  await page.getByRole('link', { name: /python fundamentals/i }).first().click();
  const row = page.getByRole('listitem').filter({ has: page.locator('.item-title', { hasText: /^Nested loops$/ }) });
  await row.getByRole('link', { name: /learn this/i }).click();
  await page.getByRole('link', { name: 'Your progress on this topic' }).click();
  await expect(page.getByRole('heading', { name: 'Nested loops', level: 1 })).toBeVisible();
  await expectNoSeriousA11yViolations(page);

  // Steps 1–2: "I'm stuck" ranks what it builds on and starts a short diagnostic.
  await page.getByRole('button', { name: "I'm stuck" }).click();
  await expect(page.getByRole('heading', { name: 'Gap check: Nested loops' })).toBeVisible();
  await expect(page.getByText(/Loops \(for and while\)/).first()).toBeVisible();
  const gapUrl = page.url();
  const diag = new URL(await page.getByRole('link', { name: 'Answer the questions' }).getAttribute('href') ?? '', gapUrl).pathname.split('/').pop()!;
  await answerSession(page, diag, 'py-loops');
  await page.getByRole('button', { name: /show what you found/i }).click();

  // Steps 3–4: the weakest prerequisite is confirmed and explained.
  await expect(page.getByRole('heading', { name: 'Gap found: Loops (for and while)' })).toBeVisible();
  await expect(page.getByText(/builds on "Loops \(for and while\)"/)).toBeVisible();
  await expectNoSeriousA11yViolations(page);
  await page.getByRole('button', { name: 'Next: learn it' }).click();

  // Step 5: focused lesson + practice on the gap; the student can leave and resume.
  await expect(page.getByRole('link', { name: 'Open the lesson' })).toHaveAttribute('href', /\/app\/learn\//);
  await page.reload();
  await page.getByRole('button', { name: /check me with new questions/i }).click();

  // Step 6: new questions; step 7: back to the original topic.
  const recheck = new URL(await page.getByRole('link', { name: 'Answer the check questions' }).getAttribute('href') ?? '', gapUrl).pathname.split('/').pop()!;
  await answerSession(page, recheck, null);
  await page.getByRole('button', { name: /see the result/i }).click();
  await expect(page.getByRole('heading', { name: /Gap closed: Loops/ })).toBeVisible();
  await page.getByRole('link', { name: 'Back to Nested loops' }).click();
  await expect(page).toHaveURL(/\/app\/learn\//);

  // Progress shows the gap, and the skills map now has states.
  await page.goto('/app/progress?tab=skills');
  await expect(page.getByText('1 found · 1 resolved · 0 with no gap · 0 open')).toBeVisible();
  await expectNoSeriousA11yViolations(page);
  await page.goto('/app/maps/skills');
  await page.getByRole('radio', { name: 'List' }).check();
  await expect(page.getByRole('list', { name: /topics/ })).toBeVisible();
  await expectNoSeriousA11yViolations(page);
});
