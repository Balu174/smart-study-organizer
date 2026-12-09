import { api } from './client';
import type { LaneItem, LaneKey, Mission, WeeklyGoal } from './types';

// ---------------------------------------------------------------- dashboard item actions
export const dashboardApi = {
  pin: (ref: string) => api.post<void>(`/api/dashboard/items/${encodeURIComponent(ref)}/pin`),
  snooze: (ref: string, days = 3) => api.post<void>(`/api/dashboard/items/${encodeURIComponent(ref)}/snooze`, { days }),
  skip: (ref: string) => api.post<void>(`/api/dashboard/items/${encodeURIComponent(ref)}/skip`),
  clear: (ref: string) => api.delete<void>(`/api/dashboard/items/${encodeURIComponent(ref)}`),
  lane: (lane: LaneKey) => api.get<LaneItem[]>(`/api/dashboard/lanes/${lane}`),
};

// ---------------------------------------------------------------- streaks, XP, badges
export interface BadgeInfo { code: string; title: string; description: string; icon: string; earnedAt?: string }
export interface MotivationSummary {
  streak: {
    current: number; longest: number; freezes: number; qualifiedToday: boolean; restDayToday: boolean;
    comeback?: { brokenLength: number; until: string; progress: number; target: number };
  };
  xp: { today: number; total: number; practiceToday: number; practiceCap: number };
  badges: BadgeInfo[];
  missions: Mission[];
  weeklyGoal: WeeklyGoal;
  reminder?: string;
  recentXp: { amount: number; reason: string; domain: string | null; at: string }[];
}

export const motivationApi = {
  summary: () => api.get<MotivationSummary>('/api/motivation/summary'),
  setWeeklyGoal: (body: { targetMinutes: number; targetItems: number }) => api.put<WeeklyGoal>('/api/motivation/weekly-goal', body),
  dismissReminder: () => api.post<void>('/api/motivation/reminder/dismiss'),
};

// ---------------------------------------------------------------- resources
export const RESOURCE_TYPES = [
  ['WEBSITE', 'Website'], ['VIDEO', 'Video'], ['PDF', 'PDF'], ['TEXTBOOK', 'Textbook'], ['BOOK_CHAPTER', 'Book chapter'], ['NOTES', 'Notes'],
  ['ONLINE_COURSE', 'Online course'], ['PREVIOUS_YEAR_PAPER', 'Previous-year paper'], ['STUDY_GUIDE', 'Study guide'],
  ['EXERCISE', 'Practical exercise'], ['INTERACTIVE', 'Interactive'], ['OTHER', 'Other'],
] as const;
export const typeLabel = (t: string) => RESOURCE_TYPES.find(([k]) => k === t)?.[1] ?? t;

export interface ResourceLink { id: string; targetType: string; targetId: string; domain: string; targetTitle: string | null }
export interface Resource {
  id: string; resourceType: string; title: string; url: string | null; documentId: string | null; providerName: string | null; description: string | null;
  language: string; level: string | null; teachingStyle: string[]; curated: boolean; mine: boolean; reviewStatus: string; links: ResourceLink[];
  myHelpful: boolean | null; myClarity: number | null; helpfulCount: number; notHelpfulCount: number; version: number;
}
export interface ResourceInput {
  resourceType: string; title: string; url?: string; documentId?: string; providerName?: string; description?: string; language?: string;
  level?: string; teachingStyle?: string[];
}
export interface Recommendation { resource: Resource; score: number; why: string[] }
export interface Recommendations {
  items: Recommendation[]; aiAvailable: boolean; searchSuggestions: { query: string; type: string; why: string; searchUrl: string }[];
}

export const resourcesApi = {
  list: (p: { q?: string; type?: string; targetType?: string; targetId?: string } = {}) => api.get<Resource[]>('/api/resources', { params: p }),
  create: (b: ResourceInput) => api.post<Resource>('/api/resources', b),
  update: (id: string, b: ResourceInput) => api.put<Resource>(`/api/resources/${id}`, b),
  remove: (id: string) => api.delete<void>(`/api/resources/${id}`),
  link: (id: string, targetType: string, targetId: string) => api.post<Resource>(`/api/resources/${id}/links`, { targetType, targetId }),
  unlink: (id: string, linkId: string) => api.delete<void>(`/api/resources/${id}/links/${linkId}`),
  feedback: (id: string, b: { helpful: boolean; clarity?: number; comment?: string }) => api.post<Resource>(`/api/resources/${id}/feedback`, b),
  recommendations: (p: { conceptId?: string; goalId?: string }) => api.get<Recommendations>('/api/resources/recommendations', { params: p }),
};

export const reportApi = {
  report: (b: { targetType: string; targetId: string; reason: string; details?: string }) => api.post<{ message: string }>('/api/reports', b),
};

// ---------------------------------------------------------------- admin
export interface AdminOverview {
  users: { total: number; students: number; admins: number; newThisWeek: number };
  aiConfigured: boolean;
  aiUsageByDay: { day: string; feature: string; requests: number; tokens: number; costUsd: number; failures: number }[];
  aiUsageTotals: { requests: number; costUsd: number };
  openReports: number; pendingShareRequests: number; pendingCatalog: number; resourcesNeedingReview: number;
}
export interface CatalogEntry { kind: 'institution' | 'programme' | 'regulation'; id: string; name: string; detail: string; createdAt: string }
export interface AdminReport { id: string; targetType: string; targetId: string; reason: string; details: string | null; status: string; createdAt: string; targetTitle: string | null }
export interface CuratedResource {
  id: string; resourceType: string; title: string; url: string; providerName: string | null; description: string | null; level: string | null;
  reviewStatus: string; reviewerNotes: string | null; authorNote: string | null; helpful: number; notHelpful: number; linkedTo: string;
}
export interface ShareRequest { id: string; [k: string]: unknown }

export const adminApi = {
  overview: () => api.get<AdminOverview>('/api/admin/overview'),
  catalog: () => api.get<CatalogEntry[]>('/api/admin/catalog/pending'),
  decideCatalog: (kind: string, id: string, decision: 'VERIFY' | 'REMOVE', notes?: string) =>
    api.post<void>(`/api/admin/catalog/${kind}/${id}/decision`, { decision, notes }),
  reports: (status = 'OPEN') => api.get<AdminReport[]>('/api/admin/reports', { params: { status } }),
  resolveReport: (id: string, status: 'RESOLVED' | 'DISMISSED', notes?: string) => api.post<void>(`/api/admin/reports/${id}/resolve`, { status, notes }),
  resources: () => api.get<CuratedResource[]>('/api/admin/resources'),
  createResource: (resource: Record<string, string>, links: { targetType: string; targetId: string }[]) =>
    api.post<{ id: string }>('/api/admin/resources', { resource, links }),
  reviewResource: (id: string, status: string, notes?: string) => api.post<void>(`/api/admin/resources/${id}/review`, { status, notes }),
  shareRequests: () => api.get<ShareRequest[]>('/api/admin/share-requests'),
  resetPassword: (email: string, temporaryPassword: string) =>
    api.post<void>('/api/admin/users/password-reset', { email, temporaryPassword }),
  decideShare: (id: string, decision: string, notes?: string) => api.post<unknown>(`/api/admin/share-requests/${id}/decision`, { decision, notes }),
};

// ---------------------------------------------------------------- account
export const accountApi = {
  /** Downloads the zip through the browser's normal download (the session cookie is sent automatically). */
  exportUrl: '/api/me/export',
  deleteAccount: (password: string) => api.post<void>('/api/me/delete-account', { password }),
};
