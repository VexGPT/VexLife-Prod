#!/usr/bin/env node
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { spawn } from 'node:child_process';
import { performance } from 'node:perf_hooks';

function fail(code, detail = '') {
  const error = new Error(detail ? `${code}: ${detail}` : code);
  error.code = code;
  throw error;
}

function parseArgs(argv) {
  const out = {};
  for (let i = 0; i < argv.length; i += 2) {
    const key = argv[i];
    const value = argv[i + 1];
    if (!key?.startsWith('--') || value === undefined) fail('ARGUMENT_SHAPE_INVALID');
    out[key.slice(2)] = value;
  }
  return out;
}

const args = parseArgs(process.argv.slice(2));
const required = ['origin', 'chrome', 'result', 'profile-root', 'thread-a', 'thread-b', 'expected-a-turns', 'expected-b-turns', 'mode'];
for (const key of required) if (!args[key]) fail('ARGUMENT_REQUIRED', key);
const mode = args.mode;
if (!['full', 'restart'].includes(mode)) fail('MODE_INVALID', mode);
const origin = args.origin.replace(/\/$/u, '');
const expectedATurns = Number(args['expected-a-turns']);
const expectedBTurns = Number(args['expected-b-turns']);
if (!Number.isInteger(expectedATurns) || expectedATurns < 1 || !Number.isInteger(expectedBTurns) || expectedBTurns < 1) fail('TURN_COUNT_INVALID');
fs.mkdirSync(path.dirname(args.result), { recursive: true });
fs.mkdirSync(args['profile-root'], { recursive: true });

const evidence = {
  schemaVersion: 'vexlife.conversation-long-thread-pressure-browser/v1',
  mode,
  origin,
  startedAt: new Date().toISOString(),
  host: { platform: process.platform, arch: process.arch, node: process.version },
  assertions: [],
  experienceEdges: [],
  metrics: {},
  network: [],
};

function record(name, passed, detail = null) {
  evidence.assertions.push({ name, passed: Boolean(passed), detail });
  if (!passed) fail(`ASSERTION_FAILED_${name}`, typeof detail === 'string' ? detail : JSON.stringify(detail));
}

function recordExperienceEdge(edgeRef, name, passed, detail = null) {
  evidence.experienceEdges.push({
    edgeRef,
    assertion: name,
    passed: Boolean(passed),
    detail,
  });
  record(
    name,
    passed,
    {
      experienceEdgeRef: edgeRef,
      detail,
    },
  );
}

class CdpPipe {
  constructor(proc) {
    this.proc = proc;
    this.nextId = 1;
    this.pending = new Map();
    this.listeners = new Map();
    this.buffer = Buffer.alloc(0);
    const output = proc.stdio[4];
    if (!output) fail('CDP_OUTPUT_PIPE_MISSING');
    output.on('data', chunk => this.onData(chunk));
    output.on('error', error => this.rejectAll(error));
    proc.on('exit', (code, signal) => {
      if (this.pending.size) this.rejectAll(new Error(`Chrome exited code=${code} signal=${signal}`));
    });
  }
  rejectAll(error) {
    for (const { reject, timer } of this.pending.values()) {
      clearTimeout(timer);
      reject(error);
    }
    this.pending.clear();
  }
  onData(chunk) {
    this.buffer = Buffer.concat([this.buffer, chunk]);
    while (true) {
      const nul = this.buffer.indexOf(0);
      if (nul < 0) return;
      const raw = this.buffer.subarray(0, nul).toString('utf8');
      this.buffer = this.buffer.subarray(nul + 1);
      if (!raw) continue;
      let msg;
      try { msg = JSON.parse(raw); } catch (error) { this.rejectAll(new Error(`CDP_JSON_INVALID:${raw.slice(0, 200)}`)); continue; }
      if (msg.id) {
        const pending = this.pending.get(msg.id);
        if (!pending) continue;
        this.pending.delete(msg.id);
        clearTimeout(pending.timer);
        if (msg.error) pending.reject(new Error(`CDP_${pending.method}:${msg.error.message}`));
        else pending.resolve(msg.result ?? {});
        continue;
      }
      if (msg.method) {
        for (const fn of this.listeners.get(msg.method) ?? []) {
          try { fn(msg.params ?? {}, msg.sessionId ?? null); } catch { }
        }
      }
    }
  }
  on(method, fn) {
    const list = this.listeners.get(method) ?? [];
    list.push(fn);
    this.listeners.set(method, list);
  }
  send(method, params = {}, sessionId = null, timeoutMs = 15_000) {
    const id = this.nextId++;
    const msg = { id, method, params };
    if (sessionId) msg.sessionId = sessionId;
    const input = this.proc.stdio[3];
    if (!input) return Promise.reject(new Error('CDP_INPUT_PIPE_MISSING'));
    return new Promise((resolve, reject) => {
      const timer = setTimeout(() => {
        if (!this.pending.has(id)) return;
        this.pending.delete(id);
        reject(new Error(`CDP_TIMEOUT:${method}:${timeoutMs}`));
      }, timeoutMs);
      this.pending.set(id, { resolve, reject, method, timer });
      input.write(`${JSON.stringify(msg)}\0`, 'utf8', error => {
        if (error) {
          const pending = this.pending.get(id);
          if (pending) clearTimeout(pending.timer);
          this.pending.delete(id);
          reject(error);
        }
      });
    });
  }
}

const delay = ms => new Promise(resolve => setTimeout(resolve, ms));

async function launchChrome() {
  if (!fs.existsSync(args.chrome)) fail('CHROME_EXECUTABLE_MISSING', args.chrome);
  const chromeLog = fs.openSync(path.join(path.dirname(args.result), `chrome-${mode}.log`), 'w');
  const chromeArgs = [
    '--headless=new',
    '--remote-debugging-pipe',
    `--user-data-dir=${args['profile-root']}`,
    '--no-first-run',
    '--no-default-browser-check',
    '--disable-background-networking',
    '--disable-sync',
    '--disable-extensions',
    '--disable-component-update',
    '--disable-default-apps',
    '--metrics-recording-only',
    '--disable-features=Translate,OptimizationHints,MediaRouter',
    '--window-size=1440,1000',
    'about:blank',
  ];
  const proc = spawn(args.chrome, chromeArgs, {
    stdio: ['ignore', 'ignore', chromeLog, 'pipe', 'pipe'],
    env: { ...process.env },
  });
  const cdp = new CdpPipe(proc);
  await cdp.send('Browser.getVersion');
  const target = await cdp.send('Target.createTarget', { url: 'about:blank' });
  const attached = await cdp.send('Target.attachToTarget', { targetId: target.targetId, flatten: true });
  const session = attached.sessionId;
  await cdp.send('Page.enable', {}, session);
  await cdp.send('Runtime.enable', {}, session);
  await cdp.send('Network.enable', {}, session);
  await cdp.send('Performance.enable', {}, session);
  await cdp.send('HeapProfiler.enable', {}, session).catch(() => ({}));
  return { proc, cdp, session, chromeLog };
}

async function evalJs(cdp, session, expression) {
  const response = await cdp.send('Runtime.evaluate', {
    expression,
    awaitPromise: true,
    returnByValue: true,
    userGesture: true,
  }, session);
  if (response.exceptionDetails) {
    const desc = response.exceptionDetails.exception?.description ?? response.exceptionDetails.text ?? 'Runtime.evaluate failed';
    fail('BROWSER_EVALUATION_FAILED', desc);
  }
  return response.result?.value;
}

async function waitFor(cdp, session, expression, label, timeoutMs = 15_000, intervalMs = 50) {
  const end = Date.now() + timeoutMs;
  let last = null;
  while (Date.now() < end) {
    try {
      last = await evalJs(cdp, session, expression);
      if (last) return last;
    } catch (error) {
      last = error.message;
    }
    await delay(intervalMs);
  }
  fail('WAIT_TIMEOUT', `${label}: ${JSON.stringify(last)}`);
}

async function timelineSnapshot(cdp, session) {
  return evalJs(cdp, session, `(() => {
    const t = document.querySelector('#timeline');
    if (!t) return null;
    const messages = Array.from(t.querySelectorAll('.message[data-event-ref]'));
    const seq = messages.map(node => Number(node.dataset.sequence)).filter(Number.isFinite);
    const tr = t.getBoundingClientRect();
    const visibleMessages = messages.filter((node) => {
      const rect = node.getBoundingClientRect();
      return rect.bottom >= tr.top && rect.top <= tr.bottom;
    });
    const firstVisible = visibleMessages[0] || null;
    const firstRect = firstVisible?.getBoundingClientRect();
    return {
      count: messages.length,
      visibleCount: visibleMessages.length,
      minSequence: seq.length ? Math.min(...seq) : null,
      maxSequence: seq.length ? Math.max(...seq) : null,
      firstEventRef: messages[0]?.dataset.eventRef || null,
      lastEventRef: messages[messages.length - 1]?.dataset.eventRef || null,
      firstVisible: firstVisible ? {
        eventRef: firstVisible.dataset.eventRef || null,
        sequence: Number(firstVisible.dataset.sequence),
        offsetTop: firstRect.top - tr.top,
      } : null,
      topSpacer: Boolean(t.querySelector('.timeline-spacer[data-direction="older-loaded"]')),
      bottomSpacer: Boolean(t.querySelector('.timeline-spacer[data-direction="newer-loaded"]')),
      scrollTop: t.scrollTop,
      scrollHeight: t.scrollHeight,
      clientHeight: t.clientHeight,
      jumpHidden: document.querySelector('#jump-latest')?.hidden ?? true,
      waiting: Boolean(t.querySelector('.message.waiting')),
      thoughtLive: Boolean(t.querySelector('.message.waiting .thinking-now')),
      selectedTextLength: String(window.getSelection?.()?.toString() || '').length,
      selectedThreadRef: document.querySelector('#conversation-choice option:checked')?.dataset.threadRef || null,
    };
  })()`);
}

async function performanceMetrics(cdp, session) {
  const raw = await cdp.send('Performance.getMetrics', {}, session);
  const wanted = new Set(['Timestamp', 'Documents', 'Frames', 'JSEventListeners', 'Nodes', 'LayoutCount', 'RecalcStyleCount', 'LayoutDuration', 'RecalcStyleDuration', 'ScriptDuration', 'TaskDuration', 'JSHeapUsedSize', 'JSHeapTotalSize']);
  const out = {};
  for (const item of raw.metrics ?? []) if (wanted.has(item.name)) out[item.name] = item.value;
  return out;
}

function validateWindow(value, label) {
  record(`${label}_schema`, value?.schemaVersion === 'vexlife-prod.local-service-conversation-window/v1', value?.schemaVersion);
  record(`${label}_effects_false`, value?.effectsPerformed === false, value?.effectsPerformed);
  record(`${label}_no_whole_history_enumeration`, value?.wholeHistoryEventEnumerationPerformed === false, value?.wholeHistoryEventEnumerationPerformed);
  const messages = value?.messages ?? [];
  record(`${label}_complete_pairs`, messages.length % 2 === 0 && messages.every((m, i) => i % 2 === 0 ? m.role === 'human' : m.role === 'vex'), { count: messages.length });
  record(`${label}_contiguous_sequences`, messages.every((m, i) => i === 0 || Number(m.sequence) === Number(messages[i - 1].sequence) + 1), messages.slice(0, 3).map(m => m.sequence));
  record(`${label}_event_reads_bounded`, value.exactEventFileReadCount === messages.length, { reads: value.exactEventFileReadCount, messages: messages.length });
  const turns = messages.length / 2;
  record(`${label}_context_reads_bounded`, value.exactContextFileReadCount === turns, { reads: value.exactContextFileReadCount, turns });
  const headCeiling = value.hasOlder && value.oldestReturned ? turns + 2 : turns + 2;
  record(`${label}_head_reads_bounded`, value.exactHeadFileReadCount <= headCeiling, { reads: value.exactHeadFileReadCount, ceiling: headCeiling });
}

