#!/usr/bin/env node
/**
 * 从网页版规则源码导出 Wear OS core 的内容数据与差分测试向量。
 *
 * 产物：
 *   - watch/core/src/main/kotlin/com/idealismo/watercube/core/ContentGenerated.kt
 *   - watch/core/src/test/resources/golden.json
 *
 * 用法：
 *   node scripts/export-watch-content.mjs          # 重新生成
 *   node scripts/export-watch-content.mjs --check  # 只比较，不写文件
 */
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import {
  DEFAULT_CONFIG,
  DEFAULT_SPAWN,
  TIERS,
} from '../src/game/config.ts';
import {
  CODEX_ENTRIES,
  COLLECTED_FACTOR,
  LEGACY_MISLABELED_MYTH_IDS,
  MIN_WEIGHT,
  MYTH_ENTRIES,
  PARTNER_BOOST,
  RARITIES,
  WEIGHT_CAP,
} from '../src/game/codex.ts';
import {
  MYTH_RECIPES,
  PRODUCTS,
  RECIPES,
  specialEntries,
} from '../src/game/recipes.ts';
import { LORE } from '../src/game/lore.ts';
import {
  ABOUT_TEXT,
  GAME_NAME,
  GAME_TAGLINE,
  GAME_VERSION,
  LEGACY_VERSION,
  VERSION_NOTES,
} from '../src/game/meta.ts';
import {
  SAVE_CODE_PREFIX,
  decodeSaveBundle,
  encodeSaveBundle,
  summarizeSaveBundle,
} from '../src/ui/save-transfer.ts';
import {
  canMove,
  createGame,
  deserialize,
  move,
  needsLegacyMythMigration,
  serialize,
} from '../src/game/engine.ts';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const GENERATED_KT = path.join(
  ROOT,
  'watch/core/src/main/kotlin/com/idealismo/watercube/core/ContentGenerated.kt',
);
const GOLDEN_JSON = path.join(ROOT, 'watch/core/src/test/resources/golden.json');

if (!DEFAULT_CONFIG.codex) throw new Error('DEFAULT_CONFIG 缺少 codex');

/* ------------------------------------------------------------------ */
/* Kotlin 字面量                                                        */
/* ------------------------------------------------------------------ */

function ktString(value) {
  let out = '"';
  for (const ch of value) {
    const code = ch.codePointAt(0);
    if (ch === '\\') out += '\\\\';
    else if (ch === '"') out += '\\"';
    else if (ch === '$') out += '\\$';
    else if (ch === '\n') out += '\\n';
    else if (ch === '\r') out += '\\r';
    else if (ch === '\t') out += '\\t';
    else if (code < 0x20) out += `\\u${code.toString(16).padStart(4, '0')}`;
    else out += ch;
  }
  return `${out}"`;
}

function ktDouble(value) {
  if (!Number.isFinite(value)) throw new Error(`非有限数字：${value}`);
  if (Number.isInteger(value)) return `${value}.0`;
  return String(value);
}

function ktInt(value) {
  if (!Number.isInteger(value)) throw new Error(`不是整数：${value}`);
  return String(value);
}

function ktNullableString(value) {
  return value === undefined || value === null ? 'null' : ktString(value);
}

function ktNullableInt(value) {
  return value === undefined || value === null ? 'null' : ktInt(value);
}

function ktCodexEntry(entry) {
  return (
    'CodexEntry(' +
    `id = ${ktString(entry.id)}, ` +
    `name = ${ktString(entry.name)}, ` +
    `rarity = ${ktString(entry.rarity)}, ` +
    `kind = ${ktNullableString(entry.kind)}, ` +
    `ring = ${entry.ring === true}, ` +
    `tileName = ${ktNullableString(entry.tileName)}, ` +
    `recipe = ${ktNullableString(entry.recipe)}, ` +
    `weight = ${ktDouble(entry.weight ?? 1)}, ` +
    `hue = ${ktNullableInt(entry.hue)}, ` +
    `hue2 = ${ktNullableInt(entry.hue2)}, ` +
    `mythic = ${entry.mythic === true}` +
    ')'
  );
}

function ktTier(tier) {
  return (
    'Tier(' +
    `id = ${ktString(tier.id)}, ` +
    `label = ${ktString(tier.label)}, ` +
    `sup = ${ktNullableString(tier.sup)}, ` +
    `name = ${ktString(tier.name)}, ` +
    `points = ${ktInt(tier.points)}, ` +
    `latin = ${tier.latin === true}` +
    ')'
  );
}

function ktSpawnRule(rule) {
  return `SpawnRule(rank = ${ktInt(rule.rank)}, weight = ${ktDouble(rule.weight)})`;
}

function ktMatcher(matcher) {
  if ('variant' in matcher) {
    return `TileMatcher.Variant(${ktString(matcher.variant)})`;
  }
  return `TileMatcher.Rank(${ktInt(matcher.rank)})`;
}

function ktRecipe(recipe) {
  return `Recipe(a = ${ktMatcher(recipe.a)}, b = ${ktMatcher(recipe.b)}, product = ${ktString(recipe.product)})`;
}

function ktMythRecipe(recipe) {
  return `MythRecipe(a = ${ktMatcher(recipe.a)}, b = ${ktMatcher(recipe.b)}, revealAfter = ${ktString(recipe.revealAfter)})`;
}

function ktBuffDef(buff) {
  return `BuffDef(id = ${ktString(buff.id)}, label = ${ktString(buff.label)}, mult = ${ktDouble(buff.mult)}, moves = ${ktInt(buff.moves)})`;
}

function ktSpecialProduct(product) {
  return (
    'SpecialProduct(' +
    `entry = ${ktCodexEntry(product.entry)}, ` +
    `points = ${ktInt(product.points)}, ` +
    `buff = ${ktBuffDef(product.buff)}, ` +
    `trueWin = ${product.trueWin === true}, ` +
    `revealAfter = ${ktNullableString(product.revealAfter)}` +
    ')'
  );
}

