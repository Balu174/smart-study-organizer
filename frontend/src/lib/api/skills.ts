import { api } from './client';

export interface TrackSummary {
  id: string; key?: string; title: string; category: string; level?: string; description?: string; curated: boolean;
  conceptCount: number; projectCount: number;
}
export interface TrackConcept {
  id: string; key?: string; title: string; summary?: string; kind: string; estimatedMinutes: number; difficulty: number;
  orderIndex: number; prerequisiteIds: string[];
}
export interface TemplateMilestone { title: string; minutes: number; description?: string; checklist: string[]; concepts: string[] }
export interface ProjectTemplate { id: string; key: string; title: string; description: string; milestones: TemplateMilestone[] }
export interface TrackDetail { track: TrackSummary; concepts: TrackConcept[]; projects: ProjectTemplate[] }

export type GoalStatus = 'ACTIVE' | 'PAUSED' | 'COMPLETED' | 'ARCHIVED';
export interface GoalInput {
  title: string; motivation?: string | null; desiredOutcome?: string | null; currentLevel?: string; weeklyMinutes: number;
  targetDate?: string | null; skillTrackId?: string | null; status?: GoalStatus;
}
export interface Goal {
  id: string; title: string; motivation?: string; desiredOutcome?: string; currentLevel: string; weeklyMinutes: number;
  targetDate?: string; skillTrackId?: string; skillTrackTitle?: string; status: GoalStatus; projectedCompletionDate?: string;
  projectionReason?: string; hasRoadmap: boolean; doneSessions: number; totalSessions: number; createdAt: string;
}
export interface GoalConcept {
  id: string; title: string; summary?: string; kind: string; estimatedMinutes: number; orderIndex: number;
  prerequisiteIds: string[]; state: string;
}
export interface ConceptInput { title: string; summary?: string | null; kind?: string; estimatedMinutes?: number; prerequisiteIds?: string[] }

export interface RoadmapItem {
  id: string; conceptId?: string; projectMilestoneId?: string; activityType: string; title: string; minutes: number; status: string;
  reason?: string; completedAt?: string;
}
export interface RoadmapWeek { weekStart: string; current: boolean; plannedMinutes: number; items: RoadmapItem[] }
export interface SkillRoadmap {
  id: string; goalId: string; goalTitle: string; generatedBy: 'RULES' | 'MANUAL' | 'AI_ASSISTED'; planVersion: number;
  weeklyMinutes: number; projectedCompletionDate?: string; projectionReason?: string; notes: string[]; weeks: RoadmapWeek[];
  doneSessions: number; totalSessions: number; lastChange?: string; version: number;
}

export interface Submission { description?: string | null; link?: string | null; text?: string | null }
export interface Milestone {
  id: string; orderIndex: number; title: string; description?: string; checklist: string[]; linkedConceptIds: string[];
  minutes: number; status: 'PENDING' | 'SUBMITTED' | 'COMPLETED'; submission?: Submission; checkedItems: number[];
  submittedAt?: string; completedAt?: string;
}
export interface Project {
  id: string; goalId?: string; templateKey?: string; title: string; description?: string; status: 'ACTIVE' | 'COMPLETED' | 'ARCHIVED';
  milestones: Milestone[]; completedMilestones: number; version: number; createdAt: string;
}
export interface ProjectInput {
  goalId?: string | null; templateKey?: string | null; title?: string; description?: string | null;
  milestones?: { title: string; description?: string | null; checklist: string[]; minutes?: number }[];
}

export const SKILL_CATEGORIES: { value: string; label: string }[] = [
  { value: 'PROGRAMMING', label: 'Programming' },
  { value: 'AI_ML', label: 'AI & ML' },
  { value: 'DATA_ANALYTICS', label: 'Data Analytics' },
  { value: 'EXCEL', label: 'Advanced Excel' },
  { value: 'FINANCE', label: 'Finance & Financial Modelling' },
  { value: 'BUSINESS', label: 'Business & Digital Marketing' },
  { value: 'COMMUNICATION', label: 'Communication' },
  { value: 'ENTREPRENEURSHIP', label: 'Entrepreneurship' },
  { value: 'TECHNOLOGY', label: 'Technology' },
  { value: 'CREATIVE', label: 'Creative & personal interests' },
];

const q = (params: Record<string, string | undefined>) => {
  const p = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => v && p.set(k, v));
  const s = p.toString();
  return s ? `?${s}` : '';
};

