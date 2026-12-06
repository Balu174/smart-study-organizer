import { api } from './client';
import { ApiError } from './errors';

// ---------------------------------------------------------------- types (mirror the Spring DTOs)

export type Verification = 'OFFICIAL_VERIFIED' | 'STUDENT_UPLOADED' | 'AI_EXTRACTED_PENDING' | 'OUTDATED';

export interface Institution {
  id: string; name: string; type: string; city?: string; state?: string; parentUniversityId?: string;
  parentUniversityName?: string; verified: boolean; addedByMe: boolean; sample: boolean;
}
export interface Programme { id: string; institutionId: string; name: string; level: string; durationSemesters: number; verified: boolean; addedByMe: boolean; sample: boolean }
export interface Regulation { id: string; programmeId: string; code: string; effectiveFromAcademicYear?: string; description?: string; verified: boolean; addedByMe: boolean; sample: boolean }

export interface ProfileInput {
  institutionId: string; programmeId: string; regulationId: string | null; currentYear: number; currentSemester: number;
  academicYear: string; examPatternNotes?: string | null;
}
export interface AcademicProfile extends Omit<ProfileInput, 'regulationId'> {
  id: string; institutionName: string; institutionType: string; universityId?: string; universityName?: string;
  programmeName: string; regulationId?: string; regulationCode?: string; regulationConfirmed: boolean;
  catalogueVerified: boolean; sample: boolean; version: number;
}
export interface Curriculum {
  id: string; regulationCode?: string; semesterNo: number; academicYear: string; version: number; verificationStatus: Verification;
  visibility: 'PRIVATE' | 'SHARED' | 'OFFICIAL'; mine: boolean; confirmationsCount: number; subjectCount: number;
  subjectNames: string[]; sample: boolean; updatedAt: string;
}
export interface CurriculumMatch { curriculum: Curriculum; matchKind: string }

export type MapMode = 'PREREQUISITE_GRAPH' | 'COVERAGE';
export const SUBJECT_CATEGORIES = ['ACCOUNTING', 'BUSINESS_THEORY', 'ECONOMICS', 'MATHEMATICS', 'PROGRAMMING', 'PHYSICS',
  'CHEMISTRY', 'BIOLOGY', 'LANGUAGE', 'GENERAL'] as const;
export interface SubjectSummary {
  id: string; curriculumId: string; code?: string; name: string; credits?: number; category: string; mapMode: MapMode;
  orderIndex: number; unitCount: number; topicCount: number; topicsUnderstood: number;
}
export interface Topic {
  id: string; unitId: string; title: string; summary?: string; kind: string; estimatedMinutes: number; difficulty: number;
  orderIndex: number; state: string; prerequisiteIds: string[];
}
export interface Unit { id: string; number: number; title: string; orderIndex: number; topics: Topic[] }
export interface SubjectDetail {
  id: string; curriculumId: string; code?: string; name: string; credits?: number; category: string; mapMode: MapMode;
  verificationStatus: Verification; confirmationsCount: number; editable: boolean; sample: boolean; units: Unit[];
}
export interface SubjectInput { code?: string | null; name: string; credits?: number | null; category?: string; mapMode?: MapMode }
export interface TopicInput { title: string; summary?: string | null; kind?: string; estimatedMinutes?: number; difficulty?: number }

