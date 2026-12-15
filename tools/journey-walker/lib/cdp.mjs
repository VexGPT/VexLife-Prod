import fs from 'node:fs';
import path from 'node:path';
import { spawn } from 'node:child_process';

export const delay = (ms) => new Promise((resolve) => setTimeout(resolve, ms));


function processHasExited(proc) {
  return proc.exitCode !== null || proc.signalCode !== null;
}

function waitForProcessExit(proc, timeoutMs = 5_000) {
  if (processHasExited(proc)) return Promise.resolve();

  return new Promise((resolve, reject) => {
    let timer = null;
    const cleanup = () => {
      if (timer !== null) clearTimeout(timer);
      proc.off?.('exit', onExit);
    };
    const onExit = () => {
      cleanup();
      resolve();
    };

    proc.once('exit', onExit);
    timer = setTimeout(() => {
      cleanup();
      reject(new Error(`BROWSER_PROCESS_EXIT_TIMEOUT:${timeoutMs}`));
    }, timeoutMs);
  });
}

export class CdpPipe {
  constructor(proc) {
    this.proc = proc;
    this.nextId = 1;
    this.pending = new Map();
    this.listeners = new Map();
    this.buffer = Buffer.alloc(0);

    const output = proc.stdio[4];
    if (!output) throw new Error('CDP_OUTPUT_PIPE_MISSING');
    output.on('data', (chunk) => this.#onData(chunk));
    output.on('error', (error) => this.#rejectAll(error));
    proc.on('exit', (code, signal) => {
      if (this.pending.size) this.#rejectAll(new Error(`CHROME_EXITED:${code}:${signal ?? ''}`));
    });
  }

  #rejectAll(error) {
    for (const { reject, timer } of this.pending.values()) {
      clearTimeout(timer);
      reject(error);
    }
    this.pending.clear();
  }

  #onData(chunk) {
    this.buffer = Buffer.concat([this.buffer, chunk]);
    while (true) {
      const nul = this.buffer.indexOf(0);
      if (nul < 0) return;
      const raw = this.buffer.subarray(0, nul).toString('utf8');
      this.buffer = this.buffer.subarray(nul + 1);
      if (!raw) continue;

      let message;
      try {
        message = JSON.parse(raw);
      } catch {
        this.#rejectAll(new Error(`CDP_JSON_INVALID:${raw.slice(0, 240)}`));
        continue;
      }

      if (message.id) {
        const pending = this.pending.get(message.id);
        if (!pending) continue;
        this.pending.delete(message.id);
        clearTimeout(pending.timer);
        if (message.error) pending.reject(new Error(`CDP_${pending.method}:${message.error.message}`));
        else pending.resolve(message.result ?? {});
        continue;
      }

      if (!message.method) continue;
      for (const listener of this.listeners.get(message.method) ?? []) {
        try {
          listener(message.params ?? {}, message.sessionId ?? null);
        } catch {
          // One evidence listener must not destabilize browser custody.
        }
      }
    }
  }

  on(method, listener) {
    const listeners = this.listeners.get(method) ?? [];
    listeners.push(listener);
    this.listeners.set(method, listeners);
    return () => {
      const current = this.listeners.get(method) ?? [];
      this.listeners.set(method, current.filter((item) => item !== listener));
    };
  }

  send(method, params = {}, sessionId = null, timeoutMs = 15_000) {
    const id = this.nextId++;
    const input = this.proc.stdio[3];
    if (!input) return Promise.reject(new Error('CDP_INPUT_PIPE_MISSING'));

    const message = { id, method, params };
    if (sessionId) message.sessionId = sessionId;

    return new Promise((resolve, reject) => {
      const timer = setTimeout(() => {
        if (!this.pending.has(id)) return;
        this.pending.delete(id);
        reject(new Error(`CDP_TIMEOUT:${method}:${timeoutMs}`));
      }, timeoutMs);
      this.pending.set(id, { resolve, reject, method, timer });
      input.write(`${JSON.stringify(message)}\0`, 'utf8', (error) => {
        if (!error) return;
        const pending = this.pending.get(id);
        if (pending) clearTimeout(pending.timer);
        this.pending.delete(id);
        reject(error);
      });
    });
  }
}

export function resolveChromePath(explicit = null) {
  const candidates = [
    explicit,
    '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
    '/Applications/Chromium.app/Contents/MacOS/Chromium',
    '/Applications/Brave Browser.app/Contents/MacOS/Brave Browser',
  ].filter(Boolean);
  const found = candidates.find((candidate) => fs.existsSync(candidate));
  if (!found) throw new Error(`CHROME_EXECUTABLE_MISSING:${candidates.join('|')}`);
  return found;
}

