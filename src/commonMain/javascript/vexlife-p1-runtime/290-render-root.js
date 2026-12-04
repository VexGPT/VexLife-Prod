//! Owner: Root render + currentness loads
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const renderConversationNavigation = () => {
    if (!ui.conversationNavigation || !ui.conversationChoice || !ui.conversationNew) return;
    const projection = state.conversationNavigation;
    const labs = isVexLabs();
    const privateNow = isPrivate();
    const settings = state.view === 'settings';
    const activeTurn = Boolean(state.conversationTurn?.display?.active || state.sendInFlight);
    const visible = Boolean(projection) && !settings && !labs && !privateNow;
    ui.conversationNavigation.hidden = !visible;
    if (!visible) return;

    const selectedKey = selectedConversationAddressKey();
    const conversations =
      conversationPresentationOrder(projection.conversations ?? []);
    const minuteCollisions =
      conversationMinuteCollisionCounts(conversations);
    const options = conversations.map((entry) => {
      const option = document.createElement('option');
      option.value = conversationAddressKey(entry.threadRef, entry.channelRef);
      option.dataset.threadRef = String(entry.threadRef ?? '');
      option.dataset.channelRef = String(entry.channelRef ?? '');
      option.textContent =
        conversationOptionLabel(entry, minuteCollisions);
      return option;
    });
    if (selectedKey && !options.some((option) => option.value === selectedKey)) {
      const held = document.createElement('option');
      held.value = selectedKey;
      held.dataset.threadRef = String(projection.selectedThreadRef ?? '');
      held.dataset.channelRef = String(projection.selectedChannelRef ?? '');
      held.textContent = workspaceText('workspace.label.conversation-current');
      held.title = String(projection.selectedThreadRef ?? '');
      held.disabled = true;
      options.unshift(held);
    }
    ui.conversationChoice.replaceChildren(...options);
    if (selectedKey) ui.conversationChoice.value = selectedKey;

    const disabled =
      state.conversationNavigationInFlight ||
      activeTurn ||
      state.privateInFlight ||
      Boolean(state.vexLabsInFlight);
    ui.conversationChoice.disabled = disabled || options.length === 0;
    ui.conversationNew.disabled = disabled;
    ui.conversationChoice.setAttribute(
      'aria-busy',
      String(state.conversationNavigationInFlight)
    );
    ui.conversationNew.setAttribute(
      'aria-busy',
      String(state.conversationNavigationInFlight)
    );
  };

  const renderCompanionHead = () => {
    const settings = state.view === 'settings';
    const labs = isVexLabs();
    const privateNow = isPrivate();
    const engagementMode = labs ? 'LAB' : privateNow ? 'PRIVATE' : 'CONVERSATION';
    ui.companionTitle.textContent = workspaceText(
      settings
        ? 'workspace.heading.companion-settings'
        : labs
          ? 'workspace.heading.companion-labs'
          : 'workspace.heading.companion-conversation'
    );
    ui.companionMode.hidden = settings;
    ui.companionMode.disabled = settings || state.privateInFlight || state.sendInFlight;
    ui.companionMode.value = engagementMode;
    ui.companionMode.title = labs
      ? workspaceText('workspace.heading.companion-labs')
      : state.privateMode?.display?.detail
        ? resolveText(state.privateMode.display.detail)
        : '';
    ui.companionStatus.hidden = settings;
    ui.viewSwitch.textContent = workspaceText(
      settings
        ? 'workspace.button.companion-return'
        : 'workspace.button.companion-settings'
    );
    ui.viewSwitch.setAttribute('aria-expanded', String(settings));
    ui.conversation.hidden = settings;
    ui.settings.hidden = !settings;
    renderConversationNavigation();
    const region = ui.companionTitle.closest('.region-companion');
    if (region) region.dataset.companionMode = engagementMode;
  };

  const render = () => {
    renderCompanionHead();
    renderReleaseAlerts();
    renderVision();
    renderTimeline();
    renderComposer();
    renderVoiceInput();
    renderSettings();
    renderLocalAsr();
    renderMemory();
  };

  const loadSourceCurrentness = async () => {
    const response = await productFetch(service.sourceCurrentnessPath, { headers: { accept: 'application/json' }, cache: 'no-store' });
    state.currentness = await readJson(response);
    root.dataset.vexServiceSourceSha = String(state.currentness.sourceSha ?? '');
    root.dataset.vexServicePid = String(state.currentness.processPid ?? '');
    setCompanionStatus('Ready', workspaceText('workspace.status.companion-ready'), ui.companionStatusModel.textContent);
  };

  const loadCurrentState = async () => {
    const response = await productFetch(service.currentStatePath, { headers: { accept: 'application/json' }, cache: 'no-store' });
    state.currentState = await readJson(response);
    root.dataset.vexCurrentStateObservedAt = String(state.currentState?.observedAt ?? '');
    renderSettings();
    return state.currentState;
  };

