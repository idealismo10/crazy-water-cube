/**
 * 应用控制器：不依赖 React，负责状态 / 历史 / 移动管线 / 收集 / 弹层优先级 / 存档 / 偏好。
 *
 * React 组件只做两件事：用 useSyncExternalStore 读这里的快照、调这里的方法。
 * 玩法一律走 game/engine.ts 的 move()，UI 不自己实现合并规则，也不在组件里改 GameState。
 */
import {
  DEFAULT_CONFIG,
  allEntries,
  entryById,
  mythEntries,
  type GameConfig,
} from '../game/config.ts';
import { RARITIES, drawCodexEntry, entryText, type CodexEntry } from '../game/codex.ts';
import { buffMultiplier } from '../game/buffs.ts';
import { specialProduct } from '../game/recipes.ts';
import { loreOf } from '../game/lore.ts';
import {
  canMove,
  cloneState,
  createGame,
  deserialize,
  move as applyMove,
  needsLegacyMythMigration,
  serialize,
  type Direction,
  type GameState,
  type MoveResult,
} from '../game/engine.ts';
import {
  ABOUT_TEXT,
  GAME_NAME,
  GAME_VERSION,
  LEGACY_VERSION,
  REPO_LINKS,
  VERSION_NOTES,
} from '../game/meta.ts';
import { createKV, type KV } from './storage.ts';
import { createAudio, type AudioEngine } from './audio.ts';
import {
  decodeSaveBundle,
  encodeSaveBundle,
  readSaveBundle,
  summarizeSaveBundle,
  writeSaveBundle,
} from './save-transfer.ts';
import {
  isDevSaveCode,
  readDevMode,
  writeDevMode,
  type DevActions,
  type DevMode,
  type DevStatus,
} from './dev.ts';
import {
  detectVersionChange,
  hasLegacyData,
  readSeenVersion,
  versionChangeText,
  writeSeenVersion,
  type VersionChange,
} from './version.ts';
import { createTheme, type Theme, type ThemeMode, type ThemeTone } from './theme.ts';
import { cancelTimer, later } from './timers.ts';

export interface AppOptions {
  config?: GameConfig;
  storage?: KV;
  rng?: () => number;
}

/** 图鉴计数：词条 id → 抽到 / 触发次数 */
export type CodexCounts = Record<string, number>;
export type SheetTab = 'chain' | 'codex';

export interface AppApi {
  readonly state: GameState;
  readonly best: number;
  readonly codex: Readonly<CodexCounts>;
  move(dir: Direction): void;
  restart(): void;
  undo(): void;
  openGuide(tab?: SheetTab): void;
  openAbout(): void;
  destroy(): void;
}

/* ------------------------------------------------------------------ */
/* 快照里给 React 用的视图模型                                          */
/* ------------------------------------------------------------------ */

export type DialogKind =
  | 'win'
  | 'truewin'
  | 'myth'
  | 'over'
  | 'confirm'
  | 'lore'
  | 'about'
  | 'update'
  | 'save'
  | 'export'
  | 'import'
  | 'imported'
  | 'dev'
  | 'dev-unlocked'
  | 'settings';

export interface DialogAction {
  label: string;
  primary?: boolean;
  action?: () => void;
  /** 有 href 时渲染成链接（新窗口打开），用于「关于」里的仓库地址 */
  href?: string;
}

export interface DialogView {
  /** 每次 show 递增：React 用它判断内容换没换 */
  seq: number;
  kind: DialogKind;
  eyebrow: string;
  title: string;
  text: string;
  stats?: { label: string; value: string }[];
  actions: DialogAction[];
  /** 结算类：全屏过场 + 礼花 */
  fullscreen?: boolean;
  burst?: boolean;
  /** Esc / 点遮罩关不掉，必须点按钮（通关类 / 版本更新） */
  dismissible?: boolean;
  /** 打开时焦点落在第一个按钮（而不是主按钮） */
  focusFirst?: boolean;
  /** 正文里的普通链接（「关于」的两个仓库入口） */
  links?: { label: string; url: string }[];
}

/** 棋盘上的一枚方块：key 跨渲染稳定，cell 变化时靠 CSS transition 滑动 */
export interface TileView {
  key: string;
  rank: number;
  variant?: string;
  cell: number;
  /** born = 合并结果先透明占位；pop = 滑到位后弹出；spawn = 新方块出现 */
  phase: 'idle' | 'born' | 'pop' | 'spawn';
}

export interface FxView {
  id: number;
  kind: 'float' | 'ring' | 'spark' | 'heart';
  cell: number;
  text?: string;
  boost?: boolean;
  /** 粒子随机量：按 id 确定性生成，React 不需要每次重算 */
  seed: number;
  /** ring / spark 的强度：0 普通，1 特殊产物，2 传奇 */
  level?: number;
}

export interface Snapshot {
  config: GameConfig;
  state: GameState;
  best: number;
  codex: Readonly<CodexCounts>;
  collected: number;
  total: number;
  /** 本次会话里最近收录的词条 id（新的在前）；只给开场仪表盘看，不进存档 */
  recent: readonly string[];
  tiles: readonly TileView[];
  fx: readonly FxView[];
  /** 每次无效移动 +1：棋盘抖动 */
  nudge: number;
  scoreBump: number;
  bestBump: number;
  busy: boolean;
  canUndo: boolean;
  introOpen: boolean;
  hasSave: boolean;
  guideOpen: boolean;
  guideTab: SheetTab;
  dialog: DialogView | null;
  theme: ThemeMode;
  tone: ThemeTone;
  sound: boolean;
  dev: DevMode;
  live: string;
  importedPending: boolean;
}

