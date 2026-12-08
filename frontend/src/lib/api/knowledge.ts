import { api } from './client';
import type { KnowledgeState } from '@/design-system/components';

export type Domain = 'ACADEMIC' | 'SKILL';

export interface MapScope { id: string; title: string; kind: 'SUBJECT' | 'TRACK' | 'GOAL'; mapMode?: string }
export interface MapNode {
  id: string; title: string; unitNumber: number | null; unitTitle: string | null; state: KnowledgeState; stateLabel: string;
  score: number; nextReviewAt: string | null; frontier: boolean; order: number;
  coverage?: { learned: boolean; practised: boolean; revised: boolean; lastReviewed: string };
}
export interface MapEdge { from: string; to: string; strength: 'REQUIRED' | 'HELPFUL'; source: string; confirmed: boolean; mine: boolean }
export interface KnowledgeMap {
  domain: Domain; title: string; scope: { kind: string; id: string; title: string }; mode: 'PREREQUISITE_GRAPH' | 'COVERAGE';
  nodes: MapNode[]; edges: MapEdge[]; counts: Record<KnowledgeState, number>;
  related: { id: string; title: string; relation: string; rationale: string }[];
}

export interface EvidenceItem {
  type: string; outcome: number | null; scoreBefore: number; scoreAfter: number; stateBefore: string; stateAfter: string;
  explanation: string; at: string; questionType: string | null;
}
export interface Adaptation { decision: string; reason: string; applied: boolean; studentOverridden: boolean; at: string }
export interface ConceptPrereq {
  id: string; title: string; strength: 'REQUIRED' | 'HELPFUL'; source: string; confirmed: boolean; mine: boolean; state: KnowledgeState; score: number;
}
export type PaceChoice = 'SLOWER' | 'FASTER' | 'SYSTEM';
export interface ConceptDetail {
  id: string; title: string; summary: string | null; domain: Domain; where: string | null;
  subjectId: string | null; trackId: string | null; goalId: string | null;
  mastery: {
    state: KnowledgeState; stateLabel: string; score: number; gradedAttempts: number; questionTypes: number; applicationSuccesses: number;
    daysWithEvidence: number; lastEvidenceAt: string | null; demonstratedAt: string | null; masteredAt: string | null; nextReviewAt: string | null;
    reviewIntervalDays: number | null; lastErrorCategory: string | null; lastErrorText: string | null; paceLevel: number;
    paceChoice: PaceChoice; difficultyPreference: 'EASIER' | 'HARDER' | null; explanationStyle: string | null; nextStep: string;
  };
  evidence: EvidenceItem[]; adaptations: Adaptation[]; prerequisites: ConceptPrereq[];
  dependants: { id: string; title: string; state: KnowledgeState }[]; activeGap: string | null;
  resources: { status: string; message: string };
}

export interface GapView {
  id: string; status: 'IN_PROGRESS' | 'GAP_FOUND' | 'NO_GAP' | 'RESOLVED'; step: number; steps: string[];
  target: { id: string; title: string }; suspected: { id: string; title: string }[];
  gap?: { id: string; title: string; summary: string | null };
  diagnosticSessionId: string | null; reassessmentSessionId: string | null;
  findings: {
    results?: { conceptId: string; title: string; score: number; passed: boolean }[]; why?: string; conclusion?: string; reason?: string;
    reassessmentScore?: number; reassessFailed?: boolean;
  };
}

export interface ProgressData {
  domain: Domain;
  states: Record<KnowledgeState, number>;
  masteryTrend: { week: string; averageScore: number; answers: number }[];
  retention: { checks: number; passed: number; passRate: number | null };
  gaps: { found: number; resolved: number; noGap: number; open: number };
  readinessHistory?: { examId: string; title: string; points: { day: string; readiness: number; mastery: number }[] }[];
  accuracyByType: { type: string; answered: number; correct: number; averageScore: number }[];
  writtenCriteria: { criterion: string; averageScore: number; answers: number }[];
  planAdherence: { plannedMinutes: number; doneMinutes: number; plannedSessions: number; doneSessions: number; missedSessions: number };
  insights: string[];
}

export const knowledgeApi = {
  scopes: (domain: Domain) => api.get<MapScope[]>('/api/knowledge-map/scopes', { params: { domain } }),
  map: (domain: Domain, scope: { kind: string; id: string }) =>
    api.get<KnowledgeMap>('/api/knowledge-map', {
      params: { domain, [scope.kind === 'SUBJECT' ? 'subjectId' : scope.kind === 'GOAL' ? 'goalId' : 'trackId']: scope.id },
    }),
  concept: (id: string) => api.get<ConceptDetail>(`/api/concepts/${id}`),
  pace: (id: string, body: { pace: PaceChoice; difficultyPreference?: string | null; explanationStyle?: string | null }) =>
    api.post<ConceptDetail>(`/api/concepts/${id}/pace`, body),
  addPrerequisite: (id: string, prerequisiteId: string, strength: string) =>
    api.post<{ prerequisites: ConceptPrereq[] }>(`/api/concepts/${id}/prerequisites`, { prerequisiteId, strength }),
  removePrerequisite: (id: string, pid: string) => api.delete<void>(`/api/concepts/${id}/prerequisites/${pid}`),
  confirmPrerequisite: (id: string, pid: string) => api.post<{ prerequisites: ConceptPrereq[] }>(`/api/concepts/${id}/prerequisites/${pid}/confirm`),
  diagnose: (conceptId: string) => api.post<GapView>('/api/gaps/diagnose', { conceptId }),
  gap: (id: string) => api.get<GapView>(`/api/gaps/${id}`),
  advanceGap: (id: string) => api.post<GapView>(`/api/gaps/${id}/answer`, {}),
  progress: (domain: Domain) => api.get<ProgressData>('/api/progress', { params: { domain } }),
};
