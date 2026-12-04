import test from 'node:test';
import assert from 'node:assert/strict';
import { classifySendAdmissionState } from '../walks/pr767-conversation-reliability.mjs';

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
