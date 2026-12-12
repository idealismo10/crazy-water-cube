#!/usr/bin/env node
/**
 * 构建（v4.0.0 起 UI 层是 React 19 + Tailwind CSS v4 + Liquid Glass 组件）：
 *   node scripts/build.mjs          → dist/2048.html（单文件，可直接微信发送）
 *   node scripts/build.mjs --watch  → 监听并持续重建（配合 scripts/dev.mjs）
 *
 * JS：esbuild 打包 src/main.tsx（JSX 自动运行时、@/ 指向 src），输出 IIFE 经典脚本。
 * CSS：Tailwind v4 CLI 处理 src/styles/main.css（扫描 src 下的类名），再内联。
 * 单文件版把 JS / CSS 全部内联，不依赖网络、不依赖 file:// 之外的任何资源。
 */
import { execFileSync } from 'node:child_process';
import { mkdir, readFile, rm, writeFile } from 'node:fs/promises';
import { watch } from 'node:fs';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';
import { build } from 'esbuild';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const distDir = resolve(root, 'dist');
const outFile = resolve(distDir, '2048.html');
const cssEntry = resolve(root, 'src/styles/main.css');
const tailwindCli = resolve(root, 'node_modules/@tailwindcss/cli/dist/index.mjs');

const JS_TARGET = ['chrome80', 'safari14.1', 'firefox78', 'edge88'];

async function bundleJs({ minify }) {
  const result = await build({
    entryPoints: [resolve(root, 'src/main.tsx')],
    bundle: true,
    format: 'iife',
    target: JS_TARGET,
    minify,
    write: false,
    legalComments: 'none',
    sourcemap: false,
    charset: 'utf8',
    logLevel: 'warning',
    jsx: 'automatic',
    define: { 'process.env.NODE_ENV': '"production"' },
    alias: { '@': resolve(root, 'src') },
  });
  return result.outputFiles[0].text;
}

async function bundleCss({ minify }) {
  const tmp = resolve(distDir, '.main.css');
  const args = [tailwindCli, '--input', cssEntry, '--output', tmp];
  if (minify) args.push('--minify');
  try {
    execFileSync(process.execPath, args, { cwd: root, stdio: ['ignore', 'ignore', 'inherit'] });
    return await readFile(tmp, 'utf8');
  } finally {
    await rm(tmp, { force: true });
  }
}

function assemble(template, { css, js }) {
  let html = template;

  // 注意：替换内容里可能出现 $& / $' 这类序列（压缩后的 JS 里很常见），
  // 所以必须用函数形式，避免被 String.replace 当成特殊替换模式。
  html = html.replace('<!-- INLINE_STYLE -->', () => `<style>\n${css}\n</style>`);
  // 只保留一个游戏脚本：内联的经典脚本（不是 module，file:// 下也能跑）
  html = html.replace('<!-- INLINE_SCRIPT -->', () => `<script>\n${js}\n</script>`);
  html = html.replace(
    '</head>',
    () => [
      '    <meta name="description" content="疯狂水立方：水主题 2048 合成小游戏。军 → 赢² → 水³ → Lec → OLD FIVE，真通关了吗？手机浏览器直接玩。" />',
      '    <meta property="og:title" content="疯狂水立方 · 真通关了吗？" />',
      '    <meta property="og:description" content="滑动合成，合出 OLD FIVE 只是假通关——真正的结局藏在词条之间。" />',
      '    <meta property="og:type" content="website" />',
      '</head>',
    ].join('\n'),
  );
  return html;
}

export async function buildOnce({ minify = true, quiet = false } = {}) {
  await mkdir(distDir, { recursive: true });
  const [template, css, js] = await Promise.all([
    readFile(resolve(root, 'index.html'), 'utf8'),
    bundleCss({ minify }),
    bundleJs({ minify }),
  ]);
  if (!template.includes('<!-- INLINE_SCRIPT -->') || !template.includes('<!-- INLINE_STYLE -->')) {
    throw new Error('index.html 缺少内联占位（INLINE_SCRIPT / INLINE_STYLE）');
  }
  const html = assemble(template, { css, js });
  await writeFile(outFile, html, 'utf8');
  if (!quiet) {
    const kb = (Buffer.byteLength(html, 'utf8') / 1024).toFixed(1);
    console.log(
      `✓ dist/2048.html  ${kb} KB（JS ${(Buffer.byteLength(js, 'utf8') / 1024).toFixed(1)} KB / CSS ${(Buffer.byteLength(css, 'utf8') / 1024).toFixed(1)} KB）`,
    );
  }
  return { html, js, css };
}

const watchFlag = process.argv.includes('--watch');
if (watchFlag) {
  await buildOnce({ minify: false, quiet: true });
  console.log('✓ 首轮构建完成，监听源码变化…');
  let timer = null;
  const rebuild = async () => {
    try {
      await buildOnce({ minify: false });
    } catch (error) {
      console.error('构建失败：', error.message);
    }
  };
  const schedule = () => {
    clearTimeout(timer);
    timer = setTimeout(rebuild, 120);
  };
  for (const target of ['src', 'index.html']) {
    watch(resolve(root, target), { recursive: true }, schedule);
  }
} else {
  await buildOnce();
}