export interface Controller {
  readonly config: GameConfig;
  readonly state: GameState;
  readonly best: number;
  readonly codex: Readonly<CodexCounts>;
  getSnapshot(): Snapshot;
  subscribe(listener: () => void): () => void;
  /** 棋盘现在能不能接受滑动（开场 / 弹层 / 图鉴打开时不能） */
  inputEnabled(): boolean;
  input(dir: Direction): void;
  /** 立刻重开一局（不确认） */
  restart(): void;
  /** 走「要清空这一局吗？」确认后重开 */
  requestNewGame(): void;
  undo(): void;
  enterGame(after?: () => void): void;
  openGuide(tab?: SheetTab): void;
  closeGuide(): void;
  openAbout(): void;
  openSettings(): void;
  openSaveMenu(): void;
  closeDialog(): void;
  runAction(action: DialogAction): void;
  exportCode(): string;
  importCode(text: string): { ok: boolean; error?: string };
  setTheme(mode: ThemeMode): void;
  setSound(on: boolean): void;
  setDevEnabled(on: boolean): void;
  openDevPanel(): void;
  devStatus(): DevStatus;
  devActions(): DevActions;
  /** 方块弹出 / 出现动画播完后回到静止态 */
  clearPhase(key: string): void;
  destroy(): void;
}

/** 与 CSS 里的过渡时长保持一致 */
const SLIDE_MS = 120;
const FLOAT_MS = 1100;
const RING_MS = 620;
const SPARK_MS = 900;
const HEART_MS = 1400;

const KEY_MAP: Record<string, Direction | undefined> = {
  ArrowUp: 'up',
  ArrowDown: 'down',
  ArrowLeft: 'left',
  ArrowRight: 'right',
  w: 'up',
  W: 'up',
  a: 'left',
  A: 'left',
  s: 'down',
  S: 'down',
  d: 'right',
  D: 'right',
};