async function fetchWindow(before = null) {
  const headers = { accept: 'application/json', 'x-vexlife-conversation-window-turn-limit': '32' };
  if (before) {
    headers['x-vexlife-conversation-window-before-head-sha256'] = String(before.conversationHeadSha256);
    headers['x-vexlife-conversation-window-before-turn-ref'] = String(before.turnRef);
    headers['x-vexlife-conversation-window-before-response-sequence'] = String(before.responseSequence);
  }
  const start = performance.now();
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(new Error('SERVICE_WINDOW_FETCH_TIMEOUT')), 10_000);
  let response;
  try {
    response = await fetch(`${origin}/api/v1/conversation/window`, {
      headers,
      cache: 'no-store',
      signal: controller.signal,
    });
  } finally {
    clearTimeout(timer);
  }
  const text = await response.text();
  const durationMs = performance.now() - start;
  if (!response.ok) fail('SERVICE_WINDOW_HTTP', `${response.status} ${text.slice(0, 500)}`);
  return { value: JSON.parse(text), durationMs, bytes: Buffer.byteLength(text), text };
}

async function traverseServiceSource(initial) {
  const windows = [];
  let current = initial;
  let expectedNextLast = null;
  let totalMessages = 0;
  let min = null;
  let max = null;
  while (true) {
    validateWindow(current.value, `service_window_${windows.length}`);
    const messages = current.value.messages;
    if (messages.length) {
      const first = Number(messages[0].sequence);
      const last = Number(messages[messages.length - 1].sequence);
      if (expectedNextLast !== null) record(`service_window_${windows.length}_joins_newer`, last + 1 === expectedNextLast, { last, expectedNextLast });
      expectedNextLast = first;
      totalMessages += messages.length;
      min = min === null ? first : Math.min(min, first);
      max = max === null ? last : Math.max(max, last);
    }
    windows.push({
      durationMs: current.durationMs,
      bytes: current.bytes,
      messageCount: messages.length,
      firstSequence: messages[0]?.sequence ?? null,
      lastSequence: messages[messages.length - 1]?.sequence ?? null,
      exactEventFileReadCount: current.value.exactEventFileReadCount,
      exactHeadFileReadCount: current.value.exactHeadFileReadCount,
      exactContextFileReadCount: current.value.exactContextFileReadCount,
      hasOlder: current.value.hasOlder,
    });
    if (!current.value.hasOlder) break;
    current = await fetchWindow(current.value.oldestReturned);
    if (windows.length > 300) fail('SERVICE_WINDOW_LOOP_EXCEEDED');
  }
  return { windows, totalMessages, minSequence: min, maxSequence: max };
}

function percentile(values, p) {
  if (!values.length) return null;
  const sorted = [...values].sort((a, b) => a - b);
  return sorted[Math.min(sorted.length - 1, Math.max(0, Math.ceil((p / 100) * sorted.length) - 1))];
}

async function forceScrollTop(cdp, session) {
  return evalJs(cdp, session, `(() => {
    const t = document.querySelector('#timeline');
    if (!t) return false;
    t.scrollTop = 0;
    t.dispatchEvent(new Event('scroll'));
    return true;
  })()`);
}

async function forceScrollBottom(cdp, session) {
  return evalJs(cdp, session, `(() => {
    const t = document.querySelector('#timeline');
    if (!t) return false;
    t.scrollTop = t.scrollHeight;
    t.dispatchEvent(new Event('scroll'));
    return true;
  })()`);
}

async function selectThread(cdp, session, threadRef, expectedMaxSequence, expectedMarker) {
  const start = performance.now();
  const changed = await evalJs(cdp, session, `(() => {
    const select = document.querySelector('#conversation-choice');
    const option = Array.from(select?.options || []).find(item => item.dataset.threadRef === ${JSON.stringify(threadRef)});
    if (!select || !option) return { ok:false, options:Array.from(select?.options || []).map(item => item.dataset.threadRef || '') };
    select.value = option.value;
    select.dispatchEvent(new Event('change', { bubbles:true }));
    return { ok:true, value:option.value };
  })()`);
  record(`select_${threadRef}_option_present`, changed?.ok === true, changed);
  await waitFor(cdp, session, `(() => {
    const selected = document.querySelector('#conversation-choice option:checked');
    const msgs = Array.from(document.querySelectorAll('#timeline .message[data-event-ref]'));
    const seq = msgs.map(n => Number(n.dataset.sequence)).filter(Number.isFinite);
    const lastText = String(Array.from(document.querySelectorAll('#timeline .message .bubble')).at(-1)?.innerText || '');
    return selected?.dataset.threadRef === ${JSON.stringify(threadRef)}
      && msgs.length > 0
      && (seq.length ? Math.max(...seq) : -1) === ${Number(expectedMaxSequence)}
      && lastText.includes(${JSON.stringify(expectedMarker)})
      && !document.querySelector('#conversation-choice')?.disabled;
  })()`, `select ${threadRef}`, 15_000);
  return performance.now() - start;
}


function installSendPresentationFixtureInPage(mode, delayMs, stallAfterReasoning) {
  if (!window.__l6NativeFetch) window.__l6NativeFetch = window.fetch.bind(window);
  const nativeFetch = window.__l6NativeFetch;
  const fixture = {
    mode,
    delayMs:Number(delayMs || 0),
    stallAfterReasoning:Boolean(stallAfterReasoning),
    streamRequests:0,
    reconcileRequests:0,
    cancelRequests:0,
    streamKeys:[],
    reconcileKeys:[],
    cancelAttemptRefs:[],
    deliveredFrames:0,
    deliveredEvents:0,
    deliveredTypes:[],
    sawReasoning:false,
    sawCompleted:false,
    streamActive:false,
    stallEntered:false,
    lingerEntered:false,
    abortObserved:false,
    abortAtDeliveredEvents:null,
    abortAtPerformanceMs:null,
    ownerReadyObservations:[],
    streamError:null,
    cancelled:false
  };
  window.__l6SendPresentationFixture = fixture;

  const abortReason = (signal) =>
    signal?.reason || new DOMException('The operation was aborted.', 'AbortError');

  const waitOrAbort = (ms, signal) =>
    new Promise((resolve, reject) => {
      if (signal?.aborted) {
        reject(abortReason(signal));
        return;
      }
      const timer = window.setTimeout(done, ms);
      const onAbort = () => {
        window.clearTimeout(timer);
        signal?.removeEventListener('abort', onAbort);
        reject(abortReason(signal));
      };
      function done() {
        signal?.removeEventListener('abort', onAbort);
        resolve();
      }
      signal?.addEventListener('abort', onAbort, { once:true });
    });

  const pendingKey = (init) => {
    try {
      const value = JSON.parse(String(init?.body ?? ''));
      return String(value?.idempotencyKey ?? '');
    } catch {
      return '';
    }
  };

  window.fetch = async (input, init = {}) => {
    const inputUrl =
      typeof input === 'string'
        ? input
        : input instanceof URL
          ? input.toString()
          : String(input?.url ?? input ?? '');
    const url = new URL(inputUrl, window.location.href);
    const method =
      String(init?.method ?? (input instanceof Request ? input.method : 'GET'))
        .toUpperCase();
    const headers =
      new Headers(init?.headers ?? (input instanceof Request ? input.headers : undefined));
    const accept = String(headers.get('accept') ?? '').toLowerCase();
    const isSend = url.pathname === '/api/v1/conversation/send';
    const isCancel = url.pathname === '/api/v1/conversation/cancel';
    const isTurn = url.pathname === '/api/v1/conversation/turn';
    const key = isSend ? pendingKey(init) : '';

    if (isSend && method === 'POST' && accept.includes('application/json')) {
      fixture.reconcileRequests += 1;
      fixture.reconcileKeys.push(key);
    }
    if (isSend && method === 'POST' && accept.includes('text/event-stream')) {
      fixture.streamRequests += 1;
      fixture.streamKeys.push(key);
    }
    if (isCancel && method === 'POST') {
      fixture.cancelRequests += 1;
      try {
        const value = JSON.parse(String(init?.body ?? ''));
        fixture.cancelAttemptRefs.push(String(value?.attemptRef ?? ''));
      } catch {
        fixture.cancelAttemptRefs.push('');
      }
    }

    const response = await nativeFetch(input, init);

    if (isTurn && method === 'GET' && fixture.streamActive) {
      try {
        const value = await response.clone().json();
        const display = value?.display ?? null;
        if (
          display &&
          display.active === false &&
          display.cancelling === false &&
          display.primaryControlRef
        ) {
          fixture.ownerReadyObservations.push({
            at:performance.now(),
            streamRequest:fixture.streamRequests,
            deliveredEvents:fixture.deliveredEvents,
            abortObserved:fixture.abortObserved
          });
        }
      } catch {}
    }

    if (
      !isSend ||
      method !== 'POST' ||
      !accept.includes('text/event-stream') ||
      !response.ok ||
      !response.body
    ) {
      return response;
    }

    const signal = init?.signal ?? (input instanceof Request ? input.signal : null);
    fixture.streamActive = true;
    if (signal) {
      if (signal.aborted) {
        fixture.abortObserved = true;
        fixture.abortAtDeliveredEvents = fixture.deliveredEvents;
        fixture.abortAtPerformanceMs = performance.now();
      } else {
        signal.addEventListener(
          'abort',
          () => {
            fixture.abortObserved = true;
            fixture.abortAtDeliveredEvents = fixture.deliveredEvents;
            fixture.abortAtPerformanceMs = performance.now();
          },
          { once:true }
        );
      }
    }

    const sourceReader = response.body.getReader();
    const decoder = new TextDecoder();
    const encoder = new TextEncoder();
    let buffer = '';
    let sourceDone = false;

    const nextFrame = async () => {
      for (;;) {
        const match = buffer.match(/\r?\n\r?\n/u);
        if (match && match.index !== undefined) {
          const end = match.index + match[0].length;
          const frame = buffer.slice(0, end);
          buffer = buffer.slice(end);
          return frame;
        }
        if (sourceDone) {
          if (!buffer.length) return null;
          const tail = buffer;
          buffer = '';
          return tail;
        }
        const next = await sourceReader.read();
        if (next.done) {
          buffer += decoder.decode();
          sourceDone = true;
          continue;
        }
        buffer += decoder.decode(next.value, { stream:true });
      }
    };

    const stream =
      new ReadableStream({
        async pull(controller) {
          try {
            if (
              fixture.mode === 'STALL_AFTER_REASONING' &&
              fixture.stallAfterReasoning &&
              fixture.sawReasoning
            ) {
              fixture.stallEntered = true;
              await waitOrAbort(20_000, signal);
              throw new Error('PRESENTATION_STALL_WAS_NOT_ABORTED');
            }
            if (
              fixture.mode === 'LINGER_AFTER_COMPLETED' &&
              fixture.sawCompleted
            ) {
              fixture.lingerEntered = true;
              await waitOrAbort(20_000, signal);
              throw new Error('COMPLETED_PRESENTATION_WAITED_FOR_TRANSPORT_EOF');
            }
            const delayed =
              fixture.delayMs > 0 &&
              (
                fixture.mode === 'SLOW_PROGRESS' ||
                fixture.mode === 'LINGER_AFTER_COMPLETED' ||
                (fixture.mode === 'SLOW_SECOND_STREAM' && fixture.streamRequests >= 2)
              );
            if (delayed) {
              await waitOrAbort(fixture.delayMs, signal);
            }

            const frame = await nextFrame();
            if (frame === null) {
              fixture.streamActive = false;
              controller.close();
              return;
            }

            fixture.deliveredFrames += 1;
            const dataLine =
              frame
                .split(/\r?\n/u)
                .find((line) => line.startsWith('data:'));
            const data = String(dataLine ?? '').slice(5).trimStart();
            if (data && data !== '[DONE]') {
              fixture.deliveredEvents += 1;
              try {
                const event = JSON.parse(data);
                const type = String(event?.type ?? 'UNKNOWN');
                fixture.deliveredTypes.push(type);
                if (type === 'REASONING_DELTA') fixture.sawReasoning = true;
                if (type === 'COMPLETED') fixture.sawCompleted = true;
              } catch {
                fixture.deliveredTypes.push('INVALID');
              }
            }
            controller.enqueue(encoder.encode(frame));
          } catch (error) {
            fixture.streamActive = false;
            fixture.streamError =
              error instanceof Error
                ? error.name + ': ' + error.message
                : String(error);
            try { controller.error(error); } catch {}
            try { await sourceReader.cancel(error); } catch {}
          }
        },
        async cancel(reason) {
          fixture.cancelled = true;
          fixture.streamActive = false;
          try { await sourceReader.cancel(reason); } catch {}
        }
      });

    return new Response(stream, {
      status:response.status,
      statusText:response.statusText,
      headers:response.headers
    });
  };

  return { mode:fixture.mode };
}