export async function evalJs(cdp, sessionId, expression) {
  const response = await cdp.send('Runtime.evaluate', {
    expression,
    awaitPromise: true,
    returnByValue: true,
    userGesture: true,
  }, sessionId);
  if (response.exceptionDetails) {
    const detail = response.exceptionDetails.exception?.description ?? response.exceptionDetails.text ?? 'Runtime.evaluate failed';
    throw new Error(`BROWSER_EVALUATION_FAILED:${detail}`);
  }
  return response.result?.value;
}

export async function waitFor(cdp, sessionId, expression, {
  label = 'condition',
  timeoutMs = 15_000,
  intervalMs = 75,
} = {}) {
  const deadline = Date.now() + timeoutMs;
  let last = null;
  while (Date.now() < deadline) {
    try {
      last = await evalJs(cdp, sessionId, expression);
      if (last) return last;
    } catch (error) {
      last = error.message;
    }
    await delay(intervalMs);
  }
  throw new Error(`WAIT_TIMEOUT:${label}:${JSON.stringify(last)}`);
}

export class BrowserDriver {
  #responseBodies = new Map();

  constructor({
    proc,
    cdp,
    sessionId,
    targetId,
    chromeLogPath,
    chromeLogFd = null,
    downloadRoot,
  }) {
    this.proc = proc;
    this.cdp = cdp;
    this.sessionId = sessionId;
    this.targetId = targetId;
    this.chromeLogPath = chromeLogPath;
    this.chromeLogFd = chromeLogFd;
    this.downloadRoot = downloadRoot;
    this.closed = false;
    this.network = new Map();
    this.downloads = new Map();
    this.downloadWaiters = [];

    cdp.on('Network.requestWillBeSent', (params, session) => {
      if (session !== sessionId) return;
      const request = params.request ?? {};
      this.network.set(params.requestId, {
        requestId: params.requestId,
        method: request.method ?? null,
        url: request.url ?? null,
        startedAt: new Date().toISOString(),
        status: null,
        mimeType: null,
        loadingState: 'LOADING',
        loadingError: null,
        loadingCanceled: false,
      });
    });
    cdp.on('Network.responseReceived', (params, session) => {
      if (session !== sessionId) return;
      const prior = this.network.get(params.requestId) ?? { requestId: params.requestId };
      this.network.set(params.requestId, {
        ...prior,
        status: params.response?.status ?? null,
        mimeType: params.response?.mimeType ?? null,
      });
      // The Product cancels its Send reader after the terminal application event.
      // Capture these POST streams while bytes arrive; a later getResponseBody
      // need not have a complete cached body after that intentional cancellation.
      // GET observation streams remain uncaptured and never accumulate here.
      if (
        prior.method === 'POST' &&
        String(params.response?.mimeType ?? '').split(';')[0].trim().toLowerCase() ===
          'text/event-stream'
      ) {
        this.#captureResponseBody(params.requestId);
      }
    });
    cdp.on('Network.dataReceived', (params, session) => {
      if (session !== sessionId || typeof params.data !== 'string') return;
      const capture = this.#responseBodies.get(params.requestId);
      if (!capture || capture.disposed) return;
      capture.chunks.push(Buffer.from(params.data, 'base64'));
    });
    cdp.on('Network.loadingFinished', (params, session) => {
      if (session !== sessionId) return;
      const entry = this.network.get(params.requestId);
      if (!entry) return;
      if (entry.loadingState !== 'FAILED') entry.loadingState = 'FINISHED';
      this.#finishResponseBody(params.requestId);
    });
    cdp.on('Network.loadingFailed', (params, session) => {
      if (session !== sessionId) return;
      const entry = this.network.get(params.requestId);
      if (!entry) return;
      entry.loadingState = 'FAILED';
      entry.loadingError = params.errorText ?? null;
      entry.loadingCanceled = Boolean(params.canceled);
      this.#finishResponseBody(params.requestId);
    });

    cdp.on('Browser.downloadWillBegin', (params) => {
      const entry = {
        guid: params.guid,
        url: params.url,
        suggestedFilename: params.suggestedFilename,
        state: 'IN_PROGRESS',
        receivedBytes: 0,
        totalBytes: null,
        startedAt: new Date().toISOString(),
      };
      this.downloads.set(params.guid, entry);
      this.#matchDownloadWaiters(entry);
    });
    cdp.on('Browser.downloadProgress', (params) => {
      const entry = this.downloads.get(params.guid);
      if (!entry) return;
      Object.assign(entry, {
        state: params.state,
        receivedBytes: params.receivedBytes,
        totalBytes: params.totalBytes,
        completedAt: params.state === 'completed' || params.state === 'canceled' ? new Date().toISOString() : null,
      });
      this.#matchDownloadWaiters(entry);
    });
  }

