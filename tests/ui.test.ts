/**
 * UI 行为测试（v4.0.0 重写版）。
 *
 * 原则：测行为，不测选择器。局面通过 localStorage 里的 v3 存档或公开 API（createApp 返回的
 * AppApi）驱动；界面流程只通过「可访问名称」点按钮、读弹层标题与正文来判断。
 *
 * 跑法与 v3.4.0 相同：先 `node scripts/build.mjs` 产出 dist/2048.html，再由 jsdom 加载它。
 * Liquid Glass 在 jsdom 里没有 WebGL2，会降级成普通毛玻璃，所以这里只断言结构与行为。
 */
import test from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { JSDOM, VirtualConsole } from 'jsdom';
import { GAME_VERSION } from '../src/game/meta.ts';
import { decodeSaveBundle } from '../src/ui/save-transfer.ts';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const html = await readFile(resolve(root, 'dist/2048.html'), 'utf8');

const SIG = 'jun|win|water|lec|liu';
const KEY = 'jun2048';

interface AppApi {
  readonly state: {
    cells: ({ id: number; rank: number; variant?: string } | null)[];
    score: number;
    moves: number;
    won: boolean;
    trueWon: boolean;
    over: boolean;
    buffs: { id: string; label: string; mult: number; movesLeft: number }[];
  };
  readonly best: number;
  readonly codex: Record<string, number>;
  move(dir: 'up' | 'down' | 'left' | 'right'): void;
  restart(): void;
  undo(): void;
  openGuide(tab?: 'chain' | 'codex'): void;
  openAbout(): void;
  destroy(): void;
}

interface Harness {
  dom: JSDOM;
  win: Window & typeof globalThis;
  doc: Document;
  app: AppApi;
  /** 按可访问名称点按钮 / 开关 / 标签；找不到就失败 */
  click(name: string): HTMLElement;
  /** 当前所有弹层（含开场屏） */
  dialogs(): HTMLElement[];
  /** 弹层标题（走 aria-labelledby） */
  titles(): string[];
  /** 弹层正文拼在一起 */
  dialogText(): string;
  /** 所有 role=alert 的文字 */
  alerts(): string[];
  storage(): Record<string, string>;
  key(key: string): void;
  settle(): Promise<void>;
  /** 关掉这个 jsdom 窗口（每个用例结束都会调用，失败时也不泄漏） */
  dispose(): void;
  /** 运行期有没有 JS 错误 */
  errors(): string[];
}

interface BootOptions {
  /** v3 存档对象，写进 jun2048 */
  saved?: unknown;
  codex?: unknown;
  best?: number;
  theme?: string;
  sound?: 'on' | 'off';
  /** 上次进入游戏的版本；null = 没有版本记录；不传 = 当前版本 */
  version?: string | null;
  dev?: string;
  /** 直接写入 localStorage（用于「重启后」的场景），优先级最高 */
  storage?: Record<string, string>;
  /** 固定随机源 */
  rng?: () => number;
  /** 是否点开场的开始 / 继续按钮；默认 true */
  start?: boolean;
}

const sleep = (ms: number): Promise<void> => new Promise((done) => setTimeout(done, ms));