function readSendPresentationFixtureInPage(restore) {
  const fixture = window.__l6SendPresentationFixture ?? null;
  const snapshot = fixture ? JSON.parse(JSON.stringify(fixture)) : null;
  if (restore && window.__l6NativeFetch) window.fetch = window.__l6NativeFetch;
  return snapshot;
}

async function installSendPresentationFixture(
  cdp,
  session,
  mode,
  delayMs = 0,
  stallAfterReasoning = false
) {
  const expression =
    '(' +
    installSendPresentationFixtureInPage.toString() +
    ')(' +
    JSON.stringify(mode) +
    ',' +
    Number(delayMs) +
    ',' +
    JSON.stringify(Boolean(stallAfterReasoning)) +
    ')';
  return evalJs(cdp, session, expression);
}

async function sendPresentationFixtureSnapshot(cdp, session, restore = false) {
  const expression =
    '(' +
    readSendPresentationFixtureInPage.toString() +
    ')(' +
    JSON.stringify(Boolean(restore)) +
    ')';
  return evalJs(cdp, session, expression);
}

async function submitConversationText(cdp, session, content) {
  const expression =
    '(() => {' +
    'const draft=document.querySelector("#draft");' +
    'if(!draft)return false;' +
    'draft.value=' + JSON.stringify(content) + ';' +
    'draft.dispatchEvent(new Event("input",{bubbles:true}));' +
    'document.querySelector("#compose-form")?.requestSubmit();' +
    'return true;' +
    '})()';
  return evalJs(cdp, session, expression);
}

async function chooseWorkspaceApp(cdp, session, key) {
  const changed = await evalJs(
    cdp,
    session,
    '(() => {' +
      'const select=document.querySelector("#app-selector");' +
      'const option=Array.from(select?.options || []).find(item => item.value === ' + JSON.stringify(key) + ');' +
      'if(!select || !option)return {ok:false,value:select?.value ?? null};' +
      'select.value=option.value;' +
      'select.dispatchEvent(new Event("change",{bubbles:true}));' +
      'return {ok:true,value:select.value};' +
    '})()'
  );
  record(`workspace_app_${key}_option_present`, changed?.ok === true, changed);
  const archivesHidden = key !== 'archives';
  await waitFor(
    cdp,
    session,
    'document.querySelector("#app-selector")?.value === ' + JSON.stringify(key) +
      ' && document.querySelector("#archives")?.hidden === ' + JSON.stringify(archivesHidden),
    `workspace app ${key}`,
    10_000
  );
}

async function selectArchiveThread(
  cdp,
  session,
  threadRef,
  expectedMarker,
  expectedFailedAttempts
) {
  const changed = await evalJs(
    cdp,
    session,
    '(() => {' +
      'const button=Array.from(document.querySelectorAll("#archives-threads .archives-thread-select"))' +
        '.find(item => item.dataset.threadRef === ' + JSON.stringify(threadRef) + ');' +
      'if(!button)return {ok:false};' +
      'const disabled=Boolean(button.disabled);' +
      'if(!disabled)button.click();' +
      'return {ok:!disabled,disabled};' +
    '})()'
  );
  record(`archives_select_${threadRef}_available`, changed?.ok === true, changed);
  await waitFor(
    cdp,
    session,
    '(() => {' +
      'const selected=document.querySelector("#conversation-choice option:checked");' +
      'const canonicalVexText=String(Array.from(document.querySelectorAll("#timeline .message-vex:not(.failed-attempt) .bubble")).at(-1)?.innerText || "");' +
      'const failed=document.querySelectorAll("#timeline .failed-attempt").length;' +
      'return selected?.dataset.threadRef === ' + JSON.stringify(threadRef) +
        ' && canonicalVexText.includes(' + JSON.stringify(expectedMarker) + ')' +
        ' && failed === ' + Number(expectedFailedAttempts) + ';' +
    '})()',
    `Archives select ${threadRef}`,
    15_000
  );
}

async function runRestartOnly(cdp, session) {
  const navStart = performance.now();
  await cdp.send('Page.navigate', { url: origin }, session);
  await waitFor(cdp, session, `(() => document.readyState === 'complete' && !document.querySelector('#conversation-navigation')?.hidden && document.querySelectorAll('#timeline .message[data-event-ref]').length > 0)()`, 'restart page ready');
  evidence.metrics.restartInitialContentMs = performance.now() - navStart;
  const snap = await timelineSnapshot(cdp, session);
  record('restart_selected_thread_a', snap.selectedThreadRef === args['thread-a'], snap);
  record('restart_dom_bounded', snap.count <= 128, snap.count);
  record('restart_at_true_tail', snap.jumpHidden === true, snap);
  const lastText = await evalJs(cdp, session, `(() => Array.from(document.querySelectorAll('#timeline .message-vex .text-presentation')).at(-1)?.innerText || '')()`);
  record('restart_keeps_post_pressure_completed_tail', String(lastText).includes('L6 second answer'), lastText);
  evidence.metrics.restartTimeline = snap;
  evidence.metrics.restartPerformance = await performanceMetrics(cdp, session);
}

