/**
 * M4 弹层族：同一套玻璃对话框容器，内容随 snapshot.dialog 切换；同时只出一个。
 * 结算类（假通关 / 真通关 / 传奇现世 / 无路可走）走全屏过场；其余是居中玻璃面板。
 */
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { GlassButton } from '@/components/liquid-glass/glass-button';
import {
  GlassDialog,
  GlassDialogClose,
  GlassDialogContent,
  GlassDialogDescription,
  GlassDialogFooter,
  GlassDialogTitle,
} from '@/components/liquid-glass/glass-dialog';
import { GlassInput } from '@/components/liquid-glass/glass-input';
import { GlassTabs } from '@/components/liquid-glass/glass-tabs';
import { Switch } from '@/components/liquid-glass/controls/Switch';
import { toast } from '@/components/liquid-glass/glass-toast';
import type { Controller, DialogKind, DialogView, Snapshot } from '../controller.ts';
import type { ThemeMode } from '../theme.ts';
import { IconCopy } from '../icons.tsx';
import { DevPanel } from './DevPanel.tsx';

/** 确定性伪随机：礼花每次长得一样，测试截图也稳定 */
function rand(index: number, salt: number): number {
  const value = Math.sin(index * 12.9898 + salt * 78.233) * 43758.5453;
  return value - Math.floor(value);
}

/** 礼花：水主题的蓝 / 青 / 金 亮片与水滴；传奇用更密的金 / 琥珀色 */
function Burst({ kind }: { kind: DialogKind }) {
  const myth = kind === 'myth';
  const big = kind === 'truewin' || myth;
  const hues = myth ? [45, 38, 28, 52, 205, 190] : [205, 190, 215, 45, 175, 230];
  const count = myth ? 56 : big ? 36 : kind === 'lore' ? 16 : 22;
  return (
    <div className="burst" aria-hidden="true">
      {Array.from({ length: count }, (_, i) => (
        <span
          key={i}
          className={`spark${i % 3 === 0 ? ' spark--drop' : ''}`}
          style={
            {
              '--hue': hues[i % hues.length],
              '--dx': `${Math.round((rand(i, 1) - 0.5) * (myth ? 440 : big ? 400 : 320))}px`,
              '--dy': `${Math.round(90 + rand(i, 2) * (myth ? 360 : big ? 320 : 260))}px`,
              '--rot': `${Math.round(180 + rand(i, 3) * 900)}deg`,
              '--delay': `${Math.round(rand(i, 4) * 140)}ms`,
              left: `${35 + rand(i, 5) * 30}%`,
              top: '46%',
            } as React.CSSProperties
          }
        />
      ))}
    </div>
  );
}

function ExportPanel({ controller }: { controller: Controller }) {
  const wrapRef = useRef<HTMLDivElement>(null);
  const code = controller.exportCode();
  const copy = async (): Promise<void> => {
    try {
      const clipboard = window.navigator?.clipboard;
      if (clipboard?.writeText) {
        await clipboard.writeText(code);
        toast('已复制到剪贴板');
        return;
      }
    } catch {
      /* 剪贴板权限失败，退回 execCommand */
    }
    try {
      const input = wrapRef.current?.querySelector('input');
      input?.focus();
      input?.select();
      const ok = document.execCommand('copy');
      toast(ok ? '已复制到剪贴板' : '请长按文本框全选复制');
    } catch {
      toast('请长按文本框全选复制');
    }
  };
  return (
    <div className="save" ref={wrapRef}>
      <p className="save__note">{`存档码已生成（${code.length} 字符）。长按文本框全选复制，或点下面的按钮。`}</p>
      <GlassInput
        readOnly
        value={code}
        aria-label="存档码"
        material="tinted"
        className="save__input w-full bg-white/80 dark:bg-white/10"
        inputClassName="font-mono text-xs"
      />
      <GlassButton icon={<IconCopy />} onClick={() => void copy()}>
        复制存档码
      </GlassButton>
    </div>
  );
}

function ImportPanel({ controller }: { controller: Controller }) {
  const [text, setText] = useState('');
  const [error, setError] = useState('');
  const submit = (event: FormEvent): void => {
    event.preventDefault();
    const result = controller.importCode(text);
    setError(result.ok ? '' : (result.error ?? '导入失败'));
  };
  return (
    <form className="save" onSubmit={submit}>
      <p className="save__note">把导出的存档码粘贴到下面。导入会覆盖本机当前最高分、图鉴和棋局。</p>
      <GlassInput
        value={text}
        onValueChange={(next) => {
          setText(next);
          setError('');
        }}
        placeholder="JWC1..."
        aria-label="粘贴存档码"
        clearLabel="清空存档码"
        material="tinted"
        className="save__input w-full bg-white/80 dark:bg-white/10"
        inputClassName="font-mono text-xs"
      />
      {error && (
        <p className="save__error" role="alert">
          {error}
        </p>
      )}
      <GlassButton type="submit" material="tinted" className="bg-sky-500 text-white">
        导入存档
      </GlassButton>
    </form>
  );
}

