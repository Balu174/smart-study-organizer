import { createBrowserRouter, type RouteObject } from 'react-router';
import { AppShell } from './AppShell';
import { RedirectIfSignedIn, RequireAdmin, RequireAuth } from './guards';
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
              { path: 'college/setup', lazy: lazyPage(() => import('@/features/college/SetupPage')) },
              { path: 'college/subjects/:id', lazy: lazyPage(() => import('@/features/college/SubjectPage')) },
              { path: 'college/exams', lazy: lazyPage(() => import('@/features/college/ExamsPage')) },
              { path: 'college/exams/:id/plan', lazy: lazyPage(() => import('@/features/college/ExamPlanPage')) },
              { path: 'college/calendar', lazy: lazyPage(() => import('@/features/college/CalendarPage')) },
              { path: 'college/documents', lazy: lazyPage(() => import('@/features/college/DocumentsPage')) },
              { path: 'college/documents/:id/review', lazy: lazyPage(() => import('@/features/college/ReviewPage')) },
              { path: 'college/questions', lazy: lazyPage(() => import('@/features/college/QuestionsPage')) },
              { path: 'skills', lazy: lazyPage(() => import('@/features/skills/SkillsHomePage')) },
              { path: 'skills/explore', lazy: lazyPage(() => import('@/features/skills/ExplorePage')) },
              { path: 'skills/tracks/:id', lazy: lazyPage(() => import('@/features/skills/TrackPage')) },
              { path: 'skills/goals/new', lazy: lazyPage(() => import('@/features/skills/NewGoalPage')) },
              { path: 'skills/goals/:id', lazy: lazyPage(() => import('@/features/skills/GoalPage')) },
              { path: 'skills/projects/:id', lazy: lazyPage(() => import('@/features/skills/ProjectPage')) },
              { path: 'learn', lazy: lazyPage(() => import('@/features/studio/LearnHomePage')) },
              { path: 'learn/session/:sessionId', lazy: lazyPage(() => import('@/features/studio/SessionPage')) },
              { path: 'learn/:conceptId', lazy: lazyPage(() => import('@/features/studio/LessonPage')) },
              { path: 'learn/:conceptId/practice', lazy: lazyPage(() => import('@/features/studio/PracticeStartPage')) },
              { path: 'maps', lazy: lazyPage(() => import('@/features/maps/MapsPage')) },
              { path: 'maps/:journey', lazy: lazyPage(() => import('@/features/maps/MapsPage')) },
              { path: 'concepts/:id', lazy: lazyPage(() => import('@/features/maps/ConceptPage')) },
              { path: 'gaps/:id', lazy: lazyPage(() => import('@/features/maps/GapPage')) },
              { path: 'resources', lazy: lazyPage(() => import('@/features/resources/ResourcesPage')) },
              { path: 'rewards', lazy: lazyPage(() => import('@/features/rewards/RewardsPage')) },
              { element: <RequireAdmin />, children: [{ path: 'admin', lazy: lazyPage(() => import('@/features/admin/AdminPage')) }] },
              { path: 'progress', lazy: lazyPage(() => import('@/features/progress/ProgressPage')) },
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
