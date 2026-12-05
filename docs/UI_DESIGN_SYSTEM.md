# UI Design System

Status: Phase 0 design. `frontend/src/design-system/tokens.css` will implement these values in Phase 1.

## 1. Direction
Premium, calm, professional, academic — modern and welcoming, not flashy, and **not** a generic admin dashboard
or college ERP. Generous whitespace, one primary action per screen, soft surfaces, subtle colour, clear type.
The two journeys are recognisable by a quiet accent: **College = indigo**, **Skills = teal**.

## 2. Colour tokens

### 2.1 Neutrals and brand (spec values — all pass AA)
| Token | Light | Dark |
|---|---|---|
| `--color-canvas` | `#F7F7F5` | `#0F1115` |
| `--color-surface` | `#FFFFFF` | `#171A21` |
| `--color-surface-subtle` | `#F1F2F4` | `#1E222B` |
| `--color-border` | `#E4E6EA` | `#2A2F3A` |
| `--color-text` | `#1B1F27` | `#E9ECF1` |
| `--color-text-secondary` | `#5B6372` | `#A3ABB8` |
| `--color-primary` ("Study Blue") | `#3557D6` | `#7D97FF` |
| `--color-on-primary` | `#FFFFFF` (6.02:1) | `#0F1115` (6.97:1) |
| `--color-college` | `#4C4FD8` | `#8F92FF` (6.95:1 on canvas) |
| `--color-skills` | `#0E8A7E` (fill/icon) | `#3CC2B3` |

### 2.2 Semantic colours — WCAG 2.2 AA check (measured 2026-12-05)
Contrast ratios measured with the WCAG relative-luminance formula against canvas / surface / surface-subtle.
Text needs ≥ 4.5:1; icons, borders and large fills need ≥ 3:1.

| Role | Spec light | Ratio (canvas/surface/subtle) | Result | **Light text token** | Ratio | Dark | Dark ratio |
|---|---|---|---|---|---|---|---|
| Skills accent | `#0E8A7E` | 3.95 / 4.24 / 3.78 | ❌ text, ✅ icon | `--color-skills-text: #0B7268` | 5.41 / 5.80 / 5.18 ✅ | `#3CC2B3` | 8.60 / 7.93 / 7.25 ✅ |
| Success / mastery sage | `#2F9E6E` | 3.14 / 3.37 / 3.01 | ❌ text, ✅ icon | `--color-success-text: #237A55` | 4.91 / 5.27 / 4.70 ✅ | `#5CC79A` | 9.08 / 8.37 / 7.65 ✅ |
| Attention amber | `#C47A12` | 3.19 / 3.42 / 3.05 | ❌ text, ✅ icon | `--color-attention-text: #975D0B` | 5.04 / 5.40 / 4.82 ✅ | `#E6A23C` | 8.64 / 7.96 / 7.28 ✅ |
| Error coral | `#D64545` | 4.08 / 4.38 / 3.91 | ❌ text, ✅ icon | `--color-error-text: #C03535` | 5.15 / 5.52 / 4.93 ✅ | `#F07070` | 6.53 / 6.02 / 5.50 ✅ |
| Info | `#2B7BC0` | 4.17 / 4.47 / 3.99 | ❌ text, ✅ icon | `--color-info-text: #1F649E` | 5.80 / 6.22 / 5.56 ✅ | `#64A8E6` | 7.46 / 6.87 / 6.28 ✅ |
| Primary | `#3557D6` | 5.62 / 6.02 / 5.38 | ✅ | — | — | `#7D97FF` | 6.97 / 6.42 / 5.87 ✅ |
| College | `#4C4FD8` | 5.73 / 6.15 / 5.49 | ✅ | — | — | `#8F92FF` | ✅ (≥5.8) |
| Text secondary | `#5B6372` | 5.64 / 6.05 / 5.40 | ✅ | — | — | `#A3ABB8` | 8.17 / 7.52 / 6.88 ✅ |