/** jsdom 没有 canvas：给 2D 一个只会记账的假上下文，WebGL 一律返回 null（玻璃降级） */
function fake2d(): Record<string, unknown> {
  const noop = (): void => {};
  const gradient = { addColorStop: noop };
  return {
    canvas: null,
    fillStyle: '',
    strokeStyle: '',
    font: '',
    textAlign: '',
    textBaseline: '',
    globalAlpha: 1,
    lineWidth: 1,
    lineJoin: '',
    lineCap: '',
    shadowColor: '',
    shadowBlur: 0,
    filter: 'none',
    imageSmoothingEnabled: true,
    globalCompositeOperation: 'source-over',
    save: noop,
    restore: noop,
    scale: noop,
    translate: noop,
    rotate: noop,
    transform: noop,
    setTransform: noop,
    resetTransform: noop,
    clearRect: noop,
    fillRect: noop,
    strokeRect: noop,
    beginPath: noop,
    closePath: noop,
    moveTo: noop,
    lineTo: noop,
    arc: noop,
    arcTo: noop,
    ellipse: noop,
    rect: noop,
    roundRect: noop,
    quadraticCurveTo: noop,
    bezierCurveTo: noop,
    fill: noop,
    stroke: noop,
    clip: noop,
    drawImage: noop,
    fillText: noop,
    strokeText: noop,
    setLineDash: noop,
    getLineDash: () => [],
    measureText: (text: string) => ({
      width: String(text).length * 8,
      actualBoundingBoxAscent: 8,
      actualBoundingBoxDescent: 2,
    }),
    createLinearGradient: () => gradient,
    createRadialGradient: () => gradient,
    createConicGradient: () => gradient,
    createPattern: () => null,
    getImageData: (_x: number, _y: number, width: number, height: number) => ({
      data: new Uint8ClampedArray(Math.max(1, width * height * 4)),
      width,
      height,
    }),
    putImageData: noop,
    createImageData: (width: number, height: number) => ({
      data: new Uint8ClampedArray(Math.max(1, width * height * 4)),
      width,
      height,
    }),
  };
}

/** jsdom 缺的几个浏览器 API：没有它们 React 渲染会直接抛错 */
function installStubs(win: Window & typeof globalThis): void {
  class ResizeObserverStub {
    observe(): void {}
    unobserve(): void {}
    disconnect(): void {}
  }
  class IntersectionObserverStub {
    observe(): void {}
    unobserve(): void {}
    disconnect(): void {}
    takeRecords(): unknown[] {
      return [];
    }
  }
  (win as unknown as Record<string, unknown>).ResizeObserver = ResizeObserverStub;
  (win as unknown as Record<string, unknown>).IntersectionObserver = IntersectionObserverStub;
  const perf = win.performance as unknown as { getEntriesByType?: unknown };
  if (typeof perf.getEntriesByType !== 'function') perf.getEntriesByType = () => [];
  const proto = win.HTMLCanvasElement.prototype as unknown as {
    getContext: (type: string) => unknown;
    toDataURL: () => string;
  };
  proto.getContext = function getContext(this: HTMLCanvasElement, type: string): unknown {
    if (type !== '2d') return null;
    const context = fake2d();
    context.canvas = this;
    return context;
  };
  proto.toDataURL = () => 'data:image/png;base64,';
}

function clickables(doc: Document): HTMLElement[] {
  return Array.from(
    doc.querySelectorAll<HTMLElement>(
      'button, [role="button"], [role="switch"], [role="radio"], [role="tab"], input[type="submit"], a[href]',
    ),
  );
}

function nameOf(el: HTMLElement): string {
  return (el.getAttribute('aria-label') || el.textContent || '').replace(/\s+/g, ' ').trim();
}

function dialogTitle(dialog: HTMLElement): string {
  const id = dialog.getAttribute('aria-labelledby');
  const label = id ? dialog.ownerDocument.getElementById(id) : null;
  return (label?.textContent ?? '').replace(/\s+/g, ' ').trim();
}

function fingerprint(h: Harness): string {
  return JSON.stringify([
    Array.from(h.app.state.cells, (tile) => (tile ? [tile.rank, tile.variant ?? null] : null)),
    h.app.state.score,
    h.app.state.moves,
    h.app.state.won,
    h.app.state.trueWon,
    h.app.state.over,
    h.titles(),
  ]);
}

