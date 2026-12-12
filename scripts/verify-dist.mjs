#!/usr/bin/env node
/**
 * 发布前静态自检（v4.0.0）：单文件版必须自包含、无外链、能从 file:// 直接打开。
 *
 * v4.0.0 起 UI 层是 React 19 + Tailwind CSS v4 + Liquid Glass 组件：
 * 界面是运行时渲染的，所以这里不检查 DOM 结构与 id / class，只检查
 * 「契约」——单文件、无外链、文案与版本号齐全、音频与图标内联、移动端与无障碍适配。
 * 行为由 tests/ui.test.ts 覆盖。
 */
import { readFile } from 'node:fs/promises';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const file = resolve(root, 'dist/2048.html');
const html = await readFile(file, 'utf8');
const problems = [];
const warnings = [];

const check = (ok, message) => {
  if (!ok) problems.push(message);
};

/* ---------------- 版本号：唯一来源是 src/game/meta.ts ---------------- */

const metaSource = await readFile(resolve(root, 'src/game/meta.ts'), 'utf8');
const version = /GAME_VERSION\s*=\s*'([^']+)'/.exec(metaSource)?.[1];
check(Boolean(version), '读不到 src/game/meta.ts 里的 GAME_VERSION');
check(!version || html.includes(version), `产物里缺少当前版本号 v${version}`);

/* ---------------- 单文件契约 ---------------- */