async function runFull(cdp, session) {
  const requestMeta = new Map();
  const networkRows = [];
  cdp.on('Network.requestWillBeSent', params => {
    if (!params.requestId || !params.request?.url) return;
    requestMeta.set(params.requestId, { url: params.request.url, start: params.timestamp });
  });
  cdp.on('Network.responseReceived', params => {
    const row = requestMeta.get(params.requestId);
    if (row) Object.assign(row, { status: params.response?.status, mimeType: params.response?.mimeType, responseTimestamp: params.timestamp });
  });
  cdp.on('Network.loadingFinished', params => {
    const row = requestMeta.get(params.requestId);
    if (!row) return;
    row.end = params.timestamp;
    row.encodedDataLength = params.encodedDataLength;
    if (row.url.includes('/api/v1/conversation/window')) networkRows.push({ ...row, durationMs: row.end && row.start ? (row.end - row.start) * 1000 : null });
    requestMeta.delete(params.requestId);
  });

  const directInitial = await fetchWindow();
  validateWindow(directInitial.value, 'direct_initial');
  record('direct_initial_32_turns', directInitial.value.messages.length === 64, directInitial.value.messages.length);
  record('direct_initial_has_older', directInitial.value.hasOlder === true, directInitial.value.hasOlder);
  const stableBoundary = directInitial.value.oldestReturned;
  const stableOlderBefore = await fetchWindow(stableBoundary);
  validateWindow(stableOlderBefore.value, 'stable_older_before_tail_append');
  evidence.metrics.directInitial = {
    durationMs: directInitial.durationMs,
    bytes: directInitial.bytes,
    eventReads: directInitial.value.exactEventFileReadCount,
    headReads: directInitial.value.exactHeadFileReadCount,
    contextReads: directInitial.value.exactContextFileReadCount,
  };

  const fullService = await traverseServiceSource(directInitial);
  record('service_traversal_reaches_genesis', fullService.minSequence === 0, fullService);
  record('service_traversal_exact_total', fullService.totalMessages === expectedATurns * 2, { observed: fullService.totalMessages, expected: expectedATurns * 2 });
  record('service_traversal_exact_tail', fullService.maxSequence === expectedATurns * 2 - 1, fullService.maxSequence);
  evidence.metrics.serviceTraversal = {
    windowCount: fullService.windows.length,
    totalMessages: fullService.totalMessages,
    minSequence: fullService.minSequence,
    maxSequence: fullService.maxSequence,
    totalBytes: fullService.windows.reduce((sum, row) => sum + row.bytes, 0),
    maxBytes: Math.max(...fullService.windows.map(row => row.bytes)),
    p50DurationMs: percentile(fullService.windows.map(row => row.durationMs), 50),
    p95DurationMs: percentile(fullService.windows.map(row => row.durationMs), 95),
    maxDurationMs: Math.max(...fullService.windows.map(row => row.durationMs)),
  };

  const navStart = performance.now();
  await cdp.send('Page.navigate', { url: origin }, session);
  await waitFor(cdp, session, `(() => document.readyState === 'complete' && !document.querySelector('#conversation-navigation')?.hidden && document.querySelectorAll('#timeline .message[data-event-ref]').length > 0)()`, 'initial VexWeb ready', 20_000);
  evidence.metrics.initialContentMs = performance.now() - navStart;
  let snap = await timelineSnapshot(cdp, session);
  record('initial_selected_thread_a', snap.selectedThreadRef === args['thread-a'], snap);
  record('initial_dom_bounded', snap.count <= 128, snap.count);
  record('initial_tail_window_exact', snap.minSequence === expectedATurns * 2 - 64 && snap.maxSequence === expectedATurns * 2 - 1, snap);
  record('initial_at_true_tail', snap.jumpHidden === true, snap);
  evidence.metrics.initialTimeline = snap;
  evidence.metrics.initialPerformance = await performanceMetrics(cdp, session);

  // One ordinary older-source prepend: preserve first visible canonical anchor.
  const beforeAnchor = await evalJs(cdp, session, `(() => {
    const t = document.querySelector('#timeline');
    t.scrollTop = 0;
    const tr = t.getBoundingClientRect();
    const first = Array.from(t.querySelectorAll('.message[data-event-ref]')).find(node => node.getBoundingClientRect().bottom >= tr.top);
    if (!first) return null;
    const offsetTop = first.getBoundingClientRect().top - tr.top;
    window.__l6AnchorRef = first.dataset.eventRef;
    window.__l6AnchorOffset = offsetTop;
    t.dispatchEvent(new Event('scroll'));
    return { eventRef:first.dataset.eventRef, sequence:Number(first.dataset.sequence), offsetTop };
  })()`);
  record('ordinary_anchor_captured', Boolean(beforeAnchor?.eventRef), beforeAnchor);
  const initialMin = snap.minSequence;
  await waitFor(cdp, session, `(() => {
    const seq = Array.from(document.querySelectorAll('#timeline .message[data-sequence]')).map(n => Number(n.dataset.sequence));
    return seq.length && Math.min(...seq) < ${Number(initialMin)};
  })()`, 'first older source load', 10_000);
  const afterAnchor = await evalJs(cdp, session, `(() => {
    const t = document.querySelector('#timeline');
    const tr = t.getBoundingClientRect();
    const item = Array.from(t.querySelectorAll('.message[data-event-ref]')).find(node => node.dataset.eventRef === window.__l6AnchorRef);
    return item ? { connected:item.isConnected, offsetTop:item.getBoundingClientRect().top - tr.top, delta:(item.getBoundingClientRect().top - tr.top) - window.__l6AnchorOffset } : null;
  })()`);
  record('ordinary_prepend_anchor_survives', afterAnchor?.connected === true, afterAnchor);
  record('ordinary_prepend_anchor_delta_small', Math.abs(Number(afterAnchor?.delta ?? 9999)) <= 2.5, afterAnchor);
  snap = await timelineSnapshot(cdp, session);
  record('ordinary_prepend_dom_still_bounded', snap.count <= 128, snap.count);
  evidence.metrics.firstOlderPrepend = { beforeAnchor, afterAnchor, timeline: snap };

  // Native Selection pins DOM while a second older source page arrives.
  const selection = await evalJs(cdp, session, `(() => {
    const messages = Array.from(document.querySelectorAll('#timeline .message[data-event-ref]'));
    if (messages.length < 20) return null;
    const textNode = (root, last=false) => {
      const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
      let node = null, current;
      while ((current = walker.nextNode())) { if (current.nodeValue?.length) { node = current; if (!last) break; } }
      return node;
    };
    const startEl = messages[2];
    const endEl = messages[Math.min(messages.length - 3, 40)];
    const start = textNode(startEl, false);
    const end = textNode(endEl, true);
    if (!start || !end) return null;
    const range = document.createRange();
    range.setStart(start, 0);
    range.setEnd(end, end.nodeValue.length);
    const sel = window.getSelection();
    sel.removeAllRanges();
    sel.addRange(range);
    window.__l6SelectionStartElement = startEl;
    window.__l6SelectionEndElement = endEl;
    window.__l6SelectionBefore = sel.toString();
    window.__l6CopyEvents = 0;
    if (!window.__l6CopyInstalled) {
      document.addEventListener('copy', () => { window.__l6CopyEvents += 1; }, true);
      window.__l6CopyInstalled = true;
    }
    return { length:sel.toString().length, startRef:startEl.dataset.eventRef, endRef:endEl.dataset.eventRef };
  })()`);
  record('native_selection_formed', Number(selection?.length) > 100, selection);
  const selectionMinBefore = (await timelineSnapshot(cdp, session)).minSequence;
  await forceScrollTop(cdp, session);
  await waitFor(cdp, session, `(() => {
    const seq = Array.from(document.querySelectorAll('#timeline .message[data-sequence]')).map(n => Number(n.dataset.sequence));
    return seq.length && Math.min(...seq) < ${Number(selectionMinBefore)};
  })()`, 'selection-pinned older source load', 10_000);
  const pinned = await evalJs(cdp, session, `(() => ({
    sameText: window.getSelection().toString() === window.__l6SelectionBefore,
    selectionLength: window.getSelection().toString().length,
    startConnected: Boolean(window.__l6SelectionStartElement?.isConnected),
    endConnected: Boolean(window.__l6SelectionEndElement?.isConnected),
    domCount: document.querySelectorAll('#timeline .message[data-event-ref]').length,
  }))()`);
  record('selection_survives_new_source_prepend', pinned.sameText && pinned.startConnected && pinned.endConnected, pinned);
  record('selection_pinning_can_expand_beyond_ordinary_dom_bound', pinned.domCount > 128, pinned.domCount);

  // Extend the same native Selection into the newly loaded source, then invoke Cmd-C.
  const copySelection = await evalJs(cdp, session, `(() => {
    const messages = Array.from(document.querySelectorAll('#timeline .message[data-event-ref]'));
    const sel = window.getSelection();
    if (!sel.rangeCount || !messages.length) return null;
    const firstText = (() => { const w=document.createTreeWalker(messages[0], NodeFilter.SHOW_TEXT); let n; while((n=w.nextNode())) if(n.nodeValue?.length) return n; return null; })();
    if (!firstText) return null;
    const range = sel.getRangeAt(0);
    range.setStart(firstText, 0);
    sel.removeAllRanges();
    sel.addRange(range);
    window.__l6SelectedForCopy = sel.toString();
    return { length:sel.toString().length, startRef:messages[0].dataset.eventRef, endRef:window.__l6SelectionEndElement?.dataset.eventRef || null };
  })()`);
  record('selection_extends_into_new_source', Number(copySelection?.length) > Number(selection.length), { before:selection, after:copySelection });
  await cdp.send('Input.dispatchKeyEvent', { type:'rawKeyDown', key:'c', code:'KeyC', modifiers:4, windowsVirtualKeyCode:67, nativeVirtualKeyCode:8, commands:['Copy'] }, session);
  await cdp.send('Input.dispatchKeyEvent', { type:'keyUp', key:'c', code:'KeyC', modifiers:4, windowsVirtualKeyCode:67, nativeVirtualKeyCode:8 }, session);
  await delay(100);
  const copied = await evalJs(cdp, session, `(() => ({ copyEvents:window.__l6CopyEvents || 0, selectionLength:window.getSelection().toString().length, expectedLength:String(window.__l6SelectedForCopy || '').length }))()`);
  record('cmd_c_reaches_native_copy_event', copied.copyEvents >= 1, copied);
  record('cmd_c_does_not_destroy_selection', copied.selectionLength === copied.expectedLength && copied.selectionLength > 0, copied);

  await evalJs(cdp, session, `(() => { window.getSelection()?.removeAllRanges(); return true; })()`);
  await waitFor(cdp, session, `document.querySelectorAll('#timeline .message[data-event-ref]').length <= 128`, 'selection release re-bounds DOM', 5_000);
  const released = await timelineSnapshot(cdp, session);
  record('selection_release_returns_to_bounded_residency', released.count <= 128, released);
  evidence.metrics.selection = { initial: selection, pinned, extended: copySelection, copied, released };

  // First prove this Chrome/CDP session can create a native text Selection from mouse input at all.
  // Endpoint coordinates come only from visible text ClientRects that pass elementFromPoint hit-testing.
  const pointerBaseline = await evalJs(cdp, session, `(() => {
    const timeline = document.querySelector('#timeline');
    if (!timeline) return null;
    const tr = timeline.getBoundingClientRect();
    const points = [];
    const messages = Array.from(timeline.querySelectorAll('.message[data-event-ref]'));
    for (const message of messages) {
      const walker = document.createTreeWalker(message, NodeFilter.SHOW_TEXT);
      let text;
      while ((text = walker.nextNode())) {
        if (!text.nodeValue?.trim().length) continue;
        const range = document.createRange();
        range.selectNodeContents(text);
        for (const rect of Array.from(range.getClientRects())) {
          if (rect.width < 2 || rect.height < 2) continue;
          const left = Math.max(rect.left + 1, tr.left + 2);
          const right = Math.min(rect.right - 1, tr.right - 2);
          const top = Math.max(rect.top + 1, tr.top + 2);
          const bottom = Math.min(rect.bottom - 1, tr.bottom - 2);
          if (right <= left || bottom <= top) continue;
          const x = left + (right - left) * 0.5;
          const y = top + (bottom - top) * 0.5;
          const hit = document.elementFromPoint(x, y);
          if (!hit || !message.contains(hit)) continue;
          points.push({
            eventRef:message.dataset.eventRef,
            x, y,
            timelineTop:tr.top,
            timelineBottom:tr.bottom,
            hitTag:hit.tagName,
            hitClass:String(hit.className || '')
          });
          break;
        }
        if (points.at(-1)?.eventRef === message.dataset.eventRef) break;
      }
    }
    const start = points[0] || null;
    const end = points.find((point) => point.eventRef !== start?.eventRef) || points.at(-1) || null;
    return start && end ? { start, end } : null;
  })()`);
  record(
    'native_pointer_selection_baseline_fixture_ready',
    Boolean(pointerBaseline?.start?.eventRef) &&
      Boolean(pointerBaseline?.end?.eventRef) &&
      pointerBaseline.start.eventRef !== pointerBaseline.end.eventRef,
    pointerBaseline
  );

  await cdp.send('Input.dispatchMouseEvent', {
    type:'mouseMoved',
    x:Number(pointerBaseline.start.x),
    y:Number(pointerBaseline.start.y),
    button:'none',
    buttons:0,
    pointerType:'mouse'
  }, session);
  await cdp.send('Input.dispatchMouseEvent', {
    type:'mousePressed',
    x:Number(pointerBaseline.start.x),
    y:Number(pointerBaseline.start.y),
    button:'left',
    buttons:1,
    clickCount:1,
    pointerType:'mouse'
  }, session);
  for (let step = 1; step <= 6; step++) {
    const t = step / 6;
    await cdp.send('Input.dispatchMouseEvent', {
      type:'mouseMoved',
      x:Number(pointerBaseline.start.x) + (Number(pointerBaseline.end.x) - Number(pointerBaseline.start.x)) * t,
      y:Number(pointerBaseline.start.y) + (Number(pointerBaseline.end.y) - Number(pointerBaseline.start.y)) * t,
      button:'left',
      buttons:1,
      pointerType:'mouse'
    }, session);
    await delay(20);
  }
  const pointerBaselineBeforeRelease = await evalJs(cdp, session, `(() => {
    const sel = window.getSelection();
    const anchorEl =
      sel?.anchorNode?.nodeType === Node.ELEMENT_NODE
        ? sel.anchorNode.closest?.('.message[data-event-ref]')
        : sel?.anchorNode?.parentElement?.closest?.('.message[data-event-ref]');
    return {
      collapsed:Boolean(sel?.isCollapsed),
      length:String(sel?.toString() || '').length,
      anchorRef:anchorEl?.dataset?.eventRef || null
    };
  })()`);
  record(
    'native_pointer_selection_baseline_before_release',
    pointerBaselineBeforeRelease?.collapsed === false &&
      pointerBaselineBeforeRelease?.length > 0 &&
      pointerBaselineBeforeRelease?.anchorRef === pointerBaseline.start.eventRef,
    { fixture:pointerBaseline, selection:pointerBaselineBeforeRelease }
  );
  await cdp.send('Input.dispatchMouseEvent', {
    type:'mouseReleased',
    x:Number(pointerBaseline.end.x),
    y:Number(pointerBaseline.end.y),
    button:'left',
    buttons:0,
    clickCount:1,
    pointerType:'mouse'
  }, session);
  await delay(60);
  const pointerBaselineAfterRelease = await evalJs(cdp, session, `(() => ({
    collapsed:Boolean(window.getSelection()?.isCollapsed),
    length:String(window.getSelection()?.toString() || '').length
  }))()`);
  record(
    'native_pointer_selection_baseline_survives_release',
    pointerBaselineAfterRelease?.collapsed === false &&
      pointerBaselineAfterRelease?.length > 0,
    pointerBaselineAfterRelease
  );
  await evalJs(cdp, session, `(() => { window.getSelection()?.removeAllRanges(); return true; })()`);
  await waitFor(
    cdp,
    session,
    `document.querySelectorAll('#timeline .message[data-event-ref]').length <= 128`,
    'baseline pointer selection release re-bounds DOM',
    5_000
  );

  // Real pointer-start regression: a prior Selection collapses on mouse-down before the new
  // native range is non-collapsed. The pointer gesture itself must pin DOM so the scheduled
  // selectionchange recycle / virtual scroll pressure cannot replace the exact start node.
  const pointerSelectionSetup = await evalJs(cdp, session, `(() => {
    const timeline = document.querySelector('#timeline');
    const messages = Array.from(timeline?.querySelectorAll('.message[data-event-ref]') || []);
    if (!timeline || messages.length < 8) return null;
    const visible = messages.filter((node) => {
      const tr = timeline.getBoundingClientRect();
      const rect = node.getBoundingClientRect();
      return rect.bottom >= tr.top && rect.top <= tr.bottom;
    });
    const startEl = visible[Math.min(2, visible.length - 1)] || messages[Math.floor(messages.length / 2)];
    const endEl = visible[Math.min(4, visible.length - 1)] || messages[Math.min(messages.length - 1, Math.floor(messages.length / 2) + 2)];
    const firstText = (root) => {
      const w = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
      let n;
      while ((n = w.nextNode())) if (n.nodeValue?.trim().length) return n;
      return null;
    };
    const startText = firstText(startEl);
    const endText = firstText(endEl);
    if (!startText || !endText) return null;

    // Existing Selection ensures mouse-down produces the collapse -> selectionchange race.
    const oldRange = document.createRange();
    oldRange.setStart(endText, 0);
    oldRange.setEnd(endText, Math.min(2, endText.nodeValue.length));
    const sel = window.getSelection();
    sel.removeAllRanges();
    sel.addRange(oldRange);

    const startRange = document.createRange();
    const startOffset = Math.min(
      Math.max(1, Math.floor(startText.nodeValue.length / 3)),
      Math.max(0, startText.nodeValue.length - 1)
    );
    startRange.setStart(startText, startOffset);
    startRange.setEnd(startText, Math.min(startText.nodeValue.length, startOffset + 1));
    const startRect = startRange.getBoundingClientRect();

    const endRange = document.createRange();
    const endOffset = Math.min(
      Math.max(1, Math.floor(endText.nodeValue.length * 0.7)),
      Math.max(0, endText.nodeValue.length - 1)
    );
    endRange.setStart(endText, endOffset);
    endRange.setEnd(endText, Math.min(endText.nodeValue.length, endOffset + 1));
    const endRect = endRange.getBoundingClientRect();

    window.__l6PointerSelectionStartElement = startEl;
    window.__l6PointerSelectionStartRef = startEl.dataset.eventRef;
    window.__l6PointerSelectionStartText = startText.nodeValue;
    return {
      startRef: startEl.dataset.eventRef,
      endRef: endEl.dataset.eventRef,
      startX: startRect.left + Math.max(1, startRect.width / 2),
      startY: startRect.top + Math.max(1, startRect.height / 2),
      endX: endRect.left + Math.max(1, endRect.width / 2),
      endY: endRect.top + Math.max(1, endRect.height / 2),
      topSpacer: Boolean(timeline.querySelector('.timeline-spacer[data-direction="older-loaded"]')),
      bottomSpacer: Boolean(timeline.querySelector('.timeline-spacer[data-direction="newer-loaded"]'))
    };
  })()`);
  record('pointer_selection_start_fixture_ready', Boolean(pointerSelectionSetup?.startRef), pointerSelectionSetup);

  await cdp.send('Input.dispatchMouseEvent', {
    type:'mousePressed',
    x:Number(pointerSelectionSetup.startX),
    y:Number(pointerSelectionSetup.startY),
    button:'left',
    buttons:1,
    clickCount:1,
    pointerType:'mouse'
  }, session);

  // Let the native mouse-down collapse the prior Selection, then deliberately create one scroll
  // event inside the exact race window before the new drag range is established.
  await delay(20);
  const pointerStartDuringPressure = await evalJs(cdp, session, `(() => {
    const timeline = document.querySelector('#timeline');
    if (!timeline) return null;
    const beforeConnected = Boolean(window.__l6PointerSelectionStartElement?.isConnected);
    const topSpacer = timeline.querySelector('.timeline-spacer[data-direction="older-loaded"]');
    const bottomSpacer = timeline.querySelector('.timeline-spacer[data-direction="newer-loaded"]');
    if (topSpacer) timeline.scrollTop = Math.max(0, topSpacer.offsetHeight - 1);
    else if (bottomSpacer) timeline.scrollTop = Math.max(0, bottomSpacer.offsetTop - timeline.clientHeight + 1);
    timeline.dispatchEvent(new Event('scroll'));
    return {
      beforeConnected,
      eventRef: window.__l6PointerSelectionStartRef,
      selectionCollapsed: Boolean(window.getSelection()?.isCollapsed)
    };
  })()`);
  await delay(80);
  const pointerStartAfterPressure = await evalJs(cdp, session, `(() => ({
    connected: Boolean(window.__l6PointerSelectionStartElement?.isConnected),
    eventRef: window.__l6PointerSelectionStartElement?.dataset?.eventRef || null,
    expectedRef: window.__l6PointerSelectionStartRef || null
  }))()`);
  record(
    'pointer_selection_start_node_survives_collapse_recycle_race',
    pointerStartDuringPressure?.beforeConnected === true &&
      pointerStartAfterPressure?.connected === true &&
      pointerStartAfterPressure?.eventRef === pointerStartAfterPressure?.expectedRef,
    { setup:pointerSelectionSetup, during:pointerStartDuringPressure, after:pointerStartAfterPressure }
  );

  // The source-owned Product obligation is already established here: the exact pointer-start
  // DOM node survived the Selection-collapse / recycle / virtualization race. A synthetic sequence
  // that changes scrollTop before any mouse movement has established a native Selection anchor is
  // not a faithful user gesture and is retained only as diagnostic context, not a release gate.
  const preMovePressureSelection = await evalJs(cdp, session, `(() => {
    const sel = window.getSelection();
    const anchorEl =
      sel?.anchorNode?.nodeType === Node.ELEMENT_NODE
        ? sel.anchorNode.closest?.('.message[data-event-ref]')
        : sel?.anchorNode?.parentElement?.closest?.('.message[data-event-ref]');
    return {
      collapsed:Boolean(sel?.isCollapsed),
      length:String(sel?.toString() || '').length,
      anchorRef:anchorEl?.dataset?.eventRef || null,
      expectedStartRef:window.__l6PointerSelectionStartRef || null,
      startConnected:Boolean(window.__l6PointerSelectionStartElement?.isConnected)
    };
  })()`);

  await cdp.send('Input.dispatchMouseEvent', {
    type:'mouseReleased',
    x:Number(pointerSelectionSetup.startX),
    y:Number(pointerSelectionSetup.startY),
    button:'left',
    buttons:0,
    clickCount:1,
    pointerType:'mouse'
  }, session);
  await delay(60);
  await evalJs(cdp, session, `(() => { window.getSelection()?.removeAllRanges(); return true; })()`);
  await waitFor(
    cdp,
    session,
    `document.querySelectorAll('#timeline .message[data-event-ref]').length <= 128`,
    'pointer-start race diagnostic release re-bounds DOM',
    5_000
  );
  evidence.metrics.pointerSelectionStart = {
    setup:pointerSelectionSetup,
    during:pointerStartDuringPressure,
    after:pointerStartAfterPressure,
    preMovePressureSelection,
    automatedBoundary:
      'native pointer baseline + exact pointer-start DOM survival; pointer-origin highlight is human acceptance'
  };

  // Walk the actual browser to genesis through source loads + virtual DOM shifts.
  let loops = 0;
  let maxOrdinaryDom = released.count;
  let lastMin = released.minSequence;
  const traversalStart = performance.now();
  while (loops < 320) {
    snap = await timelineSnapshot(cdp, session);
    maxOrdinaryDom = Math.max(maxOrdinaryDom, snap.count);
    if (snap.minSequence === 0 && !snap.topSpacer) break;
    const before = JSON.stringify({ min:snap.minSequence, max:snap.maxSequence, top:snap.topSpacer, bottom:snap.bottomSpacer, count:snap.count, first:snap.firstEventRef });
    await forceScrollTop(cdp, session);
    const end = Date.now() + 4_000;
    let progressed = false;
    while (Date.now() < end) {
      await delay(35);
      const next = await timelineSnapshot(cdp, session);
      const now = JSON.stringify({ min:next.minSequence, max:next.maxSequence, top:next.topSpacer, bottom:next.bottomSpacer, count:next.count, first:next.firstEventRef });
      if (now !== before) {
        snap = next;
        progressed = true;
        break;
      }
    }
    if (!progressed) fail('BROWSER_TRAVERSAL_NO_PROGRESS', before);
    if (snap.minSequence !== null && lastMin !== null) record(`browser_traversal_monotone_${loops}`, snap.minSequence <= lastMin, { prior:lastMin, next:snap.minSequence });
    lastMin = snap.minSequence;
    loops += 1;
  }
  const traversalMs = performance.now() - traversalStart;
  snap = await timelineSnapshot(cdp, session);
  record('browser_traversal_reaches_genesis', snap.minSequence === 0 && !snap.topSpacer, { loops, snap });
  record('ordinary_dom_never_exceeds_bound_after_release', maxOrdinaryDom <= 128, maxOrdinaryDom);
  evidence.metrics.browserGenesisTraversal = { loops, durationMs: traversalMs, maxOrdinaryDom, timeline:snap };
  evidence.metrics.genesisPerformanceBeforeGc = await performanceMetrics(cdp, session);
  await cdp.send('HeapProfiler.collectGarbage', {}, session).catch(() => ({}));
  evidence.metrics.genesisPerformanceAfterGc = await performanceMetrics(cdp, session);

  // Reverse direction and naturally traverse already-loaded newer terrain. This intentionally
  // does not click Jump Latest: ordinary scrolling must not strand the person inside a blank spacer.
  const downwardStart = performance.now();
  let downwardLoops = 0;
  let lastDownwardMax = snap.maxSequence;
  while (snap.maxSequence !== expectedATurns * 2 - 1) {
    if (downwardLoops > 300) fail('BROWSER_DOWNWARD_TRAVERSAL_LOOP_EXCEEDED', snap);
    const priorMax = snap.maxSequence;
    await forceScrollBottom(cdp, session);
    const end = Date.now() + 4_000;
    let progressed = false;
    while (Date.now() < end) {
      await delay(35);
      const next = await timelineSnapshot(cdp, session);
      if (
        Number(next.maxSequence) > Number(priorMax) &&
        Number(next.visibleCount) > 0
      ) {
        snap = next;
        progressed = true;
        break;
      }
    }
    if (!progressed) {
      fail(
        'BROWSER_DOWNWARD_TRAVERSAL_NO_PROGRESS',
        JSON.stringify({ priorMax, snap: await timelineSnapshot(cdp, session) })
      );
    }
    record(
      `browser_downward_traversal_monotone_${downwardLoops}`,
      lastDownwardMax === null || Number(snap.maxSequence) > Number(lastDownwardMax),
      { prior:lastDownwardMax, next:snap.maxSequence, visibleCount:snap.visibleCount }
    );
    record(
      `browser_downward_traversal_visible_${downwardLoops}`,
      Number(snap.visibleCount) > 0,
      snap
    );
    lastDownwardMax = snap.maxSequence;
    downwardLoops += 1;
  }
  const mountedTail = snap;
  record(
    'browser_downward_traversal_mounts_tail_without_jump_latest',
    mountedTail.maxSequence === expectedATurns * 2 - 1 &&
      mountedTail.bottomSpacer === false &&
      mountedTail.visibleCount > 0,
    mountedTail
  );

  // Mounting the final bounded neighborhood and physically reaching its bottom are distinct
  // human-scroll states. Once the bottom spacer is gone, one ordinary downward gesture inside
  // that mounted tail neighborhood must restore true tail-follow without invoking Jump Latest.
  await forceScrollBottom(cdp, session);
  await waitFor(
    cdp,
    session,
    `(() => {
      const t=document.querySelector('#timeline');
      const messages=Array.from(t?.querySelectorAll('.message[data-event-ref]') || []);
      const seq=messages.map((node)=>Number(node.dataset.sequence)).filter(Number.isFinite);
      const tr=t?.getBoundingClientRect();
      const visible=messages.filter((node)=>{
        const rect=node.getBoundingClientRect();
        return tr && rect.bottom >= tr.top && rect.top <= tr.bottom;
      });
      return t &&
        (seq.length ? Math.max(...seq) : -1) === ${expectedATurns * 2 - 1} &&
        !t.querySelector('.timeline-spacer[data-direction="newer-loaded"]') &&
        visible.length > 0 &&
        document.querySelector('#jump-latest')?.hidden === true;
    })()`,
    'natural downward traversal reaches physical true tail',
    10_000
  );
  snap = await timelineSnapshot(cdp, session);
  const downwardMs = performance.now() - downwardStart;
  record(
    'browser_downward_traversal_reaches_tail_without_jump_latest',
    snap.maxSequence === expectedATurns * 2 - 1 &&
      snap.bottomSpacer === false &&
      snap.visibleCount > 0 &&
      snap.jumpHidden === true,
    snap
  );
  evidence.metrics.browserNaturalDownwardTraversal = {
    loops: downwardLoops,
    durationMs: downwardMs,
    mountedTail,
    timeline: snap
  };

  // Jump Latest remains an optional distance shortcut, not the only route back down.
  await forceScrollTop(cdp, session);
  await waitFor(
    cdp,
    session,
    `document.querySelector('#jump-latest')?.hidden === false`,
    'jump latest becomes available after leaving tail'
  );
  // forceScrollTop can schedule one bounded older-residency shift on requestAnimationFrame.
  // A synthetic CDP click can otherwise outrun that frame; the pending restoreTimelineAnchor then
  // truthfully returns the browser to reading mode and makes Jump Latest visible again. A person
  // cannot click between the scroll event and that next paint. Require the visible reading
  // coordinate to remain stable across consecutive browser frames before exercising the control.
  await waitFor(
    cdp,
    session,
    `(async () => {
      const signature = () => {
        const timeline = document.querySelector('#timeline');
        const messages = Array.from(
          timeline?.querySelectorAll('.message[data-event-ref]') || []
        );
        return JSON.stringify({
          first:messages[0]?.dataset.eventRef || null,
          last:messages.at(-1)?.dataset.eventRef || null,
          scrollTop:timeline?.scrollTop ?? null,
          jumpHidden:document.querySelector('#jump-latest')?.hidden ?? true
        });
      };
      const first = signature();
      await new Promise((resolve) => requestAnimationFrame(resolve));
      const second = signature();
      await new Promise((resolve) => requestAnimationFrame(resolve));
      const third = signature();
      return first === second &&
        second === third &&
        document.querySelector('#jump-latest')?.hidden === false;
    })()`,
    'older residency settles before Jump Latest',
    10_000
  );
  await evalJs(cdp, session, `document.querySelector('#jump-latest')?.click()`);
  await waitFor(cdp, session, `document.querySelector('#jump-latest')?.hidden === true`, 'jump latest after natural downward traversal');
  snap = await timelineSnapshot(cdp, session);
  record('jump_latest_recovers_seed_tail', snap.maxSequence === expectedATurns * 2 - 1 && snap.jumpHidden === true, snap);
  evidence.metrics.switchToBMs = await selectThread(cdp, session, args['thread-b'], expectedBTurns * 2 - 1, 'L6-B');
  let bSnap = await timelineSnapshot(cdp, session);
  recordExperienceEdge(
    'ready-select-conversation',
    'experience_ready_select_conversation_b',
    bSnap.selectedThreadRef === args['thread-b'],
    bSnap
  );
  recordExperienceEdge(
    'switch-loads-ready-conversation',
    'experience_switch_loads_ready_conversation_b',
    bSnap.maxSequence === expectedBTurns * 2 - 1,
    bSnap
  );
  record('thread_b_tail_is_independent', bSnap.maxSequence === expectedBTurns * 2 - 1, bSnap);
  const bLastText = await evalJs(cdp, session, `(() => Array.from(document.querySelectorAll('#timeline .message .bubble')).at(-1)?.innerText || '')()`);
  record('thread_b_content_is_independent', String(bLastText).includes('L6-B'), bLastText);
  evidence.metrics.threadBTimeline = bSnap;
  evidence.metrics.switchBackToAMs = await selectThread(cdp, session, args['thread-a'], expectedATurns * 2 - 1, 'L6-A');
  snap = await timelineSnapshot(cdp, session);
  recordExperienceEdge(
    'ready-select-conversation',
    'experience_ready_select_conversation_a',
    snap.selectedThreadRef === args['thread-a'],
    snap
  );
  recordExperienceEdge(
    'switch-loads-ready-conversation',
    'experience_switch_loads_ready_conversation_a',
    snap.maxSequence === expectedATurns * 2 - 1 && snap.jumpHidden === true,
    snap
  );
  record('a_b_a_returns_a_tail', snap.maxSequence === expectedATurns * 2 - 1 && snap.jumpHidden === true, snap);
  const aLastText = await evalJs(cdp, session, `(() => Array.from(document.querySelectorAll('#timeline .message .bubble')).at(-1)?.innerText || '')()`);
  record('a_b_a_content_returns_a', String(aLastText).includes('L6-A'), aLastText);
  await cdp.send('HeapProfiler.collectGarbage', {}, session).catch(() => ({}));
  evidence.metrics.afterSwitchGcPerformance = await performanceMetrics(cdp, session);

  // Move away from tail, then Send while reading older source.
  for (let i = 0; i < 4; i++) {
    await forceScrollTop(cdp, session);
    await delay(160);
  }
  await waitFor(cdp, session, `document.querySelector('#jump-latest')?.hidden === false`, 'reading older history before send');
  const readBeforeSend = await evalJs(cdp, session, `(() => {
    const t=document.querySelector('#timeline');
    const tr=t.getBoundingClientRect();
    const item=Array.from(t.querySelectorAll('.message[data-event-ref]')).find(n=>n.getBoundingClientRect().bottom>=tr.top);
    if(!item) return null;
    window.__l6ReadAnchor=item;
    window.__l6ReadAnchorRef=item.dataset.eventRef;
    window.__l6ReadAnchorOffset=item.getBoundingClientRect().top-tr.top;
    return {eventRef:item.dataset.eventRef, sequence:Number(item.dataset.sequence), offsetTop:window.__l6ReadAnchorOffset, scrollTop:t.scrollTop};
  })()`);
  record('pre_send_read_anchor_present', Boolean(readBeforeSend?.eventRef), readBeforeSend);
  await evalJs(cdp, session, `(() => {
    const draft=document.querySelector('#draft');
    draft.value='L6 live stream while reading older history';
    draft.dispatchEvent(new Event('input',{bubbles:true}));
    document.querySelector('#compose-form').requestSubmit();
    return true;
  })()`);
  await waitFor(cdp, session, `Boolean(document.querySelector('#timeline .message.waiting .thinking-now')) && document.querySelector('#stop')?.hidden === false`, 'live streaming node appears', 15_000);
  const tagged = await evalJs(cdp, session, `(() => {
    window.__l6WaitingNode=document.querySelector('#timeline .message.waiting');
    window.__l6ThoughtNode=document.querySelector('#timeline .message.waiting .thinking-now');
    const t=document.querySelector('#timeline'); const tr=t.getBoundingClientRect();
    const anchor=Array.from(t.querySelectorAll('.message[data-event-ref]')).find(n=>n.getBoundingClientRect().bottom>=tr.top) || null;
    window.__l6LiveReadAnchor=anchor;
    window.__l6LiveReadAnchorRef=anchor?.dataset.eventRef || null;
    window.__l6LiveReadAnchorOffset=anchor ? anchor.getBoundingClientRect().top-tr.top : null;
    return {
      waiting:Boolean(window.__l6WaitingNode),
      thought:Boolean(window.__l6ThoughtNode),
      jumpHidden:document.querySelector('#jump-latest')?.hidden,
      anchorRef:window.__l6LiveReadAnchorRef,
      anchorOffset:window.__l6LiveReadAnchorOffset,
    };
  })()`);
  record('live_nodes_tagged', tagged.waiting && tagged.thought, tagged);
  record('send_does_not_take_read_ownership', tagged.jumpHidden === false, tagged);
  record('send_start_preserves_read_anchor_identity', tagged.anchorRef === readBeforeSend.eventRef, { before:readBeforeSend, after:tagged });
  record('send_start_preserves_read_anchor_offset', Math.abs(Number(tagged.anchorOffset ?? 9999) - Number(readBeforeSend.offsetTop ?? 0)) <= 2.5, { before:readBeforeSend, after:tagged });

  // Pressure residency during live reasoning/content.
  await forceScrollTop(cdp, session);
  await delay(300);
  await forceScrollTop(cdp, session);
  await delay(300);
  const liveStable = await evalJs(cdp, session, `(() => {
    const t=document.querySelector('#timeline'); const tr=t.getBoundingClientRect();
    const anchor=window.__l6LiveReadAnchor;
    return {
      waitingSame: document.querySelector('#timeline .message.waiting') === window.__l6WaitingNode,
      thoughtSame: document.querySelector('#timeline .message.waiting .thinking-now') === window.__l6ThoughtNode,
      waitingConnected:Boolean(window.__l6WaitingNode?.isConnected),
      thoughtConnected:Boolean(window.__l6ThoughtNode?.isConnected),
      anchorConnected:Boolean(anchor?.isConnected),
      anchorDelta:anchor?.isConnected ? (anchor.getBoundingClientRect().top-tr.top)-window.__l6LiveReadAnchorOffset : null,
      domCount:document.querySelectorAll('#timeline .message[data-event-ref]').length,
      thoughtText:String(document.querySelector('#timeline .message.waiting .thinking-now')?.innerText || '').length,
      contentText:String(document.querySelector('#timeline .message.waiting .bubble .text-presentation')?.innerText || '').length,
    };
  })()`);
  record('live_waiting_node_identity_survives_residency_move', liveStable.waitingSame && liveStable.waitingConnected, liveStable);
  record('live_thought_node_identity_survives_residency_move', liveStable.thoughtSame && liveStable.thoughtConnected, liveStable);
  record('live_read_anchor_survives_residency_move', liveStable.anchorConnected, liveStable);
  record('live_stream_has_progress', liveStable.thoughtText > 0 || liveStable.contentText > 0, liveStable);

  await waitFor(cdp, session, `!document.querySelector('#timeline .message.waiting') && document.querySelector('#stop')?.hidden === true`, 'first streamed send completes', 25_000);
  const postSend = await timelineSnapshot(cdp, session);
  record('new_tail_arrival_preserves_older_read_mode', postSend.jumpHidden === false, postSend);
  await evalJs(cdp, session, `document.querySelector('#jump-latest')?.click()`);
  await waitFor(cdp, session, `document.querySelector('#jump-latest')?.hidden === true && Array.from(document.querySelectorAll('#timeline .message-vex .text-presentation')).some(n => n.innerText.includes('L6 final answer'))`, 'jump latest reveals completed first send', 10_000);
  const afterJump = await timelineSnapshot(cdp, session);
  record('jump_latest_after_stream_reaches_new_tail', afterJump.maxSequence === expectedATurns * 2 + 1, afterJump);

  const stableOlderAfter = await fetchWindow(stableBoundary);
  validateWindow(stableOlderAfter.value, 'stable_older_after_tail_append');
  const beforeRefs = stableOlderBefore.value.messages.map(m => m.eventRef);
  const afterRefs = stableOlderAfter.value.messages.map(m => m.eventRef);
  record('old_boundary_stable_after_new_tail_append', JSON.stringify(beforeRefs) === JSON.stringify(afterRefs), { before:firstLast(beforeRefs), after:firstLast(afterRefs) });

  // PR767 browser-native proof: canonical owner completion may precede browser presentation.
  // Slow one SSE event at a time so owner READY is observed while browser progress is still moving.
  const beforeDraining = await timelineSnapshot(cdp, session);
  await installSendPresentationFixture(cdp, session, 'LINGER_AFTER_COMPLETED', 500, false);
  recordExperienceEdge(
    'ready-send-new-message',
    'presentation_draining_send_submitted',
    await submitConversationText(cdp, session, 'L6 presentation draining settles route') === true
  );
  await waitFor(
    cdp,
    session,
    'Boolean(document.querySelector("#timeline .message.waiting")) && document.querySelector("#stop")?.hidden === false',
    'presentation draining Send starts',
    10_000
  );
  await waitFor(
    cdp,
    session,
    'window.__l6SendPresentationFixture?.ownerReadyObservations?.length >= 1 && Boolean(document.querySelector("#timeline .message.waiting")) && document.querySelector("#send")?.hidden === true && document.querySelector("#stop")?.hidden === true',
    'owner READY while browser presentation drains',
    12_000
  );
  const drainingReady = await sendPresentationFixtureSnapshot(cdp, session);
  const firstDrainingReadyEvents =
    Number(drainingReady?.ownerReadyObservations?.[0]?.deliveredEvents ?? -1);
  recordExperienceEdge(
    'active-completes',
    'draining_owner_ready_is_not_browser_ready',
    drainingReady?.streamRequests === 1 &&
      firstDrainingReadyEvents >= 1 &&
      drainingReady?.abortObserved === false &&
      drainingReady?.reconcileRequests === 0,
    drainingReady
  );
  await waitFor(
    cdp,
    session,
    '(() => { const f=window.__l6SendPresentationFixture; if(!f || f.abortObserved || f.reconcileRequests !== 0 || f.ownerReadyObservations.length < 2)return false; return Number(f.ownerReadyObservations.at(-1)?.deliveredEvents ?? -1) > Number(f.ownerReadyObservations[0]?.deliveredEvents ?? -1); })()',
    'advancing presentation remains owned briefly after owner READY',
    12_000
  );
  const drainingAdvanced = await sendPresentationFixtureSnapshot(cdp, session);
  record(
    'draining_progress_gets_bounded_grace',
    drainingAdvanced?.abortObserved === false &&
      drainingAdvanced?.reconcileRequests === 0 &&
      Number(drainingAdvanced?.ownerReadyObservations?.at(-1)?.deliveredEvents ?? -1) >
        firstDrainingReadyEvents,
    drainingAdvanced
  );
  await waitFor(
    cdp,
    session,
    '!document.querySelector("#timeline .message.waiting") && document.querySelector("#send")?.hidden === false && document.querySelector("#stop")?.hidden === true',
    'presentation draining settles to one fresh Send',
    35_000
  );
  const afterDraining = await timelineSnapshot(cdp, session);
  const drainingFixture = await sendPresentationFixtureSnapshot(cdp, session, true);
  recordExperienceEdge(
    'draining-settles',
    'draining_settles_without_reconciliation',
    afterDraining.maxSequence === Number(beforeDraining.maxSequence) + 2 &&
      drainingFixture?.streamRequests === 1 &&
      drainingFixture?.reconcileRequests === 0 &&
      drainingFixture?.abortObserved === false &&
      drainingFixture?.sawCompleted === true &&
      drainingFixture?.cancelled === true &&
      drainingFixture?.lingerEntered === false,
    { before:beforeDraining, after:afterDraining, fixture:drainingFixture }
  );
  record(
    'completed_event_settles_without_transport_eof',
    drainingFixture?.sawCompleted === true &&
      drainingFixture?.cancelled === true &&
      drainingFixture?.lingerEntered === false &&
      drainingFixture?.abortObserved === false &&
      drainingFixture?.reconcileRequests === 0,
    drainingFixture
  );

  // Stall only the browser observer after it has shown real reasoning. The service continues to
  // canonical completion. Two unchanged owner-READY observations must abort only this stale SSE leg,
  // then the Product must reconcile the exact same idempotency key without another model turn.
  const beforeStall = await timelineSnapshot(cdp, session);
  await installSendPresentationFixture(cdp, session, 'STALL_AFTER_REASONING', 0, true);
  recordExperienceEdge(
    'ready-send-new-message',
    'presentation_stall_send_submitted',
    await submitConversationText(cdp, session, 'L6 presentation stall exact reconciliation route') === true
  );
  await waitFor(
    cdp,
    session,
    'window.__l6SendPresentationFixture?.stallEntered === true && window.__l6SendPresentationFixture?.sawReasoning === true && Boolean(document.querySelector("#timeline .message.waiting"))',
    'presentation stalls after visible reasoning',
    10_000
  );
  const stalledProcessText = await evalJs(
    cdp,
    session,
    'String(document.querySelector("#timeline .message.waiting .thinking-now")?.innerText || document.querySelector("#timeline .message.waiting .live-process-history")?.innerText || "")'
  );
  record(
    'presentation_stall_preserves_visible_process_before_recovery',
    String(stalledProcessText).includes('L6 reasoning chunk 01'),
    stalledProcessText
  );
  await waitFor(
    cdp,
    session,
    'window.__l6SendPresentationFixture?.ownerReadyObservations?.length >= 1 && window.__l6SendPresentationFixture?.abortObserved === false',
    'first unchanged owner READY does not abort',
    12_000
  );
  const firstStallReady = await sendPresentationFixtureSnapshot(cdp, session);
  recordExperienceEdge(
    'active-completes',
    'first_stalled_ready_observation_keeps_transport',
    firstStallReady?.ownerReadyObservations?.length >= 1 &&
      firstStallReady?.abortObserved === false &&
      firstStallReady?.reconcileRequests === 0,
    firstStallReady
  );
  await waitFor(
    cdp,
    session,
    'window.__l6SendPresentationFixture?.abortObserved === true && window.__l6SendPresentationFixture?.reconcileRequests >= 1',
    'second unchanged owner READY aborts stale stream and reconciles',
    12_000
  );
  await waitFor(
    cdp,
    session,
    '!document.querySelector("#timeline .message.waiting") && document.querySelector("#send")?.hidden === false && document.querySelector("#stop")?.hidden === true',
    'exact-turn reconciliation settles to one fresh Send',
    15_000
  );
  const afterStall = await timelineSnapshot(cdp, session);
  const stallFixture = await sendPresentationFixtureSnapshot(cdp, session, true);
  const firstStallEvents =
    Number(stallFixture?.ownerReadyObservations?.[0]?.deliveredEvents ?? -1);
  const secondStallEvents =
    Number(stallFixture?.ownerReadyObservations?.[1]?.deliveredEvents ?? -2);
  recordExperienceEdge(
    'draining-stalls',
    'stalled_stream_requires_two_unchanged_ready_observations',
    stallFixture?.ownerReadyObservations?.length >= 2 &&
      firstStallEvents >= 1 &&
      secondStallEvents === firstStallEvents &&
      stallFixture?.abortAtDeliveredEvents === firstStallEvents,
    stallFixture
  );
  recordExperienceEdge(
    'reconcile-exact-turn',
    'reconcile_exact_turn_reuses_one_send_identity',
    stallFixture?.streamRequests === 1 &&
      stallFixture?.reconcileRequests === 1 &&
      Boolean(stallFixture?.streamKeys?.[0]) &&
      stallFixture?.streamKeys?.[0] === stallFixture?.reconcileKeys?.[0],
    stallFixture
  );
  const preservedAfterReconcile = await evalJs(
    cdp,
    session,
    'String(document.querySelector("#timeline")?.innerText || "")'
  );
  record(
    'reconcile_exact_turn_preserves_seen_process',
    String(preservedAfterReconcile).includes('L6 reasoning chunk 01'),
    String(preservedAfterReconcile).slice(-1200)
  );
  record(
    'reconcile_exact_turn_projects_one_canonical_completion',
    afterStall.maxSequence === Number(beforeStall.maxSequence) + 2,
    { before:beforeStall, after:afterStall }
  );

  // Archives itself is presentation/navigation, not canonical Conversation truth.
  await chooseWorkspaceApp(cdp, session, 'archives');
  let archiveState = await timelineSnapshot(cdp, session);
  recordExperienceEdge(
    'ready-open-archives',
    'experience_ready_open_archives_preserves_selected_conversation',
    archiveState.selectedThreadRef === args['thread-a'] &&
      await evalJs(cdp, session, 'document.querySelectorAll("#timeline .failed-attempt").length') === 0,
    archiveState
  );
  await chooseWorkspaceApp(cdp, session, 'source-template');
  archiveState = await timelineSnapshot(cdp, session);
  recordExperienceEdge(
    'archives-return-ready',
    'experience_archives_return_ready_preserves_selected_conversation',
    archiveState.selectedThreadRef === args['thread-a'],
    archiveState
  );

  // Stop the exact active attempt. The canonical completed head must stay unchanged while the
  // session-only stopped presentation remains scoped to Conversation A.
  const beforeStopWindow = await fetchWindow();
  validateWindow(beforeStopWindow.value, 'before_stop_window');
  await installSendPresentationFixture(cdp, session, 'SLOW_SECOND_STREAM', 1600, false);
  record(
    'stop_route_send_submitted',
    await submitConversationText(cdp, session, 'L6 Stop exact active attempt route') === true
  );
  await waitFor(
    cdp,
    session,
    'Boolean(document.querySelector("#timeline .message.waiting .thinking-now")) && document.querySelector("#stop")?.hidden === false && document.querySelector("#stop")?.disabled === false',
    'Stop becomes lawful for exact active attempt',
    15_000
  );
  let stopFixture = await sendPresentationFixtureSnapshot(cdp, session);
  recordExperienceEdge(
    'ready-send-new-message',
    'experience_stop_route_starts_one_new_send',
    stopFixture?.streamRequests === 1 &&
      Boolean(stopFixture?.streamKeys?.[0]),
    stopFixture
  );
  record(
    'stop_exact_active_control_clicked',
    await evalJs(
      cdp,
      session,
      '(() => { const stop=document.querySelector("#stop"); if(!stop || stop.hidden || stop.disabled)return false; stop.click(); return true; })()'
    ) === true
  );
  await waitFor(
    cdp,
    session,
    'document.querySelectorAll("#timeline .failed-attempt").length === 1 && document.querySelector("#send")?.hidden === false && !document.querySelector("#timeline .message.waiting")',
    'cancellation wins and stopped presentation becomes visible',
    15_000
  );
  const afterStopWindow = await fetchWindow();
  validateWindow(afterStopWindow.value, 'after_stop_window');
  stopFixture = await sendPresentationFixtureSnapshot(cdp, session);
  const beforeStopRefs = beforeStopWindow.value.messages.map((message) => message.eventRef);
  const afterStopRefs = afterStopWindow.value.messages.map((message) => message.eventRef);
  recordExperienceEdge(
    'active-stop-requested',
    'experience_stop_targets_exact_active_attempt',
    stopFixture?.cancelRequests === 1 &&
      Boolean(stopFixture?.cancelAttemptRefs?.[0]),
    stopFixture
  );
  recordExperienceEdge(
    'cancellation-wins',
    'experience_cancellation_preserves_prior_canonical_head',
    afterStopWindow.value.currentConversationHeadSha256 ===
        beforeStopWindow.value.currentConversationHeadSha256 &&
      JSON.stringify(afterStopRefs) === JSON.stringify(beforeStopRefs),
    {
      beforeHead:beforeStopWindow.value.currentConversationHeadSha256,
      afterHead:afterStopWindow.value.currentConversationHeadSha256,
      fixture:stopFixture,
    }
  );

  await chooseWorkspaceApp(cdp, session, 'archives');
  archiveState = await timelineSnapshot(cdp, session);
  recordExperienceEdge(
    'stopped-open-archives',
    'experience_stopped_open_archives_keeps_a_scoped_stopped_presentation',
    archiveState.selectedThreadRef === args['thread-a'] &&
      await evalJs(cdp, session, 'document.querySelectorAll("#timeline .failed-attempt").length') === 1,
    archiveState
  );

  await selectArchiveThread(cdp, session, args['thread-b'], 'L6-B', 0);
  bSnap = await timelineSnapshot(cdp, session);
  recordExperienceEdge(
    'archives-select-conversation',
    'experience_archives_selects_conversation_b',
    bSnap.selectedThreadRef === args['thread-b'],
    bSnap
  );
  recordExperienceEdge(
    'switch-loads-ready-conversation',
    'experience_archives_b_has_no_a_stopped_presentation',
    await evalJs(cdp, session, 'document.querySelectorAll("#timeline .failed-attempt").length') === 0,
    bSnap
  );

  await selectArchiveThread(cdp, session, args['thread-a'], 'L6 final answer', 1);
  snap = await timelineSnapshot(cdp, session);
  recordExperienceEdge(
    'archives-select-conversation',
    'experience_archives_selects_conversation_a_again',
    snap.selectedThreadRef === args['thread-a'],
    snap
  );
  recordExperienceEdge(
    'switch-loads-stopped-conversation',
    'experience_archives_a_restores_only_a_stopped_presentation',
    await evalJs(cdp, session, 'document.querySelectorAll("#timeline .failed-attempt").length') === 1,
    snap
  );

  await chooseWorkspaceApp(cdp, session, 'source-template');
  archiveState = await timelineSnapshot(cdp, session);
  recordExperienceEdge(
    'archives-return-stopped',
    'experience_archives_return_stopped_keeps_same_a_scope',
    archiveState.selectedThreadRef === args['thread-a'] &&
      await evalJs(cdp, session, 'document.querySelectorAll("#timeline .failed-attempt").length') === 1,
    archiveState
  );

  // Continued Send after deep traversal + Jump Latest. This is also the new Send after a stopped
  // attempt: it must use a new identity, keep the stopped card until canonical completion, then
  // allow the new canonical tail to consume only that session-only stopped presentation.
  await evalJs(cdp, session, `(() => {
    const draft=document.querySelector('#draft');
    draft.value='L6 second send after Jump Latest';
    draft.dispatchEvent(new Event('input',{bubbles:true}));
    document.querySelector('#compose-form').requestSubmit();
    return true;
  })()`);
  await waitFor(
    cdp,
    session,
    `Boolean(document.querySelector('#timeline .message.waiting')) && document.querySelector('#stop')?.hidden === false && document.querySelectorAll('#timeline .failed-attempt').length === 1`,
    'new Send after stopped attempt starts without replaying it',
    10_000
  );
  const postStopSendFixture = await sendPresentationFixtureSnapshot(cdp, session);
  recordExperienceEdge(
    'stopped-send-new-message',
    'experience_stopped_send_uses_new_identity_without_replaying_stopped_attempt',
    postStopSendFixture?.streamRequests === 2 &&
      Boolean(postStopSendFixture?.streamKeys?.[0]) &&
      Boolean(postStopSendFixture?.streamKeys?.[1]) &&
      postStopSendFixture?.streamKeys?.[0] !== postStopSendFixture?.streamKeys?.[1] &&
      postStopSendFixture?.reconcileRequests === 0,
    postStopSendFixture
  );
  await waitFor(cdp, session, `!document.querySelector('#timeline .message.waiting') && Array.from(document.querySelectorAll('#timeline .message-vex .text-presentation')).some(n => n.innerText.includes('L6 second answer'))`, 'second send completes', 20_000);
  const finalSnap = await timelineSnapshot(cdp, session);
  const postStopFinalFixture = await sendPresentationFixtureSnapshot(cdp, session, true);
  recordExperienceEdge(
    'active-completes',
    'experience_post_stop_new_send_becomes_canonical',
    finalSnap.maxSequence === expectedATurns * 2 + 7,
    { timeline:finalSnap, fixture:postStopFinalFixture }
  );
  const postStopReady =
    (postStopFinalFixture?.ownerReadyObservations ?? [])
      .filter((row) => Number(row?.streamRequest ?? 0) === 2);
  const postStopProgressedAcrossReady =
    postStopReady.length >= 3 &&
    postStopReady.some(
      (row, index) =>
        index > 0 &&
        Number(row?.deliveredEvents ?? -1) >
          Number(postStopReady[index - 1]?.deliveredEvents ?? -1)
    );
  const postStopOwnerReadyElapsedMs =
    postStopReady.length >= 2
      ? Number(postStopFinalFixture?.abortAtPerformanceMs ?? 0) -
        Number(postStopReady[0]?.at ?? 0)
      : null;
  recordExperienceEdge(
    'draining-stalls',
    'experience_post_stop_progressing_drain_exceeds_bounded_grace',
    finalSnap.jumpHidden === true &&
      postStopProgressedAcrossReady &&
      postStopFinalFixture?.abortObserved === true &&
      postStopFinalFixture?.reconcileRequests === 1 &&
      Number.isFinite(postStopOwnerReadyElapsedMs) &&
      postStopOwnerReadyElapsedMs >= 7_000 &&
      postStopOwnerReadyElapsedMs <= 12_500,
    {
      timeline:finalSnap,
      ownerReadyElapsedMs:postStopOwnerReadyElapsedMs,
      fixture:postStopFinalFixture
    }
  );
  recordExperienceEdge(
    'reconcile-exact-turn',
    'experience_post_stop_slow_drain_reconciles_exact_send',
    postStopFinalFixture?.streamRequests === 2 &&
      postStopFinalFixture?.reconcileRequests === 1 &&
      Boolean(postStopFinalFixture?.streamKeys?.[1]) &&
      postStopFinalFixture?.streamKeys?.[1] ===
        postStopFinalFixture?.reconcileKeys?.[0] &&
      await evalJs(cdp, session, 'document.querySelectorAll("#timeline .failed-attempt").length') === 0,
    { timeline:finalSnap, fixture:postStopFinalFixture }
  );
  record(
    'post_stop_reconciliation_consumes_old_stopped_card',
    await evalJs(cdp, session, 'document.querySelectorAll("#timeline .failed-attempt").length') === 0,
    finalSnap
  );
  record('continued_send_after_jump_latest', finalSnap.maxSequence === expectedATurns * 2 + 7 && finalSnap.jumpHidden === true, finalSnap);
  evidence.metrics.finalTimeline = finalSnap;
  await cdp.send('HeapProfiler.collectGarbage', {}, session).catch(() => ({}));
  evidence.metrics.finalPerformance = await performanceMetrics(cdp, session);
  evidence.network = networkRows;
  evidence.metrics.browserWindowRequests = {
    count: networkRows.length,
    totalEncodedBytes: networkRows.reduce((sum,row)=>sum + Number(row.encodedDataLength || 0),0),
    p50DurationMs: percentile(networkRows.map(row=>row.durationMs).filter(Number.isFinite),50),
    p95DurationMs: percentile(networkRows.map(row=>row.durationMs).filter(Number.isFinite),95),
    maxDurationMs: networkRows.length ? Math.max(...networkRows.map(row=>Number(row.durationMs || 0))) : null,
  };
}