export interface PatternSection { name: string; questionCount: number; marksEach: number; attemptAny?: number | null }
export interface ExamInput {
  name: string; examKind: string; subjectId: string; examDate: string; startTime?: string | null; durationMinutes?: number | null;
  totalMarks?: number | null; pattern?: PatternSection[]; unitIds?: string[]; topicIds?: string[]; sourceDocumentId?: string | null;
}
export interface Exam extends Omit<ExamInput, 'unitIds' | 'topicIds'> {
  id: string; subjectName: string; portions: { unitIds: string[]; topicIds: string[]; labels: string[] };
  verificationStatus: Verification; status: 'UPCOMING' | 'DONE' | 'CANCELLED'; daysLeft: number; sample: boolean;
  version: number; updatedAt: string;
}
export const EVENT_TYPES = ['INTERNAL_EXAM', 'SEMESTER_EXAM', 'ASSIGNMENT_DUE', 'PRACTICAL_DUE', 'HOLIDAY', 'TERM_START', 'TERM_END', 'OTHER'] as const;
export interface EventInput { eventType: string; title: string; startDate: string; endDate?: string | null; subjectId?: string | null; notes?: string | null }
export interface CalendarItem {
  id: string; kind: 'EVENT' | 'EXAM'; eventType?: string; title: string; startDate: string; endDate?: string; subjectId?: string;
  subjectName?: string; verificationStatus: Verification; source: string; sample: boolean; examId?: string; notes?: string; version: number;
}
export const MARK_COMPONENTS = ['INTERNAL_1', 'INTERNAL_2', 'ASSIGNMENT', 'PRACTICAL', 'SEMESTER_END', 'OTHER'] as const;
export interface MarksComponentInput { component: string; label?: string | null; maxMarks: number; weightPercent?: number | null }
export interface MarksComponent extends MarksComponentInput { id: string; verificationStatus: Verification; sample: boolean }

// ---- exam plan
export interface PlanItem {
  id: string; conceptId?: string; activityType: string; title: string; date?: string; minutes: number; priority: string;
  status: string; foundation: boolean; reason?: string; actualMinutes?: number; completedAt?: string;
}
export interface PlanDay { date: string; today: boolean; revisionDay: boolean; plannedMinutes: number; items: PlanItem[] }
export interface PlanChange { id: string; trigger: string; summary: string; requiresAcceptance: boolean; accepted?: boolean; createdAt: string; decidedAt?: string }
export interface TriageOption { code: string; label: string; minutesPerDay?: number }
export interface PlanSummary {
  notes: string[]; requiredMinutes: number; availableMinutes: number; deprioritised: string[]; options: TriageOption[];
  revisionDays: string[]; suggestedMode?: string;
}
export type PlanMode = 'DEEP_LEARNING' | 'EXAM_PREPARATION' | 'EXAM_SPRINT';
export interface ExamPlan {
  id: string; examId: string; examName: string; subjectName: string; examDate: string; daysLeft: number; mode: PlanMode;
  suggestedMode: PlanMode; planVersion: number; generatedBy: string; summary: PlanSummary; days: PlanDay[]; setAside: PlanItem[];
  pendingChange?: PlanChange; minutesOverrides?: Record<string, number>; doneSessions: number; totalSessions: number; version: number;
}
export interface Readiness {
  examId: string; readinessPercent: number; masteryPercent: number; weightsAssumed: boolean; note: string;
  topics: { conceptId: string; title: string; unitNumber: number; weight: number; masteryPercent: number; readinessPercent: number; state: string }[];
}

// ---- documents
export const DOC_TYPES = ['SYLLABUS', 'ACADEMIC_CALENDAR', 'MARKS_DISTRIBUTION', 'EXAM_GUIDELINES', 'PREVIOUS_YEAR_PAPER', 'NOTES', 'OTHER'] as const;
export interface DocumentInfo {
  id: string; docType: string; originalFilename: string; mimeType: string; sizeBytes: number; sourceDescription?: string;
  version: number; verificationStatus: Verification; pageCount?: number; textExtractable?: boolean; supersedesDocumentId?: string;
  extractionStatus?: string; createdAt: string;
}
export interface DraftUnit { number?: number | null; title: string; topics: string[] }
export interface DraftSubject { code?: string | null; name: string; credits?: number | null; category?: string | null; units: DraftUnit[]; confidence?: string; sourceExcerpt?: string }
export interface DraftEvent { eventType: string; title: string; startDate: string; endDate?: string | null; subjectName?: string | null; confidence?: string; sourceExcerpt?: string }
export interface DraftMarks { subjectName: string; components: MarksComponentInput[]; confidence?: string; sourceExcerpt?: string }
export interface DraftExam {
  name: string; examKind: string; subjectName: string; examDate: string; startTime?: string | null; durationMinutes?: number | null;
  totalMarks?: number | null; unitNumbers?: number[]; confidence?: string; sourceExcerpt?: string;
}
export interface DraftQuestion {
  subjectName: string; unitNumber?: number | null; stem: string; questionType: string; marks?: number | null; examYear: number | null;
  examSession?: string | null; confidence?: string; sourceExcerpt?: string;
}
export interface Draft { subjects: DraftSubject[]; events: DraftEvent[]; marks: DraftMarks[]; exams: DraftExam[]; questions: DraftQuestion[] }
export interface Extraction {
  jobId: string; documentId: string; docType: string; status: string; method: string; textExtractable?: boolean; sourceText?: string;
  draft: Draft; notes: string[]; errorCode?: string; errorMessage?: string; version: number; updatedAt: string;
}
export interface ConfirmResult { subjects: number; units: number; topics: number; events: number; marksSubjects: number; exams: number; examsUpdated: number; questions: number }
export interface ShareRequest { id: string; curriculumId: string; status: string; reviewNotes?: string; createdAt: string; reviewedAt?: string }

