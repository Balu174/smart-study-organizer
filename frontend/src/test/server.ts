import { setupServer } from 'msw/node';
import { http, HttpResponse } from 'msw';
import type { CompanionSettings, Dashboard, Preferences, User } from '@/lib/api/types';

// Test doubles for the backend API. Used only by Vitest; the real app always talks to Spring Boot.
export const testUser: User = {
  id: '00000000-0000-0000-0000-000000000001',
  email: 'asha@example.com',
  displayName: 'Asha',
  role: 'STUDENT',
  timezone: 'Asia/Kolkata',
  onboardingCompleted: true,
  primaryIntent: 'COLLEGE',
  mustChangePassword: false,
  createdAt: '2026-12-01T10:00:00Z',
};

export const testPreferences: Preferences = {
  dailyStudyMinutes: 60,
  weekdayMinutes: null,
  restDays: ['SUNDAY'],
  explanationStyle: 'BALANCED',
  prefersVisuals: true,
  preferredLanguage: 'en',
  interests: ['Programming'],
  reducedMotion: false,
  theme: 'SYSTEM',
  serifLessons: false,
  textScale: 'MD',
  sectionBalance: 60,
  skillsPaused: false,
  remindersEnabled: true,
  quietHours: null,
};

export const testCompanion: CompanionSettings = {
  assistantName: 'Nova',
  avatarPreset: 'nova',
  colorTheme: 'blue',
  personality: 'FRIENDLY_COMPANION',
  communicationStyle: { length: 'BALANCED', tone: 'NEUTRAL', emoji: false },
  position: 'BOTTOM_RIGHT',
  visible: true,
};

export const testDashboard: Dashboard = {
  displayName: 'Asha',
  onboardingCompleted: true,
  primaryIntent: 'COLLEGE',
  nextUp: {
    ref: 'setup:college',
    title: 'Set up your college semester',
    reason: 'Add your programme and semester so we can organise your subjects and exams.',
    estimatedMinutes: 5,
    action: { type: 'OPEN_PAGE', path: '/app/college' },
  },
  lanes: { MUST: [], SHOULD: [], EXPLORE: [] },
  laneCounts: { MUST: 0, SHOULD: 0, EXPLORE: 0 },
  balanceNote: null,
  progress: {
    college: { hasAcademicProfile: false, nextExam: null, nextExamDate: null, readiness: null, conceptsDemonstrated: 0 },
    skills: { activeGoals: 0, activeGoal: null, percentComplete: null, projectedCompletion: null, conceptsDemonstrated: 0 },
  },
  upcoming: [],
  streak: { current: 0, longest: 0, freezes: 0, qualifiedToday: false, restDayToday: false, comebackAvailable: false },
  xpToday: 0,
  xpTotal: 0,
  missions: [],
  weeklyGoal: { weekStart: '2026-01-05', targetMinutes: 120, targetItems: 5, progressMinutes: 0, progressItems: 0 },
  reminder: null,
  recentActivity: [],
};

export function problem(status: number, code: string, detail: string, errors?: { field: string; message: string }[]) {
  return HttpResponse.json({ status, code, title: code, detail, errors }, { status, headers: { 'Content-Type': 'application/problem+json' } });
}

export const handlers = [
  http.get('/api/auth/csrf', () => {
    document.cookie = 'XSRF-TOKEN=test-csrf-token; path=/';
    return HttpResponse.json({ headerName: 'X-XSRF-TOKEN', token: 'masked' });
  }),
  http.get('/api/auth/me', () => HttpResponse.json(testUser)),
  http.get('/api/me/preferences', () => HttpResponse.json(testPreferences)),
  http.put('/api/me/preferences', async ({ request }) => HttpResponse.json(await request.json())),
  http.get('/api/companion/settings', () => HttpResponse.json(testCompanion)),
  http.get('/api/resources/recommendations', () => HttpResponse.json({ items: [], aiAvailable: false, searchSuggestions: [] })),
  http.get('/api/dashboard', () => HttpResponse.json(testDashboard)),
  http.post('/api/auth/logout', () => new HttpResponse(null, { status: 204 })),
  http.get('/api/system/status', () =>
    HttpResponse.json({ database: { status: 'UP' }, ai: { status: 'NOT_CONFIGURED' }, codeRunner: { status: 'NOT_CONFIGURED' }, storage: { status: 'WRITABLE' }, demoData: false }),
  ),
  // Phase 2 defaults: a student with no semester and no skill goals yet.
  http.get('/api/academic/profile', () => new HttpResponse(null, { status: 204 })),
  http.get('/api/academic/subjects', () => HttpResponse.json([])),
  http.get('/api/academic/exams', () => HttpResponse.json([])),
  http.get('/api/skills/goals', () => HttpResponse.json([])),
];

export const server = setupServer(...handlers);
