import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { JourneyEvidence, JourneyHeld, JourneyRun, safeSegment, sha256Bytes } from '../lib/evidence.mjs';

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
