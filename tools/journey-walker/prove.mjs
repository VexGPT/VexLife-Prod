#!/usr/bin/env node
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { spawnSync } from 'node:child_process';

const root = path.dirname(fileURLToPath(import.meta.url));
const syntaxTargets = [
  'lib/cdp.mjs',
  'lib/evidence.mjs',
  'lib/host-handoff.mjs',
  'lib/vexlife-ui.mjs',
  'walks/pr767-conversation-reliability.mjs',
  'walks/pr790-prior-self-reasoning.mjs',
  'run-pr767.mjs',
  'run-pr790.mjs',
  'surface-return.mjs',
];

function run(args, label) {
  const result = spawnSync(process.execPath, args, {
    cwd: root,
    encoding: 'utf8',
    stdio: 'pipe',
  });
  if (result.stdout) process.stdout.write(result.stdout);
  if (result.stderr) process.stderr.write(result.stderr);
  if (result.error) throw result.error;
  if (result.status !== 0) throw new Error(`${label}_FAILED:${result.status}`);
}

for (const target of syntaxTargets) {
  run(['--check', path.join(root, target)], `SYNTAX_${target}`);
}

run(
  [
    '--test',
    path.join(root, 'test/cdp.test.mjs'),
    path.join(root, 'test/evidence.test.mjs'),
    path.join(root, 'test/host-handoff.test.mjs'),
    path.join(root, 'test/product-refs.test.mjs'),
    path.join(root, 'test/send-admission.test.mjs'),
    path.join(root, 'test/pr790-prior-self-reasoning.test.mjs'),
  ],
  'JOURNEY_WALKER_NODE_TESTS',
);

process.stdout.write('VEXLIFE_JOURNEY_WALKER_PROOF_PASS\n');