function SettingsPanel({ controller, snap }: { controller: Controller; snap: Snapshot }) {
  return (
    <div className="settings">
      <div className="settings__row">
        <span className="settings__k">外观</span>
        <GlassTabs
          aria-label="外观"
          size="lg"
          value={snap.theme}
          onValueChange={(value) => controller.setTheme(value as ThemeMode)}
          options={[
            { value: 'auto', label: '跟随系统' },
            { value: 'light', label: '浅色' },
            { value: 'dark', label: '深色' },
          ]}
        />
      </div>
      <div className="settings__row">
        <Switch
          label="音效"
          description="合成猫叫与失败音效"
          checked={snap.sound}
          onChange={(on) => controller.setSound(on)}
        />
      </div>
      <button type="button" className="settings__link" onClick={() => controller.openSaveMenu()}>
        存档导入 / 导出
      </button>
      <button type="button" className="settings__link" onClick={() => controller.openAbout()}>
        关于本作 · 版本与仓库
      </button>
    </div>
  );
}

function DialogBody({
  controller,
  snap,
  view,
}: {
  controller: Controller;
  snap: Snapshot;
  view: DialogView;
}) {
  // 按钮顺序按「次要在前、主操作最后」排：GlassDialogFooter 会把主操作放到最上面 / 最右边
  const ordered = [...view.actions.filter((a) => !a.primary), ...view.actions.filter((a) => a.primary)];
  return (
    <>
      {view.burst && <Burst key={view.seq} kind={view.kind} />}
      <div className="dialog__scroll">
        <div className="dialog__head">
          <p className="dialog__eyebrow">{view.eyebrow}</p>
          <GlassDialogTitle className={`dialog__title dialog__title--${view.kind}`}>
            {view.title}
          </GlassDialogTitle>
          {view.text && <GlassDialogDescription className="dialog__text">{view.text}</GlassDialogDescription>}
        </div>
        {view.stats && view.stats.length > 0 && (
          <dl className="dialog__stats">
            {view.stats.map((item) => (
              <div className="stat" key={item.label}>
                <dt>{item.label}</dt>
                <dd>{item.value}</dd>
              </div>
            ))}
          </dl>
        )}
        {view.links && (
          <ul className="dialog__links">
            {view.links.map((link) => (
              <li key={link.url}>
                <a href={link.url} target="_blank" rel="noopener noreferrer">
                  {link.label}
                </a>
              </li>
            ))}
          </ul>
        )}
        {view.kind === 'export' && <ExportPanel controller={controller} />}
        {view.kind === 'import' && <ImportPanel controller={controller} />}
        {view.kind === 'settings' && <SettingsPanel controller={controller} snap={snap} />}
        {view.kind === 'dev' && <DevPanel controller={controller} />}
      </div>
      <GlassDialogFooter>
        {ordered.map((action) => (
          <GlassDialogClose
            key={action.label}
            variant={action.primary ? 'solid' : 'quiet'}
            data-primary={action.primary ? 'true' : undefined}
            onClick={() => controller.runAction(action)}
          >
            {action.label}
          </GlassDialogClose>
        ))}
      </GlassDialogFooter>
    </>
  );
}

export function Dialogs({ controller, snap }: { controller: Controller; snap: Snapshot }) {
  const dialog = snap.dialog;
  // 关掉之后内容再留一小会儿，让玻璃面板把退场动画播完
  const [ghost, setGhost] = useState<DialogView | null>(null);
  const paneRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (dialog) {
      setGhost(dialog);
      return;
    }
    if (!ghost) return;
    const timer = window.setTimeout(() => setGhost(null), 300);
    return () => window.clearTimeout(timer);
  }, [dialog, ghost]);

  const view = dialog ?? ghost;
  const locked = view?.dismissible === false;
  const full = view?.fullscreen === true;
  const contentClass = full
    ? 'dialog dialog--full !inset-0 !m-0 !h-dvh !max-h-none !w-screen !max-w-none !rounded-none !px-6 !pt-[calc(28px+env(safe-area-inset-top))] !pb-[calc(24px+env(safe-area-inset-bottom))]'
    : 'dialog';
  const initialFocus =
    view && !view.focusFirst
      ? () => paneRef.current?.querySelector<HTMLElement>('[data-primary="true"]') ?? null
      : undefined;

  return (
    <GlassDialog
      key={locked ? 'locked' : 'free'}
      open={dialog !== null}
      dismissible={!locked}
      onOpenChange={(open) => {
        if (!open) controller.closeDialog();
      }}
    >
      <GlassDialogContent
        ref={paneRef}
        className={contentClass}
        dim={full ? 0.5 : 0.3}
        initialFocus={initialFocus}
      >
        {view && <DialogBody controller={controller} snap={snap} view={view} />}
      </GlassDialogContent>
    </GlassDialog>
  );
}