/** 等一次操作彻底落定：状态与弹层连续三次采样不变 */
async function settle(h: Harness, timeout = 2500): Promise<void> {
  const started = Date.now();
  let last = fingerprint(h);
  let stable = 0;
  while (Date.now() - started < timeout) {
    await sleep(40);
    const now = fingerprint(h);
    if (now === last) {
      stable += 1;
      if (stable >= 3 && Date.now() - started >= 240) return;
    } else {
      stable = 0;
      last = now;
    }
  }
}

/** v3 存档构造器 */
function saved(
  ranks: (number | null)[],
  opts: {
    variants?: (string | null)[];
    score?: number;
    moves?: number;
    won?: boolean;
    trueWon?: boolean;
    buffs?: unknown[];
  } = {},
): unknown {
  return {
    v: 3,
    size: 4,
    sig: SIG,
    ranks,
    variants: opts.variants ?? ranks.map(() => null),
    score: opts.score ?? 0,
    moves: opts.moves ?? 0,
    won: opts.won ?? false,
    trueWon: opts.trueWon ?? false,
    buffs: opts.buffs ?? [],
  };
}

const EMPTY16: (number | null)[] = new Array(16).fill(null);

function ranksOf(h: Harness): (number | null)[] {
  // state.cells 是 jsdom 领域里 new 出来的数组，用 Array.from 回到本 realm 再比较
  return Array.from(h.app.state.cells, (tile) => (tile ? tile.rank : null));
}

function tileCount(h: Harness): number {
  return h.app.state.cells.filter(Boolean).length;
}

function isDisabled(el: HTMLElement): boolean {
  return el.hasAttribute('disabled') || el.getAttribute('aria-disabled') === 'true';
}

async function boot(options: BootOptions = {}): Promise<Harness> {
  const virtualConsole = new VirtualConsole();
  const errors: string[] = [];
  virtualConsole.on('jsdomError', (error: Error) => {
    // jsdom 的 CSS 解析器不认识 backdrop-filter 等新语法，这类噪声忽略
    if (!/Could not parse CSS/.test(error.message)) errors.push(error.message);
  });
  virtualConsole.on('error', (message: unknown) => errors.push(String(message)));

  const dom = new JSDOM(html, {
    runScripts: 'dangerously',
    pretendToBeVisual: true,
    url: 'https://example.test/2048.html',
    virtualConsole,
    beforeParse(window) {
      const win = window as unknown as Window & typeof globalThis;
      installStubs(win);
      const store = win.localStorage;
      if (options.saved !== undefined) store.setItem(KEY, JSON.stringify(options.saved));
      if (options.codex !== undefined) store.setItem(`${KEY}.codex`, JSON.stringify(options.codex));
      if (options.theme !== undefined) store.setItem(`${KEY}.theme`, options.theme);
      if (options.best !== undefined) store.setItem(`${KEY}.best`, String(options.best));
      if (options.sound !== undefined) store.setItem(`${KEY}.sound`, options.sound);
      if (options.dev !== undefined) store.setItem(`${KEY}.dev`, options.dev);
      if (options.storage) {
        for (const [key, value] of Object.entries(options.storage)) store.setItem(key, value);
      }
      // 默认视为「当前版本已经打开过」；测版本更新弹层时传 version
      const hasVersion = options.storage?.[`${KEY}.version`] !== undefined;
      if (options.version !== null && !hasVersion) {
        store.setItem(`${KEY}.version`, options.version ?? GAME_VERSION);
      }
      if (options.rng) win.Math.random = options.rng;
    },
  });

  const win = dom.window as unknown as Window & typeof globalThis;
  const doc = win.document;

  // 等 React 挂载完成：index.html 里有一段静态首屏占位，要等真正的界面（有可点按钮）出来
  const started = Date.now();
  while (Date.now() - started < 5000) {
    const app = (win as unknown as { __jun2048?: AppApi }).__jun2048;
    if (app && clickables(doc).length > 0) break;
    await sleep(30);
  }
  await sleep(80);
  const app = (win as unknown as { __jun2048?: AppApi }).__jun2048;
  assert.ok(app, 'App 未挂载');

  const h: Harness = {
    dom,
    win,
    doc,
    app,
    click(name: string): HTMLElement {
      const all = clickables(doc);
      const el = all.find((c) => nameOf(c) === name) ?? all.find((c) => nameOf(c).includes(name));
      assert.ok(el, `找不到可点击元素「${name}」；现有：${all.map(nameOf).filter(Boolean).join(' | ')}`);
      el.dispatchEvent(new win.MouseEvent('click', { bubbles: true, cancelable: true }));
      return el;
    },
    dialogs(): HTMLElement[] {
      return Array.from(doc.querySelectorAll<HTMLElement>('[role="dialog"]'));
    },
    titles(): string[] {
      return h.dialogs().map(dialogTitle);
    },
    dialogText(): string {
      return h
        .dialogs()
        .map((d) => (d.textContent ?? '').replace(/\s+/g, ' ').trim())
        .join(' ');
    },
    alerts(): string[] {
      return Array.from(doc.querySelectorAll<HTMLElement>('[role="alert"]')).map((a) =>
        (a.textContent ?? '').replace(/\s+/g, ' ').trim(),
      );
    },
    storage(): Record<string, string> {
      const out: Record<string, string> = {};
      for (let i = 0; i < win.localStorage.length; i += 1) {
        const key = win.localStorage.key(i);
        if (key !== null) out[key] = win.localStorage.getItem(key) ?? '';
      }
      return out;
    },
    key(key: string): void {
      doc.dispatchEvent(new win.KeyboardEvent('keydown', { key, bubbles: true }));
    },
    settle: () => settle(h),
    dispose(): void {
      dom.window.close();
    },
    errors: () => errors,
  };

  if (options.start !== false) {
    const all = clickables(doc).map(nameOf);
    h.click(all.includes('继续游戏') ? '继续游戏' : '开始合成');
    await h.settle();
  }
  return h;
}

