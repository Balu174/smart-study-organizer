import { api } from './client';
import { ApiError } from './errors';
import type {
  CompanionSettings, ComingLaterItem, Dashboard, LoginRequest, OnboardingRequest, Preferences, RegisterRequest,
  SystemStatus, User,
} from './types';

/** All backend calls in one place, so pages never build URLs by hand. */
export const endpoints = {
  auth: {
    /** The signed-in user, or null when nobody is signed in. */
    me: async (): Promise<User | null> => {
      try {
        return await api.get<User>('/api/auth/me');
      } catch (e) {
        if (e instanceof ApiError && e.status === 401) return null;
        throw e;
      }
    },
    register: (body: RegisterRequest) => api.post<User>('/api/auth/register', body),
    login: (body: LoginRequest) => api.post<User>('/api/auth/login', body),
    logout: () => api.post<void>('/api/auth/logout'),
  },
  me: {
    profile: () => api.get<User>('/api/me/profile'),
    updateProfile: (body: { displayName: string; timezone: string }) => api.put<User>('/api/me/profile', body),
    preferences: () => api.get<Preferences>('/api/me/preferences'),
    updatePreferences: (body: Preferences) => api.put<Preferences>('/api/me/preferences', body),
    onboarding: (body: OnboardingRequest) => api.post<User>('/api/me/onboarding', body),
    changePassword: (body: { currentPassword: string; newPassword: string }) => api.post<void>('/api/me/password', body),
  },
  companion: {
    settings: () => api.get<CompanionSettings>('/api/companion/settings'),
    updateSettings: (body: CompanionSettings) => api.put<CompanionSettings>('/api/companion/settings', body),
  },
  dashboard: () => api.get<Dashboard>('/api/dashboard'),
  system: {
    status: () => api.get<SystemStatus>('/api/system/status'),
    comingLater: () => api.get<ComingLaterItem[]>('/api/system/coming-later'),
  },
};
