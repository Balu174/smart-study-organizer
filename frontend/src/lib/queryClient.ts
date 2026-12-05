import { QueryClient } from '@tanstack/react-query';
import { ApiError } from './api/errors';

export function createQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: 30_000,
        refetchOnWindowFocus: false,
        // Retry only temporary failures (network / server), never "not allowed" or "not found".
        retry: (count, err) => count < 2 && (!(err instanceof ApiError) || err.status === 0 || err.status >= 500),
      },
      mutations: { retry: false },
    },
  });
}

export const queryKeys = {
  me: ['me'] as const,
  preferences: ['preferences'] as const,
  companion: ['companion-settings'] as const,
  dashboard: ['dashboard'] as const,
  systemStatus: ['system-status'] as const,
  comingLater: ['coming-later'] as const,
};
