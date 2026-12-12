/** 棋盘上的纯表现层：飘分 / 合并冲击环 / 火花 / 爱心粒子。全部 CSS 动画，结束后由控制器移除。 */
import type { CSSProperties } from 'react';
import type { FxView } from '../controller.ts';

const HEART_GLYPHS = ['❤', '💗', '💖'];

/** 确定性伪随机：同一个特效 id 每次渲染结果一致 */
function rand(seed: number, index: number, salt: number): number {
  const value = Math.sin(seed * 12.9898 + index * 78.233 + salt * 37.719) * 43758.5453;
  return value - Math.floor(value);
}

function cellStyle(cell: number, size: number): CSSProperties {
  return {
    '--r': Math.floor(cell / size),
    '--c': cell % size,
  } as CSSProperties;
}

export function Fx({ view, size }: { view: FxView; size: number }) {
  const base = cellStyle(view.cell, size);
  const level = view.level ?? 0;
  if (view.kind === 'float') {
    return (
      <div className={`fx fx--float${view.boost ? ' fx--boost' : ''}`} style={base}>
        <span>{view.text}</span>
      </div>
    );
  }
  if (view.kind === 'ring') {
    return (
      <div className={`fx fx--ring fx--lv${level}`} style={base}>
        <i />
      </div>
    );
  }
  if (view.kind === 'spark') {
    const count = level === 2 ? 14 : level === 1 ? 11 : 8;
    return (
      <div className={`fx fx--spark fx--lv${level}`} style={base}>
        {Array.from({ length: count }, (_, i) => (
          <i
            key={i}
            style={
              {
                '--dx': `${Math.round((rand(view.seed, i, 1) - 0.5) * (level === 2 ? 150 : 120))}px`,
                '--dy': `${Math.round((rand(view.seed, i, 2) - 0.62) * (level === 2 ? 150 : 115))}px`,
                '--rot': `${Math.round(rand(view.seed, i, 3) * 720)}deg`,
                '--delay': `${Math.round(rand(view.seed, i, 4) * 90)}ms`,
                '--scale': (0.7 + rand(view.seed, i, 5) * 0.7).toFixed(2),
              } as CSSProperties
            }
          />
        ))}
      </div>
    );
  }
  // heart：妙增益期间，从妙所在格升起一圈爱心
  return (
    <div className="fx fx--heart" style={base}>
      {Array.from({ length: 7 }, (_, i) => (
        <span
          key={i}
          style={
            {
              left: `${44 + Math.round((rand(view.seed, i, 1) - 0.5) * 46)}%`,
              '--delay': `${Math.round(rand(view.seed, i, 2) * 240)}ms`,
              '--size': (0.72 + rand(view.seed, i, 3) * 0.5).toFixed(2),
            } as CSSProperties
          }
        >
          {HEART_GLYPHS[i % HEART_GLYPHS.length]}
        </span>
      ))}
    </div>
  );
}