Decision E-22: spec colours stay for fills, icons, chart marks and borders; the darker `*-text` tokens are used
whenever the colour carries text in light mode. Dark-mode semantic colours are lightened variants (spec gives only
light values) and all pass AA. Chips use a tinted background (colour at ~12% alpha over surface) with the
`*-text` foreground — this will be re-measured in Phase 1 once tints are final.

### 2.3 Knowledge-state palette (always colour + icon + label — never colour alone)
| State | Colour (light / dark) | Icon (lucide) | Label |
|---|---|---|---|
| NOT_STARTED | grey `#5F6673` / `#9CA3AF` | `circle` | Not started |
| UPCOMING | slate `#475569` / `#94A3B8` | `calendar-clock` | Upcoming |
| CURRENTLY_LEARNING | blue `#3557D6` / `#7D97FF` | `book-open` | Learning |
| NEEDS_PRACTICE | amber `#975D0B` / `#E6A23C` | `dumbbell` | Needs practice |
| NEEDS_REVISION | orange-amber `#9A4A0B` / `#F0A060` | `rotate-ccw` | Needs revision |
| DEMONSTRATED_UNDERSTANDING | teal-green `#0B7268` / `#3CC2B3` | `check-circle` | Understood |
| MASTERED | deep sage `#1E6B4A` / `#5CC79A` | `star` | Mastered |

## 3. Typography
- UI: **Inter** — scale 12 / 14 / 16 / 18 / 20 / 24 / 30 / 36 px; body 16 px / 1.5; weights 400, 500, 600.
- Lessons: body 17–18 px, line-height 1.6, max width ~70ch; optional **Source Serif 4** (Settings › Appearance).
- Code: **JetBrains Mono** 14 px.
- Self-hosted via `@fontsource` (latin subset only to save bytes).
- Text size setting: SM (−1 step), MD, LG (+1 step) by scaling `html { font-size }`.

## 4. Space, shape, elevation, motion
- Spacing: 4 px base; tokens `--space-1…--space-12` (4, 8, 12, 16, 20, 24, 32, 40, 48, 64…).
- Radius: 8 (controls), 12 (cards), 16 (sheets/dialogs), 999 (chips).
- Shadows: `--shadow-1` (cards: 0 1px 2px rgb(0 0 0 / .06)), `--shadow-2` (popovers/sheets: 0 8px 24px rgb(0 0 0 / .10)).
- Motion: 150–250 ms ease-out (hover, sheet open, progress fill); brief check-mark + XP count-up on success.
  Disabled entirely when `prefers-reduced-motion` or the in-app setting is on. No confetti, no autoplay.
- Focus ring: 2 px `--color-primary` outline + 2 px offset, always visible on keyboard focus.

## 5. Components (design-system/components)
Button (primary / secondary / ghost / danger; sizes sm/md/lg; loading state), IconButton (with required
aria-label), Card, Badge, **StatusChip** (knowledge states), **VerificationBadge** (Officially verified ·
Student contributed — confirmed by N · AI extracted — awaiting confirmation · Outdated · Student uploaded),
**OriginBadge** (Previous-year question (year) · AI-generated practice question · Curated question · Sample),
ProgressBar, ProgressRing, Tabs, Dialog, Sheet (bottom sheet on mobile), Drawer, Tooltip, Toast, Field
(label + hint + error), TextInput, Select, Combobox (type-ahead), Checkbox, Switch, Slider, Skeleton,
EmptyState (illustration + message + next action), ErrorState (plain message + Retry), **ComingLaterBadge**
(non-interactive), Avatar (8 original SVG presets), Stepper, Timeline, Kbd.

Rules: every interactive component is keyboard operable and ≥ 44×44 px touch target on mobile; every data view
has loading (Skeleton), empty (EmptyState with a next action) and error (ErrorState with retry) states.

## 6. Navigation & layout
- **Desktop ≥ 1024 px**: left sidebar (Dashboard, College Learning, My Skills, Knowledge Maps, Resources,
  Progress, Achievements, Settings; Help and Coming later in the footer); top bar with section switcher
  (College | Skills segmented control), streak/XP chip, profile menu; content max-width ~1200 px.
- **Tablet 768–1023 px**: collapsible sidebar (icons only by default).
- **Mobile < 768 px**: bottom nav — Home, College, Skills, Progress, Companion; "More" sheet for the rest.
  The companion opens as a bottom sheet.
