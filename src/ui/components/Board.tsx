/** 4×4 棋盘：格线 / 方块层 / 特效层 + 触摸滑动。棋盘本身是普通元素，不叠玻璃。 */
import { useEffect, useRef } from 'react';
import type { Controller, Snapshot } from '../controller.ts';
import { Fx } from './Fx.tsx';
import { Tile } from './Tile.tsx';

export function Board({ controller, snap }: { controller: Controller; snap: Snapshot }) {
  const ref = useRef<HTMLDivElement>(null);
  const size = snap.config.size;

  // 触摸 / 鼠标滑动：按下记起点，抬起按主方向出一招
  useEffect(() => {
    const board = ref.current;
    if (!board) return;
    const win = board.ownerDocument.defaultView;
    let drag: { x: number; y: number } | null = null;
    const onDown = (event: PointerEvent): void => {
      if (!controller.inputEnabled()) return;
      if (event.pointerType === 'mouse' && event.button !== 0) return;
      drag = { x: event.clientX, y: event.clientY };
      try {
        board.setPointerCapture?.(event.pointerId);
      } catch {
        /* 某些浏览器不支持指针捕获 */
      }
      event.preventDefault();
    };
    const onUp = (event: PointerEvent): void => {
      if (!drag) return;
      const dx = event.clientX - drag.x;
      const dy = event.clientY - drag.y;
      drag = null;
      const limit = Math.max(14, Math.min(28, board.clientWidth * 0.05));
      if (Math.max(Math.abs(dx), Math.abs(dy)) < limit) return;
      if (Math.abs(dx) > Math.abs(dy)) controller.input(dx > 0 ? 'right' : 'left');
      else controller.input(dy > 0 ? 'down' : 'up');
    };
    const onCancel = (): void => {
      drag = null;
    };
    const onContextMenu = (event: Event): void => {
      event.preventDefault();
    };
    board.addEventListener('pointerdown', onDown);
    board.addEventListener('contextmenu', onContextMenu);
    win?.addEventListener('pointerup', onUp);
    win?.addEventListener('pointercancel', onCancel);
    return () => {
      board.removeEventListener('pointerdown', onDown);
      board.removeEventListener('contextmenu', onContextMenu);
      win?.removeEventListener('pointerup', onUp);
      win?.removeEventListener('pointercancel', onCancel);
    };
  }, [controller]);

  // 无效移动：棋盘抖一下（重新触发 CSS 动画）
  useEffect(() => {
    const board = ref.current;
    if (!board || snap.nudge === 0) return;
    board.classList.remove('board--nudge');
    void board.offsetWidth;
    board.classList.add('board--nudge');
    const timer = window.setTimeout(() => board.classList.remove('board--nudge'), 280);
    return () => window.clearTimeout(timer);
  }, [snap.nudge]);

  // 按棋盘真实宽度算出格距与方块边长（px），任何屏幕都精确对齐；jsdom 没有布局时跳过
  useEffect(() => {
    const board = ref.current;
    if (!board) return;
    const win = board.ownerDocument.defaultView;
    const layout = (): void => {
      const width = board.clientWidth;
      if (width <= 0) return;
      const round = (value: number): number => Math.round(value * 2) / 2;
      const pad = round(Math.min(14, Math.max(7, width * 0.028)));
      const gap = round(Math.min(12, Math.max(6, width * 0.024)));
      const tile = (width - 2 * pad - (size - 1) * gap) / size;
      board.style.setProperty('--pad', `${pad}px`);
      board.style.setProperty('--gap', `${gap}px`);
      board.style.setProperty('--tile', `${tile}px`);
      board.style.setProperty('--radius', `${(tile * 0.23).toFixed(2)}px`);
    };
    layout();
    const observer =
      win && 'ResizeObserver' in win ? new win.ResizeObserver(() => layout()) : null;
    observer?.observe(board);
    win?.addEventListener('resize', layout);
    win?.addEventListener('orientationchange', layout);
    return () => {
      observer?.disconnect();
      win?.removeEventListener('resize', layout);
      win?.removeEventListener('orientationchange', layout);
    };
  }, [size]);

  return (
    <div
      className="board"
      ref={ref}
      role="application"
      aria-label="疯狂水立方棋盘：上下左右滑动，或用键盘方向键移动方块"
    >
      <div className="board__grid" aria-hidden="true" style={{ '--n': size } as React.CSSProperties}>
        {Array.from({ length: size * size }, (_, i) => (
          <div className="cell" key={i} />
        ))}
      </div>
      <div className="board__tiles" aria-hidden="true">
        {snap.tiles.map((view) => (
          <Tile key={view.key} view={view} config={snap.config} onSettled={controller.clearPhase} />
        ))}
      </div>
      <div className="board__fx" aria-hidden="true">
        {snap.fx.map((view) => (
          <Fx key={view.id} view={view} size={size} />
        ))}
      </div>
    </div>
  );
}
