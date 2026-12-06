import { describe, expect, it } from 'vitest';
import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { http, HttpResponse } from 'msw';
import { server } from '@/test/server';
import { renderApp } from '@/test/render';
import type { Extraction, Page, Patterns, Question } from '@/lib/api/college';

const subject = { id: 's1', name: 'Financial Accounting I', code: null, category: 'CALCULATION', mapMode: 'PREREQUISITE_GRAPH',
  unitCount: 1, topicCount: 2, topicsUnderstood: 0, verificationStatus: 'STUDENT_UPLOADED', sample: false };

const pyq: Question = {
  id: 'q1', origin: 'PREVIOUS_YEAR', originLabel: 'Previous-year question (2023)', sample: false, subjectId: 's1',
  subjectName: 'Financial Accounting I', unitNumber: 1, concepts: [], questionType: 'SHORT_ANSWER', marks: 5, examYear: 2023,
  stem: 'Explain the accrual concept.', editable: true, version: 0, createdAt: '2026-12-01T10:00:00Z',
};

describe('College Learning', () => {
  it('asks a new student to set up their semester first', async () => {
    renderApp('/app/college');
    expect(await screen.findByRole('heading', { name: 'Set up your semester' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: /set up my semester/i })).toHaveAttribute('href', '/app/college/setup');
  });

  it('labels where each question came from and shows the past-papers-only note on patterns', async () => {
    const page: Page<Question> = { items: [pyq], page: 0, size: 20, totalItems: 1, totalPages: 1 };
    const patterns: Patterns = {
      subjectId: 's1', totalPapers: 1, papers: [{ year: 2023, session: '' }],
      units: [{ id: 'u1', label: 'Unit 1: Basics', papers: 1, questions: 1, marks: 5, text: "Appeared in 1 of the 1 papers you've added" }],
      concepts: [], questionsWithoutUnit: 0, note: 'Based on past papers only. Future questions cannot be guaranteed.',
    };
    server.use(
      http.get('/api/academic/subjects', () => HttpResponse.json([subject])),
      http.get('/api/questions', () => HttpResponse.json(page)),
      http.get('/api/questions/patterns', () => HttpResponse.json(patterns)),
    );
    const user = userEvent.setup();
    renderApp('/app/college/questions');
    expect(await screen.findByText('Previous-year question (2023)')).toBeInTheDocument();
    expect(screen.getByText('Explain the accrual concept.')).toBeInTheDocument();
    // AI help is honestly marked as not available yet, with no button that pretends to work.
    expect(screen.getByLabelText('Coming later — not available yet')).toBeInTheDocument();

    await user.selectOptions(await screen.findByRole('combobox', { name: 'Subject' }), 's1');
    await user.click(screen.getByRole('tab', { name: /past-paper patterns/i }));
    expect(await screen.findByText('Based on past papers only. Future questions cannot be guaranteed.')).toBeInTheDocument();
    expect(screen.getByText("Appeared in 1 of the 1 papers you've added")).toBeInTheDocument();
  });

  it('starts reading a new document and lets the student check the draft before confirming', async () => {
    const job: Extraction = {
      jobId: 'j1', documentId: 'd1', docType: 'ACADEMIC_CALENDAR', status: 'AWAITING_CONFIRMATION', method: 'MANUAL',
      sourceText: 'Internal test 1 — 12 Jan', draft: { subjects: [], events: [], marks: [], exams: [], questions: [] },
      notes: ['AI reading is not connected, so please enter the details yourself.'], version: 0, updatedAt: '2026-12-01T10:00:00Z',
    };
    let started = false;
    let confirmedVersion: string | null = null;
    server.use(
      http.get('/api/academic/documents/d1', () => HttpResponse.json({ id: 'd1', docType: 'ACADEMIC_CALENDAR', originalFilename: 'calendar.txt',
        mimeType: 'text/plain', sizeBytes: 100, version: 1, verificationStatus: 'STUDENT_UPLOADED', createdAt: '2026-12-01T10:00:00Z' })),
      http.get('/api/academic/documents/d1/extraction', () => (started ? HttpResponse.json(job)
        : HttpResponse.json({ status: 404, code: 'NOT_FOUND', detail: 'The extraction was not found.' }, { status: 404 }))),
      http.post('/api/academic/documents/d1/extract', () => { started = true; return HttpResponse.json(job); }),
      http.put('/api/academic/documents/d1/extraction', async ({ request }) =>
        HttpResponse.json({ ...job, draft: await request.json(), version: 1 })),
      http.post('/api/academic/documents/d1/extraction/confirm', ({ request }) => {
        confirmedVersion = request.headers.get('If-Match');
        return HttpResponse.json({ subjects: 0, units: 0, topics: 0, events: 1, marksSubjects: 0, exams: 0, examsUpdated: 0, questions: 0 });
      }),
    );
    const user = userEvent.setup();
    renderApp('/app/college/documents/d1/review');
    expect(await screen.findByText(/AI reading is not connected/)).toBeInTheDocument();
    expect(started).toBe(true);
    expect(screen.getByText('Internal test 1 — 12 Jan')).toBeInTheDocument();

    const confirm = screen.getByRole('button', { name: /confirm and save 0 items/i });
    expect(confirm).toBeDisabled();
    await user.click(screen.getByRole('button', { name: 'Add a date' }));
    const dates = screen.getByRole('region', { name: 'Calendar dates' });
    await user.type(within(dates).getByRole('textbox', { name: 'Title' }), 'Internal test 1');
    await user.click(screen.getByRole('button', { name: /confirm and save 1 item/i }));
    await waitFor(() => expect(confirmedVersion).toBe('1'));
  });
});
