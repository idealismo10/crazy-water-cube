/** M7 开发者工具面板（低频）：改动立即写入本机存档并重绘。 */
import { useState } from 'react';
import { allEntries } from '@/game/config.ts';
import { RARITIES } from '@/game/codex.ts';
import type { Controller } from '../controller.ts';

export function DevPanel({ controller }: { controller: Controller }) {
  const actions = controller.devActions();
  const [status, setStatus] = useState(() => controller.devStatus());
  const [message, setMessage] = useState('');
  const [best, setBest] = useState(() => String(controller.devStatus().best));
  const [score, setScore] = useState(() => String(controller.devStatus().score));
  const [entryId, setEntryId] = useState(() => allEntries(controller.config)[0]?.id ?? '');
  const entries = allEntries(controller.config);

  const run = (fn: () => string): void => {
    const text = fn();
    const next = controller.devStatus();
    setMessage(text);
    setStatus(next);
    setBest(String(next.best));
    setScore(String(next.score));
  };

  return (
    <div className="dev">
      <p className="dev__status">
        {'最高分 ' + status.best + ' · 当前 ' + status.score + ' · 图鉴 ' + status.collected + '/' + status.total + ' · 棋盘 ' + status.tiles + '/16 · 假通关：' + (status.won ? '是' : '否') + ' · 真通关：' + (status.trueWon ? '是' : '否') + ' · 增益 ' + status.buffs}
      </p>

      <section className="dev__group">
        <p className="dev__title">图鉴</p>
        <div className="dev__row">
          <button type="button" className="dev__btn" onClick={() => run(actions.collectAll)}>
            图鉴全收集
          </button>
          <button type="button" className="dev__btn" onClick={() => run(actions.clearCodex)}>
            清空图鉴
          </button>
        </div>
      </section>

      <section className="dev__group">
        <p className="dev__title">分数</p>
        <div className="dev__row">
          <label className="dev__field">
            <span>最高分</span>
            <input
              type="number"
              min={0}
              step={1}
              inputMode="numeric"
              value={best}
              onChange={(event) => setBest(event.target.value)}
            />
          </label>
          <button type="button" className="dev__btn" onClick={() => run(() => actions.setBest(Number(best)))}>
            设置最高分
          </button>
        </div>
        <div className="dev__row">
          <label className="dev__field">
            <span>当前分</span>
            <input
              type="number"
              min={0}
              step={1}
              inputMode="numeric"
              value={score}
              onChange={(event) => setScore(event.target.value)}
            />
          </label>
          <button type="button" className="dev__btn" onClick={() => run(() => actions.setScore(Number(score)))}>
            设置当前分
          </button>
        </div>
      </section>

      <section className="dev__group">
        <p className="dev__title">棋盘</p>
        <div className="dev__row">
          <button type="button" className="dev__btn" onClick={() => run(actions.clearBoard)}>
            清空棋盘
          </button>
          <button type="button" className="dev__btn" onClick={() => run(actions.fillRandom)}>
            随机铺满词条
          </button>
          <button type="button" className="dev__btn" onClick={() => run(actions.addMyth)}>
            加一枚传奇
          </button>
          <button type="button" className="dev__btn" onClick={() => run(actions.addJiYingYing)}>
            加两枚记赢赢
          </button>
        </div>
        <div className="dev__row">
          <select
            className="dev__select"
            aria-label="选择要加入的词条"
            value={entryId}
            onChange={(event) => setEntryId(event.target.value)}
          >
            {entries.map((entry) => (
              <option key={entry.id} value={entry.id}>
                {entry.name + '（' + RARITIES[entry.rarity].label + '）'}
              </option>
            ))}
          </select>
          <button type="button" className="dev__btn dev__btn--primary" onClick={() => run(() => actions.addEntry(entryId))}>
            加入选中词条
          </button>
        </div>
      </section>

      <section className="dev__group">
        <p className="dev__title">通关 / 增益</p>
        <div className="dev__row">
          <button type="button" className="dev__btn" onClick={() => run(() => actions.setWon(true))}>
            设为假通关
          </button>
          <button type="button" className="dev__btn" onClick={() => run(() => actions.setWon(false))}>
            取消假通关
          </button>
          <button type="button" className="dev__btn" onClick={() => run(() => actions.setTrueWon(true))}>
            设为真通关
          </button>
          <button type="button" className="dev__btn" onClick={() => run(() => actions.setTrueWon(false))}>
            取消真通关
          </button>
          <button type="button" className="dev__btn" onClick={() => run(actions.clearBuffs)}>
            清空增益
          </button>
        </div>
      </section>

      {message && (
        <p className="dev__msg" role="status">
          {message}
        </p>
      )}
      <p className="dev__note">改动立即写入本机存档；开发者模式记录不进存档码。面板会剧透未收录的传奇名字。</p>
    </div>
  );
}
