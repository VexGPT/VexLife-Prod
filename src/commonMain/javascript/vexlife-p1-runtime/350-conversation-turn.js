//! Owner: VexLifeConversationTurnFamily + send presentation convergence
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const conversationRenderIdentity = (conversation) => {
    if (!conversation) return 'NONE';
    const messages = conversation.messages ?? [];
    const first = messages[0] ?? null;
    const last = messages.length > 0 ? messages[messages.length - 1] : null;
    return [
      String(conversation.currentConversationHeadSha256 ?? 'NONE'),
      String(conversation.abandonedAttemptCount ?? 0),
      String(messages.length),
      String(first?.eventSha256 ?? 'NONE'),
      String(last?.eventSha256 ?? 'NONE')
    ].join(':');
  };

  const sendPresentationConvergence = Object.freeze({
    observing: 'OBSERVING',
    reconcileExact: 'RECONCILE_EXACT'
  });

  const projectSendPresentationConvergence = (
    projection = state.conversationTurn
  ) => {
    const pendingAttemptRef =
      String(state.pending?.idempotencyKey ?? '');
    const terminalAttemptRef =
      String(projection?.terminalAttemptRef ?? '');
    const ownerTerminalForExactSend =
      Boolean(pendingAttemptRef) &&
      terminalAttemptRef === pendingAttemptRef &&
      projection?.display?.primaryControlRef ===
        conversationTurn.control.send &&
      projection?.display?.active === false &&
      projection?.display?.cancelling === false;
    const exactSendUnresolved =
      state.sendInFlight &&
      Boolean(state.pending) &&
      state.sendTransportAdmitted &&
      !state.sendTerminalObserved;
    return ownerTerminalForExactSend && exactSendUnresolved
      ? sendPresentationConvergence.reconcileExact
      : sendPresentationConvergence.observing;
  };

  const applySendPresentationConvergence = (
    projection = state.conversationTurn
  ) => {
    const relationship =
      projectSendPresentationConvergence(
        projection
      );
    if (
      relationship ===
        sendPresentationConvergence.reconcileExact
    ) {
      const transport =
        state.sendTransportAbortController;
      if (
        transport &&
        !transport.signal.aborted
      ) {
        reportFact(
          'SEND_PRESENTATION_RECONCILIATION_REQUESTED',
          {
            reason:
              'TURN_OWNER_TERMINAL_SEND_TERMINAL_NOT_OBSERVED'
          }
        );
        transport.abort();
      }
    }
    return relationship;
  };

  const applyConversationTurnProjection = (projection) => {
    state.conversationTurn = projection;
    applySendPresentationConvergence(
      projection
    );
    renderComposer();
    return projection;
  };

  const loadConversationTurn = async () => {
    const response = await productFetch(service.conversationTurnPath, {
      headers: { accept: 'application/json' },
      cache: 'no-store'
    });
    return applyConversationTurnProjection(
      await readJson(response)
    );
  };

  const observeConversationTurn = async () => {
    for (;;) {
      try {
        const response =
          await productFetch(service.conversationTurnEventsPath, {
            headers: { accept: 'text/event-stream' },
            cache: 'no-store'
          });
        if (!response.ok) {
          await readJson(response);
          throw new Error(
            workspaceText('workspace.status.local-service-not-ready')
          );
        }
        await readEventStream(response, (projection) => {
          applyConversationTurnProjection(projection);
          return false;
        });
      } catch {
        // StateFlow retains current owner truth. Reconnect only the presentation
        // subscriber; the next subscription immediately receives the latest State.
      }
      await new Promise((resolve) => window.setTimeout(resolve, 250));
    }
  };

  // Presentation-local ordering only. Attachment Draft meaning remains in its Family/runtime.
  let attachmentDraftStreamSequence = 0;

  const applyAttachmentDraftProjection = (projection, renderNow = true) => {
    state.attachmentDraft = projection;
    if (renderNow) renderComposer();
    return projection;
  };

  const applyAttachmentDraftSnapshot = (
    projection,
    observedSequence,
    renderNow = true
  ) => {
    if (attachmentDraftStreamSequence !== observedSequence) return projection;
    return applyAttachmentDraftProjection(projection, renderNow);
  };

