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
  metrics: {},
  network: [],
};

function record(name, passed, detail = null) {
  evidence.assertions.push({ name, passed: Boolean(passed), detail });
  if (!passed) fail(`ASSERTION_FAILED_${name}`, typeof detail === 'string' ? detail : JSON.stringify(detail));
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

  // The pressure step intentionally changes scrollTop. Recompute the drag endpoint from the
  // current viewport instead of using client coordinates captured before that scroll.
  const pointerSelectionEndpoint = await evalJs(cdp, session, `(() => {
    const timeline = document.querySelector('#timeline');
    const messages = Array.from(timeline?.querySelectorAll('.message[data-event-ref]') || []);
    if (!timeline || !messages.length) return null;
    const tr = timeline.getBoundingClientRect();
    for (const message of messages) {
      if (message.dataset.eventRef === window.__l6PointerSelectionStartRef) continue;
      const mr = message.getBoundingClientRect();
      if (mr.bottom < tr.top || mr.top > tr.bottom) continue;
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
          return {
            eventRef:message.dataset.eventRef,
            x, y,
            timelineTop:tr.top,
            timelineBottom:tr.bottom,
            textRectTop:rect.top,
            textRectBottom:rect.bottom,
            hitTag:hit.tagName,
            hitClass:String(hit.className || '')
          };
        }
      }
    }
    return null;
  })()`);
  record(
    'pointer_selection_post_pressure_endpoint_ready',
    Boolean(pointerSelectionEndpoint?.eventRef) &&
      Number.isFinite(Number(pointerSelectionEndpoint?.x)) &&
      Number.isFinite(Number(pointerSelectionEndpoint?.y)),
    pointerSelectionEndpoint
  );

  // Walk the held mouse through intermediate points. CDP coordinates are main-frame CSS pixels;
  // each endpoint is already hit-tested against selectable text inside the timeline.
  for (let step = 1; step <= 8; step++) {
    const t = step / 8;
    await cdp.send('Input.dispatchMouseEvent', {
      type:'mouseMoved',
      x:Number(pointerSelectionSetup.startX) +
        (Number(pointerSelectionEndpoint.x) - Number(pointerSelectionSetup.startX)) * t,
      y:Number(pointerSelectionSetup.startY) +
        (Number(pointerSelectionEndpoint.y) - Number(pointerSelectionSetup.startY)) * t,
      button:'left',
      buttons:1,
      pointerType:'mouse'
    }, session);
    await delay(20);
  }
  await delay(60);

  const pointerSelectionBeforeRelease = await evalJs(cdp, session, `(() => {
    const sel = window.getSelection();
    const anchorEl =
      sel?.anchorNode?.nodeType === Node.ELEMENT_NODE
        ? sel.anchorNode.closest?.('.message[data-event-ref]')
        : sel?.anchorNode?.parentElement?.closest?.('.message[data-event-ref]');
    const focusEl =
      sel?.focusNode?.nodeType === Node.ELEMENT_NODE
        ? sel.focusNode.closest?.('.message[data-event-ref]')
        : sel?.focusNode?.parentElement?.closest?.('.message[data-event-ref]');
    return {
      collapsed:Boolean(sel?.isCollapsed),
      length:String(sel?.toString() || '').length,
      anchorRef:anchorEl?.dataset?.eventRef || null,
      focusRef:focusEl?.dataset?.eventRef || null,
      expectedStartRef:window.__l6PointerSelectionStartRef || null,
      startConnected:Boolean(window.__l6PointerSelectionStartElement?.isConnected)
    };
  })()`);
  record(
    'pointer_selection_anchor_starts_at_human_pointer_origin_before_release',
    pointerSelectionBeforeRelease?.collapsed === false &&
      pointerSelectionBeforeRelease?.length > 0 &&
      pointerSelectionBeforeRelease?.anchorRef === pointerSelectionBeforeRelease?.expectedStartRef &&
      pointerSelectionBeforeRelease?.startConnected === true,
    { endpoint:pointerSelectionEndpoint, selection:pointerSelectionBeforeRelease }
  );

  await cdp.send('Input.dispatchMouseEvent', {
    type:'mouseReleased',
    x:Number(pointerSelectionEndpoint.x),
    y:Number(pointerSelectionEndpoint.y),
    button:'left',
    buttons:0,
    clickCount:1,
    pointerType:'mouse'
  }, session);
  await delay(80);

  const pointerSelectionResult = await evalJs(cdp, session, `(() => {
    const sel = window.getSelection();
    const anchorEl =
      sel?.anchorNode?.nodeType === Node.ELEMENT_NODE
        ? sel.anchorNode.closest?.('.message[data-event-ref]')
        : sel?.anchorNode?.parentElement?.closest?.('.message[data-event-ref]');
    const focusEl =
      sel?.focusNode?.nodeType === Node.ELEMENT_NODE
        ? sel.focusNode.closest?.('.message[data-event-ref]')
        : sel?.focusNode?.parentElement?.closest?.('.message[data-event-ref]');
    return {
      collapsed: Boolean(sel?.isCollapsed),
      length: String(sel?.toString() || '').length,
      anchorRef: anchorEl?.dataset?.eventRef || null,
      focusRef: focusEl?.dataset?.eventRef || null,
      expectedStartRef: window.__l6PointerSelectionStartRef || null,
      startConnected: Boolean(window.__l6PointerSelectionStartElement?.isConnected)
    };
  })()`);
  record(
    'pointer_selection_anchor_starts_at_human_pointer_origin',
    pointerSelectionResult?.collapsed === false &&
      pointerSelectionResult?.length > 0 &&
      pointerSelectionResult?.anchorRef === pointerSelectionResult?.expectedStartRef &&
      pointerSelectionResult?.startConnected === true,
    { beforeRelease:pointerSelectionBeforeRelease, afterRelease:pointerSelectionResult }
  );

  await evalJs(cdp, session, `(() => { window.getSelection()?.removeAllRanges(); return true; })()`);
  await waitFor(cdp, session, `document.querySelectorAll('#timeline .message[data-event-ref]').length <= 128`, 'pointer selection release re-bounds DOM', 5_000);
  evidence.metrics.pointerSelectionStart = {
    setup:pointerSelectionSetup,
    during:pointerStartDuringPressure,
    after:pointerStartAfterPressure,
    endpoint:pointerSelectionEndpoint,
    beforeRelease:pointerSelectionBeforeRelease,
    result:pointerSelectionResult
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
  await evalJs(cdp, session, `document.querySelector('#jump-latest')?.click()`);
  await waitFor(cdp, session, `document.querySelector('#jump-latest')?.hidden === true`, 'jump latest after natural downward traversal');
  snap = await timelineSnapshot(cdp, session);
  record('jump_latest_recovers_seed_tail', snap.maxSequence === expectedATurns * 2 - 1 && snap.jumpHidden === true, snap);
  evidence.metrics.switchToBMs = await selectThread(cdp, session, args['thread-b'], expectedBTurns * 2 - 1, 'L6-B');
  let bSnap = await timelineSnapshot(cdp, session);
  record('thread_b_tail_is_independent', bSnap.maxSequence === expectedBTurns * 2 - 1, bSnap);
  const bLastText = await evalJs(cdp, session, `(() => Array.from(document.querySelectorAll('#timeline .message .bubble')).at(-1)?.innerText || '')()`);
  record('thread_b_content_is_independent', String(bLastText).includes('L6-B'), bLastText);
  evidence.metrics.threadBTimeline = bSnap;
  evidence.metrics.switchBackToAMs = await selectThread(cdp, session, args['thread-a'], expectedATurns * 2 - 1, 'L6-A');
  snap = await timelineSnapshot(cdp, session);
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

  // Continued Send after deep traversal + Jump Latest.
  await evalJs(cdp, session, `(() => {
    const draft=document.querySelector('#draft');
    draft.value='L6 second send after Jump Latest';
    draft.dispatchEvent(new Event('input',{bubbles:true}));
    document.querySelector('#compose-form').requestSubmit();
    return true;
  })()`);
  await waitFor(cdp, session, `Boolean(document.querySelector('#timeline .message.waiting'))`, 'second send starts', 10_000);
  await waitFor(cdp, session, `!document.querySelector('#timeline .message.waiting') && Array.from(document.querySelectorAll('#timeline .message-vex .text-presentation')).some(n => n.innerText.includes('L6 second answer'))`, 'second send completes', 20_000);
  const finalSnap = await timelineSnapshot(cdp, session);
  record('continued_send_after_jump_latest', finalSnap.maxSequence === expectedATurns * 2 + 3 && finalSnap.jumpHidden === true, finalSnap);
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