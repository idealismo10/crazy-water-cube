/**
 * 应用入口：createApp(root, options) → AppApi。
 * 形状与 v3.4.0 保持一致（state / best / codex / move / restart / undo / openGuide / openAbout / destroy），
 * 内部换成「控制器 + React 19 组件」。
 */
import { createRoot, type Root } from 'react-dom/client';
import { App } from './components/App.tsx';
import { createController, type AppApi, type AppOptions, type Controller } from './controller.ts';

export type { AppApi, AppOptions, CodexCounts, SheetTab } from './controller.ts';

export function createApp(root: HTMLElement, options: AppOptions = {}): AppApi {
  const controller: Controller = createController(root, options);
  const reactRoot: Root = createRoot(root);
  reactRoot.render(<App controller={controller} />);
  return {
    get state() {
      return controller.state;
    },
    get best() {
      return controller.best;
    },
    get codex() {
      return controller.codex;
    },
    move: (dir) => controller.input(dir),
    restart: () => controller.restart(),
    undo: () => controller.undo(),
    openGuide: (tab) => controller.openGuide(tab),
    openAbout: () => controller.openAbout(),
    destroy() {
      reactRoot.unmount();
      controller.destroy();
    },
  };
}
