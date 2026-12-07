import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { spawnSync } from 'node:child_process';

export function sha256Bytes(bytes) {
  return crypto.createHash('sha256').update(bytes).digest('hex');
}

export function sha256File(file) {
  return sha256Bytes(fs.readFileSync(file));
}

export function safeSegment(value) {
  const result = String(value ?? '').trim().replace(/[^A-Za-z0-9._-]+/g, '-').replace(/^-+|-+$/g, '');
  if (!result) throw new Error(`SAFE_SEGMENT_REQUIRED:${value}`);
  return result;
}

export function appendJsonl(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.appendFileSync(file, `${JSON.stringify(value)}\n`);
}

export class JourneyHeld extends Error {
  constructor(code, detail = null) {
    super(detail ? `${code}:${detail}` : code);
    this.name = 'JourneyHeld';
    this.code = code;
    this.detail = detail;
  }
}

export class JourneyEvidence {
  constructor({ root, walkRef, runRef, candidate }) {
    this.root = path.resolve(root);
    this.walkRef = walkRef;
    this.runRef = runRef;
    this.candidate = candidate;
    this.eventsFile = path.join(this.root, 'walk-events.jsonl');
    this.checkpointsFile = path.join(this.root, 'checkpoints.jsonl');
    this.visualManifestFile = path.join(this.root, 'visual-manifest.jsonl');
    this.screenshotsRoot = path.join(this.root, 'screenshots');
    this.downloadsRoot = path.join(this.root, 'downloads');
    this.held = [];
    this.failed = [];
    fs.mkdirSync(this.screenshotsRoot, { recursive: true });
    fs.mkdirSync(this.downloadsRoot, { recursive: true });
  }

  checkpoint(phaseRef, status, details = {}) {
    appendJsonl(this.checkpointsFile, {
      schemaVersion: 'vexlife.journey-walker-checkpoint/v1',
      walkRef: this.walkRef,
      runRef: this.runRef,
      phaseRef,
      status,
      observedAt: new Date().toISOString(),
      details,
    });
  }

  record(stepRef, status, { edgeRefs = [], phase = null, details = {}, visual = null } = {}) {
    const event = {
      schemaVersion: 'vexlife.journey-walk-event/v1',
      walkRef: this.walkRef,
      runRef: this.runRef,
      stepRef,
      edgeRefs: [...edgeRefs],
      status,
      phase,
      observedAt: new Date().toISOString(),
      candidate: this.candidate,
      details,
      visual,
    };
    appendJsonl(this.eventsFile, event);
    if (status === 'HELD') this.held.push({ stepRef, details });
    if (status === 'FAIL') this.failed.push({ stepRef, details });
    return event;
  }

  async capture(driver, { stepRef, phase = 'AFTER_RESULT', edgeRefs = [], details = {} }) {
    const bytes = await driver.screenshot();
    const fileName = `${safeSegment(stepRef)}.${safeSegment(phase.toLowerCase())}.png`;
    const relativePath = path.join('screenshots', fileName);
    const output = path.join(this.root, relativePath);
    fs.writeFileSync(output, bytes);
    const visual = {
      schemaVersion: 'vexlife.journey-visual-evidence/v1',
      walkRef: this.walkRef,
      runRef: this.runRef,
      stepRef,
      edgeRefs: [...edgeRefs],
      capturePhase: phase,
      captureMode: 'BROWSER_VIEWPORT',
      relativePath,
      sha256: sha256Bytes(bytes),
      bytes: bytes.length,
      observedAt: new Date().toISOString(),
      candidate: this.candidate,
      details,
    };
    appendJsonl(this.visualManifestFile, visual);
    return visual;
  }

  recordDownload(stepRef, download) {
    const source = path.join(this.downloadsRoot, download.suggestedFilename);
    if (!fs.existsSync(source)) throw new Error(`DOWNLOAD_FILE_MISSING:${source}`);
    const row = {
      schemaVersion: 'vexlife.journey-download-evidence/v1',
      walkRef: this.walkRef,
      runRef: this.runRef,
      stepRef,
      suggestedFilename: download.suggestedFilename,
      url: download.url,
      relativePath: path.relative(this.root, source),
      sha256: sha256File(source),
      bytes: fs.statSync(source).size,
      observedAt: new Date().toISOString(),
    };
    appendJsonl(path.join(this.root, 'downloads.jsonl'), row);
    return row;
  }

  writeNetwork(entries) {
    fs.writeFileSync(path.join(this.root, 'network-summary.json'), `${JSON.stringify(entries, null, 2)}\n`);
  }

