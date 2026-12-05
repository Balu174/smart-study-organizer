import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { endpoints } from './api/endpoints';
import { queryKeys } from './queryClient';
import type { LoginRequest, RegisterRequest, User } from './api/types';

export function useMe() {
  return useQuery({ queryKey: queryKeys.me, queryFn: endpoints.auth.me, staleTime: 5 * 60_000 });
}

/** After login/register the old (anonymous) cache must not leak into the new session. */
function useStartSession() {
  const qc = useQueryClient();
  return (user: User) => {
    qc.clear();
    qc.setQueryData(queryKeys.me, user);
  };
}

export function useLogin() {
  const start = useStartSession();
  return useMutation({ mutationFn: (body: LoginRequest) => endpoints.auth.login(body), onSuccess: start });
}

export function useRegister() {
  const start = useStartSession();
  return useMutation({ mutationFn: (body: RegisterRequest) => endpoints.auth.register(body), onSuccess: start });
}

export function useLogout() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: endpoints.auth.logout,
    onSettled: () => {
      qc.clear();
      qc.setQueryData(queryKeys.me, null);
    },
  });
}

/** The browser's timezone, e.g. "Asia/Kolkata". Falls back to the app default. */
export function detectTimezone(): string {
  try {
    return Intl.DateTimeFormat().resolvedOptions().timeZone || 'Asia/Kolkata';
  } catch {
    return 'Asia/Kolkata';
  }
}

/** Every IANA timezone the browser knows, for the timezone pickers. */
export function timezoneOptions(current?: string): { value: string; label: string }[] {
  let zones: string[];
  try {
    zones = (Intl as unknown as { supportedValuesOf?: (k: string) => string[] }).supportedValuesOf?.('timeZone') ?? [];
  } catch {
    zones = [];
  }
  const all = new Set([...zones, 'Asia/Kolkata', 'UTC', ...(current ? [current] : [])]);
  return [...all].sort().map((z) => ({ value: z, label: z.replace(/_/g, ' ') }));
}
