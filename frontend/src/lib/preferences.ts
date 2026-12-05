import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { endpoints } from './api/endpoints';
import { queryKeys } from './queryClient';
import type { Preferences } from './api/types';

export function usePreferences() {
  return useQuery({ queryKey: queryKeys.preferences, queryFn: endpoints.me.preferences });
}

/** Saves the whole preferences object; the dashboard is refreshed because suggestions depend on it. */
export function useSavePreferences() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (p: Preferences) => endpoints.me.updatePreferences(p),
    onSuccess: (saved) => {
      qc.setQueryData(queryKeys.preferences, saved);
      qc.invalidateQueries({ queryKey: queryKeys.dashboard });
    },
  });
}
