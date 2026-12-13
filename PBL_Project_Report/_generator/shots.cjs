// Captures real screenshots of the running app (demo profile, SAMPLE DATA) for the report.
const { chromium } = require('playwright');
const OUT = process.argv[2];
const BASE = 'http://localhost:5173';
const log = (...a) => console.log(...a);

(async () => {
  const browser = await chromium.launch();
  const ctx = await browser.newContext({ viewport: { width: 1280, height: 800 }, deviceScaleFactor: 1.5 });
  const page = await ctx.newPage();
  const errors = [];
  page.on('console', (m) => { if (m.type() === 'error') errors.push(m.text()); });
  const settle = async () => { await page.waitForLoadState('networkidle').catch(() => {}); await page.waitForTimeout(700); };
  const shot = async (name, full = false) => { await settle(); await page.screenshot({ path: `${OUT}/${name}.png`, fullPage: full }); log('shot', name); };

  // Public pages
  await page.goto(BASE + '/'); await shot('s01_landing');
  await page.goto(BASE + '/register'); await shot('s02_register');
  await page.goto(BASE + '/privacy'); await shot('s15_privacy_organiser', true);

  // Sign in as the demo student
  await page.goto(BASE + '/login');
  await page.getByLabel('Email').fill('demo@smartstudy.local');
  await page.getByLabel('Password').fill(process.env.DEMO_PW);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await page.waitForURL(/\/app/, { timeout: 20000 });
  if (/onboarding/.test(page.url())) {
    await page.getByRole('button', { name: /skip/i }).first().click();
    await page.waitForURL(/\/app$/);
  }
  await shot('s03_dashboard');

  await page.goto(BASE + '/app/college'); await shot('s04_college_home');
  const subj = page.locator('a[href*="/app/college/subjects/"]').first();
  if (await subj.count()) { await subj.click(); await shot('s05_subject_syllabus'); }
  await page.goto(BASE + '/app/college/exams'); await shot('s06_exams');
  const plan = page.locator('a[href*="/plan"]').first();
  if (await plan.count()) {
    await plan.click(); await settle();
    const make = page.getByRole('button', { name: /make|create|generate/i }).first();
    if (await make.count()) { await make.click().catch(() => {}); }
    await shot('s07_exam_plan');
  }

  await page.goto(BASE + '/app/skills/explore'); await shot('s08_skills_explore');
  await page.getByRole('link', { name: /python fundamentals/i }).first().click();
  await shot('s09_python_track');

  const learn = page.getByRole('listitem').filter({ has: page.locator('.item-title', { hasText: /^Variables & data types$/ }) })
    .getByRole('link', { name: /learn this/i });
  await learn.click();
  await page.getByRole('heading', { level: 1, name: 'Variables & data types' }).waitFor();
  await shot('s10_lesson');
  const check = page.locator('section.check').first();
  await check.getByRole('radio', { name: 'float' }).check();
  await check.getByRole('button', { name: 'Submit answer' }).click();
  await check.getByText('Correct', { exact: true }).waitFor();
  await check.scrollIntoViewIfNeeded();
  await shot('s11_lesson_check_feedback');

  await page.getByRole('link', { name: 'Practise this topic' }).click();
  await page.getByRole('button', { name: 'Start' }).click();
  await page.waitForURL(/\/app\/learn\/session\//);
  await shot('s12_practice_session');

  await page.goto(BASE + '/app/maps/skills'); await shot('s13_knowledge_map');
  await page.goto(BASE + '/app/progress'); await shot('s14_progress');
  await page.goto(BASE + '/app/rewards'); await shot('s16_rewards');
  await page.goto(BASE + '/app/help'); await shot('s17_help_status');
  await page.goto(BASE + '/app/resources'); await shot('s18_resources');

  // Mobile layout (bottom navigation)
  const m = await browser.newContext({ ...require('playwright').devices['Pixel 7'], storageState: await ctx.storageState() });
  const mp = await m.newPage();
  await mp.goto(BASE + '/app'); await mp.waitForLoadState('networkidle'); await mp.waitForTimeout(700);
  await mp.screenshot({ path: `${OUT}/s19_mobile_dashboard.png` }); log('shot', 's19_mobile_dashboard');

  log('console errors:', errors.length, errors.slice(0, 5));
  await browser.close();
})().catch((e) => { console.error(e); process.exit(1); });
