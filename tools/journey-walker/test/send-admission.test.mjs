import test from 'node:test';
import assert from 'node:assert/strict';
import { classifySendAdmissionState, fetchJson } from '../walks/pr767-conversation-reliability.mjs';

const active = {
  waiting: true,
  stopVisible: true,
  stopEnabled: true,
  sendVisible: false,
  sendEnabled: false,
  pendingAttemptEventRef: 'presentation.pending.send.1',
};

const pending = {
  waiting: true,
  stopVisible: false,
  stopEnabled: false,
  sendVisible: true,
  sendEnabled: true,
  pendingAttemptEventRef: 'presentation.pending.send.1',
};

test('canonical completion wins even if active presentation was too brief to observe', () => {
  assert.equal(
    classifySendAdmissionState({
      lifecycle: pending,
      models: null,
      canonicalAdvanced: true,
    }),
    'COMPLETED',
  );
});

test('Stop-enabled waiting presentation is one admitted active turn', () => {
  assert.equal(
    classifySendAdmissionState({
      lifecycle: active,
      models: null,
    }),
    'ACTIVE',
  );
});

test('exact pending Send waits on Models-owned local switch progress', () => {
  assert.equal(
    classifySendAdmissionState({
      lifecycle: pending,
      models: {
        switching: {
          handle: 'model.heretic-4b',
          phase: 'SWITCHING_RUNTIME',
        },
        switchPending: true,
      },
    }),
    'WAIT_MODEL_SWITCH',
  );
});

test('failed Models switch is a typed hold, not a blind exact retry', () => {
  assert.equal(
    classifySendAdmissionState({
      lifecycle: pending,
      models: {
        switching: null,
        switchPending: true,
        lastOutcome: {
          controlRef: 'USE',
          state: 'FAILED',
        },
      },
    }),
    'HELD_MODEL_SWITCH',
  );
});

test('once Models is current, the existing pending Product Send is retried exactly', () => {
  assert.equal(
    classifySendAdmissionState({
      lifecycle: pending,
      models: {
        switching: null,
        switchPending: false,
        selectedHandle: 'Heretic 4B Distill',
        servingHandle: 'Heretic 4B Distill',
      },
    }),
    'RETRY_EXACT_PENDING',
  );
});

test('no pending Product identity means keep observing rather than inventing a retry', () => {
  assert.equal(
    classifySendAdmissionState({
      lifecycle: {
        waiting: false,
        stopVisible: false,
        stopEnabled: false,
        sendVisible: true,
        sendEnabled: true,
        pendingAttemptEventRef: null,
      },
      models: null,
    }),
    'WAIT',
  );
});

// [VXG RealForever]


test('bounded Models observation reports a typed fetch timeout instead of raw AbortError', async () => {
  const priorFetch = globalThis.fetch;
  globalThis.fetch = async (_url, init = {}) =>
    new Promise((_resolve, reject) => {
      const abort = () => {
        const error = new Error('aborted');
        error.name = 'AbortError';
        reject(error);
      };
      if (init.signal?.aborted) {
        abort();
        return;
      }
      init.signal?.addEventListener('abort', abort, { once: true });
    });

  try {
    await assert.rejects(
      () => fetchJson('http://127.0.0.1:18210/api/v1/models', {}, 5),
      (error) => {
        assert.equal(error.code, 'FETCH_TIMEOUT');
        assert.equal(error.timeoutMs, 5);
        assert.equal(error.url, 'http://127.0.0.1:18210/api/v1/models');
        assert.match(error.message, /^FETCH_TIMEOUT:5:/u);
        return true;
      },
    );
  } finally {
    globalThis.fetch = priorFetch;
  }
});
