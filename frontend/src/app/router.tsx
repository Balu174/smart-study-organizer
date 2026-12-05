import { createBrowserRouter, type RouteObject } from 'react-router';
import { AppShell } from './AppShell';
import { RedirectIfSignedIn, RequireAuth } from './guards';
import { NotFoundPage, RouteError } from './RouteError';
import { PageSkeleton } from '@/design-system/components';

// Pages are loaded on demand (code splitting) so the first download stays small.
const lazyPage = (load: () => Promise<{ default: React.ComponentType }>) => async () => ({ Component: (await load()).default });

export const routes: RouteObject[] = [
  {
    errorElement: <RouteError />,
    // Shown for the split second while the first page's code downloads.
    hydrateFallbackElement: <PageSkeleton />,
    children: [
      { path: '/', lazy: lazyPage(() => import('@/features/public/LandingPage')) },
      {
        element: <RedirectIfSignedIn />,
        children: [
          { path: '/login', lazy: lazyPage(() => import('@/features/auth/LoginPage')) },
          { path: '/register', lazy: lazyPage(() => import('@/features/auth/RegisterPage')) },
        ],
      },
      { path: '/privacy', lazy: lazyPage(() => import('@/features/public/PrivacyPage')) },
      {
        path: '/app',
        element: <RequireAuth />,
        children: [
          { path: 'onboarding', lazy: lazyPage(() => import('@/features/onboarding/OnboardingPage')) },
          {
            element: <AppShell />,
            children: [
              { index: true, lazy: lazyPage(() => import('@/features/dashboard/DashboardPage')) },
              { path: 'college', lazy: lazyPage(() => import('@/features/college/CollegeHomePage')) },
              { path: 'skills', lazy: lazyPage(() => import('@/features/skills/SkillsHomePage')) },
              { path: 'settings', lazy: lazyPage(() => import('@/features/settings/SettingsPage')) },
              { path: 'help', lazy: lazyPage(() => import('@/features/system/HelpPage')) },
              { path: 'coming-later', lazy: lazyPage(() => import('@/features/system/ComingLaterPage')) },
              { path: '*', element: <NotFoundPage /> },
            ],
          },
        ],
      },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
];

export const createRouter = () => createBrowserRouter(routes);
