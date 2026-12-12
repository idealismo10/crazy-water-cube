/** 顶部信息：品牌 + 合成链、得分 / 最高分、当前增益。 */
import { GlassCard } from '@/components/liquid-glass/glass-card';
import type { Snapshot } from '../controller.ts';

export function Hud({ snap }: { snap: Snapshot }) {
  const { state, best, config } = snap;
  const chain = config.tiers.map((tier) => tier.name).join(' → ') + (config.codex ? ' → ?' : '');
  return (
    <header className="hud">
      <div className="hud__brand">
        <span className="hud__mark" aria-hidden="true">
          💧
        </span>
        <div className="hud__meta">
          <h1 className="hud__title">疯狂水立方</h1>
          <p className="hud__chain">{chain}</p>
        </div>
      </div>
      <div className="hud__scores">
        <GlassCard className="score" role="group" aria-label="当前得分">
          <span className="score__k">得分</span>
          <strong className="score__v" key={snap.scoreBump}>
            {state.score}
          </strong>
        </GlassCard>
        <GlassCard className="score score--best" role="group" aria-label="最高分">
          <span className="score__k">最高</span>
          <strong className="score__v" key={snap.bestBump}>
            {best}
          </strong>
        </GlassCard>
      </div>
      <div className="buffs" hidden={state.buffs.length === 0} aria-label="当前增益">
        {state.buffs.map((buff) => (
          <span className="buff" key={buff.id} data-buff={buff.id}>
            <b className="buff__mult">×{buff.mult}</b>
            <span className="buff__label">
              {buff.label} · {buff.movesLeft < 0 ? '∞' : `${buff.movesLeft}步`}
            </span>
          </span>
        ))}
      </div>
    </header>
  );
}
