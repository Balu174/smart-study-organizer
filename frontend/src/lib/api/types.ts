// TypeScript mirrors of the backend DTOs (see docs/API.md). Keep in step with the Java records.

export type PrimaryIntent = 'COLLEGE' | 'SKILLS' | 'BOTH';
export type ExplanationStyle = 'SIMPLE' | 'BALANCED' | 'DETAILED';
export type ThemePreference = 'LIGHT' | 'DARK' | 'SYSTEM';
export type TextScale = 'SM' | 'MD' | 'LG';
export type DayOfWeek = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY' | 'SUNDAY';
export const DAYS: DayOfWeek[] = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];

export interface User {
  id: string;
  email: string;
  displayName: string;
  role: 'STUDENT' | 'ADMIN';
  timezone: string;
  onboardingCompleted: boolean;
  primaryIntent: PrimaryIntent | null;
  mustChangePassword: boolean;
  createdAt: string;
}

export interface RegisterRequest {
  email: string;
  password: string;
  displayName: string;
  timezone: string;
  ageConfirmed18Plus: boolean;
  acceptPrivacyNotice: boolean;
}

export interface LoginRequest {
  email: string;
  password: string;
  rememberMe: boolean;
}

export interface Preferences {
  dailyStudyMinutes: number;
  weekdayMinutes: Partial<Record<DayOfWeek, number>> | null;
  restDays: DayOfWeek[];
  explanationStyle: ExplanationStyle;
  prefersVisuals: boolean;
  preferredLanguage: string;
  interests: string[];
  reducedMotion: boolean;
  theme: ThemePreference;
  serifLessons: boolean;
  textScale: TextScale;
  sectionBalance: number;
  skillsPaused: boolean;
  remindersEnabled: boolean;
  quietHours: { start: string | null; end: string | null } | null;
}

export interface OnboardingRequest {
  primaryIntent?: PrimaryIntent;
  dailyStudyMinutes?: number;
  explanationStyle?: ExplanationStyle;
  prefersVisuals?: boolean;
  interests?: string[];
  assistantName?: string;
}

export type Personality =
  | 'FRIENDLY_COMPANION'
  | 'PROFESSIONAL_TUTOR'
  | 'MOTIVATIONAL_COACH'
  | 'STRICT_SUPPORTIVE_MENTOR'
  | 'BEGINNER_FRIENDLY_TEACHER'
  | 'CURIOUS_EXPLORER';

export interface CompanionSettings {
  assistantName: string;
  avatarPreset: string;
  colorTheme: 'blue' | 'indigo' | 'teal' | 'sage' | 'amber' | 'rose';
  personality: Personality;
  communicationStyle: { length: 'CONCISE' | 'BALANCED' | 'DETAILED'; tone: 'CASUAL' | 'NEUTRAL' | 'FORMAL'; emoji: boolean };
  position: 'BOTTOM_RIGHT' | 'BOTTOM_LEFT' | 'SIDE_PANEL';
  visible: boolean;
}

export interface Action {
  type: string;
  path: string;
}

export interface LaneItem {
  ref: string;
  section: 'COLLEGE' | 'SKILLS';
  title: string;
  reason: string;
  estimatedMinutes: number | null;
  action: Action;
}

export interface Dashboard {
  displayName: string;
  onboardingCompleted: boolean;
  primaryIntent: PrimaryIntent | null;
  nextUp: { ref: string; title: string; reason: string; estimatedMinutes: number | null; action: Action } | null;
  lanes: { MUST: LaneItem[]; SHOULD: LaneItem[]; EXPLORE: LaneItem[] };
  progress: {
    college: { hasAcademicProfile: boolean; nextExam: string | null; readiness: number | null; conceptsDemonstrated: number };
    skills: {
      activeGoals: number;
      activeGoal: string | null;
      percentComplete: number | null;
      projectedCompletion: string | null;
      conceptsDemonstrated: number;
    };
  };
  upcoming: { date: string; title: string; type: string; verificationStatus: string }[];
  streak: { current: number; longest: number };
  xpToday: number;
}

export type ServiceState = 'UP' | 'DOWN' | 'NOT_CONFIGURED' | 'DEGRADED' | string;

export interface SystemStatus {
  database: { status: ServiceState; version?: string; latestMigration?: string };
  ai: { status: ServiceState; provider?: string; modelPrimary?: string; modelFast?: string };
  codeRunner: { status: ServiceState; type?: string };
  storage: { status: ServiceState };
  demoData: boolean;
  details?: { poolActive?: number; poolIdle?: number; poolTotal?: number; seededTracks?: number; users?: number };
}

export interface ComingLaterItem {
  area: string;
  title: string;
  description: string;
  buildsOn: string[];
}