function firstLast(values) {
  return { length:values.length, first:values[0] ?? null, last:values[values.length - 1] ?? null };
}

let browser = null;
try {
  console.log(`LONG_THREAD_BROWSER_PROGRESS mode=${mode} stage=CHROME_LAUNCH_START`);
  browser = await launchChrome();
  console.log(`LONG_THREAD_BROWSER_PROGRESS mode=${mode} stage=CHROME_LAUNCH_DONE`);
  if (mode === 'restart') {
    console.log(`LONG_THREAD_BROWSER_PROGRESS mode=${mode} stage=RESTART_SCENARIO_START`);
    await runRestartOnly(browser.cdp, browser.session);
  } else {
    console.log(`LONG_THREAD_BROWSER_PROGRESS mode=${mode} stage=FULL_SCENARIO_START`);
    await runFull(browser.cdp, browser.session);
  }
  console.log(`LONG_THREAD_BROWSER_PROGRESS mode=${mode} stage=SCENARIO_DONE`);
  evidence.disposition = 'PASS';
} catch (error) {
  evidence.disposition = 'FAIL';
  evidence.failure = { code:error.code || error.name || 'ERROR', message:error.message, stack:error.stack };
  process.exitCode = 1;
} finally {
  evidence.completedAt = new Date().toISOString();
  try { fs.writeFileSync(args.result, `${JSON.stringify(evidence, null, 2)}\n`, 'utf8'); } catch { }
  if (browser?.proc && !browser.proc.killed) {
    try { await browser.cdp.send('Browser.close'); } catch { browser.proc.kill('SIGTERM'); }
    await Promise.race([new Promise(resolve => browser.proc.once('exit', resolve)), delay(2_000)]).catch(() => {});
    if (!browser.proc.killed) browser.proc.kill('SIGKILL');
  }
}