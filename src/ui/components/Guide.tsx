/**
 * M3 图鉴：底部抽屉，两页 ——「合成链」+「词条」。
 * 悬念契约：未收录的词条不剧透名字、不显示 x/y 总数，只留一张问号卡；
 * 依赖隐藏产物的配方整行隐藏，产物名在首次触发前打码。
 */
import { useEffect, useRef, type CSSProperties } from 'react';
import {
  GlassDialog,
  GlassDialogClose,
  GlassDialogContent,
  GlassDialogTitle,
} from '@/components/liquid-glass/glass-dialog';
import { GlassTabs } from '@/components/liquid-glass/glass-tabs';
import { allEntries, mythEntries, type GameConfig } from '@/game/config.ts';
import { RARITIES, entryText, huesOf, type CodexEntry } from '@/game/codex.ts';
import { MYTH_RECIPES, RECIPES, specialProduct, type TileMatcher } from '@/game/recipes.ts';
import { loreOf } from '@/game/lore.ts';
import type { Controller, SheetTab, Snapshot } from '../controller.ts';
import { IconClose } from '../icons.tsx';
import { MiniTile } from './Tile.tsx';

function recipeMini(config: GameConfig, matcher: TileMatcher) {
  return 'variant' in matcher ? (
    <MiniTile config={config} rank={config.codexRank} variant={matcher.variant} />
  ) : (
    <MiniTile config={config} rank={matcher.rank} />
  );
}

function ChainPane({ snap }: { snap: Snapshot }) {
  const { config, codex: counts } = snap;
  const tiers = config.tiers;
  const top = tiers[tiers.length - 1];
  if (!top) return null;
  // 传奇是真通关之后的隐藏延伸：记赢赢首次收集前，这一整节都不存在
  const mythUnlocked = (counts['ji-ying-ying'] ?? 0) > 0;
  let intro =
    config.codex === undefined
      ? `两枚同级相碰，合成下一级。${top.name} 是这套体系的终点，不会再合成。`
      : `两枚同级相碰，合成下一级。${top.name} 之后没有固定名字了——每次合成都随机抽一条词条，收进图鉴。稀有度只影响出现概率，任意两条词条都能合。`;
  if (mythUnlocked && (config.codex?.myths?.length ?? 0) > 0) {
    intro += '传奇是当前最高的等级，只能由两枚记赢赢相撞召来。';
  }

  const rows = [];
  for (let rank = 0; rank < tiers.length - 1; rank += 1) {
    rows.push(
      <div className="chain__row" key={rank}>
        <MiniTile config={config} rank={rank} />
        <span className="chain__times">×2</span>
        <span className="chain__arrow">→</span>
        <MiniTile config={config} rank={rank + 1} />
        <span className="chain__name">{tiers[rank + 1]?.name}</span>
      </div>,
    );
  }
  rows.push(
    <div className="chain__row chain__row--final" key="final">
      <MiniTile config={config} rank={tiers.length - 1} />
      <span className="chain__times">×2</span>
      <span className="chain__arrow">→</span>
      <MiniTile config={config} rank={config.codexRank} mystery />
      <span className="chain__name">
        {config.codex === undefined ? `${top.name} · 终点` : '随机词条 · 图鉴收录'}
      </span>
    </div>,
  );

  const recipeRows = [];
  if (config.codex !== undefined) {
    for (const recipe of RECIPES) {
      const product = specialProduct(recipe.product);
      if (!product) continue;
      const known = (counts[product.entry.id] ?? 0) > 0;
      // 真通关配方是隐藏内容：首次触发前连配方行都不显示，留给玩家探索
      if (product.trueWin && !known) continue;
      // 依赖隐藏产物的延伸配方（记赢赢 + 会成）：记赢赢首次触发前也整行隐藏
      if (product.revealAfter && (counts[product.revealAfter] ?? 0) === 0) continue;
      const buffText = product.buff.moves < 0 ? '永久' : `${product.buff.moves}步`;
      recipeRows.push(
        <div className="chain__row chain__row--recipe" key={recipe.product}>
          {recipeMini(config, recipe.a)}
          <span className="chain__times">+</span>
          {recipeMini(config, recipe.b)}
          <span className="chain__arrow">→</span>
          {known ? (
            <MiniTile config={config} rank={config.codexRank} variant={product.entry.id} />
          ) : (
            <MiniTile config={config} rank={config.codexRank} mystery />
          )}
          <span className="chain__name">
            {known
              ? `${product.entry.name} · ×${product.buff.mult}/${buffText}${product.trueWin ? ' · 真通关' : ''}`
              : '？？？ · 特殊合成'}
          </span>
        </div>,
      );
    }
  }

  const myths = config.codex?.myths ?? [];
  const mythRows = [];
  if (mythUnlocked && myths.length > 0) {
    const knownMyth = myths.find((entry) => (counts[entry.id] ?? 0) > 0);
    const mythPoints = config.codex?.mythPoints ?? 512;
    for (const recipe of MYTH_RECIPES) {
      if ((counts[recipe.revealAfter] ?? 0) === 0) continue;
      mythRows.push(
        <div className="chain__row chain__row--recipe chain__row--myth" key={recipe.revealAfter}>
          {recipeMini(config, recipe.a)}
          <span className="chain__times">×2</span>
          <span className="chain__arrow">→</span>
          {knownMyth ? (
            <MiniTile config={config} rank={config.mythRank} variant={knownMyth.id} />
          ) : (
            <MiniTile config={config} rank={config.mythRank} mystery />
          )}
          <span className="chain__name">{`传奇词条 · 随机抽取 · +${mythPoints}`}</span>
        </div>,
      );
    }
  }

  return (
    <div className="chain">
      <p className="chain__intro">{intro}</p>
      {rows}
      {config.codex !== undefined && (
        <>
          <p className="chain__section">特殊配方 · 相撞即合 · 产物首次触发前打码</p>
          {recipeRows}
        </>
      )}
      {mythRows.length > 0 && (
        <>
          <p className="chain__section chain__section--myth">传奇 · 相撞即合 · 产物随机</p>
          {mythRows}
          <p className="chain__section-hint">两枚传奇相撞，也会再召来一位传奇。</p>
        </>
      )}
    </div>
  );
}

