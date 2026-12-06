import { expect, test, type Page } from '@playwright/test';
import AxeBuilder from '@axe-core/playwright';

// Phase 2 journeys against the real backend and database (AI_PROVIDER=none, so every path is the manual one).
const PASSWORD = 'blue river morning';

function uid() {
  return `${Date.now()}-${Math.floor(Math.random() * 1e6)}`;
}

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
  await page.getByRole('button', { name: /skip setup/i }).click();
  await expect(page).toHaveURL(/\/app$/);
}

test('college: set up a semester, enter a syllabus, plan an exam, check a document and add a past-paper question', async ({ page }) => {
  const id = uid();
  await registerAndSkip(page, 'College Student');

  // 1. Semester set-up with a college and programme the student adds themselves.
  await page.goto('/app/college');
  await page.getByRole('link', { name: /set up my semester/i }).click();
  await page.getByLabel('Search for your college or university').fill(`E2E College ${id}`);
  await page.getByRole('button', { name: /add a missing college/i }).click();
  await page.getByRole('button', { name: 'Add college' }).click();
  await page.getByRole('button', { name: /programme missing\? add it/i }).click();
  await page.getByLabel('Programme name').fill('B.Com');
  await page.getByRole('button', { name: 'Add', exact: true }).click();
  await expect(page.getByLabel('Programme', { exact: true })).not.toHaveValue('');
  await page.getByRole('button', { name: /save and find my syllabus/i }).click();
  await expect(page.getByText('No syllabus found yet')).toBeVisible();
  await expectNoSeriousA11yViolations(page);

  // 2. No shared syllabus exists, so the student types theirs in.
  await page.getByRole('button', { name: 'Enter it myself' }).click();
  const addSubject = page.getByRole('dialog', { name: 'Add a subject' });
  await addSubject.getByLabel('Subject name').fill('Financial Accounting');
  await addSubject.getByLabel('Kind of subject').selectOption('ACCOUNTING');
  await addSubject.getByRole('button', { name: 'Add subject' }).click();
  await page.getByRole('link', { name: 'Financial Accounting' }).click();
  await page.getByLabel('New unit title').fill('Basics');
  await page.getByRole('button', { name: 'Add unit' }).click();
  for (const topic of ['Accounting concepts', 'Journal entries']) {
    await page.getByLabel('New topic in unit 1').fill(topic);
    await page.getByRole('button', { name: 'Add topic' }).click();
    await expect(page.locator('.item-title', { hasText: topic })).toBeVisible();
  }
  await page.getByLabel('Add a prerequisite for Journal entries').selectOption({ label: 'Accounting concepts' });
  await page.getByRole('button', { name: 'Link' }).last().click();
  await expect(page.getByText(/needs first: accounting concepts/i)).toBeVisible();

  // 3. An exam with a day-by-day plan; ticking a session done is saved.
  await page.goto('/app/college/exams');
  await page.getByRole('button', { name: 'Add exam' }).first().click();
  const examDialog = page.getByRole('dialog', { name: 'Add an exam' });
  await examDialog.getByLabel('Exam name').fill('Internal test 1');
  await examDialog.getByLabel('Subject').selectOption({ label: 'Financial Accounting' });
  await examDialog.getByRole('button', { name: 'Add exam' }).click();
  await page.getByRole('link', { name: 'Open plan' }).click();
  await page.getByRole('button', { name: 'Make my plan' }).click();
  const firstDone = page.getByRole('button', { name: /^Mark ".*" as done$/ }).first();
  await expect(firstDone).toBeVisible();
  await firstDone.click();
  await expect(page.getByRole('button', { name: /^Mark ".*" as not done$/ }).first()).toBeVisible();
  await page.reload();
  await expect(page.getByRole('button', { name: /^Mark ".*" as not done$/ }).first()).toBeVisible();
  await expect(page.getByText('Exam readiness', { exact: true }).first()).toBeVisible();
  await expectNoSeriousA11yViolations(page);

  // 4. Upload an academic calendar; without AI the student fills the draft beside the file's text, then confirms.
  await page.goto('/app/college/documents');
  await page.getByLabel('File', { exact: true }).setInputFiles({
    name: 'calendar.txt', mimeType: 'text/plain', buffer: Buffer.from('Academic calendar\nFoundation day holiday: 20 January\n'),
  });
  await page.getByLabel('What is it?').selectOption('ACADEMIC_CALENDAR');
  await page.getByRole('button', { name: 'Upload' }).click();
  await page.getByRole('link', { name: 'Read and check' }).click();
  await expect(page.getByText(/AI reading is not connected/)).toBeVisible();
  await expect(page.getByText(/Foundation day holiday/)).toBeVisible();
  await page.getByRole('button', { name: 'Add a date' }).click();
  const dates = page.getByRole('region', { name: 'Calendar dates' });
  await dates.getByLabel('What is it?').selectOption('HOLIDAY');
  await dates.getByLabel('Title').fill('Foundation day');
  const nextYear = new Date().getFullYear() + 1;
  await dates.getByLabel('Date', { exact: true }).fill(`${nextYear}-01-20`);
  await page.getByRole('button', { name: /confirm and save 1 item/i }).click();
  await expect(page).toHaveURL(/\/app\/college$/);

  // 5. A previous-year question gets an honest origin label and the patterns view keeps its caveat.
  await page.goto('/app/college/questions');
  await page.getByRole('button', { name: 'Add question' }).click();
  const q = page.getByRole('dialog', { name: 'Add a question' });
  await q.getByLabel('Subject').selectOption({ label: 'Financial Accounting' });
  await q.getByLabel('Unit (optional)').selectOption({ label: 'Unit 1: Basics' });
  await q.getByRole('textbox', { name: 'Question' }).fill('Pass journal entries for the following transactions.');
  await q.getByLabel('Marks').fill('10');
  await q.getByLabel('Exam year').fill(String(nextYear - 2));
  await q.getByRole('button', { name: 'Add question' }).click();
  await expect(page.getByText(`Previous-year question (${nextYear - 2})`)).toBeVisible();
  await page.getByLabel('Subject', { exact: true }).selectOption({ label: 'Financial Accounting' });
  await page.getByRole('tab', { name: /past-paper patterns/i }).click();
  await expect(page.getByText('Based on past papers only. Future questions cannot be guaranteed.')).toBeVisible();
  await expect(page.getByText(/Appeared in 1 of the 1 paper you've added/)).toBeVisible();
  await expectNoSeriousA11yViolations(page);
});

test('skills: start a curated track, build the roadmap, tick a session and start a project', async ({ page }) => {
  await registerAndSkip(page, 'Skills Student');

  await page.goto('/app/skills');
  await expect(page.getByText('No skill goals yet')).toBeVisible();
  await page.getByRole('link', { name: /explore skills/i }).first().click();
  await page.getByLabel('Search skills').fill('Python');
  await page.getByRole('link', { name: 'Python Fundamentals' }).click();
  await expect(page.getByText('Variables & data types').first()).toBeVisible();
  await expectNoSeriousA11yViolations(page);
  await page.getByRole('link', { name: 'Start this skill' }).click();

  await expect(page.getByLabel('What do you want to learn?')).toHaveValue('Python Fundamentals');
  await page.getByLabel('Minutes a week for this skill').fill('240');
  await page.getByRole('button', { name: 'Create goal' }).click();

  // Building: the placement check is honest about not being available (AI proposals are offered as a button).
  await expect(page.getByRole('heading', { name: 'Build your roadmap' })).toBeVisible();
  await expect(page.getByLabel('Coming later — not available yet')).toHaveCount(1);
  await page.getByRole('button', { name: 'Use the learning path' }).click();
  await expect(page.getByText(/At 240 minutes a week this takes about/)).toBeVisible();
  await expect(page.getByText('This week')).toBeVisible();
  const box = page.getByRole('checkbox', { name: /mark “variables & data types — learn” as done/i }).first();
  await box.check();
  await expect(page.getByText(/^1 of \d+ sessions done/)).toBeVisible();
  await expectNoSeriousA11yViolations(page);

  // Building from the track added its project; completing the self-check completes the first milestone.
  await page.getByRole('tab', { name: 'Projects' }).click();
  await page.getByRole('tabpanel', { name: 'Projects' }).getByRole('link').first().click();
  await expect(page).toHaveURL(/\/app\/skills\/projects\//);
  const first = page.getByRole('article').first();
  const boxes = first.getByRole('checkbox');
  await expect(boxes.first()).toBeVisible();
  for (let i = 0; i < await boxes.count(); i++) await boxes.nth(i).check();
  await first.getByRole('button', { name: 'Save self-check' }).click();
  await expect(page.getByText(/^1 of \d+ milestones completed$/)).toBeVisible();
});
