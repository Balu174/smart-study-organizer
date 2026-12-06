import type { ReactNode } from 'react';
import type { UseQueryResult } from '@tanstack/react-query';
import { AlertTriangle, FlaskConical, Hourglass, ShieldCheck, Upload, User } from 'lucide-react';
import { Badge, ErrorState, PageSkeleton } from '@/design-system/components';
import { errorMessage } from '@/lib/api/errors';
import type { Verification } from '@/lib/api/college';

/** Loading → skeleton, error → message with Retry, otherwise the content. */
export function Loadable<T>({ query, label, children }: { query: UseQueryResult<T>; label?: string; children: (data: T) => ReactNode }) {
  if (query.isPending) return <PageSkeleton label={label} />;
  if (query.isError) return <ErrorState message={errorMessage(query.error)} onRetry={() => query.refetch()} />;
  return <>{children(query.data)}</>;
}

/** "SAMPLE DATA" label for demo content: always shown in words, never only by colour. */
export function SampleBadge() {
  return <Badge tone="attention" icon={<FlaskConical aria-hidden="true" />}>SAMPLE DATA — not a real curriculum</Badge>;
}

/** Where academic information came from. */
export function SourceBadge({ status, sample, confirmations }: { status: Verification; sample?: boolean; confirmations?: number }) {
  if (sample) return <SampleBadge />;
  switch (status) {
    case 'OFFICIAL_VERIFIED':
      return <Badge tone="success" icon={<ShieldCheck aria-hidden="true" />}>Officially verified</Badge>;
    case 'AI_EXTRACTED_PENDING':
      return <Badge tone="attention" icon={<Hourglass aria-hidden="true" />}>Extracted — waiting for your check</Badge>;
    case 'OUTDATED':
      return <Badge tone="error" icon={<AlertTriangle aria-hidden="true" />}>Outdated</Badge>;
    default:
      return (
        <Badge tone="info" icon={confirmations ? <User aria-hidden="true" /> : <Upload aria-hidden="true" />}>
          Student contributed{confirmations ? ` — confirmed by ${confirmations}` : ''}
        </Badge>
      );
  }
}

/** A small "Back to …" link row shown above page titles. */
export function Crumb({ children }: { children: ReactNode }) {
  return <nav aria-label="Breadcrumb" className="crumb text-sm">{children}</nav>;
}
