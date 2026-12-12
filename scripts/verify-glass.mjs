#!/usr/bin/env node
/**
 * 校验 src/components/liquid-glass/ 逐字未改（7.8.2 铁律 / 7.8.7 验收项）。
 *
 * 组件是从上游 registry 逐字复制进来的，不允许修改；外观只能通过 props 与 class 定制。
 * docs/liquid-glass.sha256 记录了引入时每个文件的 SHA-256 与字节数：
 * 文件内容、文件数量都必须与清单一致（多一个、少一个、改一个字节都会失败）。
 */
import { createHash } from 'node:crypto';
import { readdir, readFile } from 'node:fs/promises';
import { dirname, relative, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const glassDir = resolve(root, 'src/components/liquid-glass');
const manifestFile = resolve(root, 'docs/liquid-glass.sha256');

const manifest = new Map();
for (const line of (await readFile(manifestFile, 'utf8')).split('\n')) {
  const trimmed = line.trim();
  if (!trimmed || trimmed.startsWith('#')) continue;
  const match = /^([0-9a-f]{64})\s+(\d+)\s+(.+)$/.exec(trimmed);
  if (!match) {
    console.error(`✗ 清单格式不对：${trimmed}`);
    process.exit(1);
  }
  manifest.set(match[3], { sha: match[1], bytes: Number(match[2]) });
}

async function walk(dir) {
  const out = [];
  for (const entry of await readdir(dir, { withFileTypes: true })) {
    const full = resolve(dir, entry.name);
    if (entry.isDirectory()) out.push(...(await walk(full)));
    else out.push(full);
  }
  return out;
}

const problems = [];
const files = (await walk(glassDir)).map((full) => relative(glassDir, full).replace(/\\/g, '/')).sort();
for (const name of files) {
  const expected = manifest.get(name);
  if (!expected) {
    problems.push(`多出来的文件：${name}`);
    continue;
  }
  const buffer = await readFile(resolve(glassDir, name));
  const sha = createHash('sha256').update(buffer).digest('hex');
  if (sha !== expected.sha) problems.push(`内容被改动：${name}`);
  else if (buffer.byteLength !== expected.bytes) problems.push(`大小对不上：${name}`);
  manifest.delete(name);
}
for (const name of manifest.keys()) problems.push(`缺少文件：${name}`);

if (problems.length) {
  for (const problem of problems) console.error(`✗ ${problem}`);
  console.error('玻璃组件必须逐字不动：只能通过 props 与 class 定制。');
  process.exit(1);
}
console.log(`✓ Liquid Glass 组件逐字未改（${files.length} 个文件）`);