/** 每个用例开一个窗口、跑完就关：失败时也不泄漏内存 */
async function withApp(options: BootOptions, run: (h: Harness) => Promise<void>): Promise<void> {
  const h = await boot(options);
  try {
    await run(h);
  } finally {
    h.dispose();
  }
  assert.deepEqual(h.errors(), [], '运行期不应有 JS 错误');
}

/** 往带 aria-label 的输入框里「打字」（React 受控输入要走原生 setter + input 事件） */
function typeInto(h: Harness, label: string, value: string): HTMLInputElement {
  const input = h.doc.querySelector<HTMLInputElement>(`input[aria-label="${label}"]`);
  assert.ok(input, `找不到输入框「${label}」`);
  const setter = Object.getOwnPropertyDescriptor(h.win.HTMLInputElement.prototype, 'value')?.set;
  assert.ok(setter, '拿不到 HTMLInputElement.value 的 setter');
  setter.call(input, value);
  input.dispatchEvent(new h.win.Event('input', { bubbles: true }));
  return input;
}

/** 打开「设置 → 存档导入 / 导出」 */
async function openSaveMenu(h: Harness): Promise<void> {
  h.click('设置');
  await h.settle();
  h.click('存档导入 / 导出');
  await h.settle();
}

/** 固定随机源：让新生成的方块一定是「军」，断言不随运气变 */
const ALWAYS_JUN = (): number => 0.5;

/* ------------------------------------------------------------------ */
/* 1. 无存档 → 开始游戏 → 2 个方块                                      */
/* ------------------------------------------------------------------ */

