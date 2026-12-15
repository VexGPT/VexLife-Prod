import { JourneyHeld } from '../lib/evidence.mjs';
import { AppKeys, ProductRefs, VexLifeUi } from '../lib/vexlife-ui.mjs';

const EDGES = Object.freeze({
  fresh: ['ready-start-fresh-conversation', 'fresh-conversation-ready'],
  send: ['ready-send-new-message', 'active-completes', 'draining-settles'],
  stop: ['active-stop-requested', 'cancellation-wins'],
  stoppedOpenArchives: ['stopped-open-archives'],
  archivesSelect: ['archives-select-conversation'],
  switchReady: ['switch-loads-ready-conversation'],
  switchStopped: ['switch-loads-stopped-conversation'],
  stoppedSend: ['stopped-send-new-message', 'active-completes', 'draining-settles'],
});

export async function fetchJson(url, options = {}, timeoutMs = 10_000) {
  const controller = new AbortController();
  let timedOut = false;
  const timer = setTimeout(() => {
    timedOut = true;
    controller.abort();
  }, timeoutMs);
  try {
    const response = await fetch(url, { ...options, signal: controller.signal, cache: 'no-store' });
    const text = await response.text();
    if (!response.ok) throw new Error(`HTTP_${response.status}:${url}:${text.slice(0, 500)}`);
    return text.trim() ? JSON.parse(text) : {};
  } catch (error) {
    if (timedOut && error?.name === 'AbortError') {
      const timeout = new Error(`FETCH_TIMEOUT:${timeoutMs}:${url}`);
      timeout.code = 'FETCH_TIMEOUT';
      timeout.url = url;
      timeout.timeoutMs = timeoutMs;
      throw timeout;
    }
    throw error;
  } finally {
    clearTimeout(timer);
  }
}

async function currentWindow(origin) {
  return fetchJson(`${origin}/api/v1/conversation/window`, {
    headers: {
      accept: 'application/json',
      'x-vexlife-conversation-window-turn-limit': '32',
    },
  });
}

async function currentModels(origin, timeoutMs = 180_000) {
  return fetchJson(`${origin}/api/v1/models`, {
    headers: {
      accept: 'application/json',
    },
  }, timeoutMs);
}

async function currentConversationNavigation(origin) {
  return fetchJson(`${origin}/api/v1/conversation-navigation`, {
    headers: {
      accept: 'application/json',
    },
  });
}

export function classifyCleanupProjection({ projection, original, created }) {
  const conversations = Array.isArray(projection?.conversations) ? projection.conversations : [];
  const selectedExact =
    projection?.selectedThreadRef === original?.threadRef &&
    projection?.selectedChannelRef === original?.channelRef;
  const remainingRunOwned = (created ?? []).filter((address) =>
    conversations.some(
      (entry) =>
        entry?.threadRef === address?.threadRef &&
        entry?.channelRef === address?.channelRef,
    ),
  );
  return {
    selectedExact,
    remainingRunOwned,
    pass: selectedExact && remainingRunOwned.length === 0,
  };
}

export async function waitCleanupProjection({
  origin,
  original,
  created,
  timeoutMs = 30_000,
}) {
  const deadline = Date.now() + timeoutMs;
  let last = null;
  while (Date.now() < deadline) {
    const projection = await currentConversationNavigation(origin);
    const classified = classifyCleanupProjection({
      projection,
      original,
      created,
    });
    last = {
      projection,
      ...classified,
    };
    if (classified.pass) return last;
    await new Promise((resolve) => setTimeout(resolve, 125));
  }
  throw new Error(
    `CLEANUP_DID_NOT_CONVERGE:${JSON.stringify({
      selectedThreadRef: last?.projection?.selectedThreadRef ?? null,
      selectedChannelRef: last?.projection?.selectedChannelRef ?? null,
      expectedOriginal: original ?? null,
      remainingRunOwned: last?.remainingRunOwned ?? created ?? [],
    })}`,
  );
}

