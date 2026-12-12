/**
 * 外观主题：自动（跟随系统）/ 浅色 / 深色 三态，偏好持久化在 `${storageKey}.theme`。
 *
 * 页面只认 `<html data-theme="light|dark">` 这一套：auto 时由这里按系统偏好算出实际明暗，
 * 所以样式里只需要一处暗色 token，不会出现「半黑」。data-theme 永远有值。
 */
import type { KV } from './storage.ts';

export type ThemeMode = 'auto' | 'light' | 'dark';
export type ThemeTone = 'light' | 'dark';

const MODES: readonly ThemeMode[] = ['auto', 'light', 'dark'];
export const THEME_LABELS: Readonly<Record<ThemeMode, string>> = {
  auto: '跟随系统',
  light: '浅色',
  dark: '深色',
};
const META_COLOR: Readonly<Record<ThemeTone, string>> = { light: '#eaf4fa', dark: '#06121a' };

export interface Theme {
  mode(): ThemeMode;
  tone(): ThemeTone;
  set(mode: ThemeMode): void;
  onChange(fn: () => void): void;
  destroy(): void;
}

export interface ThemeOptions {
  doc: Document;
  w: Window | null;
  kv: KV;
  storageKey: string;
}

export function createTheme(opts: ThemeOptions): Theme {
  const { doc, w, kv, storageKey } = opts;
  const key = `${storageKey}.theme`;
  let mode: ThemeMode = read();
  let tone: ThemeTone = 'light';
  const listeners = new Set<() => void>();

  function read(): ThemeMode {
    const raw = kv.get(key);
    return raw === 'light' || raw === 'dark' ? raw : 'auto';
  }

  function systemDark(): boolean {
    try {
      return w?.matchMedia?.('(prefers-color-scheme: dark)').matches ?? false;
    } catch {
      return false;
    }
  }

  function apply(): void {
    tone = mode === 'auto' ? (systemDark() ? 'dark' : 'light') : mode;
    const root = doc.documentElement;
    root.dataset.theme = tone;
    for (const meta of Array.from(doc.querySelectorAll<HTMLMetaElement>('meta[name="theme-color"]'))) {
      meta.content = META_COLOR[tone];
    }
  }

  function notify(): void {
    for (const fn of listeners) fn();
  }

  let media: MediaQueryList | null = null;
  function onSystem(): void {
    if (mode !== 'auto') return;
    apply();
    notify();
  }
  try {
    media = w?.matchMedia?.('(prefers-color-scheme: dark)') ?? null;
    media?.addEventListener?.('change', onSystem);
  } catch {
    media = null;
  }

  apply();

  return {
    mode: () => mode,
    tone: () => tone,
    set(next: ThemeMode) {
      if (!MODES.includes(next) || next === mode) return;
      mode = next;
      try {
        kv.set(key, mode);
      } catch {
        /* 存不了就只在本次会话生效 */
      }
      apply();
      notify();
    },
    onChange(fn) {
      listeners.add(fn);
    },
    destroy() {
      listeners.clear();
      media?.removeEventListener?.('change', onSystem);
    },
  };
}
