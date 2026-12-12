import { useSyncExternalStore } from 'react';
import type { Controller, Snapshot } from './controller.ts';

/** 订阅控制器快照：控制器每次 emit()，用到它的组件重渲染 */
export function useSnapshot(controller: Controller): Snapshot {
  return useSyncExternalStore(controller.subscribe, controller.getSnapshot, controller.getSnapshot);
}
