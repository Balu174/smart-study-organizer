# Future enhancements

These are **not built**. They are shown honestly on the in-app "Coming later" page (`/app/coming-later`,
served from `backend/src/main/resources/registry/coming-later.json` — keep the two in step).

Each item lists what it builds on in the first release and what must exist before it can be built.

## AI Companion

### 3D and animated avatars
A fully customisable 3D avatar with an appearance editor and an animated speaking avatar.

- **Builds on:** Companion settings, Avatar presets
- **Prerequisites:** A 3D rendering library and original 3D models; performance testing on low-end phones.

### Voice conversations
Talk to your companion and hear it answer, with different voice personalities.

- **Builds on:** AI tutor, Personality settings
- **Prerequisites:** Speech-to-text and text-to-speech providers, consent for audio, cost limits.

## Learning Studio

### Interactive simulations and experiments
Generated simulations, complex interactive experiments and 3D visualisations for science and engineering topics.

- **Builds on:** Lesson blocks, Teaching strategies
- **Prerequisites:** A safe sandbox for generated interactive content and a review step.

## Adaptive learning

### Machine-learning based adaptation
Predictive learning analytics and retention prediction trained on real learning evidence.

- **Builds on:** Mastery engine, Learning-outcome records
- **Prerequisites:** Enough real, consented learning-outcome data from pilots to train and validate models.

## Assessment

### Photo answer upload
Take a photo of a handwritten answer and get feedback on it.

- **Builds on:** Written-answer feedback, Rubrics
- **Prerequisites:** Image upload with OCR or a vision-capable AI model, and rubric-based marking.

### Reading scanned documents (OCR)
Automatically read scanned syllabus PDFs and question papers.

- **Builds on:** Document upload, Extraction review
- **Prerequisites:** An OCR engine (for example Tesseract) and a review screen for low-confidence text.

### Advanced exam simulation
Mock exams that enforce choice rules like 'answer any 5 of 8' and more sophisticated automatic grading.

- **Builds on:** Mock exams, Exam patterns
- **Prerequisites:** Exam-pattern rules stored per regulation and a grading engine for choice rules.

## Resources

### Automatic video quality ranking
Large-scale, automatic quality checks of educational videos using captions and transcripts.

- **Builds on:** Resource recommendations, Resource feedback
- **Prerequisites:** Access to captions/transcripts through official APIs and an evaluation rubric.

## Motivation

### Rewards and collectibles
A reward marketplace, collectible avatar accessories and learning competitions.

- **Builds on:** XP, Badges
- **Prerequisites:** A stable XP economy and evidence that rewards help learning rather than distract.

## Ecosystem

### College ERP integration
Authorised syncing of timetables, exam dates and marks with your college's systems.

- **Builds on:** Academic calendar, Verification
- **Prerequisites:** Written permission and official APIs from each college; data-protection review.

### Study groups and peer learning
Learn together with classmates, with faculty collaboration.

- **Builds on:** Shared curricula
- **Prerequisites:** Moderation, reporting and privacy controls for shared spaces.

### Career guidance and skill portfolios
Career suggestions, certifications and a portfolio of your projects and skills.

- **Builds on:** Skill goals, Projects
- **Prerequisites:** Verified career data sources and a public-profile privacy model.

### Multilingual voice tutoring
Tutoring by voice in Indian languages.

- **Builds on:** AI tutor
- **Prerequisites:** Voice features plus quality checks of AI answers in each language.

## Platform

### Push and email notifications
Optional reminders by push or email, including self-service password reset by email. Today reminders are in-app only.

- **Builds on:** In-app reminders
- **Prerequisites:** An email/push provider, verified email addresses and unsubscribe handling.

### Offline lessons
Download lessons to study without an internet connection.

- **Builds on:** Lesson blocks
- **Prerequisites:** A service worker, offline storage and a sync strategy for attempts.

### Support for students under 18
Use by younger students with verifiable parental consent.

- **Builds on:** Consent records
- **Prerequisites:** Verifiable parental consent and an age-appropriate safety review.

## Features of the first release that are still marked "Coming later" in the UI

These are part of the first release plan and will be built in the phases listed in `docs/PROGRESS.md`;
until then the UI labels them "Coming later" instead of showing a button that does nothing:

- College semester setup (syllabus upload / manual entry), skill goals and roadmaps, knowledge maps,
  resources, progress and achievements pages, the companion chat, "Download my data" and "Delete my account".