// ---- questions
export const QUESTION_TYPES = ['SHORT_ANSWER', 'LONG_ANSWER', 'NUMERICAL', 'JOURNAL_ENTRY', 'MCQ', 'TRUE_FALSE', 'FILL_BLANK', 'CODE'] as const;
export interface QuestionInput {
  origin: 'PREVIOUS_YEAR' | 'STUDENT_ADDED'; subjectId: string; unitId?: string | null; conceptIds?: string[]; questionType: string;
  marks?: number | null; examYear?: number | null; examSession?: string | null; stem: string; modelAnswer?: string | null; difficulty?: number | null;
}
export interface Question {
  id: string; origin: string; originLabel: string; sample: boolean; subjectId?: string; subjectName?: string; unitId?: string;
  unitNumber?: number; unitTitle?: string; concepts: { id: string; title: string }[]; questionType: string; marks?: number;
  examYear?: number; examSession?: string; stem: string; modelAnswer?: string; difficulty?: number; sourceDocumentName?: string;
  editable: boolean; version: number; createdAt: string;
}
export interface TopicSuggestions { suggestions: { conceptId: string; title: string; confidence: number }[]; note: string }
export interface Page<T> { items: T[]; page: number; size: number; totalItems: number; totalPages: number }
export interface PatternRow { id: string; label: string; papers: number; questions: number; marks: number; text: string }
export interface Patterns {
  subjectId: string; totalPapers: number; papers: { year: number; session: string }[]; units: PatternRow[]; concepts: PatternRow[];
  questionsWithoutUnit: number; note: string;
}

// ---------------------------------------------------------------- endpoints

const ifMatch = (version: number) => ({ headers: { 'If-Match': String(version) } });
const qs = (params: Record<string, string | number | undefined | null>) => {
  const p = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') p.set(k, String(v));
  });
  const s = p.toString();
  return s ? `?${s}` : '';
};

