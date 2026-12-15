import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { EventEmitter } from 'node:events';
import { BrowserDriver } from '../lib/cdp.mjs';

class FakeCdp {
  constructor({ close, send } = {}) {
    this.closeImpl = close ?? (async () => ({}));
    this.sendImpl = send ?? (async () => ({}));
    this.listeners = new Map();
    this.calls = [];
  }

  on(event, handler) {
    const listeners = this.listeners.get(event) ?? [];
    listeners.push(handler);
    this.listeners.set(event, listeners);
    return () => {
      this.listeners.set(event, listeners.filter((item) => item !== handler));
    };
  }

  emit(event, params, session = 'session') {
    for (const handler of this.listeners.get(event) ?? []) handler(params, session);
  }

  async send(method, params = {}, sessionId = null) {
    this.calls.push({ method, params, sessionId });
    if (method === 'Browser.close') return this.closeImpl();
    return this.sendImpl(method, params, sessionId);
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

test('BrowserDriver responseBody reads only an observed request and decodes CDP bytes', async () => {
  class ResponseCdp extends FakeCdp {
    on(event, handler) {
      if (event === 'Network.requestWillBeSent') {
        this.requestHandler = handler;
      }
      return () => {};
    }

    async send(method, params) {
      if (method === 'Network.getResponseBody') {
        assert.equal(params.requestId, 'request-1');
        return {
          body: Buffer.from('data: {"type":"COMPLETED"}\n\n', 'utf8').toString('base64'),
          base64Encoded: true,
        };
      }
      return super.send(method, params);
    }
  }

  const cdp = new ResponseCdp();
  const value = fixture({ cdp });
  try {
    await assert.rejects(
      () => value.driver.responseBody('missing'),
      /NETWORK_REQUEST_NOT_OBSERVED:missing/u,
    );

    cdp.requestHandler(
      {
        requestId:'request-1',
        request:{
          method:'POST',
          url:'http://127.0.0.1:18210/api/v1/conversation/send',
        },
      },
      'session',
    );

    assert.equal(
      await value.driver.responseBody('request-1'),
      'data: {"type":"COMPLETED"}\n\n',
    );
  } finally {
    value.proc.markExited();
    await value.driver.close();
    fs.rmSync(value.root, { recursive:true, force:true });
  }
});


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

function emitResponse(cdp, {
  requestId = 'stream-1',
  method = 'POST',
  mimeType = 'text/event-stream',
  session = 'session',
} = {}) {
  cdp.emit('Network.requestWillBeSent', {
    requestId,
    request: { method, url: 'http://127.0.0.1:18210/api/v1/conversation/send' },
  }, session);
  cdp.emit('Network.responseReceived', {
    requestId,
    response: { status: 200, mimeType },
  }, session);
}

async function dispose(value) {
  value.proc.markExited();
  await value.driver.close();
  fs.rmSync(value.root, { recursive: true, force: true });
}

test('POST SSE capture keeps buffered prefix before chunks and decodes split UTF-8 once', async () => {
  let acknowledge;
  const cdp = new FakeCdp({
    send: async (method, params, sessionId) => {
      assert.equal(method, 'Network.streamResourceContent');
      assert.equal(params.requestId, 'stream-1');
      assert.equal(sessionId, 'session');
      return new Promise((resolve) => { acknowledge = resolve; });
    },
  });
  const value = fixture({ cdp });
  const expected = 'data: {"type":"COMPLETED","response":{"content":"戻る 🐈"}}\n\n';
  const bytes = Buffer.from(expected, 'utf8');
  const prefixEnd = 11;
  const split = bytes.indexOf(Buffer.from('戻', 'utf8')) + 1;
  try {
    emitResponse(cdp);
    cdp.emit('Network.dataReceived', {
      requestId: 'stream-1',
      data: bytes.subarray(prefixEnd, split).toString('base64'),
    });
    let resolved = false;
    const reading = value.driver.responseBody('stream-1').then((body) => {
      resolved = true;
      return body;
    });
    acknowledge({ bufferedData: bytes.subarray(0, prefixEnd).toString('base64') });
    await new Promise((resolve) => setImmediate(resolve));
    assert.equal(resolved, false);
    cdp.emit('Network.dataReceived', {
      requestId: 'stream-1',
      data: bytes.subarray(split).toString('base64'),
    });
    assert.equal(JSON.stringify(value.driver.networkSummary()).includes('戻る'), false);
    assert.equal(JSON.stringify(value.driver.networkSummary()).includes('COMPLETED'), false);
    cdp.emit('Network.loadingFinished', { requestId: 'stream-1' });
    assert.equal(await reading, expected);
    assert.deepEqual(cdp.calls.map((call) => call.method), ['Network.streamResourceContent']);
  } finally {
    await dispose(value);
  }
});

test('Product cancellation after a captured COMPLETED event preserves bytes without calling it transport success', async () => {
  const prefix = 'data: {"type":"PHASE","phase":"REASONING"}\n\n';
  const terminal = 'data: {"type":"COMPLETED","response":{"content":"Decision recorded."}}\n\n';
  const cdp = new FakeCdp({
    send: async (method) => {
      if (method === 'Network.streamResourceContent') {
        return { bufferedData: Buffer.from(prefix).toString('base64') };
      }
      throw new Error('No data found for resource with given identifier');
    },
  });
  const value = fixture({ cdp });
  try {
    emitResponse(cdp);
    cdp.emit('Network.dataReceived', {
      requestId: 'stream-1',
      data: Buffer.from(terminal).toString('base64'),
    });
    cdp.emit('Network.loadingFailed', {
      requestId: 'stream-1', errorText: 'net::ERR_ABORTED', canceled: true,
    });
    // A subsequent success notification must not erase the observed cancellation.
    cdp.emit('Network.loadingFinished', { requestId: 'stream-1' });
    assert.equal(await value.driver.responseBody('stream-1'), prefix + terminal);
    assert.equal(value.driver.networkSummary()[0].loadingState, 'FAILED');
    assert.equal(value.driver.networkSummary()[0].loadingCanceled, true);
    assert.equal(value.driver.networkSummary()[0].loadingError, 'net::ERR_ABORTED');
    assert.deepEqual(cdp.calls.map((call) => call.method), ['Network.streamResourceContent']);
    // Reading consumes the private capture; it cannot become a reusable raw archive.
    await assert.rejects(
      () => value.driver.responseBody('stream-1'),
      /No data found for resource with given identifier/u,
    );
    assert.deepEqual(cdp.calls.map((call) => call.method), [
      'Network.streamResourceContent', 'Network.getResponseBody',
    ]);
  } finally {
    await dispose(value);
  }
});

test('canceled streams with absent or truncated terminal payload return only observed bytes', async () => {
  for (const observed of [
    '',
    'data: {"type":"PHASE","phase":"REASONING"}\n\n',
    'data: {"type":"COMPLETED","response":{"content":"truncated',
  ]) {
    const cdp = new FakeCdp({
      send: async (method) => {
        assert.equal(method, 'Network.streamResourceContent');
        return { bufferedData: Buffer.from(observed).toString('base64') };
      },
    });
    const value = fixture({ cdp });
    try {
      emitResponse(cdp);
      cdp.emit('Network.loadingFailed', {
        requestId: 'stream-1', errorText: 'net::ERR_ABORTED', canceled: true,
      });
      const actual = await value.driver.responseBody('stream-1');
      assert.equal(actual, observed);
      const eventData = actual.split('\n\n').filter(Boolean).map((block) => block.slice(6));
      if (observed.includes('truncated')) {
        assert.throws(() => JSON.parse(eventData[0]), SyntaxError);
      } else {
        assert.equal(eventData.some((item) => JSON.parse(item).type === 'COMPLETED'), false);
      }
    } finally {
      await dispose(value);
    }
  }
});

test('SSE capture ignores other sessions and leaves GET streams and ordinary bodies on their existing path', async () => {
  const expected = 'data: {"type":"COMPLETED","response":{"turnRef":"owned"}}\n\n';
  const cdp = new FakeCdp({
    send: async (method) => {
      if (method === 'Network.streamResourceContent') return { bufferedData: '' };
      assert.equal(method, 'Network.getResponseBody');
      return { body: 'ordinary observed body', base64Encoded: false };
    },
  });
  const value = fixture({ cdp });
  try {
    emitResponse(cdp, { requestId: 'foreign', session: 'other-session' });
    await assert.rejects(
      () => value.driver.responseBody('foreign'), /NETWORK_REQUEST_NOT_OBSERVED:foreign/u,
    );
    emitResponse(cdp, { requestId: 'get-stream', method: 'GET' });
    emitResponse(cdp, { requestId: 'post-json', mimeType: 'application/json' });
    assert.equal(await value.driver.responseBody('get-stream'), 'ordinary observed body');
    assert.equal(await value.driver.responseBody('post-json'), 'ordinary observed body');
    emitResponse(cdp);
    cdp.emit('Network.dataReceived', {
      requestId: 'stream-1', data: Buffer.from('foreign private bytes').toString('base64'),
    }, 'other-session');
    cdp.emit('Network.loadingFailed', {
      requestId: 'stream-1', errorText: 'foreign failure', canceled: true,
    }, 'other-session');
    assert.equal(value.driver.networkSummary().find((item) => item.requestId === 'stream-1').loadingState, 'LOADING');
    cdp.emit('Network.dataReceived', {
      requestId: 'stream-1', data: Buffer.from(expected).toString('base64'),
    });
    cdp.emit('Network.loadingFinished', { requestId: 'stream-1' });
    assert.equal(await value.driver.responseBody('stream-1'), expected);
    assert.deepEqual(cdp.calls.map((call) => call.method), [
      'Network.getResponseBody', 'Network.getResponseBody', 'Network.streamResourceContent',
    ]);
    assert.equal(JSON.stringify(value.driver.networkSummary()).includes('foreign'), false);
  } finally {
    await dispose(value);
  }
});

test('capture failure stays explicit if the same observed request also has no readable body', async () => {
  const cdp = new FakeCdp({
    send: async (method) => {
      if (method === 'Network.streamResourceContent') throw new Error('stream capture unavailable');
      assert.equal(method, 'Network.getResponseBody');
      throw new Error('No data found for resource with given identifier');
    },
  });
  const value = fixture({ cdp });
  try {
    emitResponse(cdp);
    cdp.emit('Network.loadingFailed', {
      requestId: 'stream-1', errorText: 'net::ERR_ABORTED', canceled: true,
    });
    await assert.rejects(
      () => value.driver.responseBody('stream-1'),
      /NETWORK_RESPONSE_STREAM_CAPTURE_FAILED:stream-1:stream capture unavailable:No data found/u,
    );
    assert.deepEqual(cdp.calls.map((call) => call.method), [
      'Network.streamResourceContent', 'Network.getResponseBody',
    ]);
    assert.equal(cdp.calls.every((call) => call.params.requestId === 'stream-1'), true);
  } finally {
    await dispose(value);
  }
});

test('a response already finished before streaming acknowledgement is recovered by exact request identity', async () => {
  const expected = 'data: {"type":"COMPLETED","response":{"turnRef":"already-finished"}}\n\n';
  const cdp = new FakeCdp({
    send: async (method, params) => {
      assert.equal(params.requestId, 'stream-1');
      if (method === 'Network.streamResourceContent') {
        throw new Error('Request with the provided ID has already finished loading');
      }
      assert.equal(method, 'Network.getResponseBody');
      return { body: Buffer.from(expected).toString('base64'), base64Encoded: true };
    },
  });
  const value = fixture({ cdp });
  try {
    emitResponse(cdp);
    cdp.emit('Network.loadingFinished', { requestId: 'stream-1' });
    assert.equal(await value.driver.responseBody('stream-1'), expected);
    assert.deepEqual(cdp.calls.map((call) => call.method), [
      'Network.streamResourceContent', 'Network.getResponseBody',
    ]);
  } finally {
    await dispose(value);
  }
});

test('closing browser custody clears unread private stream bytes', async () => {
  const cdp = new FakeCdp({
    send: async (method) => {
      if (method === 'Network.streamResourceContent') {
        return { bufferedData: Buffer.from('private unread stream').toString('base64') };
      }
      throw new Error('Browser is closed');
    },
  });
  const value = fixture({ cdp });
  try {
    emitResponse(cdp);
    cdp.emit('Network.loadingFailed', { requestId: 'stream-1', canceled: true });
    await new Promise((resolve) => setImmediate(resolve));
    value.proc.markExited();
    await value.driver.close();
    assert.equal(JSON.stringify(value.driver.networkSummary()).includes('private unread stream'), false);
    await assert.rejects(() => value.driver.responseBody('stream-1'), /Browser is closed/u);
    assert.equal(cdp.calls.at(-1).method, 'Network.getResponseBody');
  } finally {
    await dispose(value);
  }
});

// [VXG RealForever]
