/**
 * v4.1.0 进度继承验收（交接文档 5.4）：五条全部用 v3.4.0 的真实存档样本。
 * 样本在 tests/fixtures/ 里，由 v3.4.0（提交 0391c75）的 serialize / encodeSaveBundle 生成，
 * 生成后不再手改——它就是「三条新规则没有动存档结构」的证据。
 */
import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { createConfig } from '../src/game/config.ts';
import {
  deserialize,
  move,
  needsLegacyMythMigration,
  serialize,
  type GameState,
} from '../src/game/engine.ts';
import {
  decodeSaveBundle,
  encodeSaveBundle,
  readSaveBundle,
  writeSaveBundle,
} from '../src/ui/save-transfer.ts';
import {
  detectVersionChange,
  versionChangeText,
  writeSeenVersion,
} from '../src/ui/version.ts';
import { GAME_VERSION, LEGACY_VERSION, VERSION_NOTES } from '../src/game/meta.ts';
import type { KV } from '../src/ui/storage.ts';

interface SaveFixture {
  note: string;
  game: string;
  best: string;
  codex: string;
  code: string;
}

const fixture = JSON.parse(
  readFileSync(new URL('./fixtures/v3.4.0-save.json', import.meta.url), 'utf8'),
) as SaveFixture;
const mislabeled = JSON.parse(
  readFileSync(new URL('./fixtures/v3.0.0-mislabeled-save.json', import.meta.url), 'utf8'),
) as Record<string, unknown>;

/** v3 存档的字段集合：三条新规则不许给它加字段 */
const V3_FIELDS = [
  'buffs',
  'moves',
  'ranks',
  'score',
  'sig',
  'size',
  'trueWon',
  'v',
  'variants',
  'won',
];

function kvOf(entries: Record<string, string> = {}): KV {
  const map = new Map(Object.entries(entries));
  return {
    get: (key) => map.get(key) ?? null,
    set: (key, value) => {
      map.set(key, value);
    },
    remove: (key) => {
      map.delete(key);
    },
  };
}

function variantsOf(state: GameState): (string | null)[] {
  return state.cells.map((tile) => tile?.variant ?? null);
}

test('5.4-1 老存档直接加载：棋盘 16 格、分数、步数、图鉴计数、增益逐项相等', () => {
  const config = createConfig();
  const saved = JSON.parse(fixture.game) as {
    v: number;
    size: number;
    sig: string;
    ranks: (number | null)[];
    variants: (string | null)[];
    score: number;
    moves: number;
    won: boolean;
    trueWon: boolean;
    buffs: unknown[];
  };
  assert.equal(saved.v, 3);
  assert.equal(saved.sig, 'jun|win|water|lec|liu');

  const state = deserialize(saved, config);
  assert.ok(state, 'v3.4.0 存档应能直接读入');
  assert.equal(state.cells.length, 16);
  assert.deepEqual(
    state.cells.map((tile) => tile?.rank ?? null),
    saved.ranks,
    '16 格等级逐项相等',
  );
  assert.deepEqual(variantsOf(state), saved.variants, '词条 id 逐项相等');
  assert.equal(state.score, saved.score);
  assert.equal(state.moves, saved.moves);
  assert.equal(state.won, saved.won);
  assert.equal(state.trueWon, saved.trueWon);
  assert.deepEqual(state.buffs, saved.buffs, '增益逐项相等');
  // 图鉴计数原样读出
  const codex = JSON.parse(fixture.codex) as Record<string, number>;
  assert.equal(Object.keys(codex).length, 7);
  assert.equal(codex['ji-ying-ying'], 1);
  // 方块 id 唯一
  const ids = state.cells.filter((tile) => tile !== null).map((tile) => tile!.id);
  assert.equal(new Set(ids).size, ids.length);
});

test('5.4-2 存档码往返：导出 → 清空 → 导入，与原始一致', () => {
  const bundle = decodeSaveBundle(fixture.code);
  assert.ok(bundle, 'v3.4.0 存档码应能解码');
  assert.deepEqual(bundle, { game: fixture.game, best: fixture.best, codex: fixture.codex });

  const kv = kvOf({ jun2048: 'old', 'jun2048.best': '1', 'jun2048.codex': '{}' });
  writeSaveBundle(kv, 'jun2048', bundle);
  const read = readSaveBundle(kv, 'jun2048');
  assert.deepEqual(read, bundle, '导入后三个 key 与原始一致');
  // 再导出一次，存档码逐字符相同
  assert.equal(encodeSaveBundle(read), fixture.code);

  // 导入回来的棋局读进引擎，与直接读原始存档一致
  const config = createConfig();
  const fromCode = deserialize(JSON.parse(bundle.game), config);
  const fromRaw = deserialize(JSON.parse(fixture.game), config);
  assert.ok(fromCode && fromRaw);
  assert.deepEqual(variantsOf(fromCode), variantsOf(fromRaw));
  assert.equal(fromCode.score, fromRaw.score);
});

