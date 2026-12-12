/** M1 开场 / 着陆屏：完整仪表盘 —— 最高分、已收录、本局得分与步数、当前增益、最近收录。 */
import { useEffect, useRef } from 'react';
import { GlassButton } from '@/components/liquid-glass/glass-button';
import { entryById } from '@/game/config.ts';
import { entryText } from '@/game/codex.ts';
import type { Controller, Snapshot } from '../controller.ts';

export function Intro({ controller, snap }: { controller: Controller; snap: Snapshot }) {
  const cardRef = useRef<HTMLDivElement>(null);
  const { state, config } = snap;

  // 打开即把焦点放在主入口：Enter / Space 直接开始
  useEffect(() => {
    cardRef.current?.querySelector<HTMLElement>('[data-main]')?.focus({ preventScroll: true });
  }, []);

  const chain = config.tiers.map((tier) => tier.name).join(' → ');
  const recent = snap.recent
    .map((id) => entryById(config, id))
    .filter((entry) => entry !== undefined)
    .slice(0, 5);

  return (
    <section className="intro" role="dialog" aria-modal="true" aria-labelledby="intro-title">
      <div className="intro__card" ref={cardRef}>
        <div className="intro__mark" aria-hidden="true">
          💧
        </div>
        <p className="intro__eyebrow">水主题 2048</p>
        <h1 className="intro__title" id="intro-title">
          疯狂水立方
        </h1>
        <p className="intro__chain">{chain}</p>
        <p className="intro__hook">合出 OLD FIVE 只是假通关——真正的结局，藏在词条之间。</p>

        <dl className="intro__stats">
          <div className="stat">
            <dt>最高分</dt>
            <dd>{Math.max(snap.best, state.score)}</dd>
          </div>
          <div className="stat">
            <dt>已收录</dt>
            <dd>{snap.collected} 条</dd>
          </div>
          <div className="stat">
            <dt>本局得分</dt>
            <dd>{state.score}</dd>
          </div>
          <div className="stat">
            <dt>本局步数</dt>
            <dd>{state.moves}</dd>
          </div>
        </dl>

        <div className="intro__row">
          <span className="intro__row-k">当前增益</span>
          <span className="intro__row-v">
            {state.buffs.length === 0
              ? '暂无'
              : state.buffs
                  .map((buff) => `×${buff.mult} ${buff.label}（${buff.movesLeft < 0 ? '永久' : `${buff.movesLeft}步`}）`)
                  .join(' · ')}
          </span>
        </div>
        <div className="intro__row">
          <span className="intro__row-k">最近收录</span>
          <span className="intro__row-v">
            {recent.length === 0 ? '本次打开还没有新收录' : recent.map((entry) => entryText(entry)).join(' · ')}
          </span>
        </div>

        <div className="intro__actions">
          <GlassButton
            data-main="true"
            material="tinted"
            size="xl"
            className="intro__start bg-sky-500 text-white"
            onClick={() => controller.enterGame()}
          >
            {snap.hasSave ? '继续游戏' : '开始合成'}
          </GlassButton>
          <div className="intro__secondary">
            <GlassButton
              size="lg"
              onClick={() => controller.enterGame(() => controller.openGuide('chain'))}
            >
              玩法说明
            </GlassButton>
            <GlassButton size="lg" onClick={() => controller.openSaveMenu()}>
              存档导入 / 导出
            </GlassButton>
          </div>
        </div>
        <p className="intro__hint">滑动棋盘，或按方向键 / WASD · 单文件离线可玩</p>
      </div>
    </section>
  );
}
