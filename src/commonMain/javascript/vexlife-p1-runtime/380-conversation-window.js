//! Owner: Conversation window + DOM recycling
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const conversationWindowAddressKey = (projection) => {
    if (!projection?.threadRef || !projection?.channelRef) return null;
    return String(projection.threadRef) + '|' + String(projection.channelRef);
  };

  const conversationWindowHeaders = (before = null) => {
    const headers = new Headers({ accept: 'application/json' });
    headers.set(
      service.conversationWindowTurnLimitHeader,
      String(CONVERSATION_WINDOW_DEVELOPMENT_TURNS)
    );
    if (before) {
      headers.set(
        service.conversationWindowBeforeHeadSha256Header,
        String(before.conversationHeadSha256 ?? '')
      );
      headers.set(
        service.conversationWindowBeforeTurnRefHeader,
        String(before.turnRef ?? '')
      );
      headers.set(
        service.conversationWindowBeforeResponseSequenceHeader,
        String(Number(before.responseSequence))
      );
    }
    return headers;
  };

  const validateExactConversationRange = (messages) => {
    let prior = null;
    for (const message of messages) {
      const eventRef = String(message?.eventRef ?? '');
      const eventSha256 = String(message?.eventSha256 ?? '');
      const sequence = Number(message?.sequence);
      if (!eventRef || !eventSha256 || !Number.isSafeInteger(sequence) || sequence < 0) {
        throw new Error('Conversation window returned an invalid exact event coordinate.');
      }
      if (prior && sequence !== Number(prior.sequence) + 1) {
        throw new Error('Conversation window returned a non-contiguous canonical source range.');
      }
      prior = message;
    }
  };

  const mergeExactConversationMessages = (prior, incoming) => {
    validateExactConversationRange(incoming);
    if (!prior.length) return [...incoming];
    if (!incoming.length) return prior;

    const priorStart = Number(prior[0].sequence);
    const priorEnd = Number(prior[prior.length - 1].sequence);
    const older = [];
    const newer = [];

    for (const message of incoming) {
      const sequence = Number(message.sequence);
      if (sequence < priorStart) {
        older.push(message);
        continue;
      }
      if (sequence > priorEnd) {
        newer.push(message);
        continue;
      }
      const existing = prior[sequence - priorStart];
      if (
        !existing ||
        String(existing.eventRef ?? '') !== String(message.eventRef ?? '') ||
        String(existing.eventSha256 ?? '') !== String(message.eventSha256 ?? '')
      ) {
        throw new Error('Conversation window disagrees with already-loaded canonical source.');
      }
    }

    if (
      older.length > 0 &&
      Number(older[older.length - 1].sequence) !== priorStart - 1
    ) {
      throw new Error('Conversation window left a gap before already-loaded canonical source.');
    }
    if (
      newer.length > 0 &&
      Number(newer[0].sequence) !== priorEnd + 1
    ) {
      throw new Error('Conversation window left a gap after already-loaded canonical source.');
    }
    if (!older.length && !newer.length) return prior;
    return [...older, ...prior, ...newer];
  };

  const resetConversationWindow = () => {
    state.conversation = null;
    state.conversationWindowOldestReturned = null;
    state.conversationWindowHasOlder = false;
    state.conversationWindowLoadingOlder = false;
    state.conversationDomStartSequence = null;
    state.conversationDomEndSequence = null;
    state.conversationDomAdjusting = false;
    state.conversationAverageMessageHeight = null;
  };

  const applyNewestConversationWindow = (nextConversation) => {
    const prior = state.conversation;
    const sameConversation =
      conversationWindowAddressKey(prior) !== null &&
      conversationWindowAddressKey(prior) === conversationWindowAddressKey(nextConversation);
    const priorMessages = sameConversation ? (prior?.messages ?? []) : [];
    state.conversation = {
      ...nextConversation,
      messages: mergeExactConversationMessages(priorMessages, nextConversation?.messages ?? [])
    };
    if (!sameConversation) {
      state.conversationWindowOldestReturned = nextConversation?.oldestReturned ?? null;
      state.conversationWindowHasOlder = Boolean(nextConversation?.hasOlder);
      state.conversationDomStartSequence = null;
      state.conversationDomEndSequence = null;
    } else if (state.timelineFollowTail) {
      const ordered = loadedCanonicalMessages();
      if (ordered.length > 0) {
        const end = ordered.length - 1;
        const start = Math.max(
          0,
          end - CONVERSATION_DOM_DEVELOPMENT_MESSAGES + 1
        );
        setConversationDomRangeByIndexes(ordered, start, end);
      }
    }
  };

  const loadConversation = async (renderNow = true) => {
    const response = await productFetch(service.conversationWindowPath, {
      headers: conversationWindowHeaders(),
      cache: 'no-store'
    });
    const priorIdentity = conversationRenderIdentity(state.conversation);
    const nextConversation = await readJson(response);
    applyNewestConversationWindow(nextConversation);
    const nextIdentity = conversationRenderIdentity(state.conversation);
    const messages = state.conversation?.messages ?? [];
    if (
      messages.length > 0 &&
      state.freshConversationAddressKey === selectedConversationAddressKey()
    ) {
      state.freshConversationAddressKey = null;
    }
    const latest = [...messages].reverse().find((message) => message.role === 'vex' && message.model);
    if (
      !state.conversationTurn?.display?.active &&
      !state.conversationNavigationInFlight
    ) {
      setCompanionStatus(
        'Ready',
        workspaceText('workspace.status.conversation-ready'),
        servingModelLabel() || latest?.model || ''
      );
    }
    if (renderNow && priorIdentity !== nextIdentity) {
      if (!conversationDomInteractionPinned()) {
        const anchor = state.timelineFollowTail ? null : captureTimelineAnchor();
        renderTimeline({ restoreViewport: anchor == null });
        if (anchor) restoreTimelineAnchor(anchor);
      }
      if (state.app === apps.vexContext) renderVexContext();
    }
  };

  const observeConversationChanges = async () => {
    for (;;) {
      try {
        const response = await productFetch(service.conversationEventsPath, {
          headers: { accept: 'text/event-stream' },
          cache: 'no-store'
        });
        if (!response.ok) {
          await readJson(response);
          throw new Error(workspaceText('workspace.status.local-service-not-ready'));
        }
        await readEventStream(response, (change) => {
          const selectedThreadRef =
            String(state.conversationNavigation?.selectedThreadRef ?? '');
          const selectedChannelRef =
            String(state.conversationNavigation?.selectedChannelRef ?? '');
          const changeThreadRef =
            String(change?.threadRef ?? '');
          const changeChannelRef =
            String(change?.channelRef ?? '');
          const observedHead =
            change?.currentConversationHeadSha256 ?? null;
          const presentedHead =
            state.conversation?.currentConversationHeadSha256 ?? null;
          const selectedConversationChanged =
            changeThreadRef === selectedThreadRef &&
            changeChannelRef === selectedChannelRef &&
            observedHead !== presentedHead;
          if (
            selectedConversationChanged &&
            !state.pending &&
            !state.sendInFlight &&
            !state.conversationTurn?.display?.active
          ) {
            void loadConversation().catch(() => {});
          }
          return false;
        });
      } catch {
        // Canonical Conversation is durable. Reconnect this wake subscriber instead of
        // periodically sampling the transcript/window.
      }
      await new Promise((resolve) => window.setTimeout(resolve, 250));
    }
  };

  const captureTimelineAnchor = () => {
    if (!ui.timeline) return null;
    const timelineRect = ui.timeline.getBoundingClientRect();
    for (const item of ui.timeline.querySelectorAll('.message[data-event-ref]')) {
      const rect = item.getBoundingClientRect();
      if (rect.bottom >= timelineRect.top) {
        return {
          eventRef: String(item.dataset.eventRef ?? ''),
          sequence: Number(item.dataset.sequence),
          offsetTop: rect.top - timelineRect.top
        };
      }
    }
    return null;
  };

  const restoreTimelineAnchor = (anchor) => {
    if (!anchor?.eventRef || !ui.timeline) return;
    const item = Array.from(ui.timeline.querySelectorAll('.message[data-event-ref]'))
      .find((candidate) => String(candidate.dataset.eventRef ?? '') === anchor.eventRef);
    if (!item) return;
    const timelineRect = ui.timeline.getBoundingClientRect();
    const nextOffsetTop = item.getBoundingClientRect().top - timelineRect.top;
    ui.timeline.scrollTop += nextOffsetTop - anchor.offsetTop;
    state.timelineScrollTop = ui.timeline.scrollTop;
    state.timelineFollowTail = false;
    ui.jumpLatest.hidden = false;
  };

  // A fast human scroll can move the viewport fully inside a virtual spacer, leaving no
  // mounted message intersecting the viewport. Residency still has to move in the human's
  // direction. The mounted edge overlaps the next 64-message shift, so it can preserve
  // the same virtual reading position without becoming a new source/history identity.
  const captureConversationDomShiftAnchor = (direction) => {
    const visible = captureTimelineAnchor();
    if (visible?.eventRef || !ui.timeline) return visible;
    const items =
      Array.from(ui.timeline.querySelectorAll('.message[data-event-ref]'));
    const item =
      direction === 'newer-loaded'
        ? items.at(-1)
        : items[0];
    if (!item) return null;
    const timelineRect = ui.timeline.getBoundingClientRect();
    const rect = item.getBoundingClientRect();
    return {
      eventRef: String(item.dataset.eventRef ?? ''),
      sequence: Number(item.dataset.sequence),
      offsetTop: rect.top - timelineRect.top
    };
  };

  const conversationViewportHasMountedMessage = () => {
    if (!ui.timeline) return false;
    const timelineRect = ui.timeline.getBoundingClientRect();
    return Array.from(
      ui.timeline.querySelectorAll('.message[data-event-ref]')
    ).some((item) => {
      const rect = item.getBoundingClientRect();
      return rect.bottom >= timelineRect.top && rect.top <= timelineRect.bottom;
    });
  };

  const conversationNativeSelectionActive = () => {
    const selection = window.getSelection?.();
    return Boolean(selection && !selection.isCollapsed && selection.rangeCount > 0);
  };

  const conversationDomInteractionPinned = () => {
    const timelineOwnsFocus =
      Boolean(ui.timeline && document.activeElement && ui.timeline.contains(document.activeElement));
    return (
      state.timelineSelectionPointerId !== null ||
      conversationNativeSelectionActive() ||
      timelineOwnsFocus ||
      state.sendInFlight ||
      Boolean(state.pending)
    );
  };

  const setConversationDomRangeByIndexes = (messages, start, end) => {
    if (!messages.length || end < start) {
      state.conversationDomStartSequence = null;
      state.conversationDomEndSequence = null;
      return;
    }
    state.conversationDomStartSequence = Number(messages[start].sequence);
    state.conversationDomEndSequence = Number(messages[end].sequence);
  };

  const recycleConversationDom = (preferredAnchor = null) => {
    if (
      state.conversationDomAdjusting ||
      conversationDomInteractionPinned() ||
      isPrivate() ||
      isVexLabs()
    ) return false;

    if (state.timelineFollowTail) {
      const mounted = mountConversationTail();
      if (mounted) applyTimelineViewport();
      return mounted;
    }

    const messages = loadedCanonicalMessages();
    if (messages.length <= CONVERSATION_DOM_DEVELOPMENT_MESSAGES) return false;
    const anchor = preferredAnchor ?? captureTimelineAnchor();
    if (!anchor?.eventRef) return false;
    const anchorIndex =
      conversationIndexForSequence(messages, anchor.sequence);
    if (
      anchorIndex < 0 ||
      String(messages[anchorIndex]?.eventRef ?? '') !== anchor.eventRef
    ) return false;

    const beforeAnchor = Math.floor(CONVERSATION_DOM_DEVELOPMENT_MESSAGES * 0.25);
    let start = Math.max(0, anchorIndex - beforeAnchor);
    let end = Math.min(
      messages.length - 1,
      start + CONVERSATION_DOM_DEVELOPMENT_MESSAGES - 1
    );
    start = Math.max(0, end - CONVERSATION_DOM_DEVELOPMENT_MESSAGES + 1);

    state.conversationDomAdjusting = true;
    try {
      setConversationDomRangeByIndexes(messages, start, end);
      renderTimeline({ restoreViewport: false });
      restoreTimelineAnchor(anchor);
    } finally {
      state.conversationDomAdjusting = false;
    }
    return true;
  };

  const shiftConversationDom = (direction) => {
    if (
      state.conversationDomAdjusting ||
      conversationDomInteractionPinned() ||
      isPrivate() ||
      isVexLabs()
    ) return false;

    const messages = loadedCanonicalMessages();
    const { start, end } = conversationDomIndexes(messages);
    if (!messages.length) return false;
    const anchor = captureConversationDomShiftAnchor(direction);
    if (!anchor?.eventRef) return false;

    let nextStart = start;
    let nextEnd = end;
    if (direction === 'older-loaded' && start > 0) {
      nextStart = Math.max(0, start - CONVERSATION_DOM_SHIFT_MESSAGES);
      nextEnd = Math.min(
        messages.length - 1,
        nextStart + CONVERSATION_DOM_DEVELOPMENT_MESSAGES - 1
      );
    } else if (direction === 'newer-loaded' && end < messages.length - 1) {
      nextEnd = Math.min(
        messages.length - 1,
        end + CONVERSATION_DOM_SHIFT_MESSAGES
      );
      nextStart = Math.max(
        0,
        nextEnd - CONVERSATION_DOM_DEVELOPMENT_MESSAGES + 1
      );
    } else {
      return false;
    }

    state.conversationDomAdjusting = true;
    try {
      setConversationDomRangeByIndexes(messages, nextStart, nextEnd);
      renderTimeline({ restoreViewport: false });
      restoreTimelineAnchor(anchor);
    } finally {
      state.conversationDomAdjusting = false;
    }

    // If one large trackpad/wheel movement still leaves the viewport wholly inside the
    // remaining virtual spacer, continue one bounded residency shift per animation frame
    // until mounted content intersects the human viewport (or the spacer is exhausted).
    const remainingSpacer =
      ui.timeline?.querySelector(
        '.timeline-spacer[data-direction="' + direction + '"]'
      ) ?? null;
    if (
      remainingSpacer &&
      !conversationViewportHasMountedMessage()
    ) {
      window.requestAnimationFrame(() => {
        if (
          !state.conversationDomAdjusting &&
          !conversationDomInteractionPinned()
        ) {
          shiftConversationDom(direction);
        }
      });
    }
    return true;
  };

  const expandConversationDomInPlace = (direction) => {
    if (
      state.conversationDomAdjusting ||
      !ui.timeline ||
      isPrivate() ||
      isVexLabs()
    ) return false;

    const messages = loadedCanonicalMessages();
    const { start, end } = conversationDomIndexes(messages);
    if (!messages.length) return false;
    const anchor = captureTimelineAnchor();
    let added = [];
    let spacer = null;

    if (direction === 'older-loaded' && start > 0) {
      const nextStart = Math.max(0, start - CONVERSATION_DOM_SHIFT_MESSAGES);
      added = messages.slice(nextStart, start);
      spacer =
        ui.timeline.querySelector('.timeline-spacer[data-direction="older-loaded"]');
      const nodes = added.map(messageNode);
      if (spacer) spacer.after(...nodes);
      else ui.timeline.prepend(...nodes);
      state.conversationDomStartSequence = Number(messages[nextStart].sequence);
      if (spacer) {
        if (nextStart === 0) spacer.remove();
        else {
          spacer.style.height =
            Math.max(
              1,
              Math.round(nextStart * conversationAverageMessageHeight())
            ) + 'px';
        }
      }
    } else if (direction === 'newer-loaded' && end < messages.length - 1) {
      const nextEnd = Math.min(
        messages.length - 1,
        end + CONVERSATION_DOM_SHIFT_MESSAGES
      );
      added = messages.slice(end + 1, nextEnd + 1);
      spacer =
        ui.timeline.querySelector('.timeline-spacer[data-direction="newer-loaded"]');
      const nodes = added.map(messageNode);
      if (spacer) spacer.before(...nodes);
      else ui.timeline.append(...nodes);
      state.conversationDomEndSequence = Number(messages[nextEnd].sequence);
      if (spacer) {
        const remaining = messages.length - nextEnd - 1;
        if (remaining === 0) spacer.remove();
        else {
          spacer.style.height =
            Math.max(
              1,
              Math.round(remaining * conversationAverageMessageHeight())
            ) + 'px';
        }
      }
    } else {
      return false;
    }

    if (added.length > 0) {
      restoreReasoningViewports();
      measureConversationDomHeights();
      markReading();
      restoreTimelineAnchor(anchor);
      return true;
    }
    return false;
  };

  const mountConversationTail = () => {
    if (state.sendInFlight || state.pending || isPrivate() || isVexLabs()) return false;
    const messages = loadedCanonicalMessages();
    if (!messages.length) return false;
    const end = messages.length - 1;
    const start = Math.max(
      0,
      end - CONVERSATION_DOM_DEVELOPMENT_MESSAGES + 1
    );
    state.conversationDomAdjusting = true;
    try {
      setConversationDomRangeByIndexes(messages, start, end);
      renderTimeline({ restoreViewport: false });
    } finally {
      state.conversationDomAdjusting = false;
    }
    return true;
  };

  const loadOlderConversation = async () => {
    if (
      state.conversationWindowLoadingOlder ||
      !state.conversationWindowHasOlder ||
      !state.conversationWindowOldestReturned ||
      isPrivate() ||
      isVexLabs()
    ) {
      return;
    }

    const before = state.conversationWindowOldestReturned;
    const selectedAtStart = selectedConversationAddressKey();
    const anchor = captureTimelineAnchor();
    state.conversationWindowLoadingOlder = true;
    try {
      const response = await productFetch(service.conversationWindowPath, {
        headers: conversationWindowHeaders(before),
        cache: 'no-store'
      });
      const older = await readJson(response);
      if (
        selectedAtStart !== selectedConversationAddressKey() ||
        conversationWindowAddressKey(older) !== selectedAtStart
      ) {
        return;
      }
      const priorMessages = state.conversation?.messages ?? [];
      const priorFirstSequence =
        priorMessages.length > 0 ? Number(priorMessages[0].sequence) : null;
      const olderMessages = (older.messages ?? []).filter(
        (message) =>
          priorFirstSequence == null ||
          Number(message.sequence) < priorFirstSequence
      );
      state.conversation = {
        ...state.conversation,
        currentConversationHeadSha256:
          older.currentConversationHeadSha256 ?? state.conversation?.currentConversationHeadSha256 ?? null,
        messages: mergeExactConversationMessages(priorMessages, older.messages ?? [])
      };
      state.conversationWindowOldestReturned =
        older.oldestReturned ?? state.conversationWindowOldestReturned;
      state.conversationWindowHasOlder = Boolean(older.hasOlder);
      state.timelineFollowTail = false;

      // Prepend only the newly returned canonical nodes. Existing DOM—including an
      // active live response/thought node and any native Selection/focus—keeps identity.
      if (olderMessages.length > 0 && ui.timeline) {
        ui.timeline.prepend(...olderMessages.map(messageNode));
        state.conversationDomStartSequence =
          Number(olderMessages[0].sequence);
        restoreReasoningViewports();
        measureConversationDomHeights();
        markReading();
      }
      restoreTimelineAnchor(anchor);
      recycleConversationDom(anchor);
    } finally {
      state.conversationWindowLoadingOlder = false;
    }
  };