check(/<style>/.test(html), '缺少内联 <style>');
check(/<script>/.test(html), '缺少内联 <script>');
check(!/<script[^>]+type=["']?module/i.test(html), '内联脚本必须是经典脚本，不能是 type="module"');
check(!/<script[^>]+src=/i.test(html), '仍存在外链脚本');
check(!/<link\s+rel="stylesheet"/i.test(html), '仍存在外链样式表');

// 资源加载型外链：脚本 / 样式 / 图片 / 媒体 / 内嵌页 / CSS url() / @import
const withoutDataUris = html.replace(/data:[^"')\s]+/g, '');
const loaders = [
  [/<script[^>]+src\s*=\s*["']?https?:/i, '外链脚本'],
  [/<link[^>]+href\s*=\s*["']?https?:/i, '外链样式表 / 图标'],
  [/<img[^>]+src\s*=\s*["']?https?:/i, '外链图片'],
  [/<(?:audio|video|source|iframe|embed|object)[^>]+(?:src|data)\s*=\s*["']?https?:/i, '外链媒体 / 内嵌页'],
  [/url\(\s*["']?https?:/i, 'CSS 里的外链资源'],
  [/@import\s/i, 'CSS @import'],
];
for (const [pattern, label] of loaders) {
  check(!pattern.test(withoutDataUris), `存在${label}`);
}

// 产物里出现的 http(s) 字符串：只允许仓库导航链接与框架内部的命名空间 / 报错地址
const hosts = new Set();
for (const match of withoutDataUris.matchAll(/https?:\/\/([A-Za-z0-9.-]+)/g)) hosts.add(match[1]);
const allowedHosts = new Set([
  'www.w3.org', // SVG / XLink / MathML 命名空间
  'gitee.com',
  'github.com',
  'react.dev', // React 生产版里的报错说明地址（字符串，不加载）
  'tailwindcss.com', // Tailwind 生成的注释里的官网地址（字符串，不加载）
]);
const unknownHosts = [...hosts].filter((host) => !allowedHosts.has(host));
if (unknownHosts.length) {
  warnings.push(`产物里出现未登记的域名：${unknownHosts.join('、')}（确认只是字符串、没有被加载）`);
}
check(html.includes('gitee.com/idealismo10/crazy-water-cube'), '「关于」里缺少 Gitee 仓库链接');
check(html.includes('github.com/idealismo10/crazy-water-cube'), '「关于」里缺少 GitHub 仓库链接');
check(!html.includes('github.io'), '关于里不应再有 GitHub Pages 在线玩链接');

/* ---------------- 文案：玩法与词条一个都不能少 ---------------- */

check(html.includes('疯狂水立方') && html.includes('OLD FIVE'), '缺少品牌与合成体系文案');
check(html.includes('军') && html.includes('赢') && html.includes('Lec'), '缺少合成体系文案');
check(html.includes('真通关了吗') && html.includes('记赢赢'), '缺少假通关 / 真通关文案');
check(html.includes('李娜') && html.includes('豆包AI'), '缺少词条 / 配方文案');
check(html.includes('彪') && html.includes('会成') && html.includes('🌧️'), '缺少 v2.2 新增词条文案');
check(html.includes('水军') && html.includes('水缸'), '缺少 v2.3 的水军改名 / 水缸配方文案');
check(
  html.includes('钢') && html.includes('威海') && html.includes('钉剑') && html.includes('君竹'),
  '缺少 v2.3 新增词条（钢 / 威海 / 钉剑 / 君竹）',
);
check(
  html.includes('成龙') && html.includes('霸天') && html.includes('赵一鸣') && html.includes('塑料袋'),
  '缺少 v2.4 新增词条（成龙 / 霸天 / 能 / 赵一鸣 / 塑料袋）',
);
check(html.includes('妙') && html.includes('庄宗受而藏之于庙'), '缺少 v2.4 的「彪 + 水³ → 妙」配方文案');
check(html.includes('隋圆') && html.includes('隋军隋圆'), '缺少圆环词条 / 特殊产物的新显示名（隋圆 / 隋军隋圆）');
check(html.includes('左轮') && html.includes('鱼籽') && html.includes('何思'), '缺少 v2.5 新增词条（左轮 / 鱼籽 / 何思）');
check(html.includes('记会成') && html.includes('记了就会成'), '缺少 v2.5 的「记赢赢 + 会成 → 记会成」配方文案');
check(
  ['煤灰', '昭君', '象郡', '小风', '🍒', '假生', '666', '红鹰', '王雪地', '种树', '国晶', '春橙'].every((name) =>
    html.includes(name),
  ),
  '缺少 v3.0 传奇词条（12 条）',
);
check(html.includes('雪红') && html.includes('“我认识个雪峰”'), '缺少 v3.3 新增传奇词条（雪红）');
check(html.includes('传奇词条 · 随机抽取') && html.includes('传奇 · 现世'), '缺少传奇抽取配方 / 现世文案');
check(html.includes('未完待续') && html.includes('codex__bar'), '缺少图鉴收集进度条 / 未完待续');

/* ---------------- 功能入口 ---------------- */

check(html.includes('开始合成') && html.includes('继续游戏') && html.includes('玩法说明'), '缺少开场屏入口');
check(html.includes('版本已更新') && html.includes('.version'), '缺少版本更新弹窗（jun2048.version）');
check(html.includes('JWC1.') && html.includes('存档码') && html.includes('导出存档') && html.includes('导入存档'), '缺少存档导出 / 导入入口或存档码');
check(html.includes('音效') && html.includes('外观'), '缺少音效开关 / 外观三态');
check(
  html.includes('开发者模式') && html.includes('JWC1.DEV-2048') && html.includes('图鉴全收集'),
  '缺少开发者模式开关 / 工具面板',
);
check(/__jun2048/.test(html), '缺少 App 入口');

/* ---------------- 音频与图标必须内联 ---------------- */

const inlineAudio = html.match(/data:audio\/mpeg;base64,[A-Za-z0-9+/=]{5000,}/g) ?? [];
check(inlineAudio.length >= 2, '缺少内联的合成音效 / 失败音效（应有两段 data URI）');
check(html.includes('decodeAudioData'), '音频应通过 WebAudio 解码内联音效');
check(
  /<link[^>]+rel="icon"[^>]+type="image\/svg\+xml"[^>]+href="data:image\/svg\+xml;base64,/.test(html),
  '缺少内联 SVG favicon',
);
check(
  /<link[^>]+rel="icon"[^>]+type="image\/png"[^>]+href="data:image\/png;base64,/.test(html),
  '缺少内联 PNG favicon 兜底',
);
check(!/<link[^>]+rel="icon"[^>]+href="https?:/.test(html), 'favicon 不能引外部资源');

/* ---------------- 移动端 / 无障碍 / 动效 ---------------- */

check(html.includes('viewport') && html.includes('user-scalable=no'), '缺少移动端 viewport');
check(html.includes('safe-area-inset'), '缺少安全区适配');
check(html.includes('prefers-reduced-motion'), '缺少减少动效适配');
check(
  /prefers-reduced-motion:\s*reduce/.test(html) && /transition-duration:\s*1ms/.test(html) && /animation-duration:\s*1ms/.test(html),
  '减少动效时动画 / 过渡应压到 1ms 以内',
);
check(html.includes('prefers-color-scheme'), '缺少明暗外观适配');
check(/data-theme\s*[=:]\s*["']?dark/.test(html), '缺少手动深色模式覆盖');
check(/role\s*[=:]\s*["']dialog["']/.test(html), '缺少无障碍对话框角色');
check(html.includes('aria-live'), '缺少 aria-live 状态播报');
check(/\.tile\s*\{[^}]*transition:[^;}]*transform/.test(html), '方块滑动应使用 transform transition');
check(/backdrop-filter/.test(html), '缺少玻璃材质（backdrop-filter）');

/* ---------------- 体积 ---------------- */

const kb = Buffer.byteLength(html, 'utf8') / 1024;
check(html.length > 20_000, '文件过小，疑似构建不完整');
// v3.4.0 的红线是 320 KB；v4.0.0 按用户决策引入 React + Tailwind + Liquid Glass，体积放宽，只提示不失败
if (kb > 320) warnings.push(`单文件 ${kb.toFixed(1)} KB，超过 v3.4.0 的 320 KB 提示线（v4.0.0 已按决策放宽）`);

console.log(`单文件：dist/2048.html，${kb.toFixed(1)} KB`);
for (const warning of warnings) console.log(`⚠ ${warning}`);
if (problems.length) {
  for (const problem of problems) console.error(`✗ ${problem}`);
  process.exit(1);
}
console.log('✓ 单文件自检通过：无外链、移动端就绪、可从 file:// 打开');