export const college = {
  catalog: {
    institutions: (q: string) => api.get<Institution[]>(`/api/catalog/institutions${qs({ q })}`),
    addInstitution: (body: { name: string; type: string; city?: string; state?: string; parentUniversityId?: string | null }) =>
      api.post<Institution>('/api/catalog/institutions', body),
    programmes: (institutionId: string) => api.get<Programme[]>(`/api/catalog/institutions/${institutionId}/programmes`),
    addProgramme: (body: { institutionId: string; name: string; level: string; durationSemesters: number }) =>
      api.post<Programme>('/api/catalog/programmes', body),
    regulations: (programmeId: string) => api.get<Regulation[]>(`/api/catalog/programmes/${programmeId}/regulations`),
    addRegulation: (body: { programmeId: string; code: string; effectiveFromAcademicYear?: string }) =>
      api.post<Regulation>('/api/catalog/regulations', body),
  },
  /** The academic profile, or null before the student has set one up. */
  profile: async (): Promise<AcademicProfile | null> => {
    try {
      const p = await api.get<AcademicProfile | ''>('/api/academic/profile');
      return p ? p : null;
    } catch (e) {
      if (e instanceof ApiError && e.status === 404) return null;
      throw e;
    }
  },
  saveProfile: (body: ProfileInput, version?: number) =>
    api.put<AcademicProfile>('/api/academic/profile', body, version === undefined ? undefined : ifMatch(version)),
  matches: () => api.get<CurriculumMatch[]>('/api/academic/curricula/matches'),
  myCurricula: () => api.get<Curriculum[]>('/api/academic/curricula/mine'),
  useCurriculum: (id: string, confirmRegulation: boolean) => api.post<Curriculum>(`/api/academic/curricula/${id}/use`, { confirmRegulation }),
  stopUsing: (id: string) => api.delete<void>(`/api/academic/curricula/${id}/use`),
  createOwnCurriculum: () => api.post<Curriculum>('/api/academic/curricula'),
  requestShare: (curriculumId: string) => api.post<ShareRequest>(`/api/academic/curricula/${curriculumId}/share-requests`),
  shareRequests: (curriculumId: string) => api.get<ShareRequest[]>(`/api/academic/curricula/${curriculumId}/share-requests`),

  subjects: () => api.get<SubjectSummary[]>('/api/academic/subjects'),
  subject: (id: string) => api.get<SubjectDetail>(`/api/academic/subjects/${id}`),
  addSubject: (curriculumId: string, body: SubjectInput) => api.post<SubjectDetail>(`/api/academic/curricula/${curriculumId}/subjects`, body),
  updateSubject: (id: string, body: SubjectInput) => api.put<SubjectDetail>(`/api/academic/subjects/${id}`, body),
  deleteSubject: (id: string) => api.delete<void>(`/api/academic/subjects/${id}`),
  addUnit: (subjectId: string, body: { number?: number; title: string }) => api.post<SubjectDetail>(`/api/academic/subjects/${subjectId}/units`, body),
  updateUnit: (id: string, body: { number?: number; title: string }) => api.put<SubjectDetail>(`/api/academic/units/${id}`, body),
  deleteUnit: (id: string) => api.delete<void>(`/api/academic/units/${id}`),
  addTopic: (unitId: string, body: TopicInput) => api.post<SubjectDetail>(`/api/academic/units/${unitId}/topics`, body),
  updateTopic: (id: string, body: TopicInput) => api.put<SubjectDetail>(`/api/academic/topics/${id}`, body),
  deleteTopic: (id: string) => api.delete<void>(`/api/academic/topics/${id}`),
  addPrerequisite: (topicId: string, prerequisiteId: string) =>
    api.post<SubjectDetail>(`/api/academic/topics/${topicId}/prerequisites`, { prerequisiteId }),
  removePrerequisite: (topicId: string, prerequisiteId: string) =>
    api.delete<SubjectDetail>(`/api/academic/topics/${topicId}/prerequisites/${prerequisiteId}`),
  marks: (subjectId: string) => api.get<MarksComponent[]>(`/api/academic/subjects/${subjectId}/marks`),
  saveMarks: (subjectId: string, components: MarksComponentInput[]) =>
    api.put<MarksComponent[]>(`/api/academic/subjects/${subjectId}/marks`, { components }),

  exams: (includePast = false) => api.get<Exam[]>(`/api/academic/exams${qs({ includePast: includePast ? 'true' : undefined })}`),
  exam: (id: string) => api.get<Exam>(`/api/academic/exams/${id}`),
  createExam: (body: ExamInput) => api.post<Exam>('/api/academic/exams', body),
  updateExam: (id: string, version: number, body: ExamInput) => api.put<Exam>(`/api/academic/exams/${id}`, body, ifMatch(version)),
  setExamStatus: (id: string, status: string) => api.patch<Exam>(`/api/academic/exams/${id}/status`, { status }),
  deleteExam: (id: string) => api.delete<void>(`/api/academic/exams/${id}`),

  calendar: (from?: string, to?: string) => api.get<CalendarItem[]>(`/api/academic/calendar${qs({ from, to })}`),
  addEvent: (body: EventInput) => api.post<{ id: string }>('/api/academic/events', body),
  updateEvent: (id: string, version: number, body: EventInput) => api.put<void>(`/api/academic/events/${id}`, body, ifMatch(version)),
  deleteEvent: (id: string) => api.delete<void>(`/api/academic/events/${id}`),

  plan: (examId: string) => api.get<ExamPlan>(`/api/academic/exams/${examId}/plan`),
  generatePlan: (examId: string, body: { mode?: PlanMode; minutesOverrides?: Record<string, number> | null }) =>
    api.post<ExamPlan>(`/api/academic/exams/${examId}/plan`, body),
  replan: (examId: string) => api.post<PlanChange | ''>(`/api/academic/exams/${examId}/plan/replan`),
  planChanges: (examId: string) => api.get<PlanChange[]>(`/api/academic/exams/${examId}/plan/changes`),
  decideChange: (examId: string, changeId: string, accept: boolean) =>
    api.post<ExamPlan>(`/api/academic/exams/${examId}/plan/changes/${changeId}/${accept ? 'accept' : 'reject'}`),
  updateItem: (itemId: string, body: { status?: string; actualMinutes?: number | null }) =>
    api.patch<{ item: PlanItem; change?: PlanChange }>(`/api/roadmaps/items/${itemId}`, body),
  readiness: (examId: string) => api.get<Readiness>(`/api/academic/exams/${examId}/readiness`),

  documents: () => api.get<DocumentInfo[]>('/api/academic/documents'),
  document: (id: string) => api.get<DocumentInfo>(`/api/academic/documents/${id}`),
  upload: (file: File, docType: string, sourceDescription?: string, replacesDocumentId?: string) => {
    const form = new FormData();
    form.append('file', file);
    form.append('docType', docType);
    if (sourceDescription) form.append('sourceDescription', sourceDescription);
    if (replacesDocumentId) form.append('replacesDocumentId', replacesDocumentId);
    return api.post<DocumentInfo>('/api/academic/documents', form);
  },
  deleteDocument: (id: string) => api.delete<void>(`/api/academic/documents/${id}`),
  downloadUrl: (id: string) => `/api/academic/documents/${id}/download`,
  extract: (id: string) => api.post<Extraction>(`/api/academic/documents/${id}/extract`),
  extraction: (id: string) => api.get<Extraction>(`/api/academic/documents/${id}/extraction`),
  saveDraft: (id: string, version: number, draft: Draft) => api.put<Extraction>(`/api/academic/documents/${id}/extraction`, draft, ifMatch(version)),
  confirmDraft: (id: string, version: number) => api.post<ConfirmResult>(`/api/academic/documents/${id}/extraction/confirm`, undefined, ifMatch(version)),
  rejectDraft: (id: string) => api.post<Extraction>(`/api/academic/documents/${id}/extraction/reject`),

  questions: (f: { subjectId?: string; unitId?: string; type?: string; year?: string; origin?: string; q?: string; page?: number; size?: number }) =>
    api.get<Page<Question>>(`/api/questions${qs({ ...f, sort: 'createdAt,desc' })}`),
  addQuestion: (body: QuestionInput) => api.post<Question>('/api/questions', body),
  updateQuestion: (id: string, version: number, body: QuestionInput) => api.put<Question>(`/api/questions/${id}`, body, ifMatch(version)),
  suggestTopics: (id: string) => api.post<TopicSuggestions>(`/api/questions/${id}/concept-suggestions`, {}),
  deleteQuestion: (id: string) => api.delete<void>(`/api/questions/${id}`),
  patterns: (subjectId: string) => api.get<Patterns>(`/api/questions/patterns${qs({ subjectId })}`),
};

export const collegeKeys = {
  profile: ['college', 'profile'] as const,
  matches: ['college', 'matches'] as const,
  curricula: ['college', 'curricula'] as const,
  subjects: ['college', 'subjects'] as const,
  subject: (id: string) => ['college', 'subject', id] as const,
  marks: (id: string) => ['college', 'marks', id] as const,
  exams: ['college', 'exams'] as const,
  exam: (id: string) => ['college', 'exam', id] as const,
  plan: (id: string) => ['college', 'plan', id] as const,
  readiness: (id: string) => ['college', 'readiness', id] as const,
  calendar: (from?: string, to?: string) => ['college', 'calendar', from, to] as const,
  documents: ['college', 'documents'] as const,
  extraction: (id: string) => ['college', 'extraction', id] as const,
  questions: (f: object) => ['college', 'questions', f] as const,
  patterns: (id: string) => ['college', 'patterns', id] as const,
};
