/** 开发者模式开关条：默认完全不渲染；魔法码解锁后常驻（关掉开关也保留入口）。 */
import { GlassButton } from '@/components/liquid-glass/glass-button';
import { Switch } from '@/components/liquid-glass/controls/Switch';
import type { Controller, Snapshot } from '../controller.ts';

export function DevBar({ controller, snap }: { controller: Controller; snap: Snapshot }) {
  if (!snap.dev.unlocked) return null;
  return (
    <div className="devbar" aria-label="开发者模式">
      <Switch
        label="🛠 开发者模式"
        checked={snap.dev.enabled}
        onChange={(on) => controller.setDevEnabled(on)}
      />
      <GlassButton size="sm" disabled={!snap.dev.enabled} onClick={() => controller.openDevPanel()}>
        开发者工具
      </GlassButton>
    </div>
  );
}
