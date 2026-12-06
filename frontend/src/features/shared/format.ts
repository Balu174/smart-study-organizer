/** Small display helpers shared by the College and Skills pages. */

/** "SHORT_ANSWER" → "Short answer". */
export function humanize(value?: string | null): string {
  if (!value) return '';
  const s = value.replace(/_/g, ' ').toLowerCase();
  return s.charAt(0).toUpperCase() + s.slice(1);
}

const DAY_FMT = new Intl.DateTimeFormat('en-IN', { weekday: 'short', day: 'numeric', month: 'short' });
const LONG_FMT = new Intl.DateTimeFormat('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });

/** ISO date (yyyy-mm-dd) → "Mon, 7 Dec" (read as a calendar date, not shifted by time zone). */
export function formatDay(iso?: string | null): string {
  if (!iso) return '';
  const [y, m, d] = iso.split('-').map(Number);
  return DAY_FMT.format(new Date(y, m - 1, d));
}

/** A date (yyyy-mm-dd) or a timestamp → "7 Dec 2026". Timestamps are shown in the browser's time zone. */
export function formatDate(iso?: string | null): string {
  if (!iso) return '';
  if (iso.length > 10) return LONG_FMT.format(new Date(iso));
  const [y, m, d] = iso.split('-').map(Number);
  return LONG_FMT.format(new Date(y, m - 1, d));
}

export function minutesLabel(min: number): string {
  if (min < 60) return `${min} min`;
  const h = Math.floor(min / 60);
  const m = min % 60;
  return m ? `${h} h ${m} min` : `${h} h`;
}

/** Today's date as yyyy-mm-dd in the browser's time zone. */
export function todayIso(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export function addDaysIso(iso: string, days: number): string {
  const [y, m, d] = iso.split('-').map(Number);
  const x = new Date(y, m - 1, d + days);
  return `${x.getFullYear()}-${String(x.getMonth() + 1).padStart(2, '0')}-${String(x.getDate()).padStart(2, '0')}`;
}
