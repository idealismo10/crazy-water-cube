/** 棋盘下方的操作条：新游戏 / 撤销 / 图鉴 / 设置，共用一块玻璃。 */
import {
  GlassButtonGroup,
  GlassButtonGroupItem,
  GlassButtonGroupSeparator,
} from '@/components/liquid-glass/glass-button-group';
import type { Controller, Snapshot } from '../controller.ts';
import { IconGuide, IconNewGame, IconSettings, IconUndo } from '../icons.tsx';

export function Toolbar({ controller, snap }: { controller: Controller; snap: Snapshot }) {
  return (
    <nav className="toolbar" aria-label="对局操作">
      <GlassButtonGroup aria-label="对局操作" size="lg" className="toolbar__group">
        <GlassButtonGroupItem
          reveal="新游戏"
          aria-label="新游戏"
          onClick={() => controller.requestNewGame()}
        >
          <IconNewGame />
        </GlassButtonGroupItem>
        <GlassButtonGroupItem
          reveal="撤销"
          aria-label="撤销一步"
          disabled={!snap.canUndo}
          onClick={() => controller.undo()}
        >
          <IconUndo />
        </GlassButtonGroupItem>
        <GlassButtonGroupSeparator />
        <GlassButtonGroupItem
          reveal="图鉴"
          aria-label="图鉴"
          onClick={() => controller.openGuide('codex')}
        >
          <IconGuide />
        </GlassButtonGroupItem>
        <GlassButtonGroupItem
          reveal="设置"
          aria-label="设置"
          onClick={() => controller.openSettings()}
        >
          <IconSettings />
        </GlassButtonGroupItem>
      </GlassButtonGroup>
    </nav>
  );
}