test('无存档：开场屏忽略棋盘输入，点「开始合成」后棋盘有 2 个方块', async () => {
  await withApp({ start: false }, async (h) => {
    assert.deepEqual(h.titles(), ['疯狂水立方'], '开场屏应作为唯一弹层出现');
    assert.ok(clickables(h.doc).some((c) => nameOf(c) === '开始合成'), '无存档时主按钮是「开始合成」');

    // 开场期间方向键不生效
    h.key('ArrowLeft');
    await h.settle();
    assert.equal(h.app.state.moves, 0, '开场屏打开时棋盘输入应全部忽略');

    h.click('开始合成');
    await h.settle();
    assert.deepEqual(h.titles(), [], '进入游戏后开场屏关闭');
    assert.equal(tileCount(h), 2, '开局 2 枚方块');
    assert.equal(h.app.state.score, 0);
    assert.equal(h.app.state.moves, 0);
  });
});

/* ------------------------------------------------------------------ */
/* 2. 有存档 → 继续游戏 → 恢复原棋盘与分数                              */
/* ------------------------------------------------------------------ */

test('有存档：主按钮变「继续游戏」，进入后棋盘 / 分数 / 步数原样恢复', async () => {
  const board = [0, null, 1, null, null, 2, null, null, 3, null, null, null, null, null, null, 4];
  await withApp({ saved: saved(board, { score: 128, moves: 7 }), best: 256, start: false }, async (h) => {
    assert.ok(clickables(h.doc).some((c) => nameOf(c) === '继续游戏'), '有存档时主按钮是「继续游戏」');
    h.click('继续游戏');
    await h.settle();
    assert.deepEqual(ranksOf(h), board);
    assert.equal(h.app.state.score, 128);
    assert.equal(h.app.state.moves, 7);
    assert.equal(h.app.best, 256);
  });
});

/* ------------------------------------------------------------------ */
/* 3. 合法移动 → 加分 / 位移，并生成 1 个新方块                          */
/* ------------------------------------------------------------------ */

test('一次合法移动：合并加分，并生成 1 个新方块', async () => {
  await withApp({ saved: saved([0, 0, ...EMPTY16.slice(2)]), rng: ALWAYS_JUN }, async (h) => {
    h.app.move('left');
    await h.settle();
    assert.equal(h.app.state.moves, 1);
    assert.equal(h.app.state.score, 4, '军×2 → 赢² 得 4 分');
    assert.equal(ranksOf(h).filter((rank) => rank === 1).length, 1, '合成出一枚赢²');
    assert.equal(tileCount(h), 2, '合并后剩 1 枚 + 新生成 1 枚');
  });
});

test('键盘方向键同样可以移动', async () => {
  await withApp({ saved: saved([0, 0, ...EMPTY16.slice(2)]), rng: ALWAYS_JUN }, async (h) => {
    h.key('ArrowLeft');
    await h.settle();
    assert.equal(h.app.state.moves, 1);
    assert.equal(h.app.state.score, 4);
  });
});

/* ------------------------------------------------------------------ */
/* 4. 非法移动 → 状态不变                                               */
/* ------------------------------------------------------------------ */

test('方向堵死：非法移动不改变任何状态，也不生成方块', async () => {
  const board = [0, 1, 2, 3, ...EMPTY16.slice(4)];
  await withApp({ saved: saved(board, { score: 20, moves: 3 }) }, async (h) => {
    const before = fingerprint(h);
    h.app.move('up');
    await h.settle();
    assert.equal(fingerprint(h), before, '堵死的方向不应改变局面');
    assert.equal(tileCount(h), 4);
  });
});

/* ------------------------------------------------------------------ */
/* 5. 撤销                                                             */
/* ------------------------------------------------------------------ */

