# Pilot validation plan

**Who runs this:** you (the person who owns the app), with real students and at least one teacher.
**What the build did not do:** no real student has used this app. Claude Code cannot recruit students, run sessions or
collect consent — every result below must come from your pilot. The numbers in `TEST_REPORT.md` show that the software
works as specified; they say nothing yet about whether students learn better with it.

## 1. Questions the pilot answers

1. Do students **learn** more on the topics they practise here (pre-test → post-test)?
2. Does **gap detection** point at the right earlier topic, as judged by a teacher?
3. Do students **remember** after 1–3 weeks (retention checks)?
4. Are recommended **resources** useful?
5. Do students keep using **both** sections (College and Skills) after the first week?
6. Are students **satisfied**, and would they pay (payment intent)?
7. What does **AI cost** per active student per month (only if an AI provider is connected)?

## 2. Set-up

| Item | Suggestion |
|---|---|
| Cohort | 20–40 college students aged 18+, one programme/semester (e.g. B.Com semester 1), plus a comparison group of similar size if possible. |
| Duration | 6 weeks: week 0 pre-test and onboarding, weeks 1–5 normal use, week 6 post-test and survey. A 3-week retention check after the post-test if you can. |
| Teacher | One teacher of the chosen subject reviews gap-check results (§ 4) and the pre/post tests. |
| Content | The subject's syllabus and exam dates entered from **official documents the students upload** (never invented). Python Fundamentals and Excel for Finance as skill tracks. Ask the teacher to review the curated lessons first (they were written for this build — see `PROGRESS.md` › Phase 7 content review). |
| Consent | A short written consent (purpose, what is recorded, how to withdraw, data deletion with Settings › Delete my account). Have the privacy wording reviewed by a qualified advisor (see `SECURITY_PRIVACY.md`). |
| Server | Follow `DEPLOYMENT.md` › "Checklist before inviting pilot students". Back up daily. |
| AI | Decide before starting: with or without AI. If with AI, set conservative token limits and note the provider and models used. |

## 3. Measures and where the data comes from

All tables are in the app's PostgreSQL database. Run the queries as the database owner; export only aggregated or
pseudonymised results (replace e-mails with codes).

| Metric | How to measure | Data source |
|---|---|---|
| Learning gain | Same 15–20 question concept test before and after (paper or a Google Form), written by the teacher from the syllabus. Gain = post − pre per student; compare with the comparison group. | **Outside the app** (the test must be independent of the app's own questions). |
| Practice volume | Answers per student per week, by section. | `attempts` (`user_id`, `created_at`, `submitted`), joined to `questions` → `concepts.domain` |
| Mastery progress | Topics reaching DEMONSTRATED_UNDERSTANDING / MASTERED per student. | `concept_mastery` (`state`, `updated_at`), history in `mastery_events` |
| Gap-detection accuracy | For each finished gap check, the teacher reads the topic, the student's wrong answers and the suggested prerequisite, and marks "right / partly / wrong". Target: ≥ 70 % right or partly. | `gap_diagnoses` (`target_concept_id`, `findings`, `status`), the student's `attempts` for that session |
| Retention | Share of retention-check answers that are correct 7+ days after a topic was understood. | `attempts` for `practice_sessions.session_type = 'RETENTION_CHECK'`; `concept_mastery.retention_passed_at` |
| Exam readiness vs. real marks | Compare the app's last readiness estimate with the real internal-exam mark (with the student's permission). The app says readiness is a guide, not a prediction — this checks how good a guide it is. | `exam_readiness_history`; real marks from the student |
| Resource usefulness | Helpful / not helpful votes, plus 2 survey questions. | `resource_feedback`, `learning_outcome_events` (`RESOURCE_HELPFUL`) |
| Continued use of both sections | Students with at least one learning action in College **and** one in Skills in weeks 3–5. | `daily_activity` (`activity_date`, `domains`, `qualified`), `attempts` by domain |
| Streak health (not a goal in itself) | Median streak, comeback repairs used. | `streaks` |
| Satisfaction | Survey in week 6: overall (1–5), "would recommend" (0–10), what helped, what was confusing. | **Outside the app** |
| Payment intent | Survey: "Would you pay for this? How much per month?" with price bands; ask after they used it, not before. | **Outside the app** |
| AI cost per active student per month | Sum of estimated cost ÷ students with ≥ 1 learning action that month. Check the estimate against the provider's invoice. | `ai_usage_log` (`estimated_cost_usd`, `feature`, `user_id`); admin console › Overview |
| Problems reported | Count and type of content reports and share requests. | `content_reports`, `curriculum_share_requests`; admin console |

Note: `learning_outcome_events` exists for these analyses but in this release only resource feedback writes to it. Use
the source tables named above for the other metrics.

## 4. Weekly routine

- Week 0: consent, pre-test, help students register and set up their semester; check `Help & status` is all green.
- Weekly (15 minutes): admin console (reports, share requests, AI usage); run the practice-volume and both-sections
  queries; note bugs and confusing screens.
- Week 3: teacher reviews the gap checks done so far (§ 3).
- Week 6: post-test, survey, data export for the analysis; thank-you and an explanation of what happens to their data.
- Retention: optional 3-week follow-up test.

## 5. Decide afterwards

| Result | Then |
|---|---|
| Clear learning gain and ≥ 70 % gap-check accuracy | Keep the design; widen the pilot to more subjects. |
| Gain but poor gap accuracy | Review prerequisite links for the subject with the teacher; tune `learning.*` thresholds in `application.yml`. |
| Little use of Skills after week 2 | Revisit the dashboard balance rule and the "Connect your learning" suggestions. |
| AI cost too high | Lower per-student token limits, use the fast model for more features, or run without AI. |

## 6. What not to claim

Do not tell students or anyone else that the app "improves marks" or "predicts results" until the pilot shows it, and
then only with the numbers and their limits (sample size, no randomisation, one subject).