export function createController(root: HTMLElement, options: AppOptions = {}): Controller {
  const doc = root.ownerDocument;
  const w = doc.defaultView;
  const config = options.config ?? DEFAULT_CONFIG;
  const kv = options.storage ?? createKV(w);
  const rng = options.rng ?? Math.random;
  const audio: AudioEngine = createAudio({ w, kv, storageKey: config.storageKey });
  const theme: Theme = createTheme({ doc, w, kv, storageKey: config.storageKey });
  const entries = allEntries(config);
  const key = config.storageKey;

  /* ---------------- 状态 ---------------- */
  const history: GameState[] = [];
  let state: GameState;
  let best = readBest();
  const codexCounts: CodexCounts = readCodex();
  let codexSnap: CodexCounts = { ...codexCounts };
  const recent: string[] = [];
  let busy = false;
  let queued: Direction | null = null;
  let pending: (() => void) | null = null;
  let moveTimer: number | null = null;
  let destroyed = false;
  /** 开场界面期间发现读档是死局：等玩家点「继续游戏」后再弹结束层 */
  let pendingGameOver = false;
  /** 本次死局是否已经播过失败音效（同一死局不重复播；重开 / 撤销后复位） */
  let overAnnounced = false;
  /** 刚导入存档：在重新载入前冻结回写，避免旧的内存棋局把导入档覆盖掉 */
  let importedPending = false;
  /** 开发者模式：解锁 / 开关状态存 jun2048.dev（第 7 个 key，只给调试用，不进存档码） */
  let devMode: DevMode = readDevMode(kv, key);
  let introOpen = true;
  let hasSave = false;
  let guideOpen = false;
  let guideTab: SheetTab = 'chain';
  let dialog: DialogView | null = null;
  let dialogAfter: (() => void) | null = null;
  let dialogSeq = 0;
  let live = '';
  let nudge = 0;
  let scoreBump = 0;
  let bestBump = 0;
  let views = new Map<number, TileView>();
  let gen = 0;
  let fx: FxView[] = [];
  let fxSeq = 0;
  const fxTimers = new Set<number>();
  /**
   * 进入游戏时要弹的版本更新（启动时只读推导，不写存档）：
   * 老玩家升级 / 换版本后第一次进入游戏弹一次，只显示版本号变动。
   */
  const seenVersion = readSeenVersion(kv, key);
  let pendingUpdate: VersionChange | null = detectVersionChange(
    kv,
    key,
    GAME_VERSION,
    LEGACY_VERSION,
  );
  // 全新玩家（没有版本记录、也没有任何旧存档）：启动就记下当前版本，
  // 免得这一局在初始化时写入的 jun2048 让自己下次被误认成「从 2.2.2 升级上来的老玩家」
  if (seenVersion === null && !hasLegacyData(kv, key)) {
    writeSeenVersion(kv, key, GAME_VERSION);
  }

  /* ---------------- 快照 ---------------- */
  const listeners = new Set<() => void>();
  let snapshot: Snapshot;

  function collectedCount(): number {
    return entries.filter((entry) => (codexCounts[entry.id] ?? 0) > 0).length;
  }

  /** v4.1.0 规则一：图鉴里已收录的词条 id（抽取时降权；不进存档） */
  function collectedIds(): Set<string> {
    const ids = new Set<string>();
    for (const [id, count] of Object.entries(codexCounts)) if (count > 0) ids.add(id);
    return ids;
  }

  function build(): Snapshot {
    return {
      config,
      state,
      best,
      codex: codexSnap,
      collected: collectedCount(),
      total: entries.length,
      recent: [...recent],
      tiles: [...views.values()],
      fx: [...fx],
      nudge,
      scoreBump,
      bestBump,
      busy,
      canUndo: history.length > 0,
      introOpen,
      hasSave,
      guideOpen,
      guideTab,
      dialog,
      theme: theme.mode(),
      tone: theme.tone(),
      sound: audio.enabled,
      dev: devMode,
      live,
      importedPending,
    };
  }

  function emit(): void {
    if (destroyed) return;
    snapshot = build();
    for (const listener of listeners) listener();
  }

  function announce(text: string): void {
    live = text;
  }

  /* ---------------- 存档 ---------------- */
  function readBest(): number {
    const raw = kv.get(`${key}.best`);
    const value = raw ? Number(raw) : 0;
    return Number.isFinite(value) && value > 0 ? Math.floor(value) : 0;
  }

  function writeBest(): void {
    if (best > 0) kv.set(`${key}.best`, String(best));
  }

  function readCodex(): CodexCounts {
    const raw = kv.get(`${key}.codex`);
    const out: CodexCounts = {};
    if (!raw) return out;
    try {
      const parsed: unknown = JSON.parse(raw);
      if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) return out;
      for (const [id, count] of Object.entries(parsed as Record<string, unknown>)) {
        if (typeof count === 'number' && Number.isFinite(count) && count > 0) {
          // 只保留池子/特殊产物表里还存在的 id，换池子不会污染图鉴
          if (entryById(config, id)) out[id] = Math.floor(count);
        }
      }
    } catch {
      /* 坏档当作空图鉴 */
    }
    return out;
  }

  function writeCodex(): void {
    try {
      kv.set(`${key}.codex`, JSON.stringify(codexCounts));
    } catch {
      /* 存不了就只在本次会话里记着 */
    }
    codexSnap = { ...codexCounts };
  }

  function loadState(): { state: GameState; migrated: boolean } | null {
    const raw = kv.get(key);
    if (!raw) return null;
    try {
      const parsed: unknown = JSON.parse(raw);
      // v3.0.2 旧档迁移：rank 6 上误标的 4 条旧传奇会在 deserialize 里随机换成正确传奇；
      // 这里先判断是否需要回写，避免每次刷新都重新随机一次。
      const migrated = needsLegacyMythMigration(parsed, config);
      const loaded = deserialize(parsed, config, rng);
      return loaded ? { state: loaded, migrated } : null;
    } catch {
      return null;
    }
  }

  function save(): void {
    // 刚导入存档、还没重新载入时，不要用旧的内存棋局覆盖导入档
    if (importedPending) return;
    try {
      kv.set(key, JSON.stringify(serialize(state, config)));
    } catch {
      /* 存档失败不影响继续玩 */
    }
    writeBest();
  }

  /* ---------------- 棋盘视图 ---------------- */
  function paintAll(): void {
    gen += 1;
    views = new Map();
    state.cells.forEach((tile, cell) => {
      if (tile) views.set(tile.id, viewOf(tile.id, tile.rank, tile.variant, cell, 'idle'));
    });
  }

  function viewOf(
    id: number,
    rank: number,
    variant: string | undefined,
    cell: number,
    phase: TileView['phase'],
  ): TileView {
    return { key: `${gen}:${id}`, rank, variant, cell, phase };
  }

  function addFx(item: Omit<FxView, 'id' | 'seed'>, ms: number): void {
    const id = ++fxSeq;
    fx = [...fx, { ...item, id, seed: id }];
    const timer = later(w, () => {
      fxTimers.delete(timer);
      fx = fx.filter((entry) => entry.id !== id);
      emit();
    }, ms);
    fxTimers.add(timer);
  }

  function clearPhase(viewKey: string): void {
    for (const view of views.values()) {
      if (view.key !== viewKey || view.phase === 'idle') continue;
      view.phase = 'idle';
      emit();
      return;
    }
  }

  /* ---------------- 分数 ---------------- */
  function updateScores(animate: boolean): void {
    if (state.score > best) {
      best = state.score;
      writeBest();
      bestBump += 1;
    }
    if (animate) scoreBump += 1;
  }

  /* ---------------- 弹层 ---------------- */
  function dialogOpen(): boolean {
    return dialog !== null || guideOpen;
  }

  function showDialog(view: Omit<DialogView, 'seq'>, onClose?: () => void): void {
    dialogSeq += 1;
    dialog = { ...view, seq: dialogSeq };
    dialogAfter = onClose ?? null;
    emit();
  }

  function closeDialog(): void {
    if (dialog === null) return;
    dialog = null;
    const after = dialogAfter;
    dialogAfter = null;
    emit();
    // 关闭后回调放在最后：如果它又打开一个弹层，直接换内容
    if (after) after();
  }

  function runAction(action: DialogAction): void {
    closeDialog();
    action.action?.();
  }

  /**
   * 结束层的弹层优先级最低，但失败判定不能因此被吞掉：
   * 解释卡 / 通关层关闭后再补弹结束层；如果它同时开了图鉴，结束层会盖在抽屉上面，
   * 关掉结束层还能继续看图鉴。
   */
  function scheduleGameOverAfterClose(): void {
    later(w, () => {
      if (destroyed || !state.over) return;
      if (dialog !== null || introOpen) return;
      // 这里不是「读档死局」，本局刚走完最后一步，历史里通常还能撤销
      openGameOver();
    }, 0);
  }

  function openFakeWin(deferOver = false): void {
    const tail =
      config.codex === undefined
        ? '还想再冲就继续玩。'
        : '但这真的是通关吗？从这一步起，每次词条合成都随机刷出一条词条，收进图鉴——剩下的，交给你自己探索。';
    showDialog(
      {
        kind: 'win',
        eyebrow: '通关 · ？',
        title: '真通关了吗？',
        text: `你合出了 OLD FIVE，本局 ${state.moves} 步、得分 ${state.score}。${tail}`,
        stats: [
          { label: '得分', value: String(state.score) },
          { label: '步数', value: String(state.moves) },
        ],
        actions: [
          { label: '继续合成', primary: true },
          ...(config.codex !== undefined ? [{ label: '看图鉴', action: () => openGuide('codex') }] : []),
          { label: '再来一局', action: () => startNew() },
        ],
        fullscreen: true,
        burst: true,
        dismissible: false,
      },
      deferOver ? scheduleGameOverAfterClose : undefined,
    );
  }

  function openTrueWin(deferOver = false): void {
    showDialog(
      {
        kind: 'truewin',
        eyebrow: '真通关 · 记赢赢',
        title: '真·通关！',
        text: `「记」与「赢²」相撞，合出了记赢赢——这才是真通关！本局 ${state.moves} 步、得分 ${state.score}。记赢赢·长赢已生效：本局得分永久 ×2。继续收集全部词条吧。`,
        stats: [
          { label: '得分', value: String(state.score) },
          { label: '步数', value: String(state.moves) },
        ],
        actions: [
          { label: '继续合成', primary: true },
          { label: '看图鉴', action: () => openGuide('codex') },
          { label: '再来一局', action: () => startNew() },
        ],
        fullscreen: true,
        burst: true,
        dismissible: false,
      },
      deferOver ? scheduleGameOverAfterClose : undefined,
    );
  }

  /** 首次收录词条 / 首次触发特殊合成：弹解释卡（文案在 game/lore.ts） */
  function openLore(entry: CodexEntry, deferOver = false): void {
    const special = specialProduct(entry.id);
    const stats = [
      { label: '已收录', value: String(collectedCount()) },
      { label: '得分', value: String(state.score) },
    ];
    if (special) {
      const buff = special.buff;
      stats.push({
        label: '增益',
        value: `×${buff.mult} · ${buff.moves < 0 ? '永久' : `${buff.moves}步`}`,
      });
    }
    showDialog(
      {
        kind: 'lore',
        eyebrow: special ? '特殊合成 · 首次触发' : `图鉴收录 · ${RARITIES[entry.rarity].label}`,
        title: entryText(entry),
        text: loreOf(entry.id),
        stats,
        actions: [
          { label: '继续合成', primary: true },
          { label: '查看图鉴', action: () => openGuide('codex') },
        ],
        burst: true,
      },
      deferOver ? scheduleGameOverAfterClose : undefined,
    );
  }

  /** v3.0：抽到传奇——全屏直接放大词条名，配金虹标题 + 大礼花（用户要求「体现震撼」） */
  function openMythReveal(entry: CodexEntry, after?: () => void): void {
    showDialog(
      {
        kind: 'myth',
        eyebrow: '传奇 · 现世',
        title: entryText(entry),
        text: loreOf(entry.id),
        stats: [
          { label: '图鉴收录', value: `×${codexCounts[entry.id] ?? 1}` },
          { label: '得分', value: String(state.score) },
        ],
        actions: [
          { label: '继续合成', primary: true },
          { label: '查看图鉴', action: () => openGuide('codex') },
        ],
        fullscreen: true,
        burst: true,
        dismissible: false,
      },
      after,
    );
  }

  function openGameOver(fromRestore = false): void {
    // 失败音效每个死局只播一次：被解释卡 / 通关层挡住后补弹结束层时不再重复
    if (!overAnnounced) {
      overAnnounced = true;
      audio.play('over');
    }
    const actions: DialogAction[] = [{ label: '再来一局', primary: true, action: () => startNew() }];
    if (!fromRestore && history.length > 0) actions.unshift({ label: '撤销一步', action: () => undo() });
    showDialog({
      kind: 'over',
      eyebrow: '本局结束',
      title: '无处可合了',
      text: `本局 ${state.moves} 步，得分 ${state.score} · 最高 ${best}。图鉴收录会在下一局继续累积。`,
      stats: [
        { label: '本局得分', value: String(state.score) },
        { label: '最高分', value: String(best) },
      ],
      actions,
      fullscreen: true,
    });
  }

  /* ---------------- 存档导出 / 导入 ---------------- */
  function reloadPage(): void {
    try {
      w?.location.reload();
    } catch {
      /* 某些内嵌浏览器不允许 reload；用户可以手动关掉页面再打开 */
    }
  }

  function openDevUnlockedNotice(): void {
    showDialog({
      kind: 'dev-unlocked',
      eyebrow: '开发者模式',
      title: '开发者模式已开启',
      text: '游戏界面已出现「开发者模式」开关。关掉开关后开关仍会保留，重新打开即可继续使用；开发者记录只存在本机，不进存档码。',
      actions: [{ label: '知道了', primary: true }],
    });
  }

  function openImportedNotice(summary?: string): void {
    showDialog({
      kind: 'imported',
      eyebrow: '存档 · 导入',
      title: '已导入，等待重新载入',
      text: `${summary ? `${summary}。` : ''}存档码已写入本机。重新载入页面后生效；在重新载入前不会再用旧棋局覆盖它。`,
      actions: [
        { label: '重新载入', primary: true, action: reloadPage },
        { label: '稍后手动重开' },
      ],
    });
  }

  function openSaveMenu(): void {
    showDialog({
      kind: 'save',
      eyebrow: '存档 · 导出 / 导入',
      title: '保存你的进度',
      text: '导出：把最高分、图鉴和当前棋局打包成一段存档码。\n导入：用存档码覆盖本机的最高分、图鉴和棋局。换微信文件 / 换浏览器 / 换版本后，用这里搬进度。',
      actions: [
        { label: '导出存档', primary: true, action: () => openExport() },
        { label: '导入存档', action: () => openImport() },
        { label: '关闭' },
      ],
    });
  }

  function openExport(): void {
    showDialog({
      kind: 'export',
      eyebrow: '存档 · 导出',
      title: '存档码',
      text: '先复制保存好，再升级或换入口。',
      actions: [
        { label: '返回', action: () => openSaveMenu() },
        { label: '关闭', primary: true },
      ],
    });
  }

  function openImport(): void {
    showDialog({
      kind: 'import',
      eyebrow: '存档 · 导入',
      title: '粘贴存档码',
      text: '只读写本机的最高分、图鉴和棋局，不联网。',
      actions: [
        { label: '返回', action: () => openSaveMenu() },
        { label: '关闭', primary: true },
      ],
    });
  }

  function exportCode(): string {
    try {
      return encodeSaveBundle(readSaveBundle(kv, key));
    } catch {
      return '';
    }
  }

  function importCode(text: string): { ok: boolean; error?: string } {
    // 开发者魔法码：不是存档码，不写 game / best / codex，只解锁本机开发者模式
    if (isDevSaveCode(text)) {
      devMode = { unlocked: true, enabled: true };
      writeDevMode(kv, key, devMode);
      announce('开发者模式已开启');
      openDevUnlockedNotice();
      return { ok: true };
    }
    const bundle = decodeSaveBundle(text);
    if (!bundle) {
      return {
        ok: false,
        error: '存档码无效：请确认完整复制（以 JWC1. 开头），不要带多余文字。',
      };
    }
    writeSaveBundle(kv, key, bundle);
    importedPending = true;
    openImportedNotice(summarizeSaveBundle(bundle));
    return { ok: true };
  }

  /* ---------------- 开发者工具（v3.2.0） ---------------- */
  function clampDevInt(value: number): number {
    return Number.isFinite(value) ? Math.max(0, Math.floor(value)) : 0;
  }

  function devStatus(): DevStatus {
    return {
      score: state.score,
      best,
      collected: collectedCount(),
      total: entries.length,
      tiles: state.cells.filter((tile) => tile !== null).length,
      won: state.won,
      trueWon: state.trueWon,
      buffs: state.buffs.length,
    };
  }

  const devActions: DevActions = {
    collectAll() {
      let added = 0;
      for (const entry of entries) {
        if ((codexCounts[entry.id] ?? 0) > 0) continue;
        codexCounts[entry.id] = 1;
        added += 1;
      }
      writeCodex();
      emit();
      return added > 0 ? `图鉴已补满：新增 ${added} 条` : '图鉴已经是全收集';
    },
    clearCodex() {
      for (const id of Object.keys(codexCounts)) delete codexCounts[id];
      writeCodex();
      emit();
      return '图鉴已清空';
    },
    setBest(value) {
      best = clampDevInt(value);
      if (best > 0) writeBest();
      else kv.remove(`${key}.best`);
      emit();
      return `最高分已设为 ${best}`;
    },
    setScore(value) {
      state.score = clampDevInt(value);
      updateScores(false);
      emit();
      save();
      return `当前分已设为 ${state.score}`;
    },
    clearBoard() {
      for (let i = 0; i < state.cells.length; i += 1) state.cells[i] = null;
      state.nextId = 1;
      for (const cell of [0, 1]) {
        state.cells[cell] = { id: state.nextId, rank: 0 };
        state.nextId += 1;
      }
      state.over = !canMove(state, config);
      paintAll();
      emit();
      save();
      return '棋盘已清空，补了两枚「军」';
    },
    fillRandom() {
      const codex = config.codex;
      if (!codex) return '当前配置没有词条池';
      const pool = [...codex.entries, ...codex.specials];
      for (let i = 0; i < state.cells.length; i += 1) {
        const entry = drawCodexEntry(pool, rng);
        state.cells[i] = { id: state.nextId, rank: config.codexRank, variant: entry.id };
        state.nextId += 1;
      }
      state.over = !canMove(state, config);
      paintAll();
      emit();
      save();
      return '棋盘已铺满随机词条';
    },
    addEntry(entryId) {
      const entry = entryById(config, entryId);
      if (!entry) return '找不到这条词条';
      const rank = entry.rarity === 'myth' ? config.mythRank : config.codexRank;
      if (rank < 0) return '当前配置不支持这个等级';
      const index = state.cells.findIndex((tile) => tile === null);
      if (index < 0) return '棋盘已满：先清空或合成';
      state.cells[index] = { id: state.nextId, rank, variant: entry.id };
      state.nextId += 1;
      state.over = !canMove(state, config);
      paintAll();
      emit();
      save();
      return `已加入「${entry.name}」`;
    },
    addMyth() {
      const pool = mythEntries(config);
      if (pool.length === 0) return '当前配置没有传奇池';
      return devActions.addEntry(drawCodexEntry(pool, rng).id);
    },
    addJiYingYing() {
      const first = devActions.addEntry('ji-ying-ying');
      const second = devActions.addEntry('ji-ying-ying');
      return `${first}；${second}`;
    },
    setWon(value) {
      state.won = value;
      emit();
      save();
      return value ? '已标记假通关' : '已取消假通关';
    },
    setTrueWon(value) {
      state.trueWon = value;
      emit();
      save();
      return value ? '已标记真通关' : '已取消真通关';
    },
    clearBuffs() {
      state.buffs = [];
      emit();
      save();
      return '已清空增益';
    },
  };

  function openDevPanel(): void {
    if (!devMode.enabled) return;
    showDialog({
      kind: 'dev',
      eyebrow: '开发者模式',
      title: '开发者工具',
      text: '以下操作会立即写入本机存档。开发者模式记录不进存档码；面板会剧透未收录的传奇名字。',
      actions: [{ label: '关闭', primary: true }],
    });
  }

  /* ---------------- 关于 / 设置 ---------------- */
  function openAbout(): void {
    if (guideOpen) closeGuide();
    showDialog({
      kind: 'about',
      eyebrow: `关于 · v${GAME_VERSION}`,
      title: GAME_NAME,
      text: ABOUT_TEXT,
      links: REPO_LINKS.map((link) => ({ label: link.label, url: link.url })),
      actions: [
        { label: '存档导出 / 导入', action: () => openSaveMenu() },
        { label: '关闭', primary: true },
      ],
    });
  }

  function openSettings(): void {
    showDialog({
      kind: 'settings',
      eyebrow: '偏好',
      title: '设置',
      text: '外观与音效立即生效，并记在这台设备上。',
      actions: [{ label: '关闭', primary: true }],
    });
  }

  /* ---------------- 开局 / 撤销 ---------------- */
  function requestNewGame(): void {
    if (busy) {
      whenIdle(requestNewGame);
      return;
    }
    if (state.moves === 0) {
      startNew();
      return;
    }
    showDialog({
      kind: 'confirm',
      eyebrow: '重新开始',
      title: '要清空这一局吗？',
      text: `当前得分 ${state.score}，最高 ${best}。图鉴收录不会清空。`,
      actions: [{ label: '继续玩' }, { label: '重新开始', primary: true, action: () => startNew() }],
      focusFirst: true,
    });
  }

  function startNew(): void {
    if (moveTimer !== null) {
      cancelTimer(w, moveTimer);
      moveTimer = null;
    }
    dialog = null;
    dialogAfter = null;
    guideOpen = false;
    busy = false;
    pending = null;
    queued = null;
    state = createGame(config, rng);
    overAnnounced = false;
    history.length = 0;
    paintAll();
    emit();
    save();
    audio.play('restart');
    announce('新的一局开始了');
    emit();
  }

  /** 版本更新弹层：只显示版本号变动；关掉后接着进入游戏 */
  function showUpdateNotice(change: VersionChange, done: () => void): void {
    showDialog(
      {
        kind: 'update',
        eyebrow: '版本更新',
        title: '版本已更新',
        text: versionChangeText(change, VERSION_NOTES),
        actions: [{ label: '开始玩', primary: true }],
        dismissible: false,
      },
      done,
    );
  }

  /** 从开场界面进入棋局（开始 / 继续）；after 用于「玩法说明」在弹层关掉后接图鉴 */
  function enterGame(after?: () => void): void {
    // 用户手势：解锁音频并开始（未来的）背景音乐
    audio.unlock();
    audio.startMusic();
    // 进入游戏（哪怕这次没弹更新）就记下当前版本，同一版本不再重复提示
    writeSeenVersion(kv, key, GAME_VERSION);
    const update = pendingUpdate;
    pendingUpdate = null;
    introOpen = false;
    emit();
    const finish = (): void => {
      if (pendingGameOver) {
        pendingGameOver = false;
        openGameOver(true);
        return;
      }
      audio.play('start');
      announce(state.moves > 0 ? '继续上一局' : '开局！滑动或按方向键合成');
      emit();
      after?.();
    };
    if (update) showUpdateNotice(update, finish);
    else finish();
  }

  /* ---------------- 图鉴 ---------------- */
  function openGuide(tab: SheetTab = 'chain'): void {
    guideTab = tab;
    guideOpen = true;
    emit();
  }

  function closeGuide(): void {
    if (!guideOpen) return;
    guideOpen = false;
    emit();
  }

  /* ---------------- 收集 ---------------- */
  /** 记录一条词条/特殊产物；返回是否为新收录 */
  function collect(entryId: string): boolean {
    const known = (codexCounts[entryId] ?? 0) > 0;
    codexCounts[entryId] = (codexCounts[entryId] ?? 0) + 1;
    writeCodex();
    if (!known) {
      recent.unshift(entryId);
      if (recent.length > 8) recent.length = 8;
    }
    // 特殊产物由 finishMove 单独播音效，这里只报随机词条的首次收录
    if (!known && !specialProduct(entryId)) audio.play('collect');
    return !known;
  }

  /* ---------------- 移动管线 ---------------- */
  function whenIdle(fn: () => void): void {
    if (busy) pending = fn;
    else fn();
  }

  function settle(): void {
    busy = false;
    emit();
    const action = pending;
    pending = null;
    if (action) {
      action();
      return;
    }
    if (dialogOpen()) {
      queued = null;
      return;
    }
    const nextDir = queued;
    queued = null;
    if (nextDir) doMove(nextDir);
  }

  function input(dir: Direction): void {
    if (destroyed) return;
    if (importedPending) {
      openImportedNotice();
      return;
    }
    // 开场界面还没收起时，方向键 / 滑动都不推棋盘
    if (introOpen) return;
    if (dialogOpen()) return;
    if (busy) {
      queued = dir;
      return;
    }
    doMove(dir);
  }

  function doMove(dir: Direction): void {
    if (destroyed) return;
    if (dialogOpen()) return;
    // 已经无路可走：结束层被遮罩 / Esc 关掉后再操作时重新提示（失败音效不重复）
    if (state.over) {
      openGameOver();
      return;
    }
    // 「妙」增益期间：记录本步开始前棋盘上的妙，移动后爱心跟着妙的新位置生成
    const heartIds = state.buffs.some((buff) => buff.id === 'miao')
      ? state.cells
          .filter((tile): tile is NonNullable<typeof tile> => tile?.variant === 'miao')
          .map((tile) => tile.id)
      : [];
    const before = cloneState(state);
    const mult = buffMultiplier(state.buffs);
    const result = applyMove(state, dir, config, rng, { collected: collectedIds() });
    if (!result.moved) {
      audio.play('invalid');
      nudge += 1;
      emit();
      return;
    }
    state = result.state;
    history.push(before);
    while (history.length > config.undoLimit) history.shift();
    busy = true;

    // 1) 现有方块先滑到新位置（CSS transition 负责动画）
    for (const slide of result.slides) {
      const view = views.get(slide.id);
      if (view) view.cell = slide.to;
    }
    // 2) 合并结果先以透明状态占位，滑完再弹出
    for (const merge of result.merges) {
      views.set(merge.targetId, viewOf(merge.targetId, merge.rank, merge.variant, merge.cell, 'born'));
    }

    updateScores(true);
    emit();
    save();

    // 妙移动到哪儿，爱心就在哪儿生成（若这步把妙合掉了，就落在合成后的格子）
    const heartCells = heartCellsAfterMove(heartIds, result);
    moveTimer = later(w, () => {
      moveTimer = null;
      finishMove(result, mult, dir, heartCells);
      settle();
    }, SLIDE_MS);
  }

  /** 本步开始前那些「妙」方块移动/合并后落在哪些格子 */
  function heartCellsAfterMove(ids: readonly number[], result: MoveResult): number[] {
    const cells = new Set<number>();
    for (const id of ids) {
      const slide = result.slides.find((item) => item.id === id);
      if (slide) {
        cells.add(slide.to);
        continue;
      }
      const merge = result.merges.find((item) => item.sources.includes(id));
      if (merge) {
        cells.add(merge.cell);
        continue;
      }
      const index = result.state.cells.findIndex((tile) => tile?.id === id);
      if (index >= 0) cells.add(index);
    }
    return [...cells];
  }

  function finishMove(
    result: MoveResult,
    mult: number,
    dir: Direction,
    heartCells: readonly number[],
  ): void {
    // 本步结束后已经无路可走：本步只播失败音效，不再让合成猫叫叠上来
    const overNow = state.over;
    // 音效钩子：特殊产物 > 通关 > 普通合成 > 普通移动（附带方向 / 合并数 / 得分 / 产物）
    const specials = result.merges.filter((merge) => specialProduct(merge.variant));
    const cue = overNow
      ? 'move'
      : result.justTrueWon
        ? 'truewin'
        : result.justWon
          ? 'win'
          : specials.length > 0
            ? 'special'
            : result.merges.length > 0
              ? 'merge'
              : 'move';
    audio.play({
      cue,
      direction: dir,
      merges: result.merges.length,
      gained: result.scoreGain,
      variants: result.merges
        .map((merge) => merge.variant)
        .filter((variant): variant is string => variant !== undefined),
    });

    // 3) 合并结果弹出、新方块出现：方块列表换成移动后的棋盘
    const merged = new Set(result.merges.map((merge) => merge.targetId));
    const next = new Map<number, TileView>();
    state.cells.forEach((tile, cell) => {
      if (!tile) return;
      const existing = views.get(tile.id);
      const phase: TileView['phase'] = merged.has(tile.id)
        ? 'pop'
        : result.spawn && tile.id === result.spawn.id
          ? 'spawn'
          : 'idle';
      const view = existing
        ? { ...existing, rank: tile.rank, variant: tile.variant, cell, phase }
        : viewOf(tile.id, tile.rank, tile.variant, cell, phase);
      next.set(tile.id, view);
    });
    views = next;

    for (const merge of result.merges) {
      const special = specialProduct(merge.variant) !== undefined;
      const entry = merge.variant ? entryById(config, merge.variant) : undefined;
      const level = entry?.rarity === 'myth' ? 2 : special || entry?.mythic ? 1 : 0;
      addFx({ kind: 'float', cell: merge.cell, text: `+${merge.gained}`, boost: mult > 1 }, FLOAT_MS);
      addFx({ kind: 'ring', cell: merge.cell, level }, RING_MS);
      if (level > 0 || merge.rank >= config.winRank) {
        addFx({ kind: 'spark', cell: merge.cell, level }, SPARK_MS);
      }
    }
    // 妙增益期间：爱心从妙所在格生成，跟随妙移动（纯表现，不影响规则）
    for (const cell of heartCells) addFx({ kind: 'heart', cell }, HEART_MS);

    // 收集：随机抽取 + 特殊产物（都跨局累积，撤销不回退）
    let firstNew: CodexEntry | undefined;
    const newNames: string[] = [];
    for (const draw of result.codexDraws) {
      const isNew = collect(draw.entryId);
      if (isNew) {
        const entry = entryById(config, draw.entryId);
        if (entry && !firstNew) firstNew = entry;
        newNames.push(draw.name);
      }
    }
    for (const merge of result.merges) {
      const product = specialProduct(merge.variant);
      if (!product) continue;
      const isNew = collect(product.entry.id);
      if (isNew && !firstNew) firstNew = product.entry;
    }

    // v3.0：本步抽到的传奇（记赢赢 ×2 / 传奇 ×2）——要全屏揭示，且优先级最高
    const mythDraw = result.codexDraws.find(
      (draw) => entryById(config, draw.entryId)?.rarity === 'myth',
    );
    const mythEntry = mythDraw ? entryById(config, mythDraw.entryId) : undefined;

    if (mythEntry) announce(`传奇现世：${entryText(mythEntry)}`);
    else if (result.justTrueWon) announce('真通关！合出了记赢赢，本局得分永久 ×2');
    else if (result.justWon) announce('合出 OLD FIVE——真通关了吗？');
    else if (firstNew) announce(`首次收录 ${entryText(firstNew)}，图鉴已收录 ${collectedCount()} 条`);
    else if (newNames.length > 0) announce(`抽到词条 ${newNames.join('、')}`);
    else announce(`得分 ${state.score}`);
    emit();

    // 弹层优先级：传奇现世 > 真通关 > 假通关 > 首次收录解释 > 结束
    // 「隋」「李娜」没有解释文案（v2.4 用户要求去掉）：首次收录不弹解释卡，只播报收录结果
    // 结束层优先级最低，但必须补弹：本步同时触发解释卡 / 通关层时，先记下 over，
    // 等这些弹层关闭后再由 onClose 补上「无处可合」，否则失败判定会被吞掉。
    if (mythEntry) {
      openMythReveal(mythEntry, () => {
        // 同一步的其它高优先级事件（真/假通关、首次解释、结束）在传奇层关闭后接续
        if (result.justTrueWon) openTrueWin(overNow);
        else if (result.justWon) openFakeWin(overNow);
        else if (firstNew && firstNew.id !== mythEntry.id && loreOf(firstNew.id).length > 0) {
          openLore(firstNew, overNow);
        } else if (overNow) {
          scheduleGameOverAfterClose();
        }
      });
    } else if (result.justTrueWon) openTrueWin(overNow);
    else if (result.justWon) openFakeWin(overNow);
    else if (firstNew && loreOf(firstNew.id).length > 0) openLore(firstNew, overNow);
    else if (overNow) openGameOver();
  }

  function undo(): void {
    whenIdle(() => {
      const previous = history.pop();
      if (!previous) return;
      if (moveTimer !== null) {
        cancelTimer(w, moveTimer);
        moveTimer = null;
      }
      dialog = null;
      dialogAfter = null;
      guideOpen = false;
      queued = null;
      busy = false;
      state = previous;
      overAnnounced = false;
      paintAll();
      emit();
      save();
      audio.play('undo');
      announce('已撤销一步（图鉴收录不会回退）');
      emit();
    });
  }

  /* ---------------- 键盘 ---------------- */
  function onKeyDown(event: KeyboardEvent): void {
    if (event.defaultPrevented) return;
    const key = event.key;
    if (introOpen) {
      // Enter / Space 开始；焦点在按钮 / 输入框上时交给那个控件自己处理
      if (key !== 'Enter' && key !== ' ' && key !== 'Spacebar') return;
      if (dialog !== null) return;
      const target = event.target;
      if (
        target instanceof Element &&
        target.closest('button, a, input, textarea, select, [role="button"], [role="switch"]')
      ) {
        return;
      }
      event.preventDefault();
      enterGame();
      return;
    }
    if (key === 'Escape') {
      if (dialog !== null) {
        if (dialog.dismissible !== false) closeDialog();
      } else if (guideOpen) {
        closeGuide();
      }
      return;
    }
    if (event.metaKey || event.ctrlKey || event.altKey) return;
    if (dialogOpen()) return;
    if (key === 'z' || key === 'Z') {
      event.preventDefault();
      undo();
      return;
    }
    const dir = KEY_MAP[key];
    if (!dir) return;
    event.preventDefault();
    input(dir);
  }

  function onPageHide(): void {
    save();
  }

  /* ---------------- 初始化 ---------------- */
  const restored = loadState();
  state = restored?.state ?? createGame(config, rng);
  hasSave = restored !== null;
  paintAll();
  // 新局要写档；旧档做过传奇迁移时也要立刻回写，保证下次打开不再重新随机
  if (!restored || restored.migrated) save();

  if (restored?.state.over) {
    pendingGameOver = true;
    later(w, () => {
      // 开场界面还开着就先不弹，等玩家进入游戏时再弹；
      // 版本更新弹层正开着也交给 enterGame 的关闭回调去接续，别抢在它上面
      if (!pendingGameOver || introOpen || dialog !== null) return;
      pendingGameOver = false;
      openGameOver(true);
    }, 260);
  }

  doc.addEventListener('keydown', onKeyDown);
  w?.addEventListener('pagehide', onPageHide);
  theme.onChange(() => emit());
  snapshot = build();

  return {
    config,
    get state() {
      return state;
    },
    get best() {
      return best;
    },
    get codex() {
      return codexCounts;
    },
    getSnapshot: () => snapshot,
    subscribe(listener) {
      listeners.add(listener);
      return () => {
        listeners.delete(listener);
      };
    },
    inputEnabled: () => !introOpen && !dialogOpen() && !importedPending,
    input,
    restart: startNew,
    requestNewGame,
    undo,
    enterGame,
    openGuide,
    closeGuide,
    openAbout,
    openSettings,
    openSaveMenu,
    closeDialog,
    runAction,
    exportCode,
    importCode,
    setTheme(mode) {
      theme.set(mode);
      announce(`外观：${mode === 'auto' ? '跟随系统' : mode === 'light' ? '浅色' : '深色'}`);
      emit();
    },
    setSound(on) {
      audio.setEnabled(on);
      announce(on ? '音效已开启' : '音效已关闭');
      emit();
    },
    setDevEnabled(on) {
      devMode = { unlocked: true, enabled: on };
      writeDevMode(kv, key, devMode);
      announce(on ? '开发者模式已开启' : '开发者模式已关闭');
      emit();
    },
    openDevPanel,
    devStatus,
    devActions: () => devActions,
    clearPhase,
    destroy() {
      destroyed = true;
      if (moveTimer !== null) cancelTimer(w, moveTimer);
      for (const timer of fxTimers) cancelTimer(w, timer);
      fxTimers.clear();
      doc.removeEventListener('keydown', onKeyDown);
      w?.removeEventListener('pagehide', onPageHide);
      listeners.clear();
      theme.destroy();
      audio.destroy();
    },
  };
}
