/** 方块正面：普通等级 / 词条 / 特殊产物 / 传奇 共用一份，棋盘与图鉴小方块都用它。 */
import { entryById, isMythRank, isVariantRank, type GameConfig, type Tier } from '@/game/config.ts';
import { RARITIES, huesOf, type CodexEntry } from '@/game/codex.ts';
import { specialProduct } from '@/game/recipes.ts';

export interface TileLook {
  rarity: string;
  special: boolean;
  mythic: boolean;
  hue?: number;
  hue2?: number;
  rarityColor?: string;
}

/** 这枚方块的外观参数：稀有度、是否特殊产物、是否金虹、色相 */
export function tileLook(config: GameConfig, rank: number, variant?: string): TileLook {
  if (!isVariantRank(config, rank)) return { rarity: 'tier', special: false, mythic: false };
  const entry: CodexEntry | undefined = variant ? entryById(config, variant) : undefined;
  const special = specialProduct(variant) !== undefined;
  const rarityId = special ? 'legend' : (entry?.rarity ?? (isMythRank(config, rank) ? 'myth' : 'legend'));
  const { hue, hue2 } = huesOf(entry, config.codex?.entries ?? [], variant ?? '');
  return {
    rarity: rarityId,
    special,
    mythic: entry?.mythic === true,
    hue,
    hue2,
    rarityColor: RARITIES[rarityId].color,
  };
}

/** 名字按字数缩字号：1–2 字 / 3 字 / 4 字 / 5 字以上 */
function nameSize(text: string): string {
  const width = [...text].length;
  return width <= 2 ? 'is-s1' : width === 3 ? 'is-s2' : width === 4 ? 'is-s3' : 'is-s4';
}

function TierLabel({ tier }: { tier: Tier }) {
  const stacked = tier.label.includes(' ');
  return (
    <span className={`tile__label${tier.latin ? ' tile__label--latin' : ''}`}>
      {stacked ? (
        <span className="tile__main tile__main--stack">
          {tier.label.split(' ').map((word) => (
            <span key={word}>{word}</span>
          ))}
        </span>
      ) : (
        <span className="tile__main">{tier.label}</span>
      )}
      {tier.sup && <span className="tile__sup">{tier.sup}</span>}
    </span>
  );
}

function CodexLabel({ entry, fallback }: { entry: CodexEntry | undefined; fallback: string }) {
  const text = entry?.tileName ?? entry?.name ?? fallback;
  return (
    <span className={`tile__label tile__label--codex ${nameSize(text)}`}>
      <span className={`tile__main${entry?.ring ? ' tile__main--ring' : ''}`}>{text}</span>
    </span>
  );
}

export function TileFace({
  config,
  rank,
  variant,
}: {
  config: GameConfig;
  rank: number;
  variant?: string;
}) {
  if (!isVariantRank(config, rank)) {
    const tier = config.tiers[rank];
    if (!tier) return null;
    return (
      <>
        <TierLabel tier={tier} />
        {tier.id === 'water' && (
          <span className="tile__bubbles" aria-hidden="true">
            <i />
            <i />
            <i />
          </span>
        )}
      </>
    );
  }
  const entry = variant ? entryById(config, variant) : undefined;
  const look = tileLook(config, rank, variant);
  // 记赢赢的传说材质升级成「金虹」（用 myth 光效），但角标仍是「特」
  const aura = look.mythic ? 'myth' : look.rarity;
  return (
    <>
      {aura !== 'common' && <span className={`tile__aura tile__aura--${aura}`} aria-hidden="true" />}
      <CodexLabel entry={entry} fallback={variant ?? '?'} />
      <span className="tile__rarity" data-rarity={look.rarity}>
        {look.special ? '特' : RARITIES[look.rarity as keyof typeof RARITIES]?.short ?? '传'}
      </span>
      {entry?.recipe && <span className="tile__recipe">{entry.recipe}</span>}
    </>
  );
}