  #captureResponseBody(requestId) {
    if (this.#responseBodies.has(requestId)) return;
    const capture = {
      prefix: Buffer.alloc(0),
      chunks: [],
      error: null,
      terminal: false,
      disposed: false,
      finish: null,
      ready: null,
    };
    capture.finished = new Promise((resolve) => { capture.finish = resolve; });
    this.#responseBodies.set(requestId, capture);
    capture.ready = this.cdp.send(
      'Network.streamResourceContent',
      { requestId },
      this.sessionId,
      30_000,
    ).then((value) => {
      if (capture.disposed) return;
      // dataReceived can arrive before this acknowledgement. Its chunks follow
      // bufferedData, so keep the prefix separate until the bytes are consumed.
      capture.prefix = Buffer.from(String(value?.bufferedData ?? ''), 'base64');
    }).catch((error) => {
      capture.error = error;
    });
  }

  #finishResponseBody(requestId) {
    const capture = this.#responseBodies.get(requestId);
    if (!capture) return;
    capture.terminal = true;
    capture.finish();
  }

  #releaseResponseBody(requestId) {
    const capture = this.#responseBodies.get(requestId);
    if (!capture) return;
    capture.disposed = true;
    capture.prefix = Buffer.alloc(0);
    capture.chunks = [];
    capture.finish();
    this.#responseBodies.delete(requestId);
  }

  #matchDownloadWaiters(entry) {
    for (const waiter of [...this.downloadWaiters]) {
      if (!waiter.predicate(entry)) continue;
      if (waiter.requireCompleted && entry.state !== 'completed' && entry.state !== 'canceled') continue;
      this.downloadWaiters = this.downloadWaiters.filter((item) => item !== waiter);
      clearTimeout(waiter.timer);
      if (entry.state === 'canceled') waiter.reject(new Error(`DOWNLOAD_CANCELED:${entry.suggestedFilename ?? entry.guid}`));
      else waiter.resolve({ ...entry });
    }
  }

  waitForDownload({ predicate = () => true, timeoutMs = 30_000, requireCompleted = true } = {}) {
    for (const entry of this.downloads.values()) {
      if (predicate(entry) && (!requireCompleted || entry.state === 'completed')) return Promise.resolve({ ...entry });
    }
    return new Promise((resolve, reject) => {
      const waiter = { predicate, requireCompleted, resolve, reject, timer: null };
      waiter.timer = setTimeout(() => {
        this.downloadWaiters = this.downloadWaiters.filter((item) => item !== waiter);
        reject(new Error(`DOWNLOAD_TIMEOUT:${timeoutMs}`));
      }, timeoutMs);
      this.downloadWaiters.push(waiter);
    });
  }

  async evaluate(expression) {
    return evalJs(this.cdp, this.sessionId, expression);
  }

  async wait(expression, options = {}) {
    return waitFor(this.cdp, this.sessionId, expression, options);
  }

  async navigate(url) {
    await this.cdp.send('Page.navigate', { url }, this.sessionId);
    await this.wait('document.readyState === "complete"', { label: `navigate ${url}`, timeoutMs: 30_000 });
  }

  async screenshot() {
    const value = await this.cdp.send('Page.captureScreenshot', {
      format: 'png',
      captureBeyondViewport: false,
      fromSurface: true,
    }, this.sessionId, 30_000);
    return Buffer.from(value.data, 'base64');
  }

  networkSummary() {
    return [...this.network.values()].filter((entry) => entry.url);
  }

  async responseBody(requestId) {
    if (!this.network.has(requestId)) {
      throw new Error(`NETWORK_REQUEST_NOT_OBSERVED:${requestId}`);
    }
    const capture = this.#responseBodies.get(requestId);
    if (!capture) return this.#readResponseBody(requestId);

    let timer = null;
    try {
      await capture.ready;
      if (capture.error) {
        // A fast response may finish before streaming is enabled. Reading the
        // exact same observed request remains valid evidence; never re-send it.
        try {
          return await this.#readResponseBody(requestId);
        } catch (error) {
          throw new Error(
            `NETWORK_RESPONSE_STREAM_CAPTURE_FAILED:${requestId}:` +
            `${capture.error.message}:${error.message}`,
          );
        }
      }
      if (!capture.terminal && !capture.disposed) {
        await Promise.race([
          capture.finished,
          new Promise((_, reject) => {
            timer = setTimeout(() => {
              reject(new Error(`NETWORK_RESPONSE_STREAM_TERMINAL_TIMEOUT:${requestId}`));
            }, 30_000);
          }),
        ]);
      }
      if (capture.disposed) {
        throw new Error(`NETWORK_RESPONSE_CAPTURE_RELEASED:${requestId}`);
      }
      // A canceled transport can still have delivered the complete application
      // event. Return only the observed bytes; the caller must validate that event.
      // Decode once so UTF-8 characters split across network chunks stay exact.
      return Buffer.concat([capture.prefix, ...capture.chunks]).toString('utf8');
    } finally {
      if (timer !== null) clearTimeout(timer);
      this.#releaseResponseBody(requestId);
    }
  }

  async #readResponseBody(requestId) {
    const value = await this.cdp.send(
      'Network.getResponseBody',
      { requestId },
      this.sessionId,
      30_000,
    );
    const body = String(value?.body ?? '');
    return value?.base64Encoded
      ? Buffer.from(body, 'base64').toString('utf8')
      : body;
  }

  async close() {
    if (this.closed) return;

    try {
      try {
        await this.cdp.send('Browser.close', {}, null, 5_000);
      } catch {
        try { this.proc.kill('SIGTERM'); } catch {}
      }

      try {
        await waitForProcessExit(this.proc, 5_000);
      } catch {
        try { this.proc.kill('SIGTERM'); } catch {}
        await waitForProcessExit(this.proc, 5_000);
      }
    } finally {
      for (const requestId of this.#responseBodies.keys()) {
        this.#releaseResponseBody(requestId);
      }
      if (this.chromeLogFd !== null) {
        try { fs.closeSync(this.chromeLogFd); } catch {}
        this.chromeLogFd = null;
      }
      this.closed = true;
    }
  }
}