test('撤销回到上一步；没有可撤销的步数时按钮不可用', async () => {
  await withApp({ saved: saved([0, 0, ...EMPTY16.slice(2)]), rng: ALWAYS_JUN }, async (h) => {
    const undoButton = clickables(h.doc).find((c) => nameOf(c) === '撤销一步');
    assert.ok(undoButton, '工具条要有撤销按钮');
    assert.equal(isDisabled(undoButton), true, '开局没有历史，撤销应置灰');

    const before = ranksOf(h);
    h.app.move('left');
    await h.settle();
    const afterMove = clickables(h.doc).find((c) => nameOf(c) === '撤销一步');
    assert.ok(afterMove);
    assert.equal(isDisabled(afterMove), false, '有历史时撤销可点');

    h.click('撤销一步');
    await h.settle();
    assert.deepEqual(ranksOf(h), before, '撤销后回到移动前的布局');
    assert.equal(h.app.state.moves, 0);
    assert.equal(h.app.state.score, 0);
    const undone = clickables(h.doc).find((c) => nameOf(c) === '撤销一步');
    assert.ok(undone);
    assert.equal(isDisabled(undone), true, '撤销用尽后按钮重新置灰');
  });
});

/* ------------------------------------------------------------------ */
/* 6. 合成 OLD FIVE → won 且弹层只出现一次                              */
/* ------------------------------------------------------------------ */

test('合出 OLD FIVE：won = true，假通关弹层只出现一次', async () => {
  await withApp({ saved: saved([3, 3, ...EMPTY16.slice(2)]) }, async (h) => {
    h.app.move('left');
    await h.settle();
    assert.equal(h.app.state.won, true);
    assert.equal(ranksOf(h).filter((rank) => rank === 4).length, 1, '合出一枚 OLD FIVE');
    assert.deepEqual(h.titles(), ['真通关了吗？'], '同时只出一个弹层');
    assert.match(h.dialogText(), /真通关了吗/);

    h.click('继续合成');
    await h.settle();
    assert.deepEqual(h.titles(), [], '关掉后不再弹');
    await sleep(500);
    assert.deepEqual(h.titles(), [], '同一局不会重复弹假通关');
  });
});

/* ------------------------------------------------------------------ */
/* 7. 无路可走 → over 且提示出现（读档死局延后到进入游戏）                */
/* ------------------------------------------------------------------ */

test('读档就是死局：开场屏期间不弹，进入游戏后弹「无处可合了」', async () => {
  const dead = [0, 1, 2, 3, 1, 2, 3, 4, 0, 1, 2, 3, 1, 2, 3, 4];
  await withApp({ saved: saved(dead, { score: 64, moves: 12 }), best: 512, start: false }, async (h) => {
    await sleep(500);
    assert.deepEqual(h.titles(), ['疯狂水立方'], '开场屏还开着时不抢弹结束层');

    h.click('继续游戏');
    await h.settle();
    assert.equal(h.app.state.over, true);
    assert.deepEqual(h.titles(), ['无处可合了']);
    assert.match(h.dialogText(), /64/, '结束层要给出本局得分');
  });
});

/* ------------------------------------------------------------------ */
/* 8. 图鉴：未收录只显示问号，不泄露名字与总数                            */
/* ------------------------------------------------------------------ */

test('图鉴：未收录的词条只显示问号卡，不泄露名字，也不显示总数', async () => {
  await withApp({ codex: {} }, async (h) => {
    h.app.openGuide('codex');
    await h.settle();
    const text = h.dialogText();
    assert.match(text, /图鉴还是空白的/);
    assert.match(text, /？/, '未收录显示问号卡');
    assert.equal(text.includes('记赢赢'), false, '不泄露真通关产物');
    assert.equal(text.includes('会成'), false, '不泄露隐藏配方');
    assert.equal(/共 \d+ 条/.test(text), false, '未集齐不写总数');
  });

  await withApp({ codex: { sui: 2 } }, async (h) => {
    h.app.openGuide('codex');
    await h.settle();
    const text = h.dialogText();
    assert.match(text, /隋/, '已收录的词条显示名字');
    assert.match(text, /？/, '没收录的仍然是问号卡');
    assert.equal(/共 \d+ 条/.test(text), false, '未集齐不写总数');
  });
});

/* ------------------------------------------------------------------ */
/* 9. 存档导出 / 导入往返                                               */
/* ------------------------------------------------------------------ */

