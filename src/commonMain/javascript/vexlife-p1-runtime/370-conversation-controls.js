//! Owner: Conversation Navigation, Title, Retirement, Historical Reach controls
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const applyConversationNavigationProjection = (
    sourceRef,
    projection,
    renderNow = true
  ) => {
    state.conversationNavigation = projection;
    const observation =
      conversationNavigationConvergenceRelay.acceptCurrent(sourceRef);
    const pendingRetirement =
      state.conversationRetirementPending;
    if (
      pendingRetirement &&
      !(projection?.conversations ?? []).some(
        (entry) =>
          String(entry?.threadRef ?? '') ===
            String(pendingRetirement.threadRef ?? '') &&
          String(entry?.channelRef ?? '') ===
            String(pendingRetirement.channelRef ?? '')
      )
    ) {
      state.conversationRetirementPending = null;
      notify(workspaceText('workspace.status.conversation-deleted'));
    }
    if (renderNow) {
      renderCompanionHead();
      if (
        state.app === apps.archives &&
        observation.meaningChanged
      ) {
        renderArchives();
      }
    }
    return observation;
  };

  const observeConversationNavigationEvents = async () => {
    for (;;) {
      try {
        const response = await productFetch(
          service.conversationNavigationEventsPath,
          {
            headers: { accept: 'text/event-stream' },
            cache: 'no-store'
          }
        );
        if (!response.ok) {
          await readJson(response);
          throw new Error(workspaceText('workspace.status.local-service-not-ready'));
        }
        await readEventStream(response, (projection) => {
          const observation =
            applyConversationNavigationProjection(
              'PRODUCT_EVENT',
              projection
            );
          if (
            observation.changedDimensions.includes('selection') &&
            state.conversationNavigation?.state === 'CURRENT' &&
            !state.pending &&
            !state.sendInFlight &&
            !state.conversationTurn?.display?.active
          ) {
            void refreshSelectedConversation().catch(() => {});
          }
          return false;
        });
      } catch {
        // Navigation owners retain current projection. Reconnect this subscriber;
        // do not rediscover selection/title/reach on the 2.5-second timer.
      }
      await new Promise((resolve) => window.setTimeout(resolve, 250));
    }
  };

  const observeConversationNavigation = async (renderNow = true) => {
    const observation =
      await conversationNavigationConvergenceRelay.observe(
        'PRODUCT_GET',
        async () => {
          const response = await productFetch(
            service.conversationNavigationPath,
            {
              headers: { accept: 'application/json' },
              cache: 'no-store'
            }
          );
          state.conversationNavigation = await readJson(response);
        }
      );
    if (renderNow) {
      renderCompanionHead();
      if (
        state.app === apps.archives &&
        observation.meaningChanged
      ) {
        renderArchives();
      }
    }
    return observation;
  };

  const loadConversationNavigation = async (renderNow = true) => {
    const observation =
      await observeConversationNavigation(renderNow);
    if (observation.state === 'UNAVAILABLE') {
      throw observation.error;
    }
    return observation;
  };

  const refreshSelectedConversation = async () => {
    resetConversationWindow();
    const projectionResults =
      await Promise.allSettled([
        loadConversation(false),
        loadContext(),
        loadMemory()
      ]);
    await loadConversationTurn().catch(() => {});
    state.timelineFollowTail = true;
    renderCompanionHead();
    renderTimeline();
    renderComposer();
    renderVexContext();
    if (state.app === apps.archives) renderArchives();

    const projectionFailure =
      projectionResults.find((result) => result.status === 'rejected');
    if (projectionFailure) throw projectionFailure.reason;
  };

  const applyConversationNavigationControl = async (body, reconciliationAttempt = 0, reconciliationPriorStatus = null, reconciliationProjectionUnavailable = false) => {
    if (
      state.conversationNavigationInFlight ||
      state.sendInFlight ||
      state.conversationTurn?.display?.active ||
      state.privateInFlight ||
      state.vexLabsInFlight ||
      isPrivate() ||
      isVexLabs()
    ) {
      renderCompanionHead();
      return;
    }

    const startingFresh =
      body?.controlRef === {{kotlin:jsString(vexlife.conversation.VexLifeConversationNavigationFamily.ControlStartNewFresh)}};
    const priorCompanionStatus =
      reconciliationPriorStatus ?? companionStatusSnapshot();
    const pendingStatusText =
      workspaceText(
        startingFresh
          ? 'workspace.status.conversation-starting'
          : 'workspace.status.conversation-switching'
      );
    state.conversationNavigationInFlight = true;
    state.conversationNavigationPendingKind = startingFresh ? 'start' : 'switch';
    state.conversationNavigationPendingThreadRef =
      startingFresh ? null : String(body?.threadRef ?? '');
    setCompanionStatus(
      'Checking',
      pendingStatusText,
      servingModelLabel() || ui.companionStatusModel.textContent
    );
    renderCompanionHead();
    if (state.app === apps.archives) renderArchives();
    let navigationCompleted = false;
    let reconciliationNeeded = false;
    let projectionRefreshFailed = false;
    let projectionUnavailable =
      reconciliationProjectionUnavailable;
    try {
      const response = await effectFetch(
        service.conversationNavigationControlPath,
        {
          method: 'POST',
          headers: { accept: 'application/json', 'content-type': 'application/json' },
          body: JSON.stringify(body)
        }
      );
      const result = await readJson(response);
      if (result.navigation) {
        state.conversationNavigation = result.navigation;
        conversationNavigationConvergenceRelay.acceptCurrent(
          'NAVIGATION_CONTROL_RESPONSE'
        );
      }
      if (startingFresh) {
        state.freshConversationAddressKey = selectedConversationAddressKey();
      }

      // The Product effect is complete once its authoritative Navigation projection
      // returns. Downstream Conversation/Context/Memory refresh belongs to presentation
      // currentness and must never cause the Navigation Control to replay.
      navigationCompleted = true;
      try {
        await refreshSelectedConversation();
      } catch (projectionError) {
        projectionRefreshFailed = true;
        setCompanionStatus(
          'Unavailable',
          workspaceText('workspace.status.companion-unavailable'),
          servingModelLabel() || ui.companionStatusModel.textContent
        );
        notify(
          projectionError instanceof Error
            ? projectionError.message
            : workspaceText('workspace.status.local-service-not-ready')
        );
      }
    } catch (error) {
      const code = String(error?.vexResponse?.code ?? '');
      const outcomeUnresolved =
        !code ||
        code === 'CONVERSATION_NAVIGATION_NOT_LAWFUL_NOW';

      // Product Navigation is authoritative even when this control response is lost.
      // Re-observe it before deciding what the browser may continue to present.
      const navigationObservation =
        await observeConversationNavigation(false);
      if (navigationObservation.state === 'UNAVAILABLE') {
        projectionUnavailable = true;
        setCompanionStatus(
          'Unavailable',
          workspaceText('workspace.status.companion-unavailable'),
          servingModelLabel() || ui.companionStatusModel.textContent
        );
        notify(
          navigationObservation.error instanceof Error
            ? navigationObservation.error.message
            : workspaceText('workspace.status.local-service-not-ready')
        );
      } else {
        projectionUnavailable = false;
      }
      if (
        navigationObservation.changedDimensions.includes('selection')
      ) {
        try {
          await refreshSelectedConversation();
          projectionUnavailable = false;
        } catch (projectionError) {
          projectionUnavailable = true;
          setCompanionStatus(
            'Unavailable',
            workspaceText('workspace.status.companion-unavailable'),
            servingModelLabel() || ui.companionStatusModel.textContent
          );
          notify(
            projectionError instanceof Error
              ? projectionError.message
              : workspaceText('workspace.status.local-service-not-ready')
          );
        }
      }

      if (
        outcomeUnresolved &&
        reconciliationAttempt === 0
      ) {
        // Both SELECT and START_NEW_FRESH are safe to re-drive with the exact same
        // control identity: Select is idempotent and Start New is deterministic from
        // requestRef. Keep this bounded so the browser never becomes a lifecycle owner.
        reconciliationNeeded = true;
      } else {
        renderCompanionHead();
        notify(
          error instanceof Error
            ? error.message
            : workspaceText('workspace.status.local-service-not-ready')
        );
      }
    } finally {
      state.conversationNavigationInFlight = false;
      state.conversationNavigationPendingKind = null;
      state.conversationNavigationPendingThreadRef = null;
      if (
        navigationCompleted &&
        !projectionRefreshFailed &&
        !state.sendInFlight &&
        !state.conversationTurn?.display?.active
      ) {
        setCompanionStatus(
          'Ready',
          workspaceText('workspace.status.conversation-ready'),
          servingModelLabel() || ui.companionStatusModel.textContent
        );
      } else if (
        !navigationCompleted &&
        !reconciliationNeeded &&
        !projectionUnavailable
      ) {
        restoreCompanionStatusIfPending(
          priorCompanionStatus,
          pendingStatusText
        );
      }
      renderCompanionHead();
      if (state.app === apps.archives) renderArchives();
    }

    if (reconciliationNeeded) {
      return applyConversationNavigationControl(
        body,
        1,
        priorCompanionStatus,
        projectionUnavailable
      );
    }
    return navigationCompleted;
  };

  const applyConversationTitleControl = async (entry, controlRef, title) => {
    if (
      state.conversationTitleRequestInFlight ||
      state.conversationNavigationInFlight ||
      state.conversationRetirementRequestInFlight ||
      state.sendInFlight ||
      state.conversationTurn?.display?.active ||
      state.privateInFlight ||
      state.vexLabsInFlight
    ) {
      if (state.app === apps.archives) renderArchives();
      return;
    }
    const priorCompanionStatus = companionStatusSnapshot();
    const pendingStatusText =
      workspaceText('workspace.status.conversation-title-updating');
    const titleDimensionRef =
      conversationTitleDimensionRef(
        entry?.threadRef,
        entry?.channelRef
      );
    const expectedTitle =
      controlRef === {{kotlin:jsString(vexlife.conversation.VexLifeConversationTitleFamily.ControlRename)}}
        ? String(title ?? '').trim()
        : '';
    state.conversationTitleRequestInFlight = true;
    setCompanionStatus(
      'Checking',
      pendingStatusText,
      servingModelLabel() || ui.companionStatusModel.textContent
    );
    if (state.app === apps.archives) renderArchives();
    let completed = false;
    try {
      const response = await effectFetch(
        service.conversationTitleControlPath,
        {
          method: 'POST',
          headers: { accept: 'application/json', 'content-type': 'application/json' },
          body: JSON.stringify({
            controlRef,
            threadRef: String(entry?.threadRef ?? ''),
            channelRef: String(entry?.channelRef ?? ''),
            title:
              controlRef === {{kotlin:jsString(vexlife.conversation.VexLifeConversationTitleFamily.ControlRename)}}
                ? String(title ?? '')
                : null
          })
        }
      );
      const result = await readJson(response);
      if (result.navigation) {
        state.conversationNavigation = result.navigation;
        conversationNavigationConvergenceRelay.acceptCurrent(
          'TITLE_CONTROL_RESPONSE'
        );
      }
      completed = true;
      notify(workspaceText('workspace.status.conversation-title-updated'));
    } catch (error) {
      const code = String(error?.vexResponse?.code ?? '');
      const navigationObservation =
        await observeConversationNavigation(false);
      const converged =
        !code &&
        navigationObservation.state === 'CURRENT' &&
        navigationObservation.observedDimensions?.[titleDimensionRef] ===
          expectedTitle;
      if (converged) {
        completed = true;
        notify(workspaceText('workspace.status.conversation-title-updated'));
      } else {
        notify(workspaceText('workspace.status.conversation-title-failed'));
      }
    } finally {
      state.conversationTitleRequestInFlight = false;
      if (
        completed &&
        !state.sendInFlight &&
        !state.conversationTurn?.display?.active
      ) {
        setCompanionStatus(
          'Ready',
          workspaceText('workspace.status.conversation-ready'),
          servingModelLabel() || ui.companionStatusModel.textContent
        );
      } else if (!completed) {
        restoreCompanionStatusIfPending(
          priorCompanionStatus,
          pendingStatusText
        );
      }
      renderConversationNavigation();
      if (state.app === apps.archives) renderArchives();
    }
  };

  const applyConversationRetirementControl = async (address, retirementRef, reconciliationAttempt = 0) => {
    if (
      state.conversationRetirementRequestInFlight ||
      state.conversationNavigationInFlight ||
      state.sendInFlight ||
      state.conversationTurn?.display?.active ||
      state.privateInFlight ||
      state.vexLabsInFlight
    ) {
      if (state.app === apps.archives) renderArchives();
      return;
    }

    const pending = Object.freeze({
      threadRef: String(address?.threadRef ?? ''),
      channelRef: String(address?.channelRef ?? ''),
      retirementRef: String(retirementRef ?? '')
    });
    state.conversationRetirementPending = pending;
    state.conversationRetirementRequestInFlight = true;
    const priorCompanionStatus = companionStatusSnapshot();
    const pendingStatusText =
      workspaceText('workspace.status.conversation-deleting');
    setCompanionStatus(
      'Checking',
      pendingStatusText,
      servingModelLabel() || ui.companionStatusModel.textContent
    );
    renderCompanionHead();
    if (state.app === apps.archives) renderArchives();

    let completed = false;
    let reconciliationNeeded = false;
    try {
      const response = await effectFetch(
        service.conversationRetirementControlPath,
        {
          method: 'POST',
          headers: { accept: 'application/json', 'content-type': 'application/json' },
          body: JSON.stringify({
            controlRef: {{kotlin:jsString(vexlife.conversation.VexLifeConversationRetirementFamily.ControlDelete)}},
            threadRef: pending.threadRef,
            channelRef: pending.channelRef,
            retirementRef: pending.retirementRef
          })
        }
      );
      const result = await readJson(response);
      if (String(result?.retirementRef ?? '') !== pending.retirementRef) {
        const protocolFailure =
          new Error(workspaceText('workspace.status.conversation-delete-failed'));
        protocolFailure.vexRetirementProtocolFailure = true;
        throw protocolFailure;
      }
      if (result.navigation) {
        state.conversationNavigation = result.navigation;
        conversationNavigationConvergenceRelay.acceptCurrent(
          'RETIREMENT_CONTROL_RESPONSE'
        );
      }
      if (
        result.state ===
          {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.ConversationRetirementStateCompleted)}}
      ) {
        state.conversationRetirementPending = null;
        completed = true;
        notify(workspaceText('workspace.status.conversation-deleted'));
      } else if (
        result.state ===
          {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.ConversationRetirementStateInProgress)}}
      ) {
        // Product explicitly says the exact retirement is still running. Keep the
        // browser pending projection and make one bounded same-identity reconciliation
        // after this request settles; do not turn 202 into a Product failure.
        reconciliationNeeded = true;
        notify(workspaceText('workspace.status.conversation-deleting'));
      } else {
        const protocolFailure =
          new Error(workspaceText('workspace.status.conversation-delete-failed'));
        protocolFailure.vexRetirementProtocolFailure = true;
        throw protocolFailure;
      }
    } catch (error) {
      const code = String(error?.vexResponse?.code ?? '');
      const protocolFailure =
        error?.vexRetirementProtocolFailure === true;
      const outcomeUnresolved =
        !protocolFailure &&
        (
          !code ||
          code === 'CONVERSATION_RETIREMENT_NOT_LAWFUL_NOW' ||
          code === 'CONVERSATION_RETIREMENT_CANCELLED'
        );
      const terminalProductOutcome =
        Boolean(code) &&
        !outcomeUnresolved;
      if (protocolFailure || terminalProductOutcome) {
        // An explicit Product failure/hold outranks stale browser pending state.
        // Only genuine transport/recovery ambiguity keeps this exact retirement alive.
        state.conversationRetirementPending = null;
      } else if (outcomeUnresolved) {
        // A lost response, an execution lease still held by the first request, or a
        // recovery-safe cancellation does not prove Delete failed. The Product owns a
        // durable frontier keyed by this same retirementRef, so preserve the pending
        // projection and re-drive that exact identity once.
        reconciliationNeeded = true;
      }
      notify(
        outcomeUnresolved
          ? workspaceText('workspace.status.conversation-deleting')
          : workspaceText('workspace.status.conversation-delete-failed')
      );
      await observeConversationNavigation(false);
    } finally {
      state.conversationRetirementRequestInFlight = false;
      if (
        completed &&
        !state.sendInFlight &&
        !state.conversationTurn?.display?.active
      ) {
        setCompanionStatus(
          'Ready',
          workspaceText('workspace.status.conversation-ready'),
          servingModelLabel() || ui.companionStatusModel.textContent
        );
      } else if (!completed) {
        restoreCompanionStatusIfPending(
          priorCompanionStatus,
          pendingStatusText
        );
      }
      renderConversationNavigation();
      if (state.app === apps.archives) renderArchives();

      // One bounded automatic reconciliation is enough to cover an ambiguous transport
      // leg without creating a browser polling owner. If Product still reports the
      // operation unresolved, the exact pending retirementRef stays visible and the
      // person may re-drive that same durable operation later.
      const currentPending = state.conversationRetirementPending;
      if (
        reconciliationNeeded &&
        reconciliationAttempt === 0 &&
        currentPending &&
        currentPending.retirementRef === pending.retirementRef &&
        currentPending.threadRef === pending.threadRef &&
        currentPending.channelRef === pending.channelRef
      ) {
        window.setTimeout(() => {
          const current = state.conversationRetirementPending;
          if (
            !current ||
            state.conversationRetirementRequestInFlight ||
            current.retirementRef !== pending.retirementRef ||
            current.threadRef !== pending.threadRef ||
            current.channelRef !== pending.channelRef
          ) return;
          void applyConversationRetirementControl(
            current,
            current.retirementRef,
            1
          );
        }, 1000);
      }
    }
  };

  const deleteConversationFromArchives = async (
    entry,
    current,
    retirementRef
  ) => {
    const address = Object.freeze({
      threadRef: String(entry?.threadRef ?? ''),
      channelRef: String(entry?.channelRef ?? '')
    });
    const targetKey =
      conversationAddressKey(
        address.threadRef,
        address.channelRef
      );

    if (current) {
      const replacementStarted =
        await applyConversationNavigationControl({
          controlRef: {{kotlin:jsString(vexlife.conversation.VexLifeConversationNavigationFamily.ControlStartNewFresh)}},
          requestRef:
            'conversation-start.delete-replacement.' +
            crypto.randomUUID().toLowerCase()
        });
      if (
        !replacementStarted ||
        selectedConversationAddressKey() === targetKey
      ) {
        notify(workspaceText('workspace.status.conversation-delete-failed'));
        if (state.app === apps.archives) renderArchives();
        return;
      }
    }

    await applyConversationRetirementControl(
      address,
      retirementRef
    );
  };

  const applyConversationHistoricalReachControl = async (threadRef, allowed) => {
    if (
      state.conversationNavigationInFlight ||
      state.sendInFlight ||
      state.conversationTurn?.display?.active ||
      state.privateInFlight ||
      state.vexLabsInFlight
    ) {
      if (state.app === apps.archives) renderArchives();
      return;
    }
    const priorCompanionStatus = companionStatusSnapshot();
    const pendingStatusText =
      workspaceText('workspace.status.conversation-access-updating');
    const reachDimensionRef =
      conversationHistoricalReachDimensionRef(threadRef);
    const expectedReach = String(Boolean(allowed));
    state.conversationNavigationInFlight = true;
    state.conversationNavigationPendingKind = 'reach';
    state.conversationNavigationPendingThreadRef = String(threadRef);
    setCompanionStatus(
      'Checking',
      pendingStatusText,
      servingModelLabel() || ui.companionStatusModel.textContent
    );
    renderConversationNavigation();
    if (state.app === apps.archives) renderArchives();
    let reachCompleted = false;
    try {
      const response = await effectFetch(
        service.conversationHistoricalReachControlPath,
        {
          method: 'POST',
          headers: { accept: 'application/json', 'content-type': 'application/json' },
          body: JSON.stringify({
            controlRef: allowed
              ? {{kotlin:jsString(vexlife.conversation.VexLifeConversationHistoricalReachFamily.ControlAllow)}}
              : {{kotlin:jsString(vexlife.conversation.VexLifeConversationHistoricalReachFamily.ControlExclude)}},
            threadRef
          })
        }
      );
      const result = await readJson(response);
      if (result.navigation) {
        state.conversationNavigation = result.navigation;
        conversationNavigationConvergenceRelay.acceptCurrent(
          'HISTORICAL_REACH_CONTROL_RESPONSE'
        );
      }
      reachCompleted = true;
    } catch (error) {
      const code = String(error?.vexResponse?.code ?? '');
      const navigationObservation =
        await observeConversationNavigation(false);
      const converged =
        !code &&
        navigationObservation.state === 'CURRENT' &&
        navigationObservation.observedDimensions?.[reachDimensionRef] ===
          expectedReach;
      if (converged) {
        reachCompleted = true;
      } else {
        notify(
          error instanceof Error
            ? error.message
            : workspaceText('workspace.status.local-service-not-ready')
        );
      }
    } finally {
      state.conversationNavigationInFlight = false;
      state.conversationNavigationPendingKind = null;
      state.conversationNavigationPendingThreadRef = null;
      if (
        reachCompleted &&
        !state.sendInFlight &&
        !state.conversationTurn?.display?.active
      ) {
        setCompanionStatus(
          'Ready',
          workspaceText('workspace.status.conversation-ready'),
          servingModelLabel() || ui.companionStatusModel.textContent
        );
      } else if (!reachCompleted) {
        restoreCompanionStatusIfPending(
          priorCompanionStatus,
          pendingStatusText
        );
      }
      renderConversationNavigation();
      if (state.app === apps.archives) renderArchives();
    }
  };

