//! Owner: Timeline scroll/selection wiring
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  ui.timeline.addEventListener('scroll', () => {
    state.timelineScrollTop = ui.timeline.scrollTop;
    const hasUnmountedNewer =
      !isPrivate() && !isVexLabs() && conversationHasUnmountedNewer();
    state.timelineFollowTail =
      !hasUnmountedNewer && isElementAtBottom(ui.timeline);
    ui.jumpLatest.hidden = state.timelineFollowTail;
    updateConversationDayJump();
    if (state.conversationDomAdjusting || isPrivate() || isVexLabs()) return;

    const threshold = Math.max(96, ui.timeline.clientHeight * 0.2);
    const topSpacer =
      ui.timeline.querySelector('.timeline-spacer[data-direction="older-loaded"]');
    const bottomSpacer =
      ui.timeline.querySelector('.timeline-spacer[data-direction="newer-loaded"]');

    if (
      topSpacer &&
      ui.timeline.scrollTop <= topSpacer.offsetHeight + threshold
    ) {
      if (conversationDomInteractionPinned()) {
        expandConversationDomInPlace('older-loaded');
      } else {
        shiftConversationDom('older-loaded');
      }
      return;
    }
    if (
      bottomSpacer &&
      ui.timeline.scrollTop + ui.timeline.clientHeight >=
        bottomSpacer.offsetTop - threshold
    ) {
      if (conversationDomInteractionPinned()) {
        expandConversationDomInPlace('newer-loaded');
      } else {
        shiftConversationDom('newer-loaded');
      }
      return;
    }
    if (
      !topSpacer &&
      ui.timeline.scrollTop <= threshold &&
      state.conversationWindowHasOlder &&
      !state.conversationWindowLoadingOlder
    ) {
      void loadOlderConversation().catch((error) => {
        notify(error instanceof Error ? error.message : workspaceText('workspace.status.local-service-not-ready'));
      });
    }
  });
  ui.timeline.addEventListener('click', (event) => {
    const retryFailed = event.target.closest('.failed-attempt-retry');
    if (retryFailed) {
      if (state.sendInFlight) return;
      const key = String(retryFailed.dataset.failedAttemptKey ?? '');
      const failed = currentFailedAttempts()
        .find((attempt) => attempt.idempotencyKey === key);
      if (!failed) return;
      void send({
        content: failed.content,
        // Try Again is one new Send, not a replay of the failed attempt. Re-read the
        // current explicit browser-context choice so navigation/unlocation cannot
        // smuggle stale page bytes into the successor attempt.
        browserContext: state.includePage ? state.browserContext : null
      });
      return;
    }

    const liveToggle = event.target.closest('.live-process-toggle');
    if (liveToggle) {
      state.liveProcessExpanded = !state.liveProcessExpanded;
      state.liveProcessManuallyToggled = true;
      updateLiveTurn();
      return;
    }
    const toggle = event.target.closest('.thought-toggle');
    if (!toggle) return;
    const key = String(toggle.dataset.thoughtKey ?? '');
    if (
      !key ||
      (!state.humanReasoningByResponse.has(key) && !state.processEntriesByResponse.has(key))
    ) return;
    if (state.expandedThoughts.has(key)) state.expandedThoughts.delete(key);
    else state.expandedThoughts.add(key);
    renderTimeline();
  });
  ui.jumpLatest.addEventListener('click', () => {
    mountConversationTail();
    state.timelineFollowTail = true;
    applyTimelineViewport();
  });
  ui.conversationDayJump?.addEventListener('click', () => {
    void jumpConversationToDayStart(
      String(ui.conversationDayJump.dataset.day ?? '')
    );
  });

  const timelineSelectionPointerTarget = (target) =>
    Boolean(
      target instanceof Element &&
      target.closest('.message[data-event-ref]') &&
      !target.closest(
        'button, input, textarea, select, a, [contenteditable="true"]'
      )
    );

  const releaseTimelineSelectionPointer = (event = null) => {
    if (state.timelineSelectionPointerId === null) return;
    if (
      event?.pointerId != null &&
      Number(event.pointerId) !== Number(state.timelineSelectionPointerId)
    ) return;
    state.timelineSelectionPointerId = null;
    window.setTimeout(() => {
      if (!conversationNativeSelectionActive()) {
        recycleConversationDom(captureTimelineAnchor());
      }
    }, 0);
  };

  ui.timeline.addEventListener('pointerdown', (event) => {
    if (
      event.button !== 0 ||
      event.isPrimary === false ||
      !timelineSelectionPointerTarget(event.target)
    ) return;
    state.timelineSelectionPointerId = Number(event.pointerId);
  });
  document.addEventListener('pointerup', releaseTimelineSelectionPointer);
  document.addEventListener('pointercancel', releaseTimelineSelectionPointer);
  window.addEventListener('blur', () => releaseTimelineSelectionPointer());

  document.addEventListener('selectionchange', () => {
    const selection = window.getSelection?.();
    if (selection && !selection.isCollapsed) return;
    window.setTimeout(() => {
      recycleConversationDom(captureTimelineAnchor());
    }, 0);
  });
  ui.timeline.addEventListener('focusout', () => {
    window.setTimeout(() => {
      if (!ui.timeline.contains(document.activeElement)) {
        recycleConversationDom(captureTimelineAnchor());
      }
    }, 0);
  });