function ktRarity(rarity) {
  return (
    'Rarity(' +
    `id = ${ktString(rarity.id)}, ` +
    `label = ${ktString(rarity.label)}, ` +
    `short = ${ktString(rarity.short)}, ` +
    `color = ${ktString(rarity.color)}` +
    ')'
  );
}

function generateContentKt() {
  const lines = [];
  lines.push('// 自动生成，勿手改。');
  lines.push('// 来源：src/game/{config,codex,recipes,lore,meta}.ts、src/ui/save-transfer.ts');
  lines.push('// 重新生成：node scripts/export-watch-content.mjs');
  lines.push('package com.idealismo.watercube.core');
  lines.push('');
  lines.push('object Content {');
  lines.push(`    const val GAME_NAME: String = ${ktString(GAME_NAME)}`);
  lines.push(`    const val GAME_VERSION: String = ${ktString(GAME_VERSION)}`);
  lines.push(`    const val GAME_TAGLINE: String = ${ktString(GAME_TAGLINE)}`);
  lines.push(`    const val LEGACY_VERSION: String = ${ktString(LEGACY_VERSION)}`);
  lines.push(`    const val ABOUT_TEXT: String = ${ktString(ABOUT_TEXT)}`);
  lines.push(`    const val SAVE_CODE_PREFIX: String = ${ktString(SAVE_CODE_PREFIX)}`);
  lines.push(`    const val COLLECTED_FACTOR: Double = ${ktDouble(COLLECTED_FACTOR)}`);
  lines.push(`    const val MIN_WEIGHT: Double = ${ktDouble(MIN_WEIGHT)}`);
  lines.push(`    const val PARTNER_BOOST: Double = ${ktDouble(PARTNER_BOOST)}`);
  lines.push(`    const val WEIGHT_CAP: Double = ${ktDouble(WEIGHT_CAP)}`);
  lines.push('');
  lines.push('    val VERSION_NOTES: Map<String, String> = mapOf(');
  for (const [version, note] of Object.entries(VERSION_NOTES)) {
    lines.push(`        ${ktString(version)} to ${ktString(note)},`);
  }
  lines.push('    )');
  lines.push('');

  lines.push('    val TIERS: List<Tier> = listOf(');
  for (const tier of TIERS) lines.push(`        ${ktTier(tier)},`);
  lines.push('    )');
  lines.push('');

  lines.push('    val DEFAULT_SPAWN: List<SpawnRule> = listOf(');
  for (const rule of DEFAULT_SPAWN) lines.push(`        ${ktSpawnRule(rule)},`);
  lines.push('    )');
  lines.push('');

  lines.push('    val CODEX_ENTRIES: List<CodexEntry> = listOf(');
  for (const entry of CODEX_ENTRIES) lines.push(`        ${ktCodexEntry(entry)},`);
  lines.push('    )');
  lines.push('');

  lines.push('    val MYTH_ENTRIES: List<CodexEntry> = listOf(');
  for (const entry of MYTH_ENTRIES) lines.push(`        ${ktCodexEntry(entry)},`);
  lines.push('    )');
  lines.push('');

  lines.push('    val PRODUCTS: Map<String, SpecialProduct> = linkedMapOf(');
  for (const [id, product] of Object.entries(PRODUCTS)) {
    lines.push(`        ${ktString(id)} to ${ktSpecialProduct(product)},`);
  }
  lines.push('    )');
  lines.push('');

  const specialList = specialEntries();
  if (specialList.length !== Object.keys(PRODUCTS).length) {
    throw new Error('specialEntries() 与 PRODUCTS 数量不一致');
  }
  lines.push('    val SPECIALS: List<CodexEntry> = listOf(');
  for (const entry of specialList) lines.push(`        ${ktCodexEntry(entry)},`);
  lines.push('    )');
  lines.push('');

  lines.push('    val RECIPES: List<Recipe> = listOf(');
  for (const recipe of RECIPES) lines.push(`        ${ktRecipe(recipe)},`);
  lines.push('    )');
  lines.push('');

  lines.push('    val MYTH_RECIPES: List<MythRecipe> = listOf(');
  for (const recipe of MYTH_RECIPES) lines.push(`        ${ktMythRecipe(recipe)},`);
  lines.push('    )');
  lines.push('');

  lines.push('    val RARITIES: Map<String, Rarity> = linkedMapOf(');
  for (const [id, rarity] of Object.entries(RARITIES)) {
    lines.push(`        ${ktString(id)} to ${ktRarity(rarity)},`);
  }
  lines.push('    )');
  lines.push('');

  lines.push('    val LORE: Map<String, String> = linkedMapOf(');
  for (const [id, text] of Object.entries(LORE)) {
    lines.push(`        ${ktString(id)} to ${ktString(text)},`);
  }
  lines.push('    )');
  lines.push('');

  lines.push('    val LEGACY_MISLABELED_MYTH_IDS: List<String> = listOf(');
  for (const id of LEGACY_MISLABELED_MYTH_IDS) lines.push(`        ${ktString(id)},`);
  lines.push('    )');
  lines.push('');

  const config = DEFAULT_CONFIG;
  const codex = config.codex;
  lines.push('    val DEFAULT_CONFIG: GameConfig = GameConfig(');
  lines.push(`        size = ${ktInt(config.size)},`);
  lines.push('        tiers = TIERS,');
  lines.push('        spawn = DEFAULT_SPAWN,');
  lines.push(`        winRank = ${ktInt(config.winRank)},`);
  lines.push(`        undoLimit = ${ktInt(config.undoLimit)},`);
  lines.push(`        storageKey = ${ktString(config.storageKey)},`);
  lines.push('        codex = CodexConfig(');
  lines.push('            entries = CODEX_ENTRIES,');
  lines.push(`            points = ${ktInt(codex.points)},`);
  lines.push('            specials = SPECIALS,');
  lines.push('            myths = MYTH_ENTRIES,');
  lines.push(`            mythPoints = ${ktInt(codex.mythPoints ?? 512)},`);
  lines.push('        ),');
  lines.push(`        codexRank = ${ktInt(config.codexRank)},`);
  lines.push(`        mythRank = ${ktInt(config.mythRank)},`);
  lines.push(`        maxRank = ${ktInt(config.maxRank)},`);
  lines.push(`        tiersSignature = ${ktString(config.tiersSignature)},`);
  lines.push('    )');
  lines.push('}');
  lines.push('');
  return lines.join('\n');
}