export function classifySendAdmissionState({ lifecycle, models, canonicalAdvanced = false }) {
  if (canonicalAdvanced) return 'COMPLETED';
  if (lifecycle?.waiting && lifecycle?.stopVisible && lifecycle?.stopEnabled) return 'ACTIVE';

  const pendingRetryable =
    Boolean(lifecycle?.pendingAttemptEventRef) &&
    lifecycle?.waiting === true &&
    lifecycle?.sendVisible === true &&
    lifecycle?.sendEnabled === true &&
    lifecycle?.stopVisible === false;

  if (!pendingRetryable) return 'WAIT';

  if (models?.switching) return 'WAIT_MODEL_SWITCH';
  if (models?.switchPending === true && models?.lastOutcome?.state === 'FAILED') {
    return 'HELD_MODEL_SWITCH';
  }
  if (models?.switchPending === true) return 'WAIT_MODEL_SWITCH';
  return 'RETRY_EXACT_PENDING';
}

async function waitSendAdmission({
  ui,
  origin,
  beforeHead,
  budgetMs = 180_000,
  maxExactRetries = 2,
}) {
  const deadline = Date.now() + budgetMs;
  const observations = [];
  let exactRetries = 0;
  let last = null;

  while (Date.now() < deadline) {
    const canonical = await currentWindow(origin);
    const messages = canonical.messages ?? [];
    const canonicalAdvanced =
      Boolean(canonical.currentConversationHeadSha256) &&
      canonical.currentConversationHeadSha256 !== beforeHead &&
      messages.at(-1)?.role === 'vex';

    const lifecycle = await ui.sendLifecycleSnapshot();
    let models = null;
    if (
      lifecycle?.pendingAttemptEventRef &&
      lifecycle?.waiting &&
      lifecycle?.sendVisible &&
      lifecycle?.sendEnabled &&
      !lifecycle?.stopVisible
    ) {
      const remainingBudgetMs = Math.max(1, deadline - Date.now());
      try {
        models = await currentModels(origin, remainingBudgetMs);
      } catch (error) {
        if (error?.code === 'FETCH_TIMEOUT') {
          throw new JourneyHeld(
            'HELD_MODELS_PROJECTION_PENDING_AT_RUN_BUDGET',
            JSON.stringify({
              pendingAttemptEventRef: lifecycle.pendingAttemptEventRef,
              lifecycle,
              fetch: {
                url: error.url ?? null,
                timeoutMs: error.timeoutMs ?? remainingBudgetMs,
              },
              observations,
            }),
          );
        }
        throw error;
      }
    }

    const state = classifySendAdmissionState({
      lifecycle,
      models,
      canonicalAdvanced,
    });

    const observation = {
      state,
      pendingAttemptEventRef: lifecycle?.pendingAttemptEventRef ?? null,
      waiting: Boolean(lifecycle?.waiting),
      sendVisible: Boolean(lifecycle?.sendVisible),
      stopVisible: Boolean(lifecycle?.stopVisible),
      switching: models?.switching
        ? {
            handle: models.switching.handle ?? null,
            phase: models.switching.phase ?? null,
            startedAt: models.switching.startedAt ?? null,
          }
        : null,
      switchPending: models?.switchPending ?? null,
      selectedHandle: models?.selectedHandle ?? null,
      servingHandle: models?.servingHandle ?? null,
      lastOutcome: models?.lastOutcome
        ? {
            controlRef: models.lastOutcome.controlRef ?? null,
            state: models.lastOutcome.state ?? null,
          }
        : null,
      exactRetries,
    };
    const encoded = JSON.stringify(observation);
    if (last !== encoded) {
      observations.push(observation);
      if (observations.length > 24) observations.shift();
      last = encoded;
    }

    if (state === 'COMPLETED') {
      return {
        state,
        canonical,
        live: await ui.timelineSnapshot(),
        exactRetries,
        observations,
      };
    }
    if (state === 'ACTIVE') {
      return {
        state,
        canonical: null,
        live: await ui.timelineSnapshot(),
        exactRetries,
        observations,
      };
    }
    if (state === 'HELD_MODEL_SWITCH') {
      throw new JourneyHeld(
        'HELD_MODEL_SWITCH_NOT_CURRENT',
        JSON.stringify({ models, lifecycle, observations }),
      );
    }
    if (state === 'RETRY_EXACT_PENDING') {
      if (exactRetries >= maxExactRetries) {
        throw new Error(
          `PENDING_SEND_NOT_ADMITTED_AFTER_MODEL_CURRENT:${JSON.stringify({
            lifecycle,
            models,
            observations,
          })}`
        );
      }
      await ui.retryPendingSend(lifecycle.pendingAttemptEventRef);
      exactRetries += 1;
      await new Promise((resolve) => setTimeout(resolve, 250));
      continue;
    }

    await new Promise((resolve) => setTimeout(resolve, 250));
  }

  const finalLifecycle = await ui.sendLifecycleSnapshot().catch(() => null);
  const finalModels = await currentModels(origin).catch(() => null);
  const state = classifySendAdmissionState({
    lifecycle: finalLifecycle,
    models: finalModels,
    canonicalAdvanced: false,
  });
  const detail = JSON.stringify({
    state,
    lifecycle: finalLifecycle,
    models: finalModels,
    exactRetries,
    observations,
  });

  if (state === 'WAIT_MODEL_SWITCH') {
    throw new JourneyHeld(
      'HELD_MODEL_SWITCH_STILL_PROGRESSING_AT_RUN_BUDGET',
      detail,
    );
  }
  throw new Error(`SEND_ADMISSION_DID_NOT_RESOLVE:${detail}`);
}

