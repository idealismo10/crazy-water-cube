/**
 * 开发者模式（v3.2.0 起）—— 本机调试用，不影响正式玩法。
 *
 * 解锁：在「存档导入」文本框里输入魔法码 `JWC1.DEV-2048`（不是有效存档码，不会覆盖存档）。
 * 解锁后游戏界面出现「开发者模式」开关；是否解锁 / 是否开启都记在
 * `${storageKey}.dev`（第 7 个 key，只给开发者模式用）：
 *   - key 不存在 = 没解锁，开关不显示；
 *   - 'on' / 'off' = 已解锁，开关一直显示，值就是开关状态。
 * 开发者记录不进存档码，也不改主题 / 声音 / 版本记录与游戏存档语义。
 *
 * 这里只有纯逻辑（key、魔法码、状态读写、工具面板的契约）；界面在 components/DevPanel.tsx。
 */
import type { KV } from './storage.ts';

export const DEV_SAVE_CODE = 'JWC1.DEV-2048';

export function devKey(storageKey: string): string {
  return `${storageKey}.dev`;
}

export interface DevMode {
  readonly unlocked: boolean;
  readonly enabled: boolean;
}

/** 导入框里输入的是不是开发者魔法码（大小写不敏感，前后空白忽略） */
export function isDevSaveCode(text: string): boolean {
  return text.trim().toUpperCase() === DEV_SAVE_CODE.toUpperCase();
}

export function readDevMode(kv: KV, storageKey: string): DevMode {
  let raw: string | null = null;
  try {
    raw = kv.get(devKey(storageKey));
  } catch {
    raw = null;
  }
  if (raw === null) return { unlocked: false, enabled: false };
  return { unlocked: true, enabled: raw !== 'off' };
}

export function writeDevMode(kv: KV, storageKey: string, mode: DevMode): void {
  try {
    if (!mode.unlocked) {
      kv.remove(devKey(storageKey));
      return;
    }
    kv.set(devKey(storageKey), mode.enabled ? 'on' : 'off');
  } catch {
    /* 存不了就只在本次会话里记着 */
  }
}

export interface DevStatus {
  score: number;
  best: number;
  collected: number;
  total: number;
  tiles: number;
  won: boolean;
  trueWon: boolean;
  buffs: number;
}

export interface DevActions {
  collectAll(): string;
  clearCodex(): string;
  setBest(value: number): string;
  setScore(value: number): string;
  clearBoard(): string;
  fillRandom(): string;
  addEntry(entryId: string): string;
  addMyth(): string;
  addJiYingYing(): string;
  setWon(value: boolean): string;
  setTrueWon(value: boolean): string;
  clearBuffs(): string;
}
