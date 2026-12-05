//! Owner: Keyboard, companion mode, Conversation choice, Local Sources, context share wiring
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  document.addEventListener('keydown', (event) => {
    if (event.key !== 'Escape') return;
    if (state.releaseAlertsOpen) {
      state.releaseAlertsOpen = false;
      renderReleaseAlerts();
      renderQuickActions();
    } else if (speech.choosing) {
      speech.choosing = false;
      renderSpeech();
    } else if (speech.open) {
      speech.open = false;
      renderSpeech();
    } else if (state.languageOpen) {
      state.languageOpen = false;
      renderLanguage();
    } else if (state.quickActionsOpen) {
      state.quickActionsOpen = false;
      renderQuickActions();
    }
  });

  const setCompanionMode = (next) => {
    if (next === state.companionMode) {
      renderCompanionHead();
      return;
    }
    state.companionMode = next;
    state.timelineFollowTail = true;
    if (next === 'LAB' && !state.vexLabs) {
      void loadVexLabs().catch((error) =>
        notify(error instanceof Error ? error.message : workspaceText('workspace.status.vex-labs-load-failed'))
      );
    }
    render();
  };

  const selectEngagementMode = async (requested) => {
    if (state.privateInFlight || state.sendInFlight) {
      renderCompanionHead();
      return;
    }
    const currentEngagementMode =
      isPrivate() ? 'PRIVATE' : isVexLabs() ? 'LAB' : 'CONVERSATION';
    if (requested !== currentEngagementMode) {
      // Speech reads the active Conversation/Private surface, so a surface change retires
      // the old presentation queue without changing the person's speech preference.
      stopSpeech();
    }
    if (dictation.desiredActive) {
      void applyVoiceInputControl({
        controlRef: voiceInput.control.stop,
        abort: true
      });
    }
    state.timelineFollowTail = true;
    if (requested === 'PRIVATE') {
      if (isVexLabs()) setCompanionMode('CONVERSATION');
      if (!isPrivate()) await togglePrivate();
      renderCompanionHead();
      ui.draft.focus();
      return;
    }
    if (isPrivate()) {
      await togglePrivate();
      if (isPrivate()) {
        renderCompanionHead();
        return;
      }
    }
    setCompanionMode(requested === 'LAB' ? 'LAB' : 'CONVERSATION');
    renderCompanionHead();
    ui.draft.focus();
  };

  ui.companionMode.addEventListener('change', () => {
    void selectEngagementMode(ui.companionMode.value);
  });

  ui.conversationChoice?.addEventListener('change', () => {
    const option = ui.conversationChoice.selectedOptions?.[0] ?? null;
    const threadRef = String(option?.dataset?.threadRef ?? '');
    const channelRef = String(option?.dataset?.channelRef ?? '');
    if (!threadRef || !channelRef) {
      renderConversationNavigation();
      return;
    }
    void applyConversationNavigationControl({
      controlRef: {{kotlin:jsString(vexlife.conversation.VexLifeConversationNavigationFamily.ControlSelect)}},
      threadRef,
      channelRef
    });
  });

  ui.conversationNew?.addEventListener('click', () => {
    const requestRef =
      'conversation-start.presentation.' +
      crypto.randomUUID().toLowerCase();
    void applyConversationNavigationControl({
      controlRef: {{kotlin:jsString(vexlife.conversation.VexLifeConversationNavigationFamily.ControlStartNewFresh)}},
      requestRef
    });
  });

  ui.viewSwitch.addEventListener('click', () => {
    state.view = state.view === 'settings' ? 'conversation' : 'settings';
    renderCompanionHead();
    if (state.view === 'settings') {
      renderSettings();
      renderLocalAsr();
      void loadCurrentState().catch(() => {});
      void loadMemory().catch(() => {});
      void loadLocalSources().catch(() => {});
      void loadWorkspaceEffects().catch(() => {});
      void loadWorkspaceChecks().catch(() => {});
      void loadWorkspaceRuns().catch(() => {});
      void loadLocalAsr().catch(() => {});
    }
  });

  ui.localSourcesAdd?.addEventListener('click', () => {
    const controlRef = state.localSources?.display?.addControlRef ?? null;
    if (controlRef === localSources.control.add) {
      void applyLocalSourcesControl(controlRef);
    }
  });
  ui.localSourcesList?.addEventListener('click', (event) => {
    const button = event.target.closest('button[data-control-ref][data-source-ref]');
    if (!button) return;
    const controlRef = String(button.dataset.controlRef ?? '');
    const sourceRef = String(button.dataset.sourceRef ?? '');
    if (controlRef === localSources.control.remove && sourceRef) {
      void applyLocalSourcesControl(controlRef, sourceRef);
      return;
    }
    if (
      sourceRef &&
      (controlRef === workspaceEffects.control.allow ||
        controlRef === workspaceEffects.control.revoke)
    ) {
      void applyWorkspaceEffectsControl(controlRef, sourceRef);
      return;
    }
    if (
      sourceRef &&
      (controlRef === workspaceChecks.control.allow ||
        controlRef === workspaceChecks.control.revoke)
    ) {
      void applyWorkspaceChecksControl(controlRef, sourceRef);
      return;
    }
    if (
      sourceRef &&
      (controlRef === workspaceRuns.control.allow ||
        controlRef === workspaceRuns.control.revoke)
    ) {
      void applyWorkspaceRunsControl(controlRef, sourceRef);
    }
  });

  ui.contextShare.addEventListener('click', () => {
    if (state.contextLoading) return;

    if (state.browserContext) {
      state.includePage = !state.includePage;
      renderComposer();
      return;
    }

    if (!state.contextTargetPageUrl) return;
    const contextFrameUrl = contextFrameUrlFor(state.contextTargetPageUrl);
    if (!contextFrameUrl) return;

    state.contextLoading = true;
    state.includePage = false;
    reportFact('BROWSER_CONTEXT_REQUESTED', pageRefs(state.contextTargetPageUrl));
    ui.contextFrame.src = contextFrameUrl;
    renderFrameStatus(workspaceText('workspace.status.browser-reading-context'), 'Loading');
    renderComposer();
  });

  ui.voiceInput?.addEventListener('click', () => {
    void applyVoiceInputControl();
  });

  ui.stop.addEventListener('click', () => {
    void cancelSend();
  });