function CodexCard({ entry, times, config }: { entry: CodexEntry; times: number; config: GameConfig }) {
  const { hue, hue2 } = huesOf(entry, config.codex?.entries ?? [], entry.id);
  const rarity = RARITIES[entry.rarity];
  const name = entryText(entry);
  const desc = loreOf(entry.id);
  return (
    <article
      className="card"
      data-entry={entry.id}
      data-rarity={entry.rarity}
      data-kind={entry.kind ?? 'entry'}
      data-mythic={entry.mythic ? '1' : undefined}
      style={{ '--hue': hue, '--hue2': hue2, '--rarity': rarity.color } as CSSProperties}
    >
      <div className="card__face">
        <span
          className={`card__name${[...name].length > 3 ? ' card__name--small' : ''}${entry.ring ? ' card__name--ring' : ''}`}
        >
          {name}
        </span>
      </div>
      <div className="card__meta">
        <span className="card__rarity">{entry.kind === 'special' ? '特殊合成' : rarity.label}</span>
        {times > 1 && <span className="card__times">×{times}</span>}
      </div>
      {/* 没有解释文案的词条（隋 / 李娜）不显示说明区 */}
      {desc.length > 0 && <p className="card__desc">{desc}</p>}
    </article>
  );
}

function Mystery({ text, myth = false }: { text: string; myth?: boolean }) {
  return (
    <div className={`mystery${myth ? ' mystery--myth' : ''}`}>
      <div className="mystery__face">
        <span className="mystery__mark">？</span>
      </div>
      <p className="mystery__text">{text}</p>
    </div>
  );
}

