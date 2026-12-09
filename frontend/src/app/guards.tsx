import { Navigate, Outlet, useLocation } from 'react-router';
import { useMe } from '@/lib/auth';
import { ErrorState, PageSkeleton } from '@/design-system/components';
import ForcedPasswordChange from './ForcedPasswordChange';

/** Only signed-in users get past this. New users are sent to onboarding first. */
export function RequireAuth() {
  const { data: user, isPending, isError, refetch } = useMe();
  const location = useLocation();
  if (isPending) return <PageSkeleton label="Checking your session…" />;
  if (isError) return <ErrorState message="We could not check your session." onRetry={() => refetch()} />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  // A temporary password set by an admin (R-05) must be replaced before anything else.
  if (user.mustChangePassword) return <ForcedPasswordChange />;
  if (!user.onboardingCompleted && location.pathname !== '/app/onboarding') {
    return <Navigate to="/app/onboarding" replace />;
  }
  return <Outlet />;
}

/** Signed-in users who open /login or /register go straight to the app. */
export function RedirectIfSignedIn() {
  const { data: user, isPending } = useMe();
  if (isPending) return <PageSkeleton />;
  if (user) return <Navigate to="/app" replace />;
  return <Outlet />;
}

export function RequireAdmin() {
  const { data: user } = useMe();
  if (user?.role !== 'ADMIN') return <Navigate to="/app" replace />;
  return <Outlet />;
}
