import { useEffect } from 'react';
import type { Preferences } from './api/types';

type Appearance = Pick<Preferences, 'theme' | 'textScale' | 'reducedMotion' | 'serifLessons'>;
const STORAGE_KEY = 'ss-appearance';

function systemDark() {
  return typeof window !== 'undefined' && window.matchMedia?.('(prefers-color-scheme: dark)').matches;
}

/** Applies theme, text size and motion settings to <html>. Cached locally so the first paint is right. */
export function applyAppearance(a: Partial<Appearance>) {
  const root = document.documentElement;
  const theme = a.theme ?? 'SYSTEM';
  const dark = theme === 'DARK' || (theme === 'SYSTEM' && systemDark());
  root.dataset.theme = dark ? 'dark' : 'light';
  root.dataset.textScale = a.textScale ?? 'MD';
  root.dataset.reducedMotion = String(Boolean(a.reducedMotion));
  root.classList.toggle('serif-lessons', Boolean(a.serifLessons));
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(a));
  } catch {
    /* private mode: ignore */
  }
}

export function applyCachedAppearance() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    applyAppearance(raw ? (JSON.parse(raw) as Partial<Appearance>) : {});
  } catch {
    applyAppearance({});
  }
}

/** Keeps the page in step with saved preferences (and with the OS setting when theme = SYSTEM). */
export function useAppearance(prefs: Preferences | undefined) {
  useEffect(() => {
    if (!prefs) return;
    applyAppearance(prefs);
    if (prefs.theme !== 'SYSTEM' || !window.matchMedia) return;
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const onChange = () => applyAppearance(prefs);
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, [prefs]);
}
