/** 棋盘上的一枚方块：位置只靠 CSS 变量 + transform，滑动由 transition 完成。 */
import type { CSSProperties } from 'react';
import type { GameConfig } from '@/game/config.ts';
import type { TileView } from '../controller.ts';
import { TileFace, tileLook } from './TileFace.tsx';

export function Tile({
  view,
  config,
  onSettled,
}: {
  view: TileView;
  config: GameConfig;
  onSettled(key: string): void;
}) {
  const look = tileLook(config, view.rank, view.variant);
  const style = {
    '--r': Math.floor(view.cell / config.size),
    '--c': view.cell % config.size,
    ...(look.hue !== undefined ? { '--hue': look.hue, '--hue2': look.hue2 } : {}),
    ...(look.rarityColor ? { '--rarity': look.rarityColor } : {}),
  } as CSSProperties;
  const phase = view.phase === 'idle' ? '' : ` tile--${view.phase}`;
  return (
    <div
      className={`tile${look.rarity === 'tier' ? '' : ` tile--${look.rarity}`}${look.special ? ' tile--special' : ''}${look.mythic ? ' tile--mythic' : ''}${phase}`}
      data-rank={view.rank}
      data-variant={view.variant ?? ''}
      aria-hidden="true"
      style={style}
    >
      <div
        className="tile__face"
        onAnimationEnd={(event) => {
          if (event.target === event.currentTarget) onSettled(view.key);
        }}
      >
        <TileFace config={config} rank={view.rank} variant={view.variant} />
      </div>
    </div>
  );
}

/** 图鉴 / 合成链里的小方块：静态，不参与滑动 */
export function MiniTile({
  config,
  rank,
  variant,
  mystery = false,
}: {
  config: GameConfig;
  rank: number;
  variant?: string;
  mystery?: boolean;
}) {
  if (mystery) {
    return (
      <span className="mini mini--mystery" aria-hidden="true">
        <span className="mini__face">?</span>
      </span>
    );
  }
  const look = tileLook(config, rank, variant);
  const style = {
    ...(look.hue !== undefined ? { '--hue': look.hue, '--hue2': look.hue2 } : {}),
    ...(look.rarityColor ? { '--rarity': look.rarityColor } : {}),
  } as CSSProperties;
  return (
    <span
      className={`mini${look.rarity === 'tier' ? '' : ` mini--${look.rarity}`}${look.special ? ' mini--special' : ''}${look.mythic ? ' mini--mythic' : ''}`}
      data-rank={rank}
      aria-hidden="true"
      style={style}
    >
      <span className="mini__face">
        <TileFace config={config} rank={rank} variant={variant} />
      </span>
    </span>
  );
}