test('导出得到 JWC1. 存档码；改掉现状后导入回来，进度一致', async () => {
  await withApp(
    { saved: saved([0, 0, ...EMPTY16.slice(2)], { score: 128, moves: 7 }), codex: { sui: 2 }, best: 256 },
    async (h) => {
      await openSaveMenu(h);
      h.click('导出存档');
      await h.settle();
      assert.deepEqual(h.titles(), ['存档码']);
      const input = h.doc.querySelector<HTMLInputElement>('input[aria-label="存档码"]');
      assert.ok(input, '导出面板要有只读存档码输入框');
      const code = input.value;
      assert.match(code, /^JWC1\./, '存档码以 JWC1. 开头');

      const bundle = decodeSaveBundle(code);
      assert.ok(bundle, '存档码可解码');
      assert.equal(JSON.parse(bundle.game ?? 'null')?.score, 128);
      assert.equal(bundle.best, '256');
      assert.deepEqual(JSON.parse(bundle.codex ?? 'null'), { sui: 2 });

      // 把现状改掉：重开一局，分数归零
      h.click('关闭');
      await h.settle();
      h.click('新游戏');
      await h.settle();
      assert.deepEqual(h.titles(), ['要清空这一局吗？'], '有进度时新游戏要先确认');
      h.click('重新开始');
      await h.settle();
      assert.equal(h.app.state.score, 0);

      // 导入回来
      await openSaveMenu(h);
      h.click('导入存档');
      await h.settle();
      typeInto(h, '粘贴存档码', code);
      h.click('导入存档');
      await h.settle();
      assert.deepEqual(h.titles(), ['已导入，等待重新载入']);

      const store = h.storage();
      assert.equal(JSON.parse(store[KEY] ?? 'null')?.score, 128, '棋局分数回到导出时的值');
      assert.equal(JSON.parse(store[KEY] ?? 'null')?.moves, 7);
      assert.equal(store[`${KEY}.best`], '256');
      assert.deepEqual(JSON.parse(store[`${KEY}.codex`] ?? 'null'), { sui: 2 });
    },
  );
});

/* ------------------------------------------------------------------ */
/* 10. 非法存档码 → 零写入 + 错误提示                                    */
/* ------------------------------------------------------------------ */

test('导入非法存档码：给出错误提示，且不写入任何 key', async () => {
  await withApp(
    { saved: saved([0, 0, ...EMPTY16.slice(2)], { score: 32, moves: 2 }), codex: { sui: 1 }, best: 64 },
    async (h) => {
      const before = h.storage();

      await openSaveMenu(h);
      h.click('导入存档');
      await h.settle();
      typeInto(h, '粘贴存档码', 'not-a-code');
      h.click('导入存档');
      await h.settle();

      assert.deepEqual(h.titles(), ['粘贴存档码'], '失败时停在导入面板');
      assert.ok(
        h.alerts().some((text) => text.includes('存档码无效')),
        `应有错误提示，实际：${JSON.stringify(h.alerts())}`,
      );
      assert.deepEqual(h.storage(), before, '校验失败必须零写入');
    },
  );
});

/* ------------------------------------------------------------------ */
/* 11. 版本变化 → 弹一次                                                */
/* ------------------------------------------------------------------ */

test('版本变化：弹窗显示 v旧 → v新 + 更新说明，第二次进入不再弹', async () => {
  let store: Record<string, string> = {};
  await withApp({ saved: saved([0, 0, ...EMPTY16.slice(2)]), version: '3.3.0', start: false }, async (h) => {
    h.click('继续游戏');
    await h.settle();
    assert.deepEqual(h.titles(), ['版本已更新']);
    assert.match(h.dialogText(), new RegExp(`v3\\.3\\.0 → v${GAME_VERSION.replace(/\./g, '\\.')}`));
    assert.match(h.dialogText(), /电脑端图鉴改版/, 'v4.1.0 起弹窗带一句更新说明');
    h.click('开始玩');
    await h.settle();
    assert.deepEqual(h.titles(), [], '关掉后进入棋局');
    store = h.storage();
  });

  await withApp({ storage: store, start: false }, async (h) => {
    h.click('继续游戏');
    await h.settle();
    assert.deepEqual(h.titles(), [], '同一版本不再弹更新');
  });
});