async function waitCanonicalAdvance(origin, beforeHead, timeoutMs = 180_000) {
  const deadline = Date.now() + timeoutMs;
  let last = null;
  while (Date.now() < deadline) {
    last = await currentWindow(origin);
    const messages = last.messages ?? [];
    if (last.currentConversationHeadSha256 && last.currentConversationHeadSha256 !== beforeHead && messages.at(-1)?.role === 'vex') return last;
    await new Promise((resolve) => setTimeout(resolve, 125));
  }
  throw new Error(`CANONICAL_HEAD_DID_NOT_ADVANCE:${beforeHead ?? 'null'}:${last?.currentConversationHeadSha256 ?? 'null'}`);
}

export async function settledSend({ ui, origin, text, admissionBudgetMs = 180_000, settleTimeoutMs = 180_000 }) {
  const before = await currentWindow(origin);
  await ui.submit(text);

  const admission = await waitSendAdmission({
    ui,
    origin,
    beforeHead: before.currentConversationHeadSha256,
    budgetMs: admissionBudgetMs,
  });

  const canonical =
    admission.canonical ??
    await waitCanonicalAdvance(origin, before.currentConversationHeadSha256, settleTimeoutMs);
  await ui.waitSettled(settleTimeoutMs);

  return {
    beforeHead: before.currentConversationHeadSha256 ?? null,
    afterHead: canonical.currentConversationHeadSha256,
    admissionState: admission.state,
    exactPendingRetries: admission.exactRetries,
    admissionObservations: admission.observations,
    live: admission.live,
    final: await ui.timelineSnapshot(),
    canonicalTail: canonical.messages?.at(-1) ?? null,
  };
}

async function ensureScrollable({ run, ui, origin }) {
  for (let attempt = 0; attempt < 3; attempt += 1) {
    const snapshot = await ui.timelineSnapshot();
    if (snapshot?.scrollHeight > snapshot?.clientHeight + 80) return snapshot;
    await run.step({
      ref: `read-ownership.seed-${attempt + 1}`,
      edgeRefs: EDGES.send,
      action: () => settledSend({
        ui,
        origin,
        text: 'Journey Walker visual-depth seed. Reply with 40 short numbered lines, one sentence per line, so the current Conversation has enough visible history to test reading-position ownership.',
      }),
    });
  }
  throw new JourneyHeld('HELD_TIMELINE_NOT_SCROLLABLE', JSON.stringify(await ui.timelineSnapshot()));
}