/* ------------------------------------------------------------------ */
/* golden 向量：RNG 与编码                                              */
/* ------------------------------------------------------------------ */

const CONFIG = DEFAULT_CONFIG;
const SIG = CONFIG.tiersSignature;
const SIZE = CONFIG.size;

function mulberry32(seed) {
  let a = seed >>> 0;
  return function next() {
    a = (a + 0x6d2b79f5) | 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t = (t + Math.imul(t ^ (t >>> 7), t | 61)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function rngFromSpec(spec) {
  if (spec.kind === 'mulberry32') return mulberry32(spec.seed);
  if (spec.kind === 'sequence') {
    const values = spec.values;
    if (!Array.isArray(values) || values.length === 0) {
      throw new Error('sequence rng 不能为空');
    }
    let index = 0;
    return () => values[Math.min(index++, values.length - 1)];
  }
  throw new Error(`未知 rng 类型：${spec.kind}`);
}

const MUL_SEED = (seed) => ({ kind: 'mulberry32', seed });
const SEQ = (...values) => ({ kind: 'sequence', values });

function encodeBuff(buff) {
  return {
    id: buff.id,
    label: buff.label,
    mult: buff.mult,
    movesLeft: buff.movesLeft,
  };
}

function encodeState(state) {
  return {
    cells: state.cells.map((tile) =>
      tile
        ? {
            id: tile.id,
            rank: tile.rank,
            variant: tile.variant === undefined ? null : tile.variant,
          }
        : null,
    ),
    score: state.score,
    moves: state.moves,
    nextId: state.nextId,
    won: state.won,
    trueWon: state.trueWon,
    buffs: state.buffs.map(encodeBuff),
    over: state.over,
  };
}

function encodeMaybeState(state) {
  return state ? encodeState(state) : null;
}

function encodeResult(result) {
  return {
    moved: result.moved,
    state: encodeState(result.state),
    slides: result.slides.map((slide) => ({
      id: slide.id,
      rank: slide.rank,
      from: slide.from,
      to: slide.to,
    })),
    merges: result.merges.map((merge) => ({
      sources: [...merge.sources],
      targetId: merge.targetId,
      rank: merge.rank,
      cell: merge.cell,
      gained: merge.gained,
      variant: merge.variant === undefined ? null : merge.variant,
    })),
    spawn: result.spawn
      ? { id: result.spawn.id, rank: result.spawn.rank, cell: result.spawn.cell }
      : null,
    scoreGain: result.scoreGain,
    justWon: result.justWon,
    justTrueWon: result.justTrueWon,
    codexDraws: result.codexDraws.map((draw) => ({
      entryId: draw.entryId,
      name: draw.name,
      cell: draw.cell,
    })),
  };
}

function encodeSaved(saved) {
  return {
    v: saved.v,
    size: saved.size,
    sig: saved.sig,
    ranks: saved.ranks.map((rank) => (rank === null ? null : rank)),
    variants: saved.variants.map((variant) =>
      variant === undefined ? null : variant,
    ),
    score: saved.score,
    moves: saved.moves,
    won: saved.won,
    trueWon: saved.trueWon,
    buffs: saved.buffs.map(encodeBuff),
  };
}

/* ------------------------------------------------------------------ */
/* 构造局面                                                            */
/* ------------------------------------------------------------------ */

function board(rows, opts = {}) {
  const cells = new Array(SIZE * SIZE).fill(null);
  let id = 1;
  for (let r = 0; r < SIZE; r += 1) {
    const row = rows[r] ?? [];
    for (let c = 0; c < SIZE; c += 1) {
      const spec = row[c] ?? null;
      if (spec === null || spec === undefined) continue;
      if (typeof spec === 'number') {
        cells[r * SIZE + c] = { id: id++, rank: spec };
      } else {
        cells[r * SIZE + c] = { id: id++, rank: spec[0], variant: spec[1] };
      }
    }
  }
  return {
    cells,
    score: opts.score ?? 0,
    moves: opts.moves ?? 0,
    nextId: opts.nextId ?? id,
    won: opts.won ?? false,
    trueWon: opts.trueWon ?? false,
    buffs: (opts.buffs ?? []).map((buff) => ({ ...buff })),
    over: opts.over ?? false,
  };
}

function makeBoard(placements, opts = {}) {
  const rows = Array.from({ length: SIZE }, () => Array(SIZE).fill(null));
  for (const [r, c, spec] of placements) rows[r][c] = spec;
  return board(rows, opts);
}

function makeScenario(name, initialState, rngSpec, dirs, collected = []) {
  const rng = rngFromSpec(rngSpec);
  const collectedSet = new Set(collected);
  let state = initialState;
  const steps = [];
  for (const dir of dirs) {
    const result = move(state, dir, CONFIG, rng, { collected: collectedSet });
    steps.push({ dir, result: encodeResult(result) });
    state = result.state;
  }
  return {
    name,
    rng: rngSpec,
    initial: encodeState(initialState),
    collected: [...collectedSet],
    canMoveBefore: canMove(initialState, CONFIG),
    steps,
    final: encodeState(state),
    canMoveAfter: canMove(state, CONFIG),
  };
}

/* ------------------------------------------------------------------ */
/* golden 向量：生成                                                    */
/* ------------------------------------------------------------------ */

function generateGolden() {
  /* 1. createGame */
  const createCases = [];
  const addCreate = (name, rngSpec) => {
    const rng = rngFromSpec(rngSpec);
    const state = createGame(CONFIG, rng);
    createCases.push({
      name,
      rng: rngSpec,
      state: encodeState(state),
      canMove: canMove(state, CONFIG),
    });
  };
  for (const seed of [0, 1, 7, 42, 123456789, 0x7fffffff, -12345]) {
    addCreate(`seed-${seed}`, MUL_SEED(seed));
  }
  addCreate('sequence-all-zero', SEQ(0, 0, 0, 0));
  addCreate('sequence-varied', SEQ(0.99, 0.99, 0.5, 0.9));
  addCreate('sequence-clamped', SEQ(-1, 2, 0, -5));

  /* 2. 多步移动 */
  const scenarios = [];

  // 普通合并 / 三连 / 四连 / 四个方向
  scenarios.push(
    makeScenario(
      'plain-pair-left',
      makeBoard([
        [0, 0, 0],
        [0, 1, 0],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'four-merge-left',
      makeBoard([
        [0, 0, 0],
        [0, 1, 0],
        [0, 2, 0],
        [0, 3, 0],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'three-merge-left',
      makeBoard([
        [0, 0, 0],
        [0, 1, 0],
        [0, 2, 0],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'dir-right',
      makeBoard([
        [0, 0, 1],
        [0, 1, 1],
      ]),
      SEQ(0),
      ['right'],
    ),
  );
  scenarios.push(
    makeScenario(
      'dir-left',
      makeBoard([
        [0, 2, 1],
        [0, 3, 1],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'dir-up',
      makeBoard([
        [0, 0, 2],
        [1, 0, 2],
      ]),
      SEQ(0),
      ['up'],
    ),
  );
  scenarios.push(
    makeScenario(
      'dir-down-wins',
      makeBoard([
        [0, 0, 3],
        [1, 0, 3],
      ]),
      SEQ(0),
      ['down'],
    ),
  );

  // 特殊配方（7 种产物）
  scenarios.push(
    makeScenario(
      'special-sui-jun',
      makeBoard([
        [0, 0, [5, 'sui']],
        [0, 1, 0],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'special-sui-jun-edge',
      makeBoard([
        [0, 0, 0],
        [0, 1, [5, 'sui']],
        [0, 2, 0],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'special-sui-jun-ring',
      makeBoard([
        [0, 0, [5, 'sui-ring']],
        [0, 1, 0],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'special-shui-gang',
      makeBoard([
        [0, 0, [5, 'sui']],
        [0, 1, [5, 'gang']],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'special-lina',
      makeBoard([
        [0, 0, [5, 'li']],
        [0, 1, [5, 'na']],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'special-lina-reversed',
      makeBoard([
        [0, 0, [5, 'na']],
        [0, 1, [5, 'li']],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'special-miao',
      makeBoard([
        [0, 0, [5, 'biao']],
        [0, 1, 2],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'special-ji-ying-ying',
      makeBoard([
        [0, 0, [5, 'ji']],
        [0, 1, 1],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'special-ji-ying-ying-already-true-won',
      makeBoard(
        [
          [0, 0, [5, 'ji']],
          [0, 1, 1],
        ],
        { trueWon: true },
      ),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'special-ji-hui-cheng',
      makeBoard([
        [0, 0, [5, 'ji-ying-ying']],
        [0, 1, [5, 'huicheng']],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'special-multi-buff',
      makeBoard([
        [0, 0, [5, 'sui']],
        [0, 1, 0],
        [1, 0, [5, 'li']],
        [1, 1, [5, 'na']],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'special-plus-entry',
      makeBoard([
        [0, 0, [5, 'sui-jun']],
        [0, 1, [5, 'bayi']],
      ]),
      SEQ(0),
      ['left'],
    ),
  );

  // 词条 / 传奇
  scenarios.push(
    makeScenario(
      'codex-old-five-draw',
      makeBoard([
        [0, 0, 4],
        [0, 1, 4],
      ]),
      SEQ(0.43, 0, 0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'codex-any-pair',
      makeBoard([
        [0, 0, [5, 'sui']],
        [0, 1, [5, 'ji']],
      ]),
      SEQ(0, 0, 0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'myth-from-ji-ying-ying',
      makeBoard([
        [0, 1, [5, 'ji-ying-ying']],
        [0, 2, [5, 'ji-ying-ying']],
      ]),
      SEQ(0.3, 0, 0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'myth-myth-pair',
      makeBoard([
        [0, 0, [6, 'yingtao']],
        [0, 1, [6, 'jiasheng']],
      ]),
      SEQ(0.3, 0, 0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'myth-vs-codex-slide',
      makeBoard([
        [0, 1, [5, 'sui']],
        [0, 2, [6, 'yingtao']],
      ]),
      SEQ(0, 0),
      ['left'],
    ),
  );

  // v4.1.0：规则一（已收录降权）/ 规则二（伙伴加权）/ 规则三（记赢赢只认记赢赢和会成）
  scenarios.push(
    makeScenario(
      'rule1-collected-sui-lowers-weight',
      makeBoard([
        [0, 0, 4],
        [0, 1, 4],
      ]),
      SEQ(0.1, 0, 0),
      ['left'],
      ['sui'],
    ),
  );
  scenarios.push(
    makeScenario(
      'rule1-all-collected-same-as-empty',
      makeBoard([
        [0, 0, 4],
        [0, 1, 4],
      ]),
      SEQ(0.43, 0, 0),
      ['left'],
      CONFIG.codex.entries.map((entry) => entry.id),
    ),
  );
  scenarios.push(
    makeScenario(
      'rule2-wanted-gang-boosted',
      makeBoard([
        [0, 0, 4],
        [0, 1, 4],
        [0, 3, [5, 'sui']],
      ]),
      SEQ(0.6, 0, 0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'rule2-wanted-na-from-li',
      makeBoard([
        [0, 0, 4],
        [0, 1, 4],
        [0, 3, [5, 'li']],
      ]),
      SEQ(0.6, 0, 0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'rule3-ji-ying-ying-slides-over-sui',
      makeBoard([
        [0, 1, [5, 'ji-ying-ying']],
        [0, 2, [5, 'sui']],
      ]),
      SEQ(0, 0, 0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'rule3-ji-ying-ying-slides-over-myth',
      makeBoard([
        [0, 1, [5, 'ji-ying-ying']],
        [0, 2, [6, 'yingtao']],
      ]),
      SEQ(0, 0, 0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'rule3-ji-ying-ying-huicheng-special',
      makeBoard([
        [0, 0, [5, 'ji-ying-ying']],
        [0, 1, [5, 'huicheng']],
      ]),
      SEQ(0, 0, 0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'rule3-ji-ying-ying-level-slide',
      makeBoard([
        [0, 1, [5, 'ji-ying-ying']],
        [0, 2, 0],
      ]),
      SEQ(0, 0, 0),
      ['left'],
    ),
  );

  // 无效移动 / 死局
  scenarios.push(
    makeScenario(
      'invalid-packed-with-buff',
      makeBoard(
        [
          [0, 0, 0],
          [0, 1, 1],
          [0, 2, 2],
          [0, 3, 3],
          [1, 0, 4],
          [1, 1, 0],
          [1, 2, 1],
          [1, 3, 2],
          [2, 0, 3],
          [2, 1, 4],
          [2, 2, 0],
          [2, 3, 1],
          [3, 0, 2],
          [3, 1, 3],
          [3, 2, 4],
          [3, 3, 0],
        ],
        {
          buffs: [{ id: 'a', label: 'a', mult: 2, movesLeft: 3 }],
        },
      ),
      SEQ(0.1, 0.2, 0.3),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'over-noop',
      makeBoard(
        [
          [0, 0, 0],
          [0, 1, 1],
          [0, 2, 2],
          [0, 3, 3],
          [1, 0, 4],
          [1, 1, 0],
          [1, 2, 1],
          [1, 3, 2],
          [2, 0, 3],
          [2, 1, 4],
          [2, 2, 0],
          [2, 3, 1],
          [3, 0, 2],
          [3, 1, 3],
          [3, 2, 4],
          [3, 3, 0],
        ],
        { over: true },
      ),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'dead-after-move',
      makeBoard([
        [0, 0, 0],
        [0, 1, 1],
        [0, 2, 2],
        [0, 3, 3],
        [1, 0, 4],
        [1, 1, 0],
        [1, 2, 1],
        [1, 3, 2],
        [2, 0, 3],
        [2, 1, 4],
        [2, 2, 0],
        [2, 3, 1],
        [3, 0, 2],
        [3, 1, 3],
        [3, 2, 4],
      ]),
      SEQ(0, 0),
      ['right'],
    ),
  );

  // 增益
  scenarios.push(
    makeScenario(
      'buffs-multiply',
      makeBoard(
        [
          [0, 0, 0],
          [0, 1, 0],
        ],
        {
          buffs: [
            { id: 'a', label: 'a', mult: 2, movesLeft: 3 },
            { id: 'b', label: 'b', mult: 3, movesLeft: 5 },
          ],
        },
      ),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'buff-ticks-expire-and-permanent',
      makeBoard(
        [
          [0, 0, 0],
          [0, 1, 0],
        ],
        {
          buffs: [
            { id: 'a', label: 'a', mult: 2, movesLeft: 1 },
            { id: 'p', label: 'p', mult: 2, movesLeft: -1 },
          ],
        },
      ),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'buff-permanent-only',
      makeBoard(
        [
          [0, 0, 0],
          [0, 1, 0],
        ],
        {
          buffs: [
            { id: 'ji-ying-ying', label: '记赢赢·长赢', mult: 2, movesLeft: -1 },
          ],
        },
      ),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'buff-created-not-consumed',
      makeBoard([
        [0, 0, [5, 'sui']],
        [0, 1, 0],
        [1, 0, 0],
        [1, 1, 0],
      ]),
      SEQ(0),
      ['left'],
    ),
  );
  scenarios.push(
    makeScenario(
      'buff-next-step-active',
      makeBoard(
        [
          [0, 0, 0],
          [0, 1, 0],
        ],
        {
          buffs: [
            { id: 'sui-jun', label: '水军·蓄水', mult: 2, movesLeft: 8 },
          ],
        },
      ),
      SEQ(0),
      ['left'],
    ),
  );

  // 已通关时再合成，不重复触发
  scenarios.push(
    makeScenario(
      'won-already',
      makeBoard(
        [
          [0, 0, 3],
          [0, 1, 3],
        ],
        { won: true },
      ),
      SEQ(0),
      ['left'],
    ),
  );

  // 连续多步（固定方向序列）
  const pattern = [
    'left',
    'up',
    'right',
    'down',
    'down',
    'left',
    'up',
    'right',
  ];
  const multiDirs = Array.from(
    { length: 32 },
    (_, index) => pattern[index % pattern.length],
  );
  scenarios.push(
    makeScenario(
      'multi-step-seed-7',
      createGame(CONFIG, mulberry32(7)),
      MUL_SEED(101),
      multiDirs,
    ),
  );
  scenarios.push(
    makeScenario(
      'multi-step-seed-42',
      createGame(CONFIG, mulberry32(42)),
      MUL_SEED(202),
      multiDirs,
    ),
  );

  /* 3. canMove 判定 */
  const deadBoard = makeBoard([
    [0, 0, 0],
    [0, 1, 1],
    [0, 2, 2],
    [0, 3, 3],
    [1, 0, 4],
    [1, 1, 0],
    [1, 2, 1],
    [1, 3, 2],
    [2, 0, 3],
    [2, 1, 4],
    [2, 2, 0],
    [2, 3, 1],
    [3, 0, 2],
    [3, 1, 3],
    [3, 2, 4],
    [3, 3, 0],
  ]);
  const canMoveStates = [
    ['dead-full', deadBoard],
    [
      'dead-with-empty',
      makeBoard([
        [0, 0, 0],
        [0, 1, 1],
        [0, 2, 2],
        [0, 3, 3],
        [1, 0, 4],
        [1, 1, 0],
        [1, 2, 1],
        [1, 3, 2],
        [2, 0, 3],
        [2, 1, 4],
        [2, 2, 0],
        [2, 3, 1],
        [3, 0, 2],
        [3, 1, 3],
        [3, 2, null],
        [3, 3, 0],
      ]),
    ],
    [
      'special-adjacent-revives',
      makeBoard([
        [0, 0, 0],
        [0, 1, [5, 'sui']],
        [0, 2, 2],
        [0, 3, 3],
        [1, 0, 4],
        [1, 1, 0],
        [1, 2, 1],
        [1, 3, 2],
        [2, 0, 3],
        [2, 1, 4],
        [2, 2, 0],
        [2, 3, 1],
        [3, 0, 2],
        [3, 1, 3],
        [3, 2, 4],
        [3, 3, 0],
      ]),
    ],
    [
      'codex-pair-movable',
      makeBoard([
        [0, 0, [5, 'sui']],
        [0, 1, [5, 'ji']],
        [0, 2, 0],
        [0, 3, 1],
        [1, 0, 2],
        [1, 1, 3],
        [1, 2, 4],
        [1, 3, 0],
        [2, 0, 1],
        [2, 1, 2],
        [2, 2, 3],
        [2, 3, 4],
        [3, 0, 0],
        [3, 1, 1],
        [3, 2, 2],
        [3, 3, 3],
      ]),
    ],
    [
      'myth-pair-movable',
      makeBoard([
        [0, 0, [6, 'yingtao']],
        [0, 1, [6, 'jiasheng']],
        [0, 2, 0],
        [0, 3, 1],
        [1, 0, 2],
        [1, 1, 3],
        [1, 2, 4],
        [1, 3, 0],
        [2, 0, 1],
        [2, 1, 2],
        [2, 2, 3],
        [2, 3, 4],
        [3, 0, 0],
        [3, 1, 1],
        [3, 2, 2],
        [3, 3, 3],
      ]),
    ],
  ];
  const canMoveCases = canMoveStates.map(([name, state]) => ({
    name,
    state: encodeState(state),
    expected: canMove(state, CONFIG),
  }));

  /* 4. serialize / JSON */
  const saveState1 = makeBoard(
    [
      [0, 0, [5, 'sui']],
      [0, 1, [6, 'yingtao']],
      [0, 2, 0],
      [1, 1, [5, 'ji-ying-ying']],
      [1, 2, 1],
    ],
    {
      score: 2048,
      moves: 77,
      won: true,
      trueWon: true,
      buffs: [
        { id: 'sui-jun', label: '水军·蓄水', mult: 2, movesLeft: 3 },
        { id: 'ji-ying-ying', label: '记赢赢·长赢', mult: 2, movesLeft: -1 },
      ],
    },
  );
  const saveState2 = makeBoard(
    [
      [0, 0, [5, 'sui-ring']],
      [3, 3, [5, 'xiaoyu']],
    ],
    {
      score: 0,
      moves: 0,
      buffs: [
        { id: 'custom', label: '🌧️小雨·测试', mult: 1.5, movesLeft: 2 },
      ],
    },
  );
  const serializeCases = [
    ['mixed-variants-buffs', saveState1],
    ['emoji-buff-label', saveState2],
  ].map(([name, state]) => {
    const saved = serialize(state, CONFIG);
    return {
      name,
      state: encodeState(state),
      saved: encodeSaved(saved),
      json: JSON.stringify(saved),
    };
  });

  /* 5. deserialize（v1/v2/v3、旧档迁移、坏档） */
  function arr16(map = {}) {
    const arr = new Array(SIZE * SIZE).fill(null);
    for (const [key, value] of Object.entries(map)) arr[Number(key)] = value;
    return arr;
  }

  function baseRaw(overrides = {}) {
    return {
      v: 3,
      size: SIZE,
      sig: SIG,
      ranks: arr16(),
      variants: arr16(),
      score: 0,
      moves: 0,
      won: false,
      trueWon: false,
      buffs: [],
      ...overrides,
    };
  }

  const deserializeCases = [];
  function addRaw(name, raw, rngSpec = SEQ(0)) {
    let parsed;
    let expected = null;
    try {
      parsed = JSON.parse(raw);
    } catch {
      parsed = undefined;
    }
    if (parsed !== undefined) {
      try {
        expected = deserialize(parsed, CONFIG, rngFromSpec(rngSpec));
      } catch {
        expected = null;
      }
    }
    deserializeCases.push({
      name,
      raw,
      rng: rngSpec,
      expected: encodeMaybeState(expected),
    });
  }

  addRaw(
    'v3-roundtrip',
    JSON.stringify(
      baseRaw({
        ranks: arr16({ 0: 5, 1: 6, 2: 0, 3: 4 }),
        variants: arr16({ 0: 'sui', 1: 'yingtao' }),
        score: 1024,
        moves: 88,
        won: true,
        trueWon: true,
        buffs: [
          { id: 'ji-ying-ying', label: '记赢赢·长赢', mult: 2, movesLeft: -1 },
        ],
      }),
    ),
    MUL_SEED(7),
  );

  addRaw(
    'v1-normal',
    JSON.stringify({
      v: 1,
      size: SIZE,
      sig: SIG,
      ranks: arr16({ 0: 0, 1: 1 }),
      score: 0,
      moves: 0,
      won: false,
    }),
  );

  addRaw(
    'v2-normal',
    JSON.stringify({
      v: 2,
      size: SIZE,
      sig: SIG,
      ranks: arr16({ 0: 5 }),
      variants: arr16({ 0: 'sui' }),
      score: 10,
      moves: 3,
      won: true,
    }),
  );

  addRaw(
    'v2-buffs-filter-and-refresh',
    JSON.stringify(
      baseRaw({
        v: 2,
        ranks: arr16({ 0: 0 }),
        buffs: [
          { id: 'sui-jun', label: '隋军·蓄水', mult: 2, movesLeft: 2 },
          { id: 'custom', label: '自定义', mult: 2, movesLeft: 1 },
          { bad: true },
          { id: 'x', label: 'x', mult: 0, movesLeft: 1 },
          { id: 'y', label: 'y', mult: 2, movesLeft: 1.5 },
          { id: 'z', label: 'z', mult: 2, movesLeft: -2 },
        ],
      }),
    ),
  );

  addRaw(
    'buffs-not-array',
    JSON.stringify(baseRaw({ buffs: { bad: true } })),
  );

  addRaw('score-floor', JSON.stringify(baseRaw({ score: 12.9, moves: 3 })));

  addRaw('won-nonboolean', JSON.stringify(baseRaw({ won: 1, trueWon: 1 })));

  addRaw(
    'variants-not-array-normal-board',
    JSON.stringify(baseRaw({ variants: 'nope', ranks: arr16({ 0: 0 }) })),
  );

  addRaw(
    'v1-codex-missing-variants',
    JSON.stringify({
      v: 1,
      size: SIZE,
      sig: SIG,
      ranks: arr16({ 0: 5 }),
      score: 0,
      moves: 0,
      won: false,
    }),
  );

  addRaw('invalid-json-nope', 'nope');
  addRaw('invalid-json-empty', '');
  addRaw('json-null', 'null');
  addRaw('json-array', '[]');
  addRaw('bad-size', JSON.stringify(baseRaw({ size: SIZE + 1 })));
  addRaw('bad-sig', JSON.stringify(baseRaw({ sig: 'other' })));
  addRaw(
    'bad-ranks-length',
    JSON.stringify(baseRaw({ ranks: [99], variants: [null] })),
  );
  addRaw('rank-99', JSON.stringify(baseRaw({ ranks: arr16({ 0: 99 }) })));
  addRaw('score-negative', JSON.stringify(baseRaw({ score: -1 })));
  addRaw('score-string', JSON.stringify(baseRaw({ score: '12' })));
  addRaw('moves-fraction', JSON.stringify(baseRaw({ moves: 1.5 })));
  addRaw('moves-negative', JSON.stringify(baseRaw({ moves: -1 })));
  addRaw('moves-string', JSON.stringify(baseRaw({ moves: '3' })));
  addRaw('v4', JSON.stringify(baseRaw({ v: 4 })));
  addRaw('v-string', JSON.stringify(baseRaw({ v: '3' })));
  addRaw(
    'missing-v',
    JSON.stringify({
      size: SIZE,
      sig: SIG,
      ranks: arr16(),
      score: 0,
      moves: 0,
      won: false,
    }),
  );
  addRaw(
    'unknown-variant',
    JSON.stringify(
      baseRaw({
        ranks: arr16({ 0: 5 }),
        variants: arr16({ 0: 'removed-entry' }),
      }),
    ),
  );
  addRaw(
    'codex-missing-variant',
    JSON.stringify(baseRaw({ ranks: arr16({ 0: 5 }) })),
  );
  addRaw(
    'myth-on-codex-rank',
    JSON.stringify(
      baseRaw({
        ranks: arr16({ 0: 5 }),
        variants: arr16({ 0: 'yingtao' }),
      }),
    ),
  );
  addRaw(
    'normal-on-myth-rank',
    JSON.stringify(
      baseRaw({
        ranks: arr16({ 0: 6 }),
        variants: arr16({ 0: 'sui' }),
      }),
    ),
  );
  addRaw(
    'unknown-myth-id',
    JSON.stringify(
      baseRaw({
        ranks: arr16({ 0: 6 }),
        variants: arr16({ 0: 'removed-myth' }),
      }),
    ),
  );
  addRaw(
    'special-sui-jun-valid',
    JSON.stringify(
      baseRaw({
        ranks: arr16({ 0: 5 }),
        variants: arr16({ 0: 'sui-jun' }),
      }),
    ),
  );
  addRaw(
    'special-lina-valid',
    JSON.stringify(
      baseRaw({
        ranks: arr16({ 0: 5 }),
        variants: arr16({ 0: 'lina' }),
      }),
    ),
  );

  const legacyRaw1 = baseRaw({
    ranks: arr16({ 0: 6, 1: 6, 2: 5, 3: 5 }),
    variants: arr16({
      0: 'meihui',
      1: 'yingtao',
      2: 'meihui',
      3: 'xiangjun',
    }),
    score: 1024,
    moves: 88,
    won: true,
    trueWon: true,
    buffs: [
      { id: 'ji-ying-ying', label: '记赢赢·长赢', mult: 2, movesLeft: -1 },
    ],
  });
  addRaw('legacy-myth-migration-one', JSON.stringify(legacyRaw1), SEQ(0));

  const legacyRaw2 = baseRaw({
    ranks: arr16({ 0: 6, 1: 6 }),
    variants: arr16({ 0: 'meihui', 1: 'xiaofeng' }),
  });
  addRaw(
    'legacy-myth-migration-two',
    JSON.stringify(legacyRaw2),
    SEQ(0, 0.3),
  );

  addRaw(
    'legacy-myth-already-correct',
    JSON.stringify(
      baseRaw({
        ranks: arr16({ 0: 6 }),
        variants: arr16({ 0: 'yingtao' }),
      }),
    ),
    SEQ(0),
  );

  /* 6. needsLegacyMythMigration */
  const needsMigrationCases = [];
  function addNeed(name, raw) {
    let expected = false;
    try {
      expected = needsLegacyMythMigration(JSON.parse(raw), CONFIG);
    } catch {
      expected = false;
    }
    needsMigrationCases.push({ name, raw, expected });
  }
  addNeed('legacy-v3', JSON.stringify(legacyRaw1));
  addNeed('legacy-v3-two', JSON.stringify(legacyRaw2));
  addNeed(
    'already-correct',
    JSON.stringify(
      baseRaw({
        ranks: arr16({ 0: 6 }),
        variants: arr16({ 0: 'yingtao' }),
      }),
    ),
  );
  addNeed(
    'legacy-ids-on-codex-rank',
    JSON.stringify(
      baseRaw({
        ranks: arr16({ 0: 5, 1: 5 }),
        variants: arr16({ 0: 'meihui', 1: 'xiaofeng' }),
      }),
    ),
  );
  addNeed(
    'legacy-v2-no-v-check',
    JSON.stringify(
      baseRaw({
        v: 2,
        ranks: arr16({ 0: 6 }),
        variants: arr16({ 0: 'meihui' }),
      }),
    ),
  );
  addNeed('invalid-json', 'nope');
  addNeed('json-array', '[]');
  addNeed('bad-sig', JSON.stringify(baseRaw({ sig: 'other' })));
  addNeed(
    'variants-not-array',
    JSON.stringify(
      baseRaw({
        ranks: arr16({ 0: 6 }),
        variants: 'nope',
      }),
    ),
  );
  addNeed(
    'short-arrays',
    JSON.stringify(
      baseRaw({
        ranks: [6],
        variants: ['meihui'],
      }),
    ),
  );
  addNeed(
    'missing-ranks',
    JSON.stringify({
      v: 3,
      size: SIZE,
      sig: SIG,
      variants: arr16(),
    }),
  );

  /* 7. 存档码 */
  const bundleRoundtrip = {
    game: JSON.stringify({
      v: 3,
      size: 4,
      ranks: [6, null],
      variants: ['yingtao', null],
      buffs: [
        { id: 'ji-ying-ying', label: '记赢赢·长赢', mult: 2, movesLeft: -1 },
      ],
    }),
    best: '4096',
    codex: JSON.stringify({ yingtao: 2, meihui: 1, ji: 3 }),
  };
  const bundleEmoji = {
    game: JSON.stringify({ v: 3, note: '疯狂水立方 🌧️' }),
    best: '0',
    codex: JSON.stringify({ '🌧️': 1, sui: 2 }),
  };
  const bundles = [
    ['roundtrip', bundleRoundtrip],
    ['emoji-zh', bundleEmoji],
    ['only-best', { game: null, best: '12', codex: null }],
    ['empty', { game: null, best: null, codex: null }],
  ];
  const saveCodeCases = bundles.map(([name, bundle]) => {
    const code = encodeSaveBundle(bundle);
    const decoded = decodeSaveBundle(code);
    if (
      !decoded ||
      decoded.game !== bundle.game ||
      decoded.best !== bundle.best ||
      decoded.codex !== bundle.codex
    ) {
      throw new Error(`存档码往返失败：${name}`);
    }
    return {
      name,
      bundle,
      code,
      summary: summarizeSaveBundle(bundle),
    };
  });

  const goodCode = saveCodeCases[0].code;
  const payload = (obj) =>
    SAVE_CODE_PREFIX + Buffer.from(JSON.stringify(obj)).toString('base64url');
  const invalidTexts = [
    ['empty', ''],
    ['hello', 'hello'],
    ['wrong-prefix', 'JWC2.abc'],
    ['bad-base64', `${SAVE_CODE_PREFIX}not-base64!!`],
    ['truncated', goodCode.slice(0, -3)],
    ['v2', payload({ v: 2 })],
    ['bad-best', payload({ v: 1, game: null, best: 'abc', codex: null })],
    ['bad-codex-array', payload({ v: 1, game: null, best: '1', codex: '[]' })],
    ['bad-game-array', payload({ v: 1, game: '[]', best: null, codex: null })],
    [
      'missing-codex-field',
      payload({ v: 1, game: null, best: null }),
    ],
    [
      'codex-not-json',
      payload({ v: 1, game: null, best: null, codex: 'not json' }),
    ],
    ['top-level-array', `${SAVE_CODE_PREFIX}${Buffer.from('[]').toString('base64url')}`],
  ];
  const saveCodeInvalidCases = invalidTexts.map(([name, text]) => {
    if (decodeSaveBundle(text) !== null) {
      throw new Error(`坏存档码未被拒绝：${name}`);
    }
    return { name, text };
  });

  return {
    generatedBy: 'scripts/export-watch-content.mjs',
    rng: 'mulberry32(seed) 或 sequence(values，耗尽后重复最后一个值)',
    createCases,
    scenarios,
    canMoveCases,
    serializeCases,
    deserializeCases,
    needsMigrationCases,
    saveCodeCases,
    saveCodeInvalidCases,
  };
}

function generateGoldenJson() {
  const golden = generateGolden();
  return `${JSON.stringify(golden, null, 2)}\n`;
}

/* ------------------------------------------------------------------ */
/* 入口                                                                */
/* ------------------------------------------------------------------ */

const check = process.argv.includes('--check');
const outputs = [
  { path: GENERATED_KT, content: generateContentKt() },
  { path: GOLDEN_JSON, content: generateGoldenJson() },
];

if (check) {
  const stale = [];
  for (const output of outputs) {
    const current = existsSync(output.path)
      ? readFileSync(output.path, 'utf8')
      : null;
    if (current !== output.content) {
      stale.push(path.relative(ROOT, output.path));
    }
  }
  if (stale.length > 0) {
    console.error(`以下文件已过期，请运行 node scripts/export-watch-content.mjs：`);
    for (const file of stale) console.error(`  - ${file}`);
    process.exit(1);
  }
  console.log('watch 内容与 golden 向量均为最新');
} else {
  for (const output of outputs) {
    mkdirSync(path.dirname(output.path), { recursive: true });
    writeFileSync(output.path, output.content, 'utf8');
    console.log(`已生成 ${path.relative(ROOT, output.path)}`);
  }
}