  writeResult({ status, details = {} }) {
    const result = {
      schemaVersion: 'vexlife.journey-walker-result/v1',
      walkRef: this.walkRef,
      runRef: this.runRef,
      status,
      candidate: this.candidate,
      held: this.held,
      failed: this.failed,
      completedAt: new Date().toISOString(),
      details,
    };
    fs.writeFileSync(path.join(this.root, 'result.json'), `${JSON.stringify(result, null, 2)}\n`);
    return result;
  }
}

export class JourneyRun {
  constructor({ evidence, driver }) {
    this.evidence = evidence;
    this.driver = driver;
  }

  async step({ ref, edgeRefs = [], before = false, action, observe = null, after = true }) {
    this.evidence.checkpoint(ref, 'STARTED', { edgeRefs });
    let beforeVisual = null;
    if (before) beforeVisual = await this.evidence.capture(this.driver, { stepRef: ref, phase: 'BEFORE_ACTION', edgeRefs });
    try {
      const actionResult = action ? await action() : null;
      const observed = observe ? await observe(actionResult) : actionResult;
      const afterVisual = after ? await this.evidence.capture(this.driver, { stepRef: ref, phase: 'AFTER_RESULT', edgeRefs }) : null;
      const event = this.evidence.record(ref, 'PASS', {
        edgeRefs,
        phase: 'AFTER_RESULT',
        details: observed ?? {},
        visual: afterVisual,
      });
      this.evidence.checkpoint(ref, 'PASS', { edgeRefs });
      return { status: 'PASS', event, actionResult, observed, beforeVisual, afterVisual };
    } catch (error) {
      const status = error instanceof JourneyHeld ? 'HELD' : 'FAIL';
      let visual = null;
      try {
        visual = await this.evidence.capture(this.driver, {
          stepRef: ref,
          phase: status === 'HELD' ? 'ON_HOLD' : 'ON_FAILURE',
          edgeRefs,
          details: { code: error.code ?? null, message: error.message },
        });
      } catch {}
      this.evidence.record(ref, status, {
        edgeRefs,
        phase: status === 'HELD' ? 'ON_HOLD' : 'ON_FAILURE',
        details: { code: error.code ?? error.name, message: error.message, detail: error.detail ?? null },
        visual,
      });
      this.evidence.checkpoint(ref, status, { code: error.code ?? error.name, message: error.message });
      if (status === 'FAIL') throw error;
      return { status, error, visual };
    }
  }
}

export function formResultZip(
  resultRoot,
  {
    prefix = 'RETURN-vexlife-journey-walker',
    platform = process.platform,
    spawn = spawnSync,
    environment = process.env,
    exists = fs.existsSync,
  } = {},
) {
  const parent = path.dirname(resultRoot);
  const temporary = path.join(parent, `${prefix}.forming.zip`);
  let formed;

  if (platform === 'darwin') {
    const ditto = '/usr/bin/ditto';
    if (!exists(ditto)) throw new Error('DITTO_REQUIRED_FOR_RESULT_ZIP');
    formed = spawn(
      ditto,
      ['-c', '-k', '--sequesterRsrc', '--keepParent', resultRoot, temporary],
      { encoding: 'utf8' },
    );
  } else if (platform === 'win32') {
    const systemRoot = String(environment.SystemRoot ?? '').trim();
    if (!systemRoot) throw new Error('WINDOWS_SYSTEMROOT_REQUIRED_FOR_RESULT_ZIP');
    const powershell = path.win32.join(
      systemRoot,
      'System32',
      'WindowsPowerShell',
      'v1.0',
      'powershell.exe',
    );
    const command = [
      "$ErrorActionPreference = 'Stop'",
      'Compress-Archive -LiteralPath $env:VEXLIFE_JOURNEY_RESULT_ROOT -DestinationPath $env:VEXLIFE_JOURNEY_RETURN_ZIP -CompressionLevel Optimal -Force',
    ].join('; ');
    formed = spawn(
      powershell,
      ['-NoLogo', '-NoProfile', '-NonInteractive', '-Command', command],
      {
        encoding: 'utf8',
        env: {
          ...environment,
          VEXLIFE_JOURNEY_RESULT_ROOT: resultRoot,
          VEXLIFE_JOURNEY_RETURN_ZIP: temporary,
        },
      },
    );
  } else {
    throw new Error(`RESULT_ZIP_PLATFORM_UNSUPPORTED:${platform}`);
  }

  if (formed.error) throw new Error(`RESULT_ZIP_FORM_FAILED:${formed.error.message}`);
  if (formed.status !== 0) {
    throw new Error(`RESULT_ZIP_FORM_FAILED:${formed.stderr || formed.stdout}`);
  }
  if (!fs.existsSync(temporary)) throw new Error('RESULT_ZIP_FORM_MISSING');

  const digest = sha256File(temporary);
  const finalPath = path.join(parent, `${prefix}--sha256-${digest}.zip`);
  fs.renameSync(temporary, finalPath);
  return { path: finalPath, sha256: digest };
}