async function tryCancellation({ ui, origin, attempts = 3 }) {
  const outcomes = [];
  for (let attempt = 1; attempt <= attempts; attempt += 1) {
    const before = await currentWindow(origin);
    const failedBefore = await ui.failedAttemptCount();
    await ui.submit(`Journey Walker Stop pressure attempt ${attempt}. Produce a long response of at least 200 numbered short lines. Begin immediately and continue without summarizing.`);
    await ui.waitActive(45_000);
    const live = await ui.timelineSnapshot();
    const pendingHuman = await ui.driver.evaluate(`(() => Array.from(document.querySelectorAll('#timeline .message[data-event-ref^="presentation.pending."]')).at(-1)?.dataset.eventRef || null)()`);
    let stopClicked = true;
    try {
      await ui.click(ProductRefs.Stop);
    } catch (error) {
      if (!String(error?.message ?? '').startsWith('PRODUCT_CONTROL_NOT_CLICKABLE:')) throw error;
      stopClicked = false;
    }
    await ui.waitSettled(90_000);
    const after = await currentWindow(origin);
    const failedAfter = await ui.failedAttemptCount();
    const failedKeys = await ui.failedAttemptKeys();
    const cancellationWon = after.currentConversationHeadSha256 === before.currentConversationHeadSha256 && failedAfter === failedBefore + 1;
    outcomes.push({
      attempt,
      beforeHead: before.currentConversationHeadSha256 ?? null,
      afterHead: after.currentConversationHeadSha256 ?? null,
      failedBefore,
      failedAfter,
      failedKeys,
      pendingHuman,
      live,
      stopClicked,
      cancellationWon,
    });
    if (cancellationWon) return { won: true, outcomes, stoppedAttemptKey: failedKeys.at(-1) ?? null };
  }
  return { won: false, outcomes, stoppedAttemptKey: null };
}

