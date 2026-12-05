import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { QueryClientProvider } from '@tanstack/react-query';
import { RouterProvider } from 'react-router';
import '@fontsource/inter/latin-400.css';
import '@fontsource/inter/latin-500.css';
import '@fontsource/inter/latin-600.css';
import './design-system/tokens.css';
import './design-system/global.css';
import './design-system/components/components.css';
import { createQueryClient, queryKeys } from './lib/queryClient';
import { createRouter } from './app/router';
import { applyCachedAppearance } from './lib/theme';
import { setUnauthenticatedHandler } from './lib/api/client';

applyCachedAppearance();
const queryClient = createQueryClient();
// When the session expires, forget the user; the route guard then shows the sign-in page.
setUnauthenticatedHandler(() => {
  if (queryClient.getQueryData(queryKeys.me)) queryClient.setQueryData(queryKeys.me, null);
});
const router = createRouter();

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <RouterProvider router={router} />
    </QueryClientProvider>
  </StrictMode>,
);
