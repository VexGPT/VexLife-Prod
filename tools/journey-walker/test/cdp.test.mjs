import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { EventEmitter } from 'node:events';
import { BrowserDriver } from '../lib/cdp.mjs';

class FakeCdp {
  constructor({ close } = {}) {
    this.closeImpl = close ?? (async () => ({}));
  }

  on() {
    return () => {};
  }

  async send(method) {
    if (method === 'Browser.close') return this.closeImpl();
    return {};
  }
}

class FakeProcess extends EventEmitter {
  constructor() {
    super();
    this.exitCode = null;
    this.signalCode = null;
    this.killCalls = [];
  }

  markExited(code = 0, signal = null) {
    this.exitCode = code;
    this.signalCode = signal;
    this.emit('exit', code, signal);
  }

  kill(signal) {
    this.killCalls.push(signal);
    this.markExited(0, signal);
    return true;
  }
}

function fixture({ cdp } = {}) {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'journey-browser-custody-'));
  const logPath = path.join(root, 'chrome.log');
  const logFd = fs.openSync(logPath, 'w');
  const proc = new FakeProcess();
  const driver =
    new BrowserDriver({
      proc,
      cdp: cdp ?? new FakeCdp(),
      sessionId: 'session',
      targetId: 'target',
      chromeLogPath: logPath,
      chromeLogFd: logFd,
      downloadRoot: path.join(root, 'downloads'),
    });
  return { root, logPath, logFd, proc, driver };
}

test('BrowserDriver close waits for terminal browser exit before releasing log custody', async () => {
  const value = fixture();
  try {
    let settled = false;
    const closing =
      value.driver.close().then(() => {
        settled = true;
      });

    await new Promise((resolve) => setImmediate(resolve));
    assert.equal(settled, false);
    assert.doesNotThrow(() => fs.fstatSync(value.logFd));

    value.proc.markExited();
    await closing;

    assert.equal(settled, true);
    assert.throws(
      () => fs.fstatSync(value.logFd),
      (error) => error?.code === 'EBADF',
    );
    assert.equal(value.driver.chromeLogFd, null);

    await value.driver.close();
  } finally {
    fs.rmSync(value.root, { recursive:true, force:true });
  }
});

test('BrowserDriver close falls back to process termination and still releases log custody', async () => {
  const value =
    fixture({
      cdp:
        new FakeCdp({
          close: async () => {
            throw new Error('CDP close unavailable');
          },
        }),
    });

  try {
    await value.driver.close();

    assert.deepEqual(value.proc.killCalls, ['SIGTERM']);
    assert.throws(
      () => fs.fstatSync(value.logFd),
      (error) => error?.code === 'EBADF',
    );
    assert.equal(value.driver.chromeLogFd, null);
  } finally {
    fs.rmSync(value.root, { recursive:true, force:true });
  }
});

// [VXG RealForever]