export async function runPr767ConversationReliability({ run, driver, origin, cleanup = true }) {
  const ui = new VexLifeUi(driver);
  await ui.waitForRef(ProductRefs.AppSelector, 30_000);
  await ui.waitForRef(ProductRefs.ConversationSelection, 30_000);
  await ui.waitForRef(ProductRefs.ConversationStartNew, 30_000);
  await ui.waitForRef(ProductRefs.Send, 30_000);
  await ui.waitForRef(ProductRefs.Stop, 30_000);
  await ui.waitConversationNavigationReady(30_000);

  const original = await ui.conversationAddress();
  if (!original?.threadRef || !original?.channelRef) {
    throw new Error(`ORIGINAL_CONVERSATION_ADDRESS_MISSING:${JSON.stringify(original)}`);
  }
  const created = [];
  let a = null;
  let b = null;
  let stopWon = false;

  try {
    const freshA = await run.step({
      ref: 'conversation-a.start-fresh',
      edgeRefs: EDGES.fresh,
      action: () => ui.startFreshConversation(),
    });
    a = freshA.actionResult;
    created.push(a);

    await run.step({
      ref: 'conversation-a.ordinary-send',
      edgeRefs: EDGES.send,
      action: () => settledSend({
        ui,
        origin,
        text: 'Journey Walker ordinary Send. Reply with 20 short numbered lines. Keep each line concise and do not include private or external information.',
      }),
    });

    await ensureScrollable({ run, ui, origin });

    const freshB = await run.step({
      ref: 'conversation-b.start-fresh',
      edgeRefs: EDGES.fresh,
      action: () => ui.startFreshConversation(),
    });
    b = freshB.actionResult;
    created.push(b);

    await run.step({
      ref: 'conversation-a.return',
      edgeRefs: ['ready-select-conversation', 'switch-loads-ready-conversation'],
      action: async () => {
        await ui.selectConversation(a);
        return { selected: await ui.conversationAddress() };
      },
    });

    await run.step({
      ref: 'conversation-a.read-ownership',
      edgeRefs: EDGES.send,
      before: true,
      action: async () => {
        const moved = await ui.scrollAwayFromTail();
        if (!moved?.ok) throw new JourneyHeld('HELD_TIMELINE_NOT_SCROLLABLE', JSON.stringify(moved));
        const beforeAnchor = moved.snapshot?.firstVisible;
        if (!beforeAnchor?.eventRef) throw new Error(`READ_ANCHOR_MISSING:${JSON.stringify(moved)}`);
        const before = await currentWindow(origin);
        await ui.submit('Journey Walker read-ownership check. Reply with five short numbered lines.');
        await ui.waitActive(45_000);
        const during = await ui.timelineSnapshot();
        const duringAnchor = during?.firstVisible;
        const duringDelta = duringAnchor?.eventRef === beforeAnchor.eventRef ? Math.abs(Number(duringAnchor.offsetTop) - Number(beforeAnchor.offsetTop)) : Number.POSITIVE_INFINITY;
        if (duringAnchor?.eventRef !== beforeAnchor.eventRef || duringDelta > 2.5) {
          throw new Error(`READ_ANCHOR_MOVED_DURING_SEND:${JSON.stringify({beforeAnchor,duringAnchor,duringDelta})}`);
        }
        const canonical = await waitCanonicalAdvance(origin, before.currentConversationHeadSha256, 180_000);
        await ui.waitSettled(180_000);
        const after = await ui.timelineSnapshot();
        const afterAnchor = after?.firstVisible;
        const afterDelta = afterAnchor?.eventRef === beforeAnchor.eventRef ? Math.abs(Number(afterAnchor.offsetTop) - Number(beforeAnchor.offsetTop)) : Number.POSITIVE_INFINITY;
        if (afterAnchor?.eventRef !== beforeAnchor.eventRef || afterDelta > 2.5 || after?.jumpHidden !== false) {
          throw new Error(`READ_ANCHOR_MOVED_AFTER_COMPLETION:${JSON.stringify({beforeAnchor,afterAnchor,afterDelta,after})}`);
        }
        return { beforeAnchor, duringAnchor, duringDelta, afterAnchor, afterDelta, canonicalHead: canonical.currentConversationHeadSha256 };
      },
    });

    await run.step({
      ref: 'conversation-a.jump-latest',
      edgeRefs: [],
      action: async () => {
        await ui.jumpLatest();
        return ui.timelineSnapshot();
      },
    });

    const stopResult = await run.step({
      ref: 'conversation-a.stop-active-turn',
      edgeRefs: EDGES.stop,
      action: async () => {
        const result = await tryCancellation({ ui, origin, attempts: 3 });
        if (!result.won) throw new JourneyHeld('HELD_REAL_MODEL_TOO_FAST_FOR_CANCELLATION', JSON.stringify(result.outcomes));
        return result;
      },
    });
    stopWon = stopResult.status === 'PASS';

    if (stopWon) {
      await run.step({
        ref: 'archives.a-stopped-open',
        edgeRefs: EDGES.stoppedOpenArchives,
        action: async () => {
          await ui.selectApp(AppKeys.Archives);
          const count = await ui.failedAttemptCount();
          if (count !== 1) throw new Error(`A_STOPPED_CARD_COUNT:${count}`);
          return { failedAttempts: count };
        },
      });

      await run.step({
        ref: 'archives.a-to-b',
        edgeRefs: [...EDGES.archivesSelect, ...EDGES.switchReady],
        action: async () => {
          await ui.selectArchiveConversation(b);
          const count = await ui.failedAttemptCount();
          if (count !== 0) throw new Error(`B_LEAKED_A_STOPPED_PRESENTATION:${count}`);
          return { selected: await ui.conversationAddress(), failedAttempts: count };
        },
      });

      await run.step({
        ref: 'archives.b-to-a',
        edgeRefs: [...EDGES.archivesSelect, ...EDGES.switchStopped],
        action: async () => {
          await ui.selectArchiveConversation(a);
          const count = await ui.failedAttemptCount();
          if (count !== 1) throw new Error(`A_STOPPED_PRESENTATION_NOT_RESTORED:${count}`);
          return { selected: await ui.conversationAddress(), failedAttempts: count };
        },
      });

      await run.step({
        ref: 'conversation-a.post-stop-new-send',
        edgeRefs: EDGES.stoppedSend,
        action: async () => {
          await ui.selectApp(AppKeys.SourceTemplate);
          const oldKey = (await ui.failedAttemptKeys()).at(-1) ?? null;
          const result = await settledSend({
            ui,
            origin,
            text: 'Journey Walker post-Stop continuation. Reply with one concise sentence confirming this is a fresh turn.',
          });
          const remaining = await ui.failedAttemptCount();
          if (remaining !== 0) throw new Error(`STOPPED_PRESENTATION_NOT_CONSUMED:${remaining}`);
          return { ...result, priorStoppedAttemptKey: oldKey, failedAttemptsAfter: remaining };
        },
      });
    }

    await run.step({
      ref: 'settings.diagnostics-export',
      edgeRefs: [],
      action: async () => {
        await ui.selectApp(AppKeys.SourceTemplate);
        await ui.openSettings();
        const downloadPromise = driver.waitForDownload({
          predicate: (entry) => String(entry.suggestedFilename || '').endsWith('.zip'),
          timeoutMs: 45_000,
        });
        await ui.click(ProductRefs.DiagnosticsExport);
        const download = await downloadPromise;
        return { download };
      },
      observe: ({ download }) => run.evidence.recordDownload('settings.diagnostics-export', download),
    });

    await run.step({
      ref: 'vex-context.profile-export',
      edgeRefs: [],
      action: async () => {
        await ui.closeSettings();
        await ui.selectApp(AppKeys.VexContext);
        const downloadPromise = driver.waitForDownload({
          predicate: (entry) => String(entry.suggestedFilename || '').endsWith('.json'),
          timeoutMs: 45_000,
        });
        await ui.click(ProductRefs.ContextProfilePortability);
        const download = await downloadPromise;
        return { download };
      },
      observe: ({ download }) => run.evidence.recordDownload('vex-context.profile-export', download),
    });

    return {
      original,
      created,
      stopRoute: stopWon ? 'PASS' : 'HELD_REAL_MODEL_TOO_FAST_FOR_CANCELLATION',
    };
  } finally {
    if (cleanup && original?.threadRef) {
      let cleanupFailure = null;
      let cleanupProjection = null;
      try {
        await ui.closeSettings();
        await ui.selectApp(AppKeys.SourceTemplate);

        const current = await ui.conversationAddress();
        if (
          current?.threadRef !== original.threadRef ||
          current?.channelRef !== original.channelRef
        ) {
          await ui.selectConversation(original);
        }

        for (const address of [...created].reverse()) {
          if (
            !address?.threadRef ||
            !address?.channelRef ||
            (
              address.threadRef === original.threadRef &&
              address.channelRef === original.channelRef
            )
          ) {
            continue;
          }
          const navigation = await currentConversationNavigation(origin);
          const present = (navigation.conversations ?? []).some(
            (entry) =>
              entry?.threadRef === address.threadRef &&
              entry?.channelRef === address.channelRef,
          );
          if (!present) continue;
          await ui.retireConversation(address);
        }

        cleanupProjection = await waitCleanupProjection({
          origin,
          original,
          created,
        });
        await ui.selectApp(AppKeys.SourceTemplate);
      } catch (error) {
        cleanupFailure = error;
      }

      if (cleanupFailure) {
        let visual = null;
        try {
          visual = await run.evidence.capture(driver, {
            stepRef:'cleanup.restore-and-retire',
            phase:'ON_FAILURE',
            edgeRefs:[],
            details:{
              code:cleanupFailure.code ?? cleanupFailure.name ?? null,
              message:cleanupFailure.message ?? String(cleanupFailure),
            },
          });
        } catch {}
        run.evidence.record('cleanup.restore-and-retire', 'FAIL', {
          edgeRefs:[],
          phase:'ON_FAILURE',
          details:{
            code:cleanupFailure.code ?? cleanupFailure.name ?? null,
            message:cleanupFailure.message ?? String(cleanupFailure),
            original,
            created,
          },
          visual,
        });
        run.evidence.checkpoint('cleanup.restore-and-retire', 'FAIL', {
          code:cleanupFailure.code ?? cleanupFailure.name ?? null,
          message:cleanupFailure.message ?? String(cleanupFailure),
        });
      } else {
        run.evidence.record('cleanup.restore-and-retire', 'PASS', {
          edgeRefs:[],
          phase:'AFTER_RESULT',
          details:{
            original,
            created,
            selectedThreadRef: cleanupProjection?.projection?.selectedThreadRef ?? null,
            selectedChannelRef: cleanupProjection?.projection?.selectedChannelRef ?? null,
            remainingRunOwned: cleanupProjection?.remainingRunOwned ?? [],
          },
          visual:null,
        });
        run.evidence.checkpoint('cleanup.restore-and-retire', 'PASS', {
          selectedThreadRef: cleanupProjection?.projection?.selectedThreadRef ?? null,
          selectedChannelRef: cleanupProjection?.projection?.selectedChannelRef ?? null,
          remainingRunOwned: cleanupProjection?.remainingRunOwned ?? [],
        });
      }
    }
  }
}
