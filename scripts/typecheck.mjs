#!/usr/bin/env node
/**
 * 类型检查（v4.0.0 起带 Liquid Glass 组件）：
 *   node scripts/typecheck.mjs
 *
 * 跑两个程序：主程序（src）与测试程序（src + tests）。
 *
 * `src/components/liquid-glass/` 是逐字引入的上游组件，**不允许修改**。
 * 它在 `noUncheckedIndexedAccess` 下有一批已知报错（上游写法问题，不影响运行），
 * 这里把这些报错按「文件路径」过滤掉，其余任何报错都照常失败。
 * 过滤只针对该目录；我们自己的代码（包括对玻璃组件的调用）仍然完整检查。
 */
import { spawnSync } from 'node:child_process';
import { dirname, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const VENDORED = 'src/components/liquid-glass/';
const HEAD = /^(.+?)\((\d+),(\d+)\): (error|warning) TS\d+/;

function run(label, args) {
  const proc = spawnSync('npx', ['tsc', ...args], { cwd: root, encoding: 'utf8' });
  const text = `${proc.stdout || ''}${proc.stderr || ''}`;
  const kept = [];
  let ignored = 0;
  let inVendored = false;
  for (const line of text.split('\n')) {
    const head = HEAD.exec(line);
    if (head) {
      inVendored = head[1].replace(/\\/g, '/').includes(VENDORED);
      if (inVendored) {
        ignored += 1;
        continue;
      }
      kept.push(line);
      continue;
    }
    if (/^Found \d+ error/.test(line)) continue;
    if (!inVendored && line.trim()) kept.push(line);
  }
  return { label, kept, ignored, code: proc.status, text };
}

const programs = [
  ['src', ['--noEmit']],
  ['src + tests', ['-p', 'tsconfig.test.json', '--noEmit']],
];

let failed = false;
let totalIgnored = 0;
for (const [label, args] of programs) {
  const { kept, ignored, code, text } = run(label, args);
  totalIgnored += ignored;
  if (kept.length) {
    failed = true;
    console.error(`✗ 类型检查失败（${label}）：`);
    for (const line of kept) console.error(`  ${line}`);
  } else if (code !== 0 && ignored === 0) {
    failed = true;
    console.error(`✗ tsc 异常退出（${label}），退出码 ${code}：`);
    console.error(text.trim().slice(0, 2000));
  } else {
    console.log(`✓ 类型检查通过（${label}）`);
  }
}

console.log(`  已忽略 src/components/liquid-glass/ 的已知报错 ${totalIgnored} 条（上游组件逐字不动）`);
process.exit(failed ? 1 : 0);
