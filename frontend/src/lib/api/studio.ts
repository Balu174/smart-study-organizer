import { api } from './client';

export type QuestionType =
  | 'MCQ' | 'MULTI_SELECT' | 'TRUE_FALSE' | 'FILL_BLANK' | 'NUMERICAL' | 'ORDERING' | 'JOURNAL_ENTRY' | 'SHORT_ANSWER' | 'LONG_ANSWER' | 'CODE';

export interface ChoiceOption { id: string; text: string }
export interface CodeView {
  language: string; starter: string; visibleTests: { id: string; input: string; expected: string }[]; hiddenTestCount: number;
  selfCheck: { id: string; text: string }[];
}
export interface SelfEvaluation { modelAnswer?: string; criteria: { id: string; text: string; marks: number }[]; marks: number }
export interface QuestionResult {
  correct: boolean | null; score: number; maxScore: number; errorCategory: string; feedbackSource?: string | null; aiEstimate: boolean;
  aiNote?: string; feedback?: Record<string, unknown> | null; explanation?: string | null; correctAnswer?: unknown; response?: unknown;
  hintsUsed: number; solutionViewed: boolean;
}
export interface QuestionState {
  submitted: boolean; hintsUsed: number; solutionViewed: boolean; result?: QuestionResult; pendingSelfEvaluation?: SelfEvaluation; response?: unknown;
}
export interface StudyQuestion {
  id: string; type: QuestionType; stem: string; marks: number; application: boolean; conceptId?: string; hintCount: number;
  options?: ChoiceOption[]; blanks?: number; unit?: string; requireUnit?: boolean; multiple?: boolean; hasRubric?: boolean; code?: CodeView;
  state?: QuestionState;
}

export type LessonBlock = { type: string; [k: string]: unknown } & { question?: StudyQuestion; questionId?: string };
export interface LessonConcept { id: string; title: string; where: string; summary: string; kind: string; domain: string }
export interface LessonResponse {
  status: 'READY' | 'GENERATING' | 'AI_SETUP_NEEDED' | 'FAILED';
  concept: LessonConcept;
  prerequisites: { id: string; title: string; state: string }[];
  aiAvailable: boolean; hasPractice: boolean; message?: string; jobId?: string; errorCode?: string;
  lessonId?: string; origin?: 'CURATED' | 'AI' | 'AI_VARIANT'; level?: string; style?: string; mode?: string; aiGenerated?: boolean; label?: string;
  blocks?: LessonBlock[];
  progress?: { lastBlockIndex: number; checkpointsPassed: number; completed: boolean; controlCounts: Record<string, number> } | null;
}

export type SessionType = 'LESSON_CHECK' | 'PRACTICE' | 'QUIZ' | 'DIAGNOSTIC' | 'RETENTION_CHECK' | 'MOCK_EXAM' | 'PYQ_PRACTICE';
export interface PracticeSession {
  id: string; type: SessionType; status: 'ACTIVE' | 'COMPLETED' | 'ABANDONED'; conceptId?: string; subjectId?: string; examId?: string;
  startedAt: string; timeLimitMinutes?: number | null; deadline?: string | null; feedbackDeferred: boolean; graded: boolean;
  questions: StudyQuestion[]; answered: number; codeRunnerAvailable: boolean; aiFeedbackAvailable: boolean;
}
export interface StartSession {
  type: SessionType; conceptId?: string; subjectId?: string; examId?: string; questionIds?: string[]; count?: number; timeLimitMinutes?: number;
}
export type AnswerOutcome =
  | ({ status: 'GRADED' } & QuestionResult)
  | { status: 'SAVED'; message: string }
  | { status: 'SELF_EVALUATION_NEEDED'; reason: string; selfEvaluation: SelfEvaluation };

export interface SessionResults {
  sessionId: string; type: SessionType; conceptId?: string; score: number; maxScore: number; percent: number; answered: number; questionCount: number;
  items: (Partial<QuestionResult> & { questionId: string; type: QuestionType; stem: string; marks: number; answered: boolean })[];
  byConcept: { conceptId: string; title: string; score: number; max: number; percent: number }[];
  errorCategories: Record<string, number>; hasAiEstimate: boolean; aiNote?: string;
  nextSteps: { kind: string; label: string; conceptId?: string }[];
}

export const studioApi = {
  lesson: (conceptId: string, p: { level?: string; style?: string; mode?: string } = {}) =>
    api.get<LessonResponse>(`/api/studio/concepts/${conceptId}/lesson`, { params: p }),
  job: (jobId: string, mode?: string) => api.get<LessonResponse>(`/api/studio/lesson-jobs/${jobId}`, { params: { mode } }),
  variant: (lessonId: string, control: string, mode?: string) =>
    api.post<LessonResponse>(`/api/studio/lessons/${lessonId}/variant`, { control, mode }),
  saveProgress: (lessonId: string, body: { lastBlockIndex?: number; checkpointsPassed?: number; completed?: boolean; control?: string }) =>
    api.put<void>(`/api/studio/lessons/${lessonId}/progress`, body),
  report: (targetType: 'LESSON' | 'QUESTION', targetId: string, reason?: string) => api.post<void>('/api/content-reports', { targetType, targetId, reason }),

  start: (body: StartSession) => api.post<PracticeSession>('/api/practice/sessions', body),
  recent: () => api.get<{ id: string; type: SessionType; status: string; conceptId?: string; questionCount: number; startedAt: string; score?: number; maxScore?: number }[]>('/api/practice/sessions'),
  session: (id: string) => api.get<PracticeSession>(`/api/practice/sessions/${id}`),
  answer: (sessionId: string, questionId: string, response: unknown, timeSpentMs?: number) =>
    api.post<AnswerOutcome>(`/api/practice/sessions/${sessionId}/answers`, { questionId, response, timeSpentMs }),
  hint: (sessionId: string, questionId: string) =>
    api.post<{ hint: string; number: number; total: number; message?: string }>(`/api/practice/sessions/${sessionId}/questions/${questionId}/hint`, {}),
  solution: (sessionId: string, questionId: string) =>
    api.post<{ explanation?: string; correctAnswer?: unknown; note?: string }>(`/api/practice/sessions/${sessionId}/questions/${questionId}/solution`, {}),
  explainMistake: (sessionId: string, questionId: string) =>
    api.post<{ explanation: string }>(`/api/practice/sessions/${sessionId}/questions/${questionId}/explain-mistake`, {}),
  complete: (id: string) => api.post<SessionResults>(`/api/practice/sessions/${id}/complete`, {}),
  results: (id: string) => api.get<SessionResults>(`/api/practice/sessions/${id}/results`),
  saveDraft: (questionId: string, content: string) => api.put<void>(`/api/practice/drafts/${questionId}`, { content }),
  draft: (questionId: string) => api.get<{ content: string }>(`/api/practice/drafts/${questionId}`),
  runCode: (questionId: string, source: string, stdin?: string) =>
    api.post<{ stdout: string; stderr: string; status: string; ok: boolean }>('/api/practice/code/run', { questionId, source, stdin }),
};
