#!/usr/bin/env node
// Product-owned host adapter for Conversation L6 long-thread browser pressure.
// It keeps orchestration in source: Relay/VexLocalBridge only carries the exact checkout and invokes
// this command. The adapter uses a scratch Home, deterministic provider stream and installed Chrome.
// [VXG RealForever]
import { spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const repo = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');
const argv = process.argv.slice(2);
const args = {};
for (let index = 0; index < argv.length; index += 1) {
  const key = argv[index];
  if (!key.startsWith('--')) throw new Error(`arguments are --key value: ${key}`);
  const next = argv[index + 1];
  if (next !== undefined && !next.startsWith('--')) {
    args[key.slice(2)] = next;
    index += 1;
  } else {
    args[key.slice(2)] = 'true';
  }
}
if (!args['result-dir']) throw new Error('--result-dir is required');
if (process.platform !== 'darwin') throw new Error('Conversation long-thread pressure requires macOS');

const chromeCandidates = [
  '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
  '/Applications/Google Chrome Canary.app/Contents/MacOS/Google Chrome Canary',
  '/Applications/Chromium.app/Contents/MacOS/Chromium',
];
const chrome = chromeCandidates.find(candidate => fs.existsSync(candidate));
if (!chrome) throw new Error(`qualified Chromium-family executable not found: ${chromeCandidates.join(', ')}`);

const git = (...gitArgs) => {
  const result = spawnSync('/usr/bin/git', gitArgs, { cwd: repo, encoding: 'utf8' });
  if (result.status !== 0) {
    throw new Error(`git ${gitArgs.join(' ')} failed: ${String(result.stderr || '').trim()}`);
  }
  return String(result.stdout || '').trim();
};
const sourceSha = git('rev-parse', 'HEAD');
const sourceTree = git('rev-parse', 'HEAD^{tree}');
const status = git('status', '--porcelain=v1', '--untracked-files=all');
const sourceClean = status.length === 0;
if (!sourceClean) throw new Error(`Conversation long-thread pressure requires clean source:\n${status}`);

const resultDir = path.resolve(args['result-dir']);
fs.mkdirSync(resultDir, { recursive: true });
const browserProbe = path.join(repo, 'tools', 'conversation-long-thread-pressure', 'browser-probe.mjs');
const forwarded = [
  '--result-root', resultDir,
  '--browser-probe', browserProbe,
  '--chrome', chrome,
  '--node', process.execPath,
  '--source-sha', sourceSha,
  '--source-tree', sourceTree,
  '--source-clean', String(sourceClean),
];

console.log(`LONG_THREAD_PRESSURE source=${sourceSha} tree=${sourceTree}`);
console.log(`LONG_THREAD_PRESSURE chrome=${chrome}`);
const gradle = spawnSync(
  './gradlew',
  [
    '--no-daemon',
    '-Dorg.gradle.jvmargs=-Xmx4g',
    '-Dkotlin.daemon.jvm.options=-Xmx4g',
    '--max-workers=1',
    '--console=plain',
    `-PvexlifeLongThreadPressureResultRoot=${resultDir}`,
    `-PvexlifeLongThreadPressureBrowserProbe=${browserProbe}`,
    `-PvexlifeLongThreadPressureChrome=${chrome}`,
    `-PvexlifeLongThreadPressureNode=${process.execPath}`,
    `-PvexlifeLongThreadPressureSourceSha=${sourceSha}`,
    `-PvexlifeLongThreadPressureSourceTree=${sourceTree}`,
    `-PvexlifeLongThreadPressureSourceClean=${sourceClean}`,
    'conversationLongThreadPressure',
  ],
  { cwd: repo, stdio: 'inherit' },
);

const resultFile = path.join(resultDir, 'result.json');
let code = gradle.status ?? 1;
if (fs.existsSync(resultFile)) {
  const result = JSON.parse(fs.readFileSync(resultFile, 'utf8'));
  console.log(`LONG_THREAD_PRESSURE_RESULT ${JSON.stringify(result)}`);
  if (result.disposition === 'PASS') code = 0;
  else if (result.disposition === 'FAIL') code = 2;
}
process.exitCode = code;