//! Owner: Conversation timeline nodes, sent resources, live turn, ticket
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const sentResourceHeaders = (message, resource) => {
    const headers = new Headers();
    headers.set(service.conversationResourceEventRefHeader, String(message.eventRef ?? ''));
    headers.set(service.conversationResourceEventHashHeader, String(message.eventSha256 ?? ''));
    headers.set(service.conversationResourceSequenceHeader, String(Number(message.sequence) || 0));
    headers.set(service.conversationResourceRefHeader, String(resource.resourceRef ?? ''));
    return headers;
  };

  const sentResourceDetail = (metadata) => {
    if (metadata?.status) return resolveText(metadata.status);
    if (metadata?.representation === 'STATIC_IMAGE') {
      const width = Number(metadata?.widthPixels ?? 0);
      const height = Number(metadata?.heightPixels ?? 0);
      return width > 0 && height > 0
        ? width.toLocaleString(document.documentElement.lang || undefined) +
            ' × ' +
            height.toLocaleString(document.documentElement.lang || undefined)
        : '';
    }
    return '';
  };

  const sentResourceNode = (message, resource) => {
    const card = document.createElement('div');
    card.className = 'sent-resource';
    card.dataset.state = 'bound';

    const summary = document.createElement('button');
    summary.type = 'button';
    summary.className = 'sent-resource-summary';
    summary.title = String(resource.displayName ?? '');

    const name = document.createElement('span');
    name.className = 'sent-resource-name';
    name.textContent = String(resource.displayName ?? '');

    const detail = document.createElement('span');
    detail.className = 'sent-resource-detail';
    detail.hidden = true;

    summary.append(name, detail);

    const preview = document.createElement('div');
    preview.className = 'sent-resource-preview';
    preview.hidden = true;

    let loaded = false;
    summary.addEventListener('click', async () => {
      if (loaded) {
        preview.hidden = !preview.hidden;
        summary.setAttribute('aria-expanded', String(!preview.hidden));
        return;
      }

      card.dataset.state = 'loading';
      summary.setAttribute('aria-busy', 'true');
      detail.textContent = '';
      detail.hidden = true;
      summary.disabled = true;
      try {
        const headers = sentResourceHeaders(message, resource);
        const metadataResponse = await productFetch(
          service.conversationResourceMetadataPath,
          { method: 'GET', headers }
        );
        const metadata = await readJson(metadataResponse);
        detail.textContent = sentResourceDetail(metadata);
        detail.hidden = !detail.textContent;

        if (!metadata?.contentAvailable) {
          card.dataset.state =
            metadata?.originalCustody === 'INVALID' || metadata?.projectionCustody === 'INVALID'
              ? 'invalid'
              : 'missing';
          return;
        }

        const contentResponse = await productFetch(
          service.conversationResourceContentPath,
          { method: 'GET', headers }
        );
        if (!contentResponse.ok) await readJson(contentResponse);

        if (metadata.representation === 'STATIC_IMAGE') {
          const blob = await contentResponse.blob();
          const image = document.createElement('img');
          image.className = 'sent-resource-thumbnail';
          image.loading = 'lazy';
          image.alt = String(resource.displayName ?? '');
          const url = URL.createObjectURL(blob);
          image.addEventListener('load', () => URL.revokeObjectURL(url), { once: true });
          image.addEventListener('error', () => URL.revokeObjectURL(url), { once: true });
          image.src = url;
          preview.replaceChildren(image);
        } else if (metadata.representation === 'PARSED_TEXT') {
          const text = await contentResponse.text();
          const pre = document.createElement('pre');
          pre.className = 'sent-resource-text-preview';
          const maximumPreviewCharacters = 6000;
          pre.textContent =
            text.length > maximumPreviewCharacters
              ? text.slice(0, maximumPreviewCharacters) + '\n…'
              : text;
          preview.replaceChildren(pre);
        }

        loaded = preview.childNodes.length > 0;
        preview.hidden = !loaded;
        summary.setAttribute('aria-expanded', String(loaded));
        card.dataset.state = loaded ? 'reviewed' : 'bound';
      } catch (error) {
        card.dataset.state = 'error';
        detail.textContent = workspaceText({{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.ConversationResourceReviewFailedTextKey)}});
        detail.hidden = false;
        notify(detail.textContent);
      } finally {
        summary.removeAttribute('aria-busy');
        summary.disabled = false;
      }
    });

    card.append(summary, preview);
    return card;
  };

  const sentResourcesNode = (message) => {
    const resources =
      Array.isArray(message?.resources)
        ? message.resources.filter((resource) => resource && resource.resourceRef && resource.displayName)
        : [];
    if (!resources.length) return null;

    const tray = document.createElement('div');
    tray.className = 'sent-resources';
    tray.append(...resources.map((resource) => sentResourceNode(message, resource)));
    return tray;
  };

  const messageNode = (message) => {
    const item = document.createElement('li');
    const human = message.role === 'human';
    item.className = 'message ' + (human ? 'message-you' : 'message-vex');
    item.dataset.eventRef = String(message.eventRef ?? '');
    item.dataset.sequence = String(Number(message.sequence) || 0);
    const formedAt = String(message.formedAt ?? '');
    if (!Number.isNaN(Date.parse(formedAt))) {
      item.dataset.formedAt = formedAt;
      item.dataset.day = archiveDayKey(new Date(formedAt));
    }

    const index = document.createElement('p');
    index.className = 'message-index';
    index.textContent = '[' + String(Number(message.sequence) || 0).padStart(2, '0') + ']';

    const bubble = document.createElement('div');
    bubble.className = 'bubble';
    if (human) {
      // What the person wrote is shown exactly as written. Sent resources are a separate
      // projection of the durable RequestBinding and never rewrite this paragraph.
      const paragraph = document.createElement('p');
      paragraph.textContent = String(message.content ?? '');
      bubble.append(paragraph);
      const resources = sentResourcesNode(message);
      if (resources) bubble.append(resources);
    } else {
      bubble.append(textPresentationBody(message.content));
    }

    const speaker = document.createElement('p');
    speaker.className = 'speaker';
    speaker.textContent = workspaceText(
      human ? 'workspace.label.conversation-role-you' : 'workspace.label.conversation-role-vex'
    );

    const thought = completedThoughtNode(message);
    if (thought) item.append(index, thought, bubble, speaker);
    else item.append(index, bubble, speaker);
    const reached = reachedLine(message);
    if (reached) item.append(reached);
    return item;
  };

  const waitingNode = (sequence) => {
    const item = document.createElement('li');
    item.className = 'message message-vex waiting';
    item.dataset.hasContent = String(Boolean(state.streamedContent));

    const index = document.createElement('p');
    index.className = 'message-index';
    index.textContent = '[' + String(sequence).padStart(2, '0') + ']';

    const thought = document.createElement('div');
    thought.className = 'thought thinking-now';
    const who = document.createElement('span');
    who.className = 'speaker-inline';
    who.textContent = workspaceText('workspace.label.conversation-role-vex');
    const mark = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    mark.setAttribute('class', 'thought-mark');
    mark.setAttribute('viewBox', '0 0 16 16');
    mark.innerHTML = '<path d="M8 1.8 14.2 8 8 14.2 1.8 8z"/><path d="M8 5 11 8 8 11 5 8z"/>';
    const label = document.createElement('span');
    label.className = 'thinking-label';
    label.textContent =
      workspaceText(
        state.streamPhase === 'CheckingRuntime'
          ? 'workspace.status.conversation-checking-vex'
          : state.streamPhase === 'Reconnecting'
            ? 'workspace.status.conversation-reconnecting-vex'
            : state.streamPhase === 'Generating' || state.streamPhase === 'Reasoning'
              ? 'workspace.status.conversation-thinking'
              : state.streamPhase === 'Responding'
                ? 'workspace.status.conversation-responding'
                : 'workspace.status.conversation-preparing'
      );
    thought.append(who, mark, label);
    // Live process DOM is mounted once for this waiting message. Streaming updates
    // mutate/append inside it; they do not replace the panel or existing containers.
    thought.append(createLiveProcessPanel());
    syncLiveProcessPanel(thought);

    const bubble = document.createElement('div');
    bubble.className = 'bubble';
    if (state.streamedContent) bubble.append(textPresentationBody(state.streamedContent));
    const speaker = document.createElement('p');
    speaker.className = 'speaker';
    speaker.textContent = workspaceText('workspace.label.conversation-role-vex');

    item.append(index, thought, bubble, speaker);
    return item;
  };

  const failedAttemptNode = (attempt, sequence) => {
    const item = document.createElement('li');
    item.className = 'message message-vex failed-attempt';
    item.dataset.failedAttemptKey = String(attempt.idempotencyKey ?? '');

    const index = document.createElement('p');
    index.className = 'message-index';
    index.textContent = '[' + String(sequence).padStart(2, '0') + ']';

    const thought = document.createElement('div');
    thought.className = 'thought';
    const who = document.createElement('span');
    who.className = 'speaker-inline';
    who.textContent = workspaceText('workspace.label.conversation-role-vex');
    const mark = thoughtMark();
    const label = document.createElement('span');
    label.className = 'thinking-label';
    label.textContent = workspaceText('workspace.status.conversation-stopped-before-finishing');
    thought.append(who, mark, label);

    const history =
      processHistoryNode(
        attempt.processEntries ?? [],
        'failed.' + String(attempt.idempotencyKey ?? ''),
        false
      );
    if (history) thought.append(history);

    const bubble = document.createElement('div');
    bubble.className = 'bubble';
    const detail = document.createElement('p');
    detail.textContent =
      attempt.cancelledByPerson
        ? workspaceText('workspace.status.conversation-stopped')
        : workspaceText('workspace.description.conversation-failure')
            .replace('{code}', String(attempt.failureCode ?? 'TURN_FAILED'))
            .replace('{route}', failureRouteLabel(attempt.exactNextSafeRoute));
    bubble.append(detail);

    const retry = document.createElement('button');
    retry.type = 'button';
    retry.className = 'thought-toggle failed-attempt-retry';
    retry.dataset.failedAttemptKey = String(attempt.idempotencyKey ?? '');
    retry.textContent = workspaceText('workspace.button.conversation-retry');
    retry.disabled = state.sendInFlight;
    bubble.append(retry);

    const speaker = document.createElement('p');
    speaker.className = 'speaker';
    speaker.textContent = workspaceText('workspace.label.conversation-role-vex');

    item.append(index, thought, bubble, speaker);
    return item;
  };

  const ephemeralConversationSurface = ({
    kind,
    exchanges,
    pending,
    emptyHeading,
    emptyNote
  }) => {
    const prefix = kind + '.';
    const messages = (exchanges ?? []).flatMap((exchange, index) => {
      const humanKey = prefix + String(index * 2 + 1);
      const vexKey = prefix + String(index * 2 + 2);
      const reasoning = String(exchange.sealedHumanReasoning ?? '').trim();
      if (reasoning) state.humanReasoningByResponse.set(vexKey, reasoning);
      else {
        state.humanReasoningByResponse.delete(vexKey);
        state.expandedThoughts.delete(vexKey);
        state.reasoningViewports.delete('response.' + vexKey);
      }
      return [
        { role: 'human', content: exchange.human, sequence: index * 2 + 1, eventRef: humanKey },
        { role: 'vex', content: exchange.vex, sequence: index * 2 + 2, eventRef: vexKey }
      ];
    });
    return {
      kind,
      reasoningPrefix: prefix,
      messages,
      pending: pending
        ? {
            content: pending,
            sequence: messages.length + 1,
            eventRef: prefix + 'pending'
          }
        : null,
      failedAttempts: [],
      emptyHeading,
      emptyNote
    };
  };

  const currentFailedAttempts = () =>
    state.failedAttemptsByConversation.get(
      selectedConversationAddressKey()
    ) ?? [];

  const activeConversationSurface = () => {
    if (isVexLabs()) {
      return ephemeralConversationSurface({
        kind: 'vex-labs',
        exchanges: state.vexLabs?.exchanges ?? [],
        pending: state.vexLabsPending,
        emptyHeading: workspaceText('workspace.heading.conversation-empty-labs'),
        emptyNote: workspaceText('workspace.description.conversation-empty-labs')
      });
    }
    if (isPrivate()) {
      return ephemeralConversationSurface({
        kind: 'private',
        exchanges: state.privateMode?.exchanges ?? [],
        pending: state.privatePending,
        emptyHeading: workspaceText('workspace.heading.conversation-empty-private'),
        emptyNote: workspaceText('workspace.description.conversation-empty-private')
      });
    }
    const canonicalMessages = state.conversation?.messages ?? [];
    const freshSelected =
      canonicalMessages.length === 0 &&
      Boolean(state.freshConversationAddressKey) &&
      state.freshConversationAddressKey === selectedConversationAddressKey();
    return {
      kind: 'canonical',
      reasoningPrefix: null,
      messages: canonicalMessages,
      pending: state.pending
        ? {
            content: state.pending.content,
            sequence: nextSequence(),
            eventRef: 'presentation.pending.' + state.pending.idempotencyKey
          }
        : null,
      failedAttempts: currentFailedAttempts(),
      emptyHeading: workspaceText(
        freshSelected
          ? 'workspace.heading.conversation-fresh'
          : 'workspace.heading.conversation-empty'
      ),
      emptyNote: workspaceText(
        freshSelected
          ? 'workspace.description.conversation-fresh'
          : 'workspace.description.conversation-empty'
      )
    };
  };

  const pruneInactiveEphemeralReasoning = (activePrefix) => {
    for (const key of Array.from(state.humanReasoningByResponse.keys())) {
      const ephemeral = key.startsWith('private.') || key.startsWith('vex-labs.');
      if (!ephemeral || (activePrefix && key.startsWith(activePrefix))) continue;
      state.humanReasoningByResponse.delete(key);
      state.expandedThoughts.delete(key);
      state.reasoningViewports.delete('response.' + key);
    }
  };

  const loadedCanonicalMessages = () =>
    state.conversation?.messages ?? [];

  const conversationIndexForSequence = (messages, sequence) => {
    if (!messages.length || !Number.isSafeInteger(Number(sequence))) return -1;
    const firstSequence = Number(messages[0].sequence);
    const index = Number(sequence) - firstSequence;
    if (
      !Number.isSafeInteger(index) ||
      index < 0 ||
      index >= messages.length ||
      Number(messages[index]?.sequence) !== Number(sequence)
    ) {
      return -1;
    }
    return index;
  };

  const ensureConversationDomRange = (messages) => {
    if (!messages.length) {
      state.conversationDomStartSequence = null;
      state.conversationDomEndSequence = null;
      return;
    }
    const firstSequence = Number(messages[0].sequence);
    const lastSequence = Number(messages[messages.length - 1].sequence);
    const startStillLoaded =
      conversationIndexForSequence(messages, state.conversationDomStartSequence) >= 0;
    const endStillLoaded =
      conversationIndexForSequence(messages, state.conversationDomEndSequence) >= 0;
    if (
      state.conversationDomStartSequence == null ||
      state.conversationDomEndSequence == null ||
      !startStillLoaded ||
      !endStillLoaded
    ) {
      state.conversationDomStartSequence = firstSequence;
      state.conversationDomEndSequence = lastSequence;
    }
  };

  const conversationDomIndexes = (messages) => {
    ensureConversationDomRange(messages);
    if (!messages.length) return { start: 0, end: -1 };
    let start =
      conversationIndexForSequence(messages, state.conversationDomStartSequence);
    let end =
      conversationIndexForSequence(messages, state.conversationDomEndSequence);
    if (start < 0) start = 0;
    if (end < start) end = messages.length - 1;
    return { start, end };
  };

  const conversationAverageMessageHeight = () =>
    Number.isFinite(state.conversationAverageMessageHeight) &&
    state.conversationAverageMessageHeight > 0
      ? state.conversationAverageMessageHeight
      : CONVERSATION_DOM_FALLBACK_MESSAGE_HEIGHT;

  const conversationSpacerNode = (direction, messageCount) => {
    if (messageCount <= 0) return null;
    const spacer = document.createElement('li');
    spacer.className = 'timeline-spacer';
    spacer.dataset.direction = direction;
    spacer.setAttribute('aria-hidden', 'true');
    spacer.style.height =
      Math.max(1, Math.round(messageCount * conversationAverageMessageHeight())) + 'px';
    return spacer;
  };

  const canonicalConversationNodes = (messages) => {
    const ordered = [...messages]
      .sort((left, right) => Number(left.sequence) - Number(right.sequence));
    const { start, end } = conversationDomIndexes(ordered);
    const mounted = end >= start ? ordered.slice(start, end + 1) : [];
    const nodes = [];
    const topSpacer = conversationSpacerNode('older-loaded', start);
    if (topSpacer) nodes.push(topSpacer);
    nodes.push(...mounted.map(messageNode));
    const bottomSpacer = conversationSpacerNode(
      'newer-loaded',
      Math.max(0, ordered.length - end - 1)
    );
    if (bottomSpacer) nodes.push(bottomSpacer);
    return nodes;
  };

  const measureConversationDomHeights = () => {
    if (!ui.timeline) return;
    const heights =
      Array.from(ui.timeline.querySelectorAll('.message[data-event-ref]'))
        .map((item) => item.getBoundingClientRect().height)
        .filter((height) => Number.isFinite(height) && height > 0);
    if (!heights.length) return;
    const observed =
      heights.reduce((sum, height) => sum + height, 0) /
      heights.length;
    state.conversationAverageMessageHeight =
      Number.isFinite(state.conversationAverageMessageHeight) &&
      state.conversationAverageMessageHeight > 0
        ? (state.conversationAverageMessageHeight * 0.75) + (observed * 0.25)
        : observed;
  };

  const conversationHasUnmountedNewer = () => {
    if (
      state.sendInFlight ||
      state.pending ||
      currentFailedAttempts().length > 0
    ) {
      return false;
    }
    const messages = loadedCanonicalMessages();
    if (!messages.length || state.conversationDomEndSequence == null) return false;
    return Number(state.conversationDomEndSequence) <
      Number(messages[messages.length - 1].sequence);
  };

  const renderTimeline = ({ restoreViewport = true } = {}) => {
    if (!ui.timeline) return;
    const surface = activeConversationSurface();
    const readAnchor =
      restoreViewport &&
      surface.kind === 'canonical' &&
      !state.timelineFollowTail
        ? captureTimelineAnchor()
        : null;
    ui.timeline.dataset.private = String(surface.kind === 'private');
    ui.timeline.dataset.vexLabs = String(surface.kind === 'vex-labs');
    pruneInactiveEphemeralReasoning(surface.reasoningPrefix);

    const nodes =
      surface.kind === 'canonical'
        ? canonicalConversationNodes(surface.messages)
        : surface.messages.map(messageNode);
    let sequence =
      surface.kind === 'canonical'
        ? nextSequence()
        : surface.messages.length + 1;

    for (const attempt of surface.failedAttempts) {
      nodes.push(messageNode({
        role: 'human',
        content: attempt.content,
        sequence,
        eventRef: 'presentation.failed.' + attempt.idempotencyKey
      }));
      sequence += 1;
      nodes.push(failedAttemptNode(attempt, sequence));
      sequence += 1;
    }

    if (surface.pending) {
      const pendingSequence =
        surface.kind === 'canonical'
          ? sequence
          : surface.pending.sequence;
      nodes.push(messageNode({
        role: 'human',
        content: surface.pending.content,
        sequence: pendingSequence,
        eventRef: surface.pending.eventRef
      }));
      nodes.push(waitingNode(pendingSequence + 1));
    }

    if (!nodes.length) {
      const empty = document.createElement('li');
      empty.className = 'timeline-empty';
      const heading = document.createElement('p');
      heading.className = 'timeline-empty-heading';
      heading.textContent = surface.emptyHeading;
      const note = document.createElement('p');
      note.textContent = surface.emptyNote;
      empty.append(heading, note);
      nodes.push(empty);
    }

    ui.timeline.replaceChildren(...nodes);
    restoreReasoningViewports();
    measureConversationDomHeights();
    if (restoreViewport) {
      if (readAnchor?.eventRef) restoreTimelineAnchor(readAnchor);
      else applyTimelineViewport();
    }
    markReading();
    updateConversationDayJump();
  };

  const updateLiveTurn = () => {
    const item = ui.timeline.querySelector('.message.waiting');
    if (!item) {
      renderTimeline();
      return;
    }

    item.dataset.hasContent = String(Boolean(state.streamedContent));
    const label = item.querySelector('.thinking-label');
    if (label) {
      label.textContent =
        workspaceText(
          state.streamPhase === 'CheckingRuntime'
            ? 'workspace.status.conversation-checking-vex'
            : state.streamPhase === 'Reconnecting'
              ? 'workspace.status.conversation-reconnecting-vex'
              : state.streamPhase === 'Generating' || state.streamPhase === 'Reasoning'
                ? 'workspace.status.conversation-thinking'
                : state.streamPhase === 'Responding'
                  ? 'workspace.status.conversation-responding'
                  : 'workspace.status.conversation-preparing'
        );
    }

    const thought = item.querySelector('.thinking-now');
    // Preserve live DOM identity while Vex streams. This is a continuation of the
    // T004 scroll-ownership fix: state restoration cannot compensate for destroying
    // the element a human is actively scrolling/dragging.
    if (thought) syncLiveProcessPanel(thought);

    const bubble = item.querySelector('.bubble');
    let body = bubble?.querySelector('.text-presentation');
    if (state.streamedContent) {
      if (!body && bubble) {
        body = textPresentationBody('');
        bubble.append(body);
      }
      if (body) scheduleLiveTextPresentation(body, state.streamedContent, () => applyTimelineViewport(false));
    } else if (body) {
      body.remove();
    }

    applyTimelineViewport(false);
  };

  const renderTicket = () => {
    const context = state.browserContext;
    const visible = state.includePage && context;
    ui.ticket.hidden = !visible;
    if (!visible) return;
    ui.ticket.dataset.state = 'Ready';
    ui.ticketTitle.textContent = context.title || workspaceText('workspace.label.context-receipt-included-page');
    ui.ticketLine.textContent = workspaceText('workspace.description.context-receipt-next-turn');
    ui.ticketUrl.textContent = context.pageUrl;
    ui.ticketHash.textContent = '';
    ui.ticketView.dataset.contextReady = 'true';
  };

