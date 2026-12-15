#!/usr/bin/env node
import crypto from 'node:crypto';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { launchBrowser } from './lib/cdp.mjs';
import { JourneyEvidence, JourneyRun, formResultZip } from './lib/evidence.mjs';
import { runPr790PriorSelfReasoning } from './walks/pr790-prior-self-reasoning.mjs';

const WALK_REF = 'journey.vexlife-prod.pr790.prior-self-reasoning/v1';
const DEFAULT_ORIGIN = 'http://127.0.0.1:18210';

function parseArgs(argv) {
  const out = {};
  for (let index = 0; index < argv.length; index += 1) {
    const arg = argv[index];
    if (!arg.startsWith('--')) throw new Error(`ARGUMENT_FLAG_REQUIRED:${arg}`);
    const key = arg.slice(2);
    if (['headed', 'cleanup'].includes(key)) {
      const next = argv[index + 1];
      if (next && !next.startsWith('--')) {
        out[key] = next;
        index += 1;
      } else {
        out[key] = 'true';
      }
      continue;
    }
    const value = argv[index + 1];
    if (value === undefined || value.startsWith('--')) {
      throw new Error(`ARGUMENT_VALUE_REQUIRED:${key}`);
    }
    out[key] = value;
    index += 1;
  }
  return out;
}

function bool(value, fallback) {
  if (value === undefined) return fallback;
  if (value === true || value === 'true' || value === '1') return true;
  if (value === false || value === 'false' || value === '0') return false;
  throw new Error(`BOOLEAN_ARGUMENT_INVALID:${value}`);
}

async function fetchJson(url, timeoutMs = 10_000) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const response = await fetch(url, {
      headers:{ accept:'application/json' },
      cache:'no-store',
      signal:controller.signal,
    });
    const text = await response.text();
    if (!response.ok) {
      throw new Error(`HTTP_${response.status}:${url}:${text.slice(0,500)}`);
    }
    return JSON.parse(text);
  } finally {
    clearTimeout(timer);
  }
}

const args = parseArgs(process.argv.slice(2));
const expectedSource = args['expected-source-sha'];
if (!/^[0-9a-f]{40}$/u.test(expectedSource ?? '')) {
  throw new Error('EXPECTED_SOURCE_SHA_REQUIRED');
}
const expectedModelRef = args['expected-model-ref'] ?? null;
const origin = (args.origin ?? DEFAULT_ORIGIN).replace(/\/$/u, '');
const runRef =
  `run-${new Date().toISOString().replace(/[:.]/g,'-')}-${crypto.randomUUID().slice(0,8)}`;
const resultParent =
  path.resolve(args['result-parent'] ?? path.join(process.cwd(), 'build', 'journey-walker'));
const resultRoot = path.join(resultParent, `pr790-${runRef}`);
fs.mkdirSync(resultRoot, { recursive:true });
const profileRoot =
  fs.mkdtempSync(path.join(os.tmpdir(), 'vexlife-pr790-journey-profile-'));

const candidate = {
  expectedSourceSha:expectedSource,
  expectedModelRef,
};
const evidence =
  new JourneyEvidence({
    root:resultRoot,
    walkRef:WALK_REF,
    runRef,
    candidate,
  });
let sourceCurrentness = null;
let driver = null;
let resultStatus = 'FAIL';
let walkResult = null;
let failure = null;

try {
  sourceCurrentness = await fetchJson(`${origin}/api/v1/source-currentness`);
  if (sourceCurrentness.schemaVersion !== 'vexlife-prod.local-service-source-currentness/v3') {
    throw new Error(
      `SOURCE_CURRENTNESS_SCHEMA_MISMATCH:${sourceCurrentness.schemaVersion}`,
    );
  }
  if (sourceCurrentness.sourceSha !== expectedSource) {
    throw new Error(
      `RUNNING_PRODUCT_SOURCE_MISMATCH:expected=${expectedSource}:observed=${sourceCurrentness.sourceSha}`,
    );
  }
  if (sourceCurrentness.effectsPerformed !== false) {
    throw new Error('SOURCE_CURRENTNESS_EFFECTFUL_PROJECTION');
  }
  Object.assign(candidate, {
    observedSourceSha:sourceCurrentness.sourceSha,
    serviceRef:sourceCurrentness.serviceRef,
    productRef:sourceCurrentness.productRef,
    processPid:sourceCurrentness.processPid,
    runtimeCurrentness:sourceCurrentness.runtimeCurrentness,
    frameHostOrigin:sourceCurrentness.frameHostOrigin,
  });
  evidence.checkpoint(
    'preflight.source-currentness',
    'PASS',
    sourceCurrentness,
  );

  driver = await launchBrowser({
    origin,
    chromePath:args.chrome ?? null,
    profileRoot,
    downloadRoot:evidence.downloadsRoot,
    logRoot:resultRoot,
    headed:bool(args.headed, true),
  });
  evidence.checkpoint(
    'browser.launch',
    'PASS',
    {
      chromeLogPath:driver.chromeLogPath,
      headed:bool(args.headed, true),
    },
  );

  const run = new JourneyRun({ evidence, driver });
  walkResult = await runPr790PriorSelfReasoning({
    run,
    driver,
    origin,
    expectedModelRef,
    cleanup:bool(args.cleanup, true),
  });
  resultStatus =
    evidence.failed.length
      ? 'FAIL'
      : evidence.held.length
        ? 'HELD'
        : 'PASS';
} catch (error) {
  failure = {
    name:error.name,
    code:error.code ?? null,
    message:error.message,
    stack:error.stack ?? null,
  };
  evidence.record(
    'walk.unhandled-failure',
    'FAIL',
    { details:failure },
  );
  resultStatus = 'FAIL';
} finally {
  if (driver) {
    try { evidence.writeNetwork(driver.networkSummary()); } catch {}
    try { await driver.close(); } catch {}
  }
  try { fs.rmSync(profileRoot, { recursive:true, force:true }); } catch {}
}

const result =
  evidence.writeResult({
    status:resultStatus,
    details:{
      walkResult,
      failure,
      sourceCurrentness,
    },
  });
const zip =
  formResultZip(
    resultRoot,
    {
      prefix:`RETURN-vexlife-pr790-prior-self-reasoning-${runRef}`,
    },
  );

process.stdout.write(`VEXLIFE_PR790_JOURNEY_STATUS\t${result.status}\n`);
process.stdout.write(`VEXLIFE_PR790_JOURNEY_RESULT\t${resultRoot}\n`);
process.stdout.write(`VEXLIFE_PR790_JOURNEY_RETURN\t${zip.path}\n`);
process.stdout.write(`VEXLIFE_PR790_JOURNEY_RETURN_SHA256\t${zip.sha256}\n`);
if (result.status === 'FAIL') process.exitCode = 1;
