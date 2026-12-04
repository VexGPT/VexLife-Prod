//! Owner: Conversation live process, reasoning viewports, reach
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const SCROLL_END_EPSILON = 2;
  // Provisional request bound for L4 browser integration. Pressure proof owns the
  // release value; this constant is deliberately not a semantic/source boundary.
  const CONVERSATION_WINDOW_DEVELOPMENT_TURNS = 32;
  const CONVERSATION_DOM_DEVELOPMENT_MESSAGES =
    CONVERSATION_WINDOW_DEVELOPMENT_TURNS * 4;
  const CONVERSATION_DOM_SHIFT_MESSAGES =
    CONVERSATION_WINDOW_DEVELOPMENT_TURNS * 2;
  const CONVERSATION_DOM_FALLBACK_MESSAGE_HEIGHT = 96;

  const isElementAtBottom = (element) =>
    element.scrollHeight - element.scrollTop - element.clientHeight <= SCROLL_END_EPSILON;

  const reasoningViewport = (key, initialFollowTail = false) => {
    let viewport = state.reasoningViewports.get(key);
    if (!viewport) {
      viewport = { followTail: initialFollowTail, scrollTop: 0 };
      state.reasoningViewports.set(key, viewport);
    }
    return viewport;
  };

  const bindReasoningViewport = (element, key, initialFollowTail = false) => {
    element.dataset.scrollKey = key;
    reasoningViewport(key, initialFollowTail);
    element.addEventListener('scroll', () => {
      const viewport = reasoningViewport(key, initialFollowTail);
      viewport.scrollTop = element.scrollTop;
      viewport.followTail = isElementAtBottom(element);
    });
  };

  const applyReasoningViewport = (
    element,
    key,
    initialFollowTail = false,
    restoreReadingPosition = true
  ) => {
    const viewport = reasoningViewport(key, initialFollowTail);
    if (viewport.followTail) {
      element.scrollTop = element.scrollHeight;
    } else if (restoreReadingPosition) {
      const maxScrollTop = Math.max(0, element.scrollHeight - element.clientHeight);
      element.scrollTop = Math.min(viewport.scrollTop, maxScrollTop);
    }
    viewport.scrollTop = element.scrollTop;
  };

  const restoreReasoningViewports = () => {
    ui.timeline.querySelectorAll('.reasoning[data-scroll-key]').forEach((element) => {
      const key = String(element.dataset.scrollKey ?? '');
      const liveTail = element.dataset.liveTail === 'true';
      applyReasoningViewport(element, key, liveTail);
    });
  };

  const resetLiveProcessViewports = () => {
    for (const key of state.reasoningViewports.keys()) {
      if (key === 'live' || key.startsWith('live.process.')) {
        state.reasoningViewports.delete(key);
      }
    }
  };

  const applyTimelineViewport = (restoreReadingPosition = true) => {
    if (state.timelineFollowTail) {
      ui.timeline.scrollTop = ui.timeline.scrollHeight;
    } else if (restoreReadingPosition) {
      const maxScrollTop = Math.max(0, ui.timeline.scrollHeight - ui.timeline.clientHeight);
      ui.timeline.scrollTop = Math.min(state.timelineScrollTop, maxScrollTop);
    }
    state.timelineScrollTop = ui.timeline.scrollTop;
    ui.jumpLatest.hidden = state.timelineFollowTail;
  };

  const nextSequence = () => {
    const messages = state.conversation?.messages ?? [];
    return messages.reduce((max, message) => Math.max(max, Number(message.sequence) || 0), -1) + 1;
  };

  const thoughtMark = () => {
    const mark = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    mark.setAttribute('class', 'thought-mark');
    mark.setAttribute('viewBox', '0 0 16 16');
    mark.innerHTML = '<path d="M8 1.8 14.2 8 8 14.2 1.8 8z"/><path d="M8 5 11 8 8 11 5 8z"/>';
    return mark;
  };

  // Reach in the person's words: the bridge names handle/action/target, the words are keyed.
  const reachText = (use) => {
    const target = String(use?.target ?? '')
      .replace(/^home:/u, '')
      .replace(/^search: /u, '')
      .replace(/^memory: /u, '');
    const key =
      use?.handle === 'web' && use?.action === 'search'
        ? 'workspace.status.reach-web-search'
        : use?.handle === 'web'
          ? 'workspace.status.reach-web-fetch'
          : use?.handle === 'github'
            ? 'workspace.status.reach-github'
            : use?.handle === 'home'
              ? 'workspace.status.reach-home'
              : use?.handle === 'memory'
                ? 'workspace.status.reach-memory'
                : 'workspace.status.reach-atlas';
    const words = workspaceText(key).replace('{target}', target);
    if (!use?.state || use.state === 'RETURNED') return words;
    const settled = String(use.state).toLowerCase().replace(/_/gu, ' ');
    return words + ' ' + workspaceText('workspace.label.reach-state').replace('{state}', settled);
  };

  const reachList = (uses) => {
    const list = document.createElement('ul');
    list.className = 'reaches live-reaches';
    for (const use of uses) {
      const line = document.createElement('li');
      line.textContent = reachText(use);
      list.append(line);
    }
    return list;
  };

  const cloneReach = (use) => ({
    handle: String(use?.handle ?? ''),
    action: String(use?.action ?? ''),
    target: use?.target == null ? null : String(use.target),
    state: use?.state == null ? null : String(use.state)
  });

  const freezeActiveProcessThought = () => {
    const entry = state.liveProcessEntries[state.liveProcessEntries.length - 1];
    if (entry?.kind === 'thought' && entry.active) entry.active = false;
  };

  const appendProcessReasoning = (delta) => {
    let entry = state.liveProcessEntries[state.liveProcessEntries.length - 1];
    if (entry?.kind !== 'thought' || !entry.active) {
      entry = { kind: 'thought', text: '', active: true };
      state.liveProcessEntries.push(entry);
    }
    entry.text += String(delta ?? '');
  };

  const projectProcessReach = (use) => {
    freezeActiveProcessThought();
    const next = cloneReach(use);
    if (next.state) {
      for (let index = state.liveProcessEntries.length - 1; index >= 0; index -= 1) {
        const entry = state.liveProcessEntries[index];
        if (
          entry?.kind === 'reach' &&
          !entry.use.state &&
          entry.use.handle === next.handle &&
          entry.use.action === next.action &&
          entry.use.target === next.target
        ) {
          entry.use = next;
          return;
        }
      }
    }
    state.liveProcessEntries.push({ kind: 'reach', use: next });
  };

  const freezeLiveProcess = () => {
    freezeActiveProcessThought();
  };

  const snapshotLiveProcess = () =>
    state.liveProcessEntries.map((entry) =>
      entry.kind === 'thought'
        ? { kind: 'thought', text: entry.text, active: false }
        : { kind: 'reach', use: cloneReach(entry.use) });

  const clearLiveProcessState = () => {
    state.streamPhase = null;
    state.streamedContent = '';
    state.streamedReasoning = '';
    state.liveReaches = [];
    state.liveProcessEntries = [];
    state.liveProcessExpanded = true;
    state.liveProcessManuallyToggled = false;
    resetLiveProcessViewports();
  };

  const failureRouteLabel = (route) =>
    route === 'RESUME_LAST_VALID_HEAD_THEN_FORM_NEW_SEND_ATTEMPT'
      ? workspaceText('workspace.description.conversation-retry-last-completed')
      : route === 'FORM_NEW_SEND_ATTEMPT_AND_RETRY'
        ? workspaceText('workspace.description.conversation-retry-new-send')
        : route
          ? workspaceText('workspace.description.conversation-retry-safe-route')
          : workspaceText('workspace.description.conversation-failure-stopped');

  const processEntryNode = (entry, viewportKey, live) => {
    if (entry.kind === 'thought') {
      if (!state.thoughtsVisible || !String(entry.text ?? '').trim()) return null;
      const box = document.createElement('div');
      box.className = 'reasoning process-thought' + (live && entry.active ? ' live-reasoning' : '');
      box.dataset.liveTail = String(Boolean(live && entry.active));
      bindReasoningViewport(box, viewportKey, live && entry.active);
      // The reasoning viewport remains the scroll owner. TextPresentation lives inside
      // that mounted viewport so Markdown readability can evolve without replacing the
      // scrollbar/pointer surface or changing the raw reasoning owned by the stream.
      box.append(textPresentationBody(entry.text));
      return box;
    }

    const use = entry.use;
    const line = document.createElement('div');
    line.className = 'process-action';
    line.dataset.state = use?.state ? String(use.state) : 'ACTIVE';
    const mark = document.createElement('span');
    mark.className = 'process-action-mark';
    mark.setAttribute('aria-hidden', 'true');
    mark.textContent = !use?.state ? '↳' : use.state === 'RETURNED' ? '✓' : '!';
    const text = document.createElement('span');
    text.className = 'process-action-text';
    text.textContent = reachText(use);
    line.append(mark, text);
    return line;
  };

  const processHistoryNode = (entries, keyPrefix, live) => {
    const history = document.createElement('div');
    history.className = 'process-history';
    entries.forEach((entry, index) => {
      const node = processEntryNode(entry, keyPrefix + '.' + String(index), live);
      if (node) history.append(node);
    });
    return history.childElementCount ? history : null;
  };

  const syncLiveProcessEntry = (node, entry, viewportKey) => {
    if (entry.kind === 'thought') {
      const active = Boolean(entry.active);
      node.classList.toggle('live-reasoning', active);
      node.dataset.liveTail = String(active);
      let body = node.querySelector('.text-presentation');
      if (!body) {
        body = textPresentationBody(entry.text);
        node.append(body);
      }
      // Regression boundary: T004 established that human scrolling owns follow state.
      // Keep this exact reasoning viewport mounted. Only its inner TextPresentation
      // changes. If the human is following the tail, restore the tail after geometry
      // changes; if the human scrolled away, leave scrollTop untouched.
      if (active) {
        scheduleLiveTextPresentation(
          body,
          entry.text,
          () => {
            applyReasoningViewport(node, viewportKey, true, false);
            applyTimelineViewport(false);
          }
        );
      } else {
        presentText(body, entry.text);
      }
      return;
    }

    const use = entry.use;
    node.dataset.state = use?.state ? String(use.state) : 'ACTIVE';
    const mark = node.querySelector('.process-action-mark');
    if (mark) mark.textContent = !use?.state ? '↳' : use.state === 'RETURNED' ? '✓' : '!';
    const text = node.querySelector('.process-action-text');
    if (text) text.textContent = reachText(use);
  };

  const syncLiveProcessHistory = (history) => {
    const visible = new Set();
    state.liveProcessEntries.forEach((entry, index) => {
      if (entry.kind === 'thought' && (!state.thoughtsVisible || !String(entry.text ?? '').trim())) {
        return;
      }
      const key = String(index);
      const viewportKey = 'live.process.' + key;
      let node = history.querySelector('[data-process-entry="' + key + '"]');
      if (!node) {
        node = processEntryNode(entry, viewportKey, true);
        if (!node) return;
        node.dataset.processEntry = key;
        history.append(node);
      }
      syncLiveProcessEntry(node, entry, viewportKey);
      visible.add(key);
    });

    // Removal is only for a human visibility-control change. Normal streaming is
    // append/update-only, so older process containers retain stable DOM identity.
    history.querySelectorAll('[data-process-entry]').forEach((node) => {
      if (!visible.has(String(node.dataset.processEntry ?? ''))) node.remove();
    });
  };

  const createLiveProcessPanel = () => {
    const panel = document.createElement('div');
    panel.className = 'live-process-panel';

    const toggle = document.createElement('button');
    toggle.type = 'button';
    toggle.className = 'thought-toggle live-process-toggle';
    toggle.dataset.liveProcess = 'true';
    toggle.hidden = true;
    toggle.append(thoughtMark(), document.createElement('span'));

    const history = document.createElement('div');
    history.className = 'process-history live-process-history';

    panel.append(toggle, history);
    return panel;
  };

  const syncLiveProcessPanel = (thought) => {
    let panel = thought.querySelector('.live-process-panel');
    if (!panel) {
      panel = createLiveProcessPanel();
      thought.append(panel);
    }

    const hasEntries = state.liveProcessEntries.length > 0;
    panel.hidden = !hasEntries;
    if (!hasEntries) return;

    const collapseWithAnswer = Boolean(state.streamedContent);
    const expanded = collapseWithAnswer ? state.liveProcessExpanded : true;
    const toggle = panel.querySelector('.live-process-toggle');
    if (toggle) {
      toggle.hidden = !collapseWithAnswer;
      toggle.setAttribute('aria-expanded', String(expanded));
      const label = toggle.querySelector('span');
      if (label) label.textContent = workspaceText(expanded ? 'workspace.button.process-hide' : 'workspace.button.process-view');
    }

    const history = panel.querySelector('.live-process-history');
    if (!history) return;

    // Collapse is visual only. Keep the process DOM mounted so opening it again does
    // not recreate scrollable children or cut sibling observers such as Speech/Kokoro.
    history.hidden = !expanded;
    if (expanded) syncLiveProcessHistory(history);
  };

  const reachedLine = (message) => {
    if (message.role !== 'vex') return null;
    const key = String(message.messageRef ?? '');
    if (state.processEntriesByResponse.has(key)) return null;
    const uses = state.reachesByResponse.get(key);
    if (!uses || !uses.length) return null;
    const line = document.createElement('p');
    line.className = 'receipt-line reached-line';
    line.textContent = workspaceText('workspace.label.reached') + ': ' + uses.map(reachText).join(' · ');
    return line;
  };

  const completedThoughtNode = (message) => {
    if (message.role !== 'vex') return null;
    // Durable Conversation responses use messageRef. Private responses intentionally do
    // not become Conversation messages, so their existing eventRef is enough as a
    // presentation-local key for the same ephemeral thought UI.
    const key = String(message.messageRef ?? message.eventRef ?? '');
    const entries = state.processEntriesByResponse.get(key) ?? [];
    const reasoning = state.thoughtsVisible ? state.humanReasoningByResponse.get(key) : null;
    const hasVisibleProcess =
      entries.some((entry) => entry.kind === 'reach' || (state.thoughtsVisible && String(entry.text ?? '').trim()));
    if (!hasVisibleProcess && !reasoning) return null;

    const holder = document.createElement('div');
    holder.className = 'thought';
    const expanded = state.expandedThoughts.has(key);
    const toggle = document.createElement('button');
    toggle.type = 'button';
    toggle.className = 'thought-toggle';
    toggle.dataset.thoughtKey = key;
    toggle.setAttribute('aria-expanded', String(expanded));
    const label = document.createElement('span');
    label.textContent = workspaceText(expanded ? 'workspace.button.process-hide' : 'workspace.button.process-view');
    toggle.append(thoughtMark(), label);
    holder.append(toggle);

    if (expanded) {
      const process = entries.length
        ? processHistoryNode(entries, 'response.' + key + '.process', false)
        : null;
      if (process) {
        holder.append(process);
      } else if (reasoning) {
        // Non-streaming/idempotent recovery may have only response-local reasoning.
        // Keep that truthful fallback without inventing missing process boundaries.
        const box = document.createElement('div');
        box.className = 'reasoning';
        bindReasoningViewport(box, 'response.' + key, false);
        box.append(textPresentationBody(reasoning));
        holder.append(box);
      }
    }
    return holder;
  };