- Both sections reachable in one tap from anywhere (sidebar/bottom nav).
- Test viewports: 360×800, 390×844, 768×1024, 1280×800, 1440×900.

## 7. Key screens (wireframe descriptions)

**Landing (/)** — calm hero ("One student. Two learning journeys."), three short value points (Understand your
syllabus · Learn by doing · Grow your own skills), Sign up / Sign in, a simple original line illustration.

**Onboarding** — 3 skippable steps with a Stepper: (1) intent cards College / Skills / Both; (2) chips for daily
time, explanation style, visuals yes/no, interests; (3) meet the companion — avatar, name field "Nova",
"Customise later". "Skip" on every step.

**Dashboard** — header greeting + streak/XP chip. **Next up** hero card (title, reason, minutes, Start). Three
lanes MUST / SHOULD / EXPLORE (≤3 items each, "See all"), each item with a one-line reason and pin/snooze/skip
menu. Two progress widgets side by side (College: readiness gauge labelled "Estimated" + concepts understood;
Skills: goal progress + projected date). "Coming up" list (next 14 days, ≤5 rows). Today's missions
(collapsible). On mobile everything stacks: Next up → lanes → progress → coming up.

**College overview** — semester header (programme, semester, academic year, VerificationBadge); subject cards
(ProgressRing, next exam chip); upcoming exams strip; quick links (Documents, Calendar, Questions). Empty state:
"Set up your semester" with two paths: Upload syllabus / Enter manually.

**Subject page** — units accordion → topics with StatusChips. Tabs: Topics · Map (or Coverage) · Questions ·
Resources · Exams.

**Document review** — desktop two columns (editable extracted tables | source excerpts); mobile stacked cards.
"Please check" amber highlight on LOW confidence, dates, marks, portions. Sticky bar: Reject · Save draft ·
Confirm.

**Exam plan** — header (exam, date, days left, mode segmented control Deep / Exam prep / Sprint), readiness
gauge (labelled estimate + disclaimer), triage notice (if any) with three options, plan-change notices with
Accept / Keep my plan, day cards timeline (today highlighted), "Why this plan?" disclosure, availability editor
in a Sheet.

**Skills home** — active goals (progress bar, projected completion, Continue), Explore categories grid, "Add my
own subject" card.

**Studio lesson** — concept header (StatusChip, prerequisite chips, est. time), reading column of blocks,
lesson-control chips (Simpler · More detail · Example · Visual · Step-by-step · Advanced · More practice),
progress dots; companion docked right on desktop; sticky bottom action bar on mobile (Back · Next / Check).

**Practice runner** — one question per screen on mobile; stem; answer area per type; Hint button with counter;
Submit; feedback panel (correct/incorrect, why, mistake type in friendly words, Try similar, Next).

**Knowledge map** — Graph | List toggle (List default < 768 px), state legend, node → side sheet (state, "Why
this status?", Learn / Practice buttons); dashed edges = unconfirmed AI suggestions; "Related in your other
journey" panel.

**Companion** — avatar + name header, "AI" label, context chip ("Talking about: Nested Loops"), messages,
quick-action chips, input + send. No-AI mode: template greeting, quick links, setup notice.

**Achievements** — streak calendar (rest days and freezes marked), XP history, badge grid (earned / locked with
criteria).

**Coming later** — single list of future features with ComingLaterBadge; nothing clickable as if it worked.

**Help** — "How this app works" + live connection checklist from `/api/system/status`.

## 8. Illustrations & avatars
Original, simple line-style SVGs drawn for this project (empty states, onboarding, landing). Eight original
geometric companion avatars (e.g., hexagon "Nova", rounded-square owl-like shapes without resembling any existing
character, orbit, leaf, spark, wave, prism, compass). No copyrighted characters, logos or brand art.

## 9. Performance budget
Initial JS ≤ 250 KB gzipped (measured at every checkpoint, recorded in PROGRESS.md). Mermaid, KaTeX, React Flow,
Recharts and CodeMirror are lazy-loaded chunks.
