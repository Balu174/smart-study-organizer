import type { ChatAction } from '@/lib/api/companion';

/** Where a suggested action button goes. Unknown actions get no button. */
export function actionPath(a: ChatAction): string | null {
  switch (a.action) {
    case 'OPEN_PAGE': return a.path ?? null;
    case 'OPEN_LESSON': return a.conceptId ? `/app/learn/${a.conceptId}` : null;
    case 'START_PRACTICE': return a.conceptId ? `/app/learn/${a.conceptId}/practice` : null;
    case 'START_GAP_DIAGNOSIS': return a.conceptId ? `/app/learn/${a.conceptId}/practice?mode=gap` : null;
    default: return null;
  }
}