export const skills = {
  tracks: (category?: string, search?: string) => api.get<TrackSummary[]>(`/api/skills/tracks${q({ category, q: search })}`),
  track: (id: string) => api.get<TrackDetail>(`/api/skills/tracks/${id}`),
  goals: () => api.get<Goal[]>('/api/skills/goals'),
  goal: (id: string) => api.get<Goal>(`/api/skills/goals/${id}`),
  createGoal: (body: GoalInput) => api.post<Goal>('/api/skills/goals', body),
  updateGoal: (id: string, body: GoalInput) => api.put<{ goal: Goal; rescheduleNote?: string }>(`/api/skills/goals/${id}`, body),
  deleteGoal: (id: string) => api.delete<void>(`/api/skills/goals/${id}`),
  concepts: (goalId: string) => api.get<GoalConcept[]>(`/api/skills/goals/${goalId}/concepts`),
  addConcept: (goalId: string, body: ConceptInput) => api.post<GoalConcept[]>(`/api/skills/goals/${goalId}/concepts`, body),
  updateConcept: (goalId: string, id: string, body: ConceptInput) => api.put<GoalConcept[]>(`/api/skills/goals/${goalId}/concepts/${id}`, body),
  deleteConcept: (goalId: string, id: string) => api.delete<GoalConcept[]>(`/api/skills/goals/${goalId}/concepts/${id}`),
  reorder: (goalId: string, conceptIds: string[]) => api.put<GoalConcept[]>(`/api/skills/goals/${goalId}/concepts/order`, { conceptIds }),
  roadmap: (goalId: string) => api.get<SkillRoadmap>(`/api/skills/goals/${goalId}/roadmap`),
  buildRoadmap: (goalId: string, mode: 'TRACK' | 'MANUAL' | 'AI') => api.post<SkillRoadmap>(`/api/skills/goals/${goalId}/roadmap`, { mode }),
  proposeRoadmap: (goalId: string) => api.post<RoadmapProposal>(`/api/skills/goals/${goalId}/roadmap/ai-proposal`),
  acceptProposal: (goalId: string, body: RoadmapProposal) => api.post<SkillRoadmap>(`/api/skills/goals/${goalId}/roadmap/ai-proposal/accept`, body),
  reschedule: (goalId: string) => api.post<SkillRoadmap>(`/api/skills/goals/${goalId}/roadmap/reschedule`),
  updateItem: (itemId: string, status: string) => api.patch<unknown>(`/api/roadmaps/items/${itemId}`, { status }),
  projects: (goalId?: string) => api.get<Project[]>(`/api/skills/projects${q({ goalId })}`),
  project: (id: string) => api.get<Project>(`/api/skills/projects/${id}`),
  createProject: (body: ProjectInput) => api.post<Project>('/api/skills/projects', body),
  setProjectStatus: (id: string, status: string) => api.patch<Project>(`/api/skills/projects/${id}`, { status }),
  deleteProject: (id: string) => api.delete<void>(`/api/skills/projects/${id}`),
  submit: (projectId: string, milestoneId: string, body: Submission) =>
    api.post<Milestone>(`/api/skills/projects/${projectId}/milestones/${milestoneId}/submission`, body),
  selfCheck: (projectId: string, milestoneId: string, checkedItems: number[]) =>
    api.post<{ milestone: Milestone; newlyCompleted: boolean; message: string }>(
      `/api/skills/projects/${projectId}/milestones/${milestoneId}/self-check`, { checkedItems }),
};

export const skillKeys = {
  tracks: (category?: string, search?: string) => ['skills', 'tracks', category ?? '', search ?? ''] as const,
  track: (id: string) => ['skills', 'track', id] as const,
  goals: ['skills', 'goals'] as const,
  goal: (id: string) => ['skills', 'goal', id] as const,
  concepts: (id: string) => ['skills', 'concepts', id] as const,
  roadmap: (id: string) => ['skills', 'roadmap', id] as const,
  projects: (goalId?: string) => ['skills', 'projects', goalId ?? 'all'] as const,
  project: (id: string) => ['skills', 'project', id] as const,
};

export interface ProposalItem { title: string; summary?: string | null; kind?: string; estimatedMinutes?: number; prerequisites: string[] }
export interface RoadmapProposal { concepts: ProposalItem[]; projects: { title: string; description?: string; conceptTitles: string[] }[] }