function CodexPane({ snap }: { snap: Snapshot }) {
  const { config, codex: counts } = snap;
  const entries = allEntries(config);
  const got = snap.collected;
  const total = entries.length;
  const complete = got >= total;
  const normalEntries = entries.filter((entry) => entry.rarity !== 'myth');
  const normalCollected = normalEntries.filter((entry) => (counts[entry.id] ?? 0) > 0);
  const mythList = mythEntries(config);
  const mythCollected = mythList.filter((entry) => (counts[entry.id] ?? 0) > 0);

  return (
    <div className="codex">
      <div className="codex__head">
        <span className="codex__progress">
          {complete ? `全部收录 · 共 ${total} 条` : got === 0 ? '图鉴还是空白的' : `已收录 ${got} 条`}
        </span>
        {complete && <span className="codex__badge">✦ 集齐</span>}
      </div>
      {/* 未集齐时不写总数（保持悬念），集齐后才揭示总数 */}
      <div
        className="codex__bar"
        role="progressbar"
        aria-valuemin={0}
        aria-valuemax={total}
        aria-valuenow={got}
        aria-label="图鉴收集进度"
      >
        <span className="codex__bar-fill" style={{ width: `${total > 0 ? Math.round((got / total) * 100) : 0}%` }} />
      </div>

      {normalCollected.length > 0 && (
        <div className="codex__grid">
          {normalCollected.map((entry) => (
            <CodexCard key={entry.id} entry={entry} times={counts[entry.id] ?? 0} config={config} />
          ))}
        </div>
      )}
      {normalCollected.length < normalEntries.length && (
        <Mystery text="还没收录的词条，继续合成才能揭开" />
      )}

      {mythList.length > 0 && (
        <section className="codex__section codex__section--myth">
          <h3 className="codex__section-title">
            传奇<span className="codex__section-tag">最高等级</span>
          </h3>
          <p className="codex__section-hint">
            {mythCollected.length > 0 ? `已现世 ${mythCollected.length} 位` : '藏得最深，尚未现世'}
          </p>
          {mythCollected.length > 0 ? (
            <div className="codex__grid codex__grid--myth">
              {mythCollected.map((entry) => (
                <CodexCard key={entry.id} entry={entry} times={counts[entry.id] ?? 0} config={config} />
              ))}
            </div>
          ) : (
            <Mystery myth text="传奇藏得最深，继续探索才有机会见到" />
          )}
        </section>
      )}

      {complete && (
        <div className="codex__continue">
          <span className="codex__continue-text">未完待续</span>
          <p className="codex__continue-hint">新的词条还在路上，先把这一页收好</p>
        </div>
      )}
    </div>
  );
}

export function Guide({ controller, snap }: { controller: Controller; snap: Snapshot }) {
  const got = snap.collected;

  // 焦点：抽屉打开时记住触发元素，关闭后还回去（7.9 I3 / I5）。
  // 捕获放在渲染阶段：这时玻璃面板还没把焦点移进抽屉，拿到的才是真正的触发元素。
  const returnFocus = useRef<HTMLElement | null>(null);
  const wasOpen = useRef(false);
  if (snap.guideOpen && !wasOpen.current) {
    const active = document.activeElement;
    returnFocus.current = active instanceof HTMLElement && active !== document.body ? active : null;
  }
  wasOpen.current = snap.guideOpen;

  useEffect(() => {
    if (snap.guideOpen) return;
    const target = returnFocus.current;
    returnFocus.current = null;
    if (!target) return;
    const restore = (): void => {
      if (target.isConnected) target.focus({ preventScroll: true });
    };
    restore();
    const timer = window.setTimeout(restore, 340);
    return () => window.clearTimeout(timer);
  }, [snap.guideOpen]);
  return (
    <GlassDialog
      open={snap.guideOpen}
      onOpenChange={(open) => {
        if (!open) controller.closeGuide();
      }}
    >
      <GlassDialogContent className="guide !top-auto !bottom-0 !m-0 !h-[88dvh] !max-h-[88dvh] !w-full !max-w-none !rounded-b-none !px-4 !pt-3 !pb-[calc(12px+env(safe-area-inset-bottom))]">
        <div className="guide__grip" aria-hidden="true" />
        <div className="guide__head">
          <GlassDialogTitle className="guide__title">图鉴</GlassDialogTitle>
          <GlassDialogClose className="guide__close" aria-label="关闭图鉴">
            <IconClose />
          </GlassDialogClose>
        </div>
        <GlassTabs
          aria-label="图鉴分类"
          size="lg"
          className="guide__tabs"
          value={snap.guideTab}
          onValueChange={(value) => controller.openGuide(value as SheetTab)}
          options={[
            { value: 'chain', label: '合成链' },
            { value: 'codex', label: got > 0 ? `词条 ${got}` : '词条' },
          ]}
        />
        <div className="guide__body">
          {snap.guideTab === 'chain' ? <ChainPane snap={snap} /> : <CodexPane snap={snap} />}
        </div>
        {/* 「关于」是低频功能：放进图鉴底部，远离主操作区，避免误触 */}
        <div className="guide__foot">
          <button type="button" className="guide__about" onClick={() => controller.openAbout()}>
            关于本作 · 版本与仓库
          </button>
        </div>
      </GlassDialogContent>
    </GlassDialog>
  );
}