/* ------------------------------------------------------------------ */
/* 12. 声音开关 / 外观三态 → 持久化                                     */
/* ------------------------------------------------------------------ */

test('外观三态与音效开关：立即生效，重启后仍是原样', async () => {
  let store: Record<string, string> = {};
  await withApp({}, async (h) => {
    h.click('设置');
    await h.settle();
    h.click('深色');
    await h.settle();
    assert.equal(h.doc.documentElement.getAttribute('data-theme'), 'dark', '切到深色立即生效');
    const toggle = h.doc.querySelector<HTMLElement>('[role="switch"]');
    assert.ok(toggle, '设置面板要有音效开关');
    assert.equal(toggle.getAttribute('aria-checked'), 'true', '默认开着声音');
    toggle.dispatchEvent(new h.win.MouseEvent('click', { bubbles: true, cancelable: true }));
    await h.settle();
    assert.equal(h.storage()[`${KEY}.theme`], 'dark');
    assert.equal(h.storage()[`${KEY}.sound`], 'off');
    store = h.storage();
  });

  await withApp({ storage: store }, async (h) => {
    assert.equal(h.doc.documentElement.getAttribute('data-theme'), 'dark', '重启后仍是深色');
    h.click('设置');
    await h.settle();
    const toggle = h.doc.querySelector<HTMLElement>('[role="switch"]');
    assert.ok(toggle);
    assert.equal(toggle.getAttribute('aria-checked'), 'false', '重启后声音仍是关');
  });
});

/* ------------------------------------------------------------------ */
/* 13. 弹层：Esc 关闭、关闭后焦点回到触发元素                              */
/* ------------------------------------------------------------------ */

test('Esc 关闭弹层，焦点回到打开它的按钮', async () => {
  await withApp({}, async (h) => {
    const trigger = clickables(h.doc).find((c) => nameOf(c) === '设置');
    assert.ok(trigger, '工具条要有设置按钮');
    trigger.focus();
    h.click('设置');
    await h.settle();
    assert.deepEqual(h.titles(), ['设置']);
    h.key('Escape');
    await h.settle();
    await sleep(400);
    assert.deepEqual(h.titles(), [], 'Esc 关掉设置');
    // 注意：不要用 assert.equal 比较 DOM 节点，失败时 node 会去 inspect 整个 jsdom 节点
    assert.ok(h.doc.activeElement === trigger, '焦点回到触发元素');
  });
});

/* ------------------------------------------------------------------ */
/* 14. 存档入口常驻：开场屏 / 设置 / 关于 三处都能到                      */
/* ------------------------------------------------------------------ */

test('存档入口常驻：开场屏、设置面板、关于页都能进入存档交换', async () => {
  await withApp({ start: false }, async (h) => {
    assert.ok(clickables(h.doc).some((c) => nameOf(c) === '存档导入 / 导出'), '开场屏有存档入口');
    h.click('存档导入 / 导出');
    await h.settle();
    assert.ok(h.titles().includes('保存你的进度'), '开场屏上能打开存档交换');
  });

  await withApp({}, async (h) => {
    h.click('设置');
    await h.settle();
    assert.ok(clickables(h.doc).some((c) => nameOf(c) === '存档导入 / 导出'), '设置面板有存档入口');
    h.click('关闭');
    await h.settle();

    h.app.openAbout();
    await h.settle();
    assert.ok(clickables(h.doc).some((c) => nameOf(c) === '存档导出 / 导入'), '关于页有存档入口');
  });
});
