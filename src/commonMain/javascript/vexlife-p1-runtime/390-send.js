//! Owner: Context load + canonical Send
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const loadContext = async () => {
    const response = await productFetch(service.contextPath, { headers: { accept: 'application/json' }, cache: 'no-store' });
    state.context = await readJson(response);
    renderSettings();
    renderVexContext();
    if (state.context?.state === service.contextHeldUnsupportedState) {
      const schema = String(
        state.context.durablePromptReceiptSchema ??
          workspaceText('workspace.label.resources-unknown-value')
      );
      notify(
        workspaceText('workspace.status.context-unsupported-detail')
          .replace('{schema}', schema)
      );
    }
    return state.context;
  };

  const completeCanonicalSend = async (
    result,
    streamed,
    preservedProcess = null,
    conversationKey = selectedConversationAddressKey()
  ) => {
    if (streamed) followStreamSpeech(true);
    // A terminal result is known, but browser Send custody is not released yet. Keep
    // sendInFlight true until canonical projections are refreshed and the exact pending
    // identity is retired; otherwise the composer can expose a second/retry Send during
    // reconciliation.
    state.sendTransportAbortController = null;
    state.sendTransportAdmitted = false;
    state.sendTerminalObserved = false;
    root.dataset.vexLastContextPath = String(result.contextPath ?? '');
    root.dataset.vexLastPromptReceiptRef = String(result.promptContext?.receiptRef ?? '');
    root.dataset.vexLastBrowserContextRef = String(result.promptContext?.browserContextRef ?? '');
    const responseKey = String(result.responseMessageRef ?? '');
    const preservedProcessWasVisible =
      Array.isArray(preservedProcess) &&
      preservedProcess.length > 0 &&
      state.liveProcessExpanded;
    const completedProcess =
      Array.isArray(preservedProcess)
        ? preservedProcess
        : state.liveProcessEntries.length
          ? (freezeLiveProcess(), snapshotLiveProcess())
          : [];
    if (responseKey && completedProcess.length) {
      state.processEntriesByResponse.set(responseKey, completedProcess);
      if (
        preservedProcessWasVisible ||
        (state.liveProcessManuallyToggled && state.liveProcessExpanded)
      ) {
        // Exact reconciliation must not hide process/reasoning the person was already
        // looking at merely because recovered durable truth cannot contain ephemeral raw
        // reasoning. Preserve the browser-visible expansion state across the rejoin.
        state.expandedThoughts.add(responseKey);
      }
    } else if (responseKey) {
      state.processEntriesByResponse.delete(responseKey);
    }
    if (responseKey && Array.isArray(result.providerRequests) && result.providerRequests.length > 0) {
      state.providerRequestsByResponse.set(responseKey, result.providerRequests);
    } else if (responseKey) {
      state.providerRequestsByResponse.delete(responseKey);
    }
    const reasoning = result.humanReasoning;
    if (
      reasoning?.state === 'PRESENT_EPHEMERAL' &&
      typeof reasoning.text === 'string' &&
      reasoning.text.length > 0
    ) {
      state.humanReasoningByResponse.set(responseKey, reasoning.text);
    } else if (result.responseMessageRef) {
      state.humanReasoningByResponse.delete(responseKey);
      if (!state.processEntriesByResponse.has(responseKey)) state.expandedThoughts.delete(responseKey);
    }
    if (Array.isArray(result.capabilityUses) && result.capabilityUses.length > 0) {
      state.reachesByResponse.set(String(result.responseMessageRef ?? ''), result.capabilityUses);
    }
    if (
      responseKey &&
      state.contextProcessRetention === 'PREVIOUS_TURN'
    ) {
      for (const key of Array.from(state.humanReasoningByResponse.keys())) {
        if (!key.startsWith('private.') && key !== responseKey) state.humanReasoningByResponse.delete(key);
      }
      for (const key of Array.from(state.providerRequestsByResponse.keys())) {
        if (key !== responseKey) state.providerRequestsByResponse.delete(key);
      }
      for (const key of Array.from(state.processEntriesByResponse.keys())) {
        if (key !== responseKey) state.processEntriesByResponse.delete(key);
      }
      for (const key of Array.from(state.reachesByResponse.keys())) {
        if (key !== responseKey) state.reachesByResponse.delete(key);
      }
    }
    state.liveReaches = [];

    // A terminal failed/stopped Send is browser-session presentation only. Once a later
    // canonical Send completes durably, that durable Conversation tail becomes current
    // and the prior session-only failure card must not be appended after it again.
    state.failedAttemptsByConversation.delete(conversationKey);

    // Canonical Conversation/Context own completion. Streaming presentation is only a
    // projection, so refresh from those durable owners before retiring the pending Send.
    try {
      await Promise.all([
        loadConversation(false),
        loadConversationTurn(),
        loadAttachmentDraft(false),
        loadContext()
      ]);
    } catch (projectionError) {
      notify(
        workspaceText('workspace.status.context-refresh-failed')
          .replace(
            '{detail}',
            projectionError instanceof Error
              ? projectionError.message
              : workspaceText('workspace.status.context-unavailable-build')
          )
      );
    }

    // The person owns their reading coordinate across the whole completion manifestation.
    // renderTimeline() already preserves the exact anchor across its own DOM rebuild, but the root
    // render continues through composer/layout manifestation afterward. Capture the latest current
    // anchor once here and reassert it after the whole root render so presentation geometry cannot
    // silently reinterpret completion as "follow latest".
    const completionReadAnchor =
      state.timelineFollowTail
        ? null
        : captureTimelineAnchor();

    state.sendTerminalObserved = false;
    state.pending = null;
    clearLiveProcessState();
    state.sendInFlight = false;
    state.sendCancelInFlight = false;
    state.sendCancelRequested = false;
    recycleConversationDom(completionReadAnchor);
    setCompanionStatus(
      'Ready',
      workspaceText('workspace.status.companion-ready'),
      servingModelLabel() || result.model || ''
    );
    render();
    if (completionReadAnchor?.eventRef) {
      restoreTimelineAnchor(completionReadAnchor);
    }
  };

  const reconcileSendOutcome = async (pending) => {
    // Re-present the exact same idempotency key through the non-streaming contract.
    // The turn owner either returns an already-completed durable result, reports the
    // already-failed attempt, or performs the originally intended Send if the first
    // transport never reached it. It must never create a second model call for one
    // already-completed/failed attempt.
    const response = await effectFetch(service.sendPath, {
      method: 'POST',
      headers: { accept: 'application/json', 'content-type': 'application/json' },
      body: JSON.stringify(pending)
    });
    return readJson(response);
  };

  const cancelSend = async () => {
    const display = state.conversationTurn?.display ?? null;
    const attemptRef = display?.targetAttemptRef ?? null;
    if (
      state.sendCancelInFlight ||
      display?.primaryControlRef !== conversationTurn.control.stop ||
      !attemptRef
    ) return;

    state.sendCancelInFlight = true;
    setCompanionStatus(
      'Checking',
      resolveText(display.status),
      servingModelLabel() || ''
    );
    renderComposer();
    try {
      const response = await effectFetch(service.cancelPath, {
        method: 'POST',
        headers: { accept: 'application/json', 'content-type': 'application/json' },
        body: JSON.stringify({ attemptRef })
      });
      const result = await readJson(response);
      state.conversationTurn = result.turn ?? state.conversationTurn;
      if (result.outcome === conversationTurn.outcome.realized) {
        state.sendCancelRequested = true;
      }
      notify(
        result.outcome === conversationTurn.outcome.realized
          ? resolveText(result.turn?.display?.status)
          : workspaceText('workspace.status.conversation-cancel-not-active')
      );
    } catch (error) {
      notify(
        error instanceof Error
          ? error.message
          : workspaceText('workspace.status.conversation-cancel-unavailable')
      );
    } finally {
      state.sendCancelInFlight = false;
      renderComposer();
    }
  };

  const send = async (newAttemptSeed = null) => {
    if (isPrivate()) {
      await sendPrivate();
      return;
    }
    if (state.sendInFlight) return;
    if (state.attachmentUploads.size > 0) return;
    if (state.attachmentDraft?.display?.requestResourcesReady === false) return;

    const retryingExactAttempt = state.pending !== null && newAttemptSeed === null;
    const content =
      newAttemptSeed
        ? String(newAttemptSeed.content ?? '').trim()
        : retryingExactAttempt
          ? state.pending.content
          : ui.draft.value.trim();
    if (!content) return;

    const sendConversationKey = selectedConversationAddressKey();
    const pending =
      newAttemptSeed
        ? Object.freeze({
            idempotencyKey: 'send.' + crypto.randomUUID().toLowerCase(),
            content,
            browserContext: newAttemptSeed.browserContext ?? null
          })
        : state.pending ?? Object.freeze({
            idempotencyKey: 'send.' + crypto.randomUUID().toLowerCase(),
            content,
            browserContext: state.includePage ? state.browserContext : null
          });
    state.pending = pending;
    state.sendInFlight = true;
    const transportAbortController = new AbortController();
    state.sendTransportAbortController = transportAbortController;
    state.sendTransportAdmitted = false;
    state.sendTerminalObserved = false;
    state.sendCancelInFlight = false;
    state.sendCancelRequested = false;
    if (!retryingExactAttempt) {
      // A genuinely new Send owns a new live process slot. Reconciliation of the same
      // pending idempotency key must preserve the process already observed for it.
      state.liveReaches = [];
      state.liveProcessEntries = [];
      state.liveProcessExpanded = true;
      state.liveProcessManuallyToggled = false;
      resetLiveProcessViewports();
    }
    state.streamPhase = 'CheckingRuntime';
    state.streamedContent = '';
    state.streamedReasoning = '';
    // Speech and the visual process projection intentionally share only these raw
    // stream accumulators/events; neither presentation consumer owns the other.
    speech.stream = { reply: 0, thought: 0 };
    if (speech.settings.enabled) audioContext();
    if (!retryingExactAttempt && newAttemptSeed === null) {
      ui.draft.value = '';
      sizeDraft();
    }
    setCompanionStatus(
      'Checking',
      retryingExactAttempt
        ? workspaceText('workspace.status.companion-retrying-exact')
        : newAttemptSeed
          ? workspaceText('workspace.status.companion-trying-again')
          : workspaceText('workspace.status.companion-checking'),
      ''
    );
    render();

    if (!retryingExactAttempt) {
      void observeCompanionSafetyNotice(
        pending.idempotencyKey,
        pending.content
      ).catch(() => {});
    }

    try {
      const response = await effectFetch(service.sendPath, {
        method: 'POST',
        headers: { accept: 'text/event-stream', 'content-type': 'application/json' },
        body: JSON.stringify(pending),
        signal: transportAbortController.signal
      });
      const responseContentType =
        String(response.headers.get('content-type') ?? '')
          .toLowerCase();
      state.sendTransportAdmitted =
        response.ok &&
        responseContentType.includes('text/event-stream');
      applySendPresentationConvergence();

      // ConversationTurn State is observed through the service StateFlow subscription.
      // This Send stream owns only progress + terminal result presentation.
      let result = null;
      await readEventStream(response, (event) => {
        if (event?.type === 'PHASE') {
          state.streamPhase = String(event.phase ?? '');
          if (state.streamPhase === 'CheckingRuntime') {
            setCompanionStatus('Checking', workspaceText('workspace.status.companion-checking'), '');
          } else if (state.streamPhase === 'Reconnecting') {
            setCompanionStatus('Checking', workspaceText('workspace.status.companion-reconnecting'), '');
          } else if (state.streamPhase === 'Generating') {
            setCompanionStatus('Checking', workspaceText('workspace.status.companion-thinking'), '');
          }
          updateLiveTurn();
          return;
        }
        if (event?.type === 'REASONING_DELTA' && typeof event.delta === 'string') {
          state.streamPhase = 'Reasoning';
          state.streamedReasoning += event.delta;
          appendProcessReasoning(event.delta);
          setCompanionStatus('Checking', workspaceText('workspace.status.companion-thinking'), '');
          updateLiveTurn();
          // Kokoro consumes the raw aggregate above, never the visual containers.
          followStreamSpeech(false);
          return;
        }
        if (event?.type === 'REACH' && event.reach) {
          // A request Vex made (state absent) or what came back (state present). The
          // returned event settles the newest open request of the same handle/action.
          const use = event.reach;
          let settled = false;
          if (use.state) {
            for (let index = state.liveReaches.length - 1; index >= 0; index -= 1) {
              const open = state.liveReaches[index];
              if (!open.state && open.handle === use.handle && open.action === use.action) {
                state.liveReaches[index] = use;
                settled = true;
                break;
              }
            }
          }
          if (!settled) state.liveReaches.push(use);
          projectProcessReach(use);
          setCompanionStatus('Checking', reachText(use), '');
          updateLiveTurn();
          return;
        }
        if (event?.type === 'CONTENT_DELTA' && typeof event.delta === 'string') {
          state.streamPhase = 'Responding';
          state.streamedContent += event.delta;
          freezeActiveProcessThought();
          if (!state.liveProcessManuallyToggled) state.liveProcessExpanded = false;
          setCompanionStatus('Checking', workspaceText('workspace.status.companion-responding'), '');
          updateLiveTurn();
          // Final-answer speech remains on the same raw stream as T004.
          followStreamSpeech(false);
          return;
        }
        if (event?.type === 'FAILED') {
          state.sendTerminalObserved = true;
          const failure = event.error ?? {};
          const error = new Error(String(failure.message ?? workspaceText('workspace.status.conversation-turn-failed')));
          error.vexStatus = 409;
          error.vexResponse = failure;
          throw error;
        }
        if (event?.type === 'COMPLETED') {
          state.sendTerminalObserved = true;
          result = event.response ?? null;
          // COMPLETED is the terminal Product projection. Do not keep browser Send
          // custody waiting for a later [DONE] frame or socket EOF.
          return true;
        }
        return false;
      });
      if (!result) throw new Error(workspaceText('workspace.status.conversation-stream-ended'));
      await completeCanonicalSend(result, true, null, sendConversationKey);
    } catch (error) {
      // Preserve what the human already saw until the canonical turn owner returns
      // terminal truth. Presentation transport is not authority to erase process state.
      freezeLiveProcess();
      const interruptedProcess = snapshotLiveProcess();

      let terminalError = error;
      let status = Number(error?.vexStatus ?? 0);
      let retryAllowed = error?.vexResponse?.retrySameSendAttemptAllowed;
      let retireAttempt = status === 400 || retryAllowed === false;

      if (!retireAttempt) {
        setCompanionStatus('Checking', workspaceText('workspace.status.companion-reconciling'), '');
        render();
        try {
          const reconciled = await reconcileSendOutcome(pending);
          await completeCanonicalSend(
            reconciled,
            false,
            interruptedProcess,
            sendConversationKey
          );
          return;
        } catch (reconciliationError) {
          terminalError = reconciliationError;
          status = Number(reconciliationError?.vexStatus ?? 0);
          retryAllowed = reconciliationError?.vexResponse?.retrySameSendAttemptAllowed;
          retireAttempt = status === 400 || retryAllowed === false;
        }
      }

      state.sendInFlight = false;
      state.sendTransportAbortController = null;
      state.sendTransportAdmitted = false;
      state.sendTerminalObserved = false;
      state.sendCancelInFlight = false;
      await Promise.all([
        loadConversationTurn().catch(() => {}),
        loadAttachmentDraft(false).catch(() => {})
      ]);
      const cancelledByPerson = state.sendCancelRequested;
      state.sendCancelRequested = false;
      if (retireAttempt) {
        const failure = terminalError?.vexResponse ?? {};
        const failedAttempts =
          state.failedAttemptsByConversation.get(sendConversationKey) ?? [];
        failedAttempts.push({
          idempotencyKey: pending.idempotencyKey,
          content: pending.content,
          browserContext: pending.browserContext ?? null,
          failureCode: String(failure.code ?? terminalError?.name ?? 'TURN_FAILED'),
          exactNextSafeRoute: failure.exactNextSafeRoute ?? null,
          processEntries: interruptedProcess,
          cancelledByPerson
        });
        state.failedAttemptsByConversation.set(
          sendConversationKey,
          failedAttempts
        );
        if (cancelledByPerson && !ui.draft.value.trim()) {
          ui.draft.value = pending.content;
        }
        state.pending = null;
        clearLiveProcessState();
        setCompanionStatus(
          cancelledByPerson ? 'Ready' : 'Unavailable',
          cancelledByPerson
            ? workspaceText('workspace.status.conversation-stopped')
            : workspaceText('workspace.status.companion-send-failed'),
          servingModelLabel() || ''
        );
      } else {
        // Outcome is still unresolved: keep the same idempotency key and the process the
        // human watched. A later exact retry/reconciliation must not look like a new Send.
        state.pending = pending;
        state.streamPhase = 'Reconnecting';
        setCompanionStatus('Unavailable', workspaceText('workspace.status.companion-send-unresolved'), '');
        reportFact(
          'SEND_OUTCOME_UNRESOLVED_SHOWN',
          { reason: terminalError instanceof Error ? terminalError.name : 'unknown' }
        );
      }

      sizeDraft();
      render();
      notify(
        cancelledByPerson
          ? workspaceText('workspace.description.conversation-stopped')
          : terminalError instanceof Error
            ? terminalError.message
            : workspaceText('workspace.status.companion-send-failed')
      );
    }
  };

