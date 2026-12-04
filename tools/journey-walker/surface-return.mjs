#!/usr/bin/env node
import process from 'node:process';
import { surfaceReturnArtifact } from './lib/host-handoff.mjs';

function parseArgs(argv) {
  const out = {};
  for (let index = 0; index < argv.length; index += 1) {
    const arg = argv[index];
    if (!arg.startsWith('--')) throw new Error(`ARGUMENT_FLAG_REQUIRED:${arg}`);
    const key = arg.slice(2);
    const value = argv[index + 1];
    if (value === undefined || value.startsWith('--')) {
      throw new Error(`ARGUMENT_VALUE_REQUIRED:${key}`);
    }
    out[key] = value;
    index += 1;
  }
  return out;
}

const args = parseArgs(process.argv.slice(2));
const returnPath = String(args.path ?? '').trim();
const expectedSha256 = String(args.sha256 ?? '').trim();
const label =
  String(
    args.label ??
      'VEXLIFE_JOURNEY_WALKER_RETURN',
  ).trim();

if (!returnPath) throw new Error('RETURN_PATH_REQUIRED');
if (!expectedSha256) throw new Error('RETURN_SHA256_REQUIRED');
if (!/^[A-Z0-9_]+$/.test(label)) throw new Error(`RETURN_LABEL_INVALID:${label}`);

surfaceReturnArtifact({
  returnPath,
  expectedSha256,
  label,
});

// [VXG RealForever]
