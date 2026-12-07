import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { formResultZip, JourneyEvidence, JourneyHeld, JourneyRun, safeSegment, sha256Bytes } from '../lib/evidence.mjs';

class FakeDriver {
  constructor() { this.captures = 0; }
  async screenshot() { this.captures += 1; return Buffer.from(`png-${this.captures}`); }
}

test('safe evidence segments are stable and path-safe', () => {
  assert.equal(safeSegment('conversation-a.start/fresh'), 'conversation-a.start-fresh');
  assert.throws(() => safeSegment('---'));
});

test('screenshot evidence is indexed with digest and candidate identity', async () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'journey-evidence-'));
  try {
    const evidence = new JourneyEvidence({
      root,
      walkRef:'walk.test/v1',
      runRef:'run-test',
      candidate:{ observedSourceSha:'a'.repeat(40) },
    });
    const visual = await evidence.capture(new FakeDriver(), {
      stepRef:'send',
      phase:'AFTER_RESULT',
      edgeRefs:['active-completes'],
    });
    assert.equal(visual.sha256, sha256Bytes(Buffer.from('png-1')));
    assert.equal(fs.existsSync(path.join(root, visual.relativePath)), true);
    const rows = fs.readFileSync(evidence.visualManifestFile, 'utf8').trim().split('\n').map(JSON.parse);
    assert.equal(rows[0].stepRef, 'send');
    assert.deepEqual(rows[0].edgeRefs, ['active-completes']);
  } finally { fs.rmSync(root, {recursive:true,force:true}); }
});

test('held step stays evidence without becoming a failed run', async () => {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'journey-held-'));
  try {
    const evidence = new JourneyEvidence({root,walkRef:'walk.test/v1',runRef:'run-test',candidate:{}});
    const run = new JourneyRun({ evidence, driver:new FakeDriver() });
    const result = await run.step({
      ref:'stop-race',
      action:async()=>{ throw new JourneyHeld('HELD_REAL_MODEL_TOO_FAST'); },
    });
    assert.equal(result.status, 'HELD');
    assert.equal(evidence.held.length, 1);
    assert.equal(evidence.failed.length, 0);
  } finally { fs.rmSync(root, {recursive:true,force:true}); }
});


function resultArchiveFixture() {
  const parent = fs.mkdtempSync(path.join(os.tmpdir(), 'journey-result-archive-'));
  const root = path.join(parent, 'result-root');
  fs.mkdirSync(root);
  fs.writeFileSync(path.join(root, 'result.json'), '{"status":"PASS"}\n');
  return { parent, root };
}

test('result ZIP preserves the existing macOS ditto realization', () => {
  const value = resultArchiveFixture();
  const calls = [];
  try {
    const zipBytes = Buffer.from('mac-result-zip');
    const result = formResultZip(value.root, {
      prefix:'RETURN-test-mac',
      platform:'darwin',
      exists:(candidate)=>candidate === '/usr/bin/ditto',
      spawn:(executable,args,options)=>{
        calls.push({ executable, args, options });
        fs.writeFileSync(args.at(-1), zipBytes);
        return { status:0, stdout:'', stderr:'' };
      },
    });

    assert.equal(calls.length, 1);
    assert.equal(calls[0].executable, '/usr/bin/ditto');
    assert.deepEqual(
      calls[0].args,
      [
        '-c',
        '-k',
        '--sequesterRsrc',
        '--keepParent',
        value.root,
        path.join(value.parent, 'RETURN-test-mac.forming.zip'),
      ],
    );
    assert.equal(calls[0].options.encoding, 'utf8');
    assert.equal(result.sha256, sha256Bytes(zipBytes));
    assert.equal(
      result.path,
      path.join(value.parent, `RETURN-test-mac--sha256-${result.sha256}.zip`),
    );
    assert.equal(fs.existsSync(result.path), true);
  } finally {
    fs.rmSync(value.parent, {recursive:true,force:true});
  }
});

test('result ZIP swaps only archive realization on Windows', () => {
  const value = resultArchiveFixture();
  const calls = [];
  try {
    const zipBytes = Buffer.from('windows-result-zip');
    const result = formResultZip(value.root, {
      prefix:'RETURN-test-windows',
      platform:'win32',
      environment:{ SystemRoot:'C:\\Windows' },
      spawn:(executable,args,options)=>{
        calls.push({ executable, args, options });
        fs.writeFileSync(options.env.VEXLIFE_JOURNEY_RETURN_ZIP, zipBytes);
        return { status:0, stdout:'', stderr:'' };
      },
    });

    assert.equal(calls.length, 1);
    assert.equal(
      calls[0].executable,
      'C:\\Windows\\System32\\WindowsPowerShell\\v1.0\\powershell.exe',
    );
    assert.deepEqual(
      calls[0].args.slice(0, 4),
      ['-NoLogo', '-NoProfile', '-NonInteractive', '-Command'],
    );
    assert.match(calls[0].args[4], /Compress-Archive/);
    assert.equal(calls[0].options.env.VEXLIFE_JOURNEY_RESULT_ROOT, value.root);
    assert.equal(
      calls[0].options.env.VEXLIFE_JOURNEY_RETURN_ZIP,
      path.join(value.parent, 'RETURN-test-windows.forming.zip'),
    );
    assert.equal(result.sha256, sha256Bytes(zipBytes));
    assert.equal(fs.existsSync(result.path), true);
  } finally {
    fs.rmSync(value.parent, {recursive:true,force:true});
  }
});

test('result ZIP rejects hosts with no admitted archive realization', () => {
  const value = resultArchiveFixture();
  try {
    assert.throws(
      () => formResultZip(value.root, { platform:'linux' }),
      /RESULT_ZIP_PLATFORM_UNSUPPORTED:linux/,
    );
  } finally {
    fs.rmSync(value.parent, {recursive:true,force:true});
  }
});