export async function launchBrowser({
  origin,
  chromePath = null,
  profileRoot,
  downloadRoot,
  logRoot = null,
  headed = true,
  windowSize = '1440,1000',
}) {
  fs.mkdirSync(profileRoot, { recursive: true });
  fs.mkdirSync(downloadRoot, { recursive: true });
  const chrome = resolveChromePath(chromePath);
  const chromeLogPath = path.join(logRoot ?? path.dirname(profileRoot), 'chrome.log');
  fs.mkdirSync(path.dirname(chromeLogPath), { recursive: true });
  const chromeLog = fs.openSync(chromeLogPath, 'w');
  const args = [
    '--remote-debugging-pipe',
    `--user-data-dir=${profileRoot}`,
    '--no-first-run',
    '--no-default-browser-check',
    '--disable-background-networking',
    '--disable-sync',
    '--disable-extensions',
    '--disable-component-update',
    '--disable-default-apps',
    '--metrics-recording-only',
    '--disable-features=Translate,OptimizationHints,MediaRouter',
    `--window-size=${windowSize}`,
  ];
  if (!headed) args.push('--headless=new');
  args.push('about:blank');

  const proc = spawn(chrome, args, {
    stdio: ['ignore', 'ignore', chromeLog, 'pipe', 'pipe'],
    env: { ...process.env },
  });
  const cdp = new CdpPipe(proc);
  await cdp.send('Browser.getVersion');
  await cdp.send('Browser.setDownloadBehavior', {
    behavior: 'allow',
    downloadPath: downloadRoot,
    eventsEnabled: true,
  });
  const target = await cdp.send('Target.createTarget', { url: origin });
  const attached = await cdp.send('Target.attachToTarget', { targetId: target.targetId, flatten: true });
  const sessionId = attached.sessionId;
  for (const domain of ['Page.enable', 'Runtime.enable', 'Network.enable']) {
    await cdp.send(domain, {}, sessionId);
  }

  const driver = new BrowserDriver({
    proc,
    cdp,
    sessionId,
    targetId: target.targetId,
    chromeLogPath,
    chromeLogFd: chromeLog,
    downloadRoot,
  });
  await driver.wait('document.readyState === "complete"', { label: 'initial Product page', timeoutMs: 30_000 });
  return driver;
}