test('5.4-3 旧档迁移不受影响：v3.0.0 误标传奇仍被正确迁移', () => {
  const config = createConfig();
  assert.equal(needsLegacyMythMigration(mislabeled, config), true);
  const restored = deserialize(mislabeled, config, () => 0);
  assert.ok(restored);
  const tiles = restored.cells.filter((tile) => tile !== null);
  assert.equal(tiles.length, 4);
  assert.equal(tiles[0]!.rank, 6);
  assert.equal(tiles[0]!.variant, 'yingtao', '误标的旧 id 换成正确传奇');
  assert.equal(tiles[1]!.variant, 'yingtao', '已经正确的传奇不动');
  assert.equal(tiles[2]!.variant, 'meihui', 'rank 5 上的普通词条不动');
  assert.equal(tiles[3]!.variant, 'xiangjun');
  assert.equal(restored.score, 1024);
  assert.equal(restored.moves, 88);
  assert.equal(restored.won, true);
  assert.equal(restored.trueWon, true);
  assert.deepEqual(restored.buffs, mislabeled.buffs);
  // 回写后不再需要迁移
  assert.equal(needsLegacyMythMigration(serialize(restored, config), config), false);
});

test('5.4-4 新规则不改存档：含记赢赢的棋局存盘 → 读回，variants 完全一致', () => {
  const config = createConfig();
  const state = deserialize(JSON.parse(fixture.game), config);
  assert.ok(state);
  assert.ok(state.cells.some((tile) => tile?.variant === 'ji-ying-ying'), '样本里应有记赢赢');

  const saved = serialize(state, config);
  assert.equal(saved.v, 3, 'SavedGame 仍是 v3');
  assert.deepEqual(Object.keys(saved).sort(), V3_FIELDS, '不新增字段');
  assert.equal(saved.sig, 'jun|win|water|lec|liu');

  const back = deserialize(saved, config);
  assert.ok(back);
  assert.deepEqual(variantsOf(back), saved.variants, '读回后 variants 完全一致');

  // 带着三条新规则走一步（B 例外：记赢赢 + 会成 仍可合成），存档结构照样不变
  const moved = move(state, 'left', config, () => 0, {
    collected: new Set(['sui', 'huicheng']),
  });
  assert.equal(moved.moved, true);
  const after = serialize(moved.state, config);
  assert.deepEqual(Object.keys(after).sort(), V3_FIELDS, '走一步后也不新增字段');
  const afterBack = deserialize(after, config);
  assert.ok(afterBack);
  assert.deepEqual(variantsOf(afterBack), after.variants);

  // 规则三：记赢赢与普通词条不相合时，存档里它照样原样保存
  const lonely = deserialize(
    {
      ...JSON.parse(fixture.game),
      ranks: [5, 5, null, null, null, null, null, null, null, null, null, null, null, null, null, null],
      variants: ['ji-ying-ying', 'sui', null, null, null, null, null, null, null, null, null, null, null, null, null, null],
    },
    config,
  );
  assert.ok(lonely);
  const slid = move(lonely, 'right', config, () => 0, { collected: new Set(['sui']) });
  assert.equal(slid.merges.length, 0, '记赢赢 × 隋 不合成');
  assert.deepEqual(variantsOf(deserialize(serialize(slid.state, config), config)!), variantsOf(slid.state));
});

test('5.4-5 版本弹窗：老玩家（有存档、无版本记录）看到 v2.2.2 → 当前版本，只弹一次', () => {
  assert.equal(GAME_VERSION, '4.1.1');
  const kv = kvOf({
    jun2048: fixture.game,
    'jun2048.best': fixture.best,
    'jun2048.codex': fixture.codex,
  });
  const change = detectVersionChange(kv, 'jun2048', GAME_VERSION, LEGACY_VERSION);
  assert.deepEqual(change, { from: LEGACY_VERSION, to: GAME_VERSION });
  const text = versionChangeText(change!, VERSION_NOTES);
  assert.ok(text.includes(`v${LEGACY_VERSION} → v${GAME_VERSION}`), `应显示版本号变动：${text}`);
  assert.ok(text.includes('电脑端图鉴改版'), `v4.1.1 应带更新说明：${text}`);

  // 进入游戏后记下当前版本：同一版本不再弹
  writeSeenVersion(kv, 'jun2048', GAME_VERSION);
  assert.equal(detectVersionChange(kv, 'jun2048', GAME_VERSION, LEGACY_VERSION), null);
});
