/** 计时小工具：统一走页面自己的 window，测试里也指向 jsdom 的 window。 */

export function later(w: Window | null, fn: () => void, ms: number): number {
  return w ? w.setTimeout(fn, ms) : (setTimeout(fn, ms) as unknown as number);
}

export function cancelTimer(w: Window | null, id: number): void {
  if (w) w.clearTimeout(id);
  else clearTimeout(id as unknown as number);
}
