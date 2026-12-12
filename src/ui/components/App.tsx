/** 应用外壳：背景 + 对局屏（M2）+ 开场（M1）+ 图鉴（M3）+ 弹层（M4）+ 播报（M5）+ 通知。 */
import { GlassToaster } from '@/components/liquid-glass/glass-toast';
import type { Controller } from '../controller.ts';
import { useSnapshot } from '../use-controller.ts';
import { Board } from './Board.tsx';
import { DevBar } from './DevBar.tsx';
import { Dialogs } from './Dialogs.tsx';
import { Guide } from './Guide.tsx';
import { Hud } from './Hud.tsx';
import { Intro } from './Intro.tsx';
import { Scene } from './Scene.tsx';
import { Toolbar } from './Toolbar.tsx';

export function App({ controller }: { controller: Controller }) {
  const snap = useSnapshot(controller);
  return (
    <>
      <Scene />
      {/* 开场屏打开时，对局屏整体不可聚焦、不响应 */}
      <div className={snap.introOpen ? 'shell shell--hidden' : 'shell'} inert={snap.introOpen || undefined}>
        <Hud snap={snap} />
        <Board controller={controller} snap={snap} />
        <Toolbar controller={controller} snap={snap} />
        <DevBar controller={controller} snap={snap} />
      </div>
      {snap.introOpen && <Intro controller={controller} snap={snap} />}
      <Guide controller={controller} snap={snap} />
      <Dialogs controller={controller} snap={snap} />
      <p className="sr-only" role="status" aria-live="polite">
        {snap.live}
      </p>
      <GlassToaster
        side="bottom"
        align="center"
        gather={false}
        aria-label="通知"
        labels={{ less: '收起', clear: '清空' }}
      />
    </>
  );
}
