import { isRouteErrorResponse, Link, useRouteError } from 'react-router';
import { ErrorState } from '@/design-system/components';

/** Shown if a page crashes. Plain words, no stack trace; the details go to the browser console only. */
export function RouteError() {
  const error = useRouteError();
  if (isRouteErrorResponse(error) && error.status === 404) return <NotFoundPage />;
  console.error(error);
  return (
    <div className="page">
      <ErrorState title="This page ran into a problem" message="Reloading usually fixes it. Your saved work is safe."
        onRetry={() => window.location.reload()} />
    </div>
  );
}

export function NotFoundPage() {
  return (
    <div className="page state-box">
      <h1>Page not found</h1>
      <p>The page you are looking for does not exist or has moved.</p>
      <Link to="/app" className="btn btn-primary">Go to your dashboard</Link>
    </div>
  );
}
