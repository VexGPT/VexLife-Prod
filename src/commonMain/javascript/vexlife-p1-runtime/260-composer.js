//! Owner: Composer, attachments rendering, active Conversation controller
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const chooseApp = (app) => {
    if (!apps.keys.includes(app)) return;
    state.app = app;
    try {
      localStorage.setItem(apps.storageKey, app);
    } catch {}
    if (app === apps.archives || app === apps.vexContext) {
      state.includePage = false;
    } else if (app === apps.sourceTemplate && !inSourceTemplate(state.humanPageUrl)) {
      navigate(apps.sourceTemplateHome);
    }
    renderApp();
    renderComposer();
  };

  const activeConversationController = () => {
    if (isVexLabs()) {
      return {
        kind: 'vex-labs',
        inFlight: state.vexLabsInFlight,
        submit: sendVexLabs,
        pageContextAllowed: false,
        voiceAllowed: false,
        holdText: workspaceText(state.vexLabsInFlight
          ? 'workspace.description.vex-labs-controller-running'
          : 'workspace.description.vex-labs-controller-scratch')
      };
    }
    if (isPrivate()) {
      return {
        kind: 'private',
        inFlight: state.privateInFlight,
        submit: sendPrivate,
        pageContextAllowed: false,
        voiceAllowed: true,
        holdText: workspaceText(state.privateInFlight
          ? 'workspace.description.private-replying'
          : 'workspace.description.private-composer-hold')
      };
    }
    return {
      kind: 'canonical',
      inFlight: state.sendInFlight,
      submit: send,
      pageContextAllowed: true,
      voiceAllowed: true,
      holdText: null
    };
  };

  const submitActiveConversation = () => {
    const controller = activeConversationController();
    void controller.submit();
  };

  const attachmentDisplayByRef = () =>
    new Map(
      (state.attachmentDraft?.display?.items ?? []).map((item) => [
        String(item.draftRef ?? ''),
        item
      ])
    );

  const renderAttachments = ({ canonicalNow, sendLawful, turnActive, turnCancelling }) => {
    if (!ui.attach || !ui.composerAttachments) return;
    const projection = state.attachmentDraft;
    const display = projection?.display ?? null;
    const displayByRef = attachmentDisplayByRef();
    const items = Array.isArray(projection?.items) ? projection.items : [];
    const editable =
      canonicalNow &&
      sendLawful &&
      !turnActive &&
      !turnCancelling &&
      !state.sendInFlight &&
      !state.pending;
    const addLabel =
      display?.addLabel
        ? resolveText(display.addLabel)
        : workspaceText('workspace.button.attach');
    ui.attach.hidden = !canonicalNow;
    ui.attach.disabled =
      !editable ||
      display?.addControlRef !== attachmentDraft.control.add;
    ui.attach.setAttribute('aria-label', addLabel);
    ui.attach.title = addLabel;

    ui.composerAttachments.replaceChildren();
    for (const item of items) {
      const itemDisplay = displayByRef.get(String(item.draftRef ?? '')) ?? null;
      const row = document.createElement('li');
      row.className = 'composer-attachment';
      row.dataset.status = String(item.status ?? '');

      const main = document.createElement('span');
      main.className = 'composer-attachment-main';
      const name = document.createElement('span');
      name.className = 'composer-attachment-name';
      name.textContent = String(item.displayName ?? 'File');
      name.title = name.textContent;
      const status = document.createElement('span');
      status.className = 'composer-attachment-status';

      const upload = state.attachmentUploads.get(String(item.draftRef ?? ''));
      if (item.status === attachmentDraft.status.staging && upload) {
        const loaded = Number(upload.loaded ?? 0);
        const total = Number(upload.total ?? 0);
        status.textContent =
          total > 0
            ? workspaceText('workspace.status.attachment-staging') + ' ' +
              Math.min(100, Math.round((loaded / total) * 100)) + '%'
            : workspaceText('workspace.status.attachment-staging');
      } else {
        status.textContent = itemDisplay?.status
          ? resolveText(itemDisplay.status)
          : String(item.status ?? '');
      }
      main.append(name, status);
      row.append(main);

      const controlRef = itemDisplay?.controlRef ?? null;
      if (controlRef && canonicalNow) {
        const button = document.createElement('button');
        button.type = 'button';
        button.dataset.controlRef = String(controlRef);
        button.dataset.draftRef = String(item.draftRef ?? '');
        const label = itemDisplay?.controlLabel
          ? resolveText(itemDisplay.controlLabel)
          : controlRef === attachmentDraft.control.cancelStage
            ? workspaceText('workspace.button.attachment-cancel')
            : workspaceText('workspace.button.attachment-remove');
        button.textContent =
          controlRef === attachmentDraft.control.cancelStage ? 'Cancel' : '×';
        button.setAttribute('aria-label', label + ' ' + name.textContent);
        button.title = label;
        button.disabled =
          state.sendInFlight ||
          Boolean(state.pending) ||
          (controlRef === attachmentDraft.control.remove && !editable);
        row.append(button);
      }
      ui.composerAttachments.append(row);
    }

    const localOnly = [...state.attachmentUploads.values()]
      .filter((upload) => !items.some((item) => item.draftRef === upload.draftRef));
    for (const upload of localOnly) {
      const row = document.createElement('li');
      row.className = 'composer-attachment';
      row.dataset.status = attachmentDraft.status.staging;
      const main = document.createElement('span');
      main.className = 'composer-attachment-main';
      const name = document.createElement('span');
      name.className = 'composer-attachment-name';
      name.textContent = upload.name;
      const status = document.createElement('span');
      status.className = 'composer-attachment-status';
      status.textContent = workspaceText('workspace.status.attachment-staging');
      main.append(name, status);
      row.append(main);
      ui.composerAttachments.append(row);
    }

    ui.composerAttachments.hidden =
      !canonicalNow ||
      (items.length === 0 && localOnly.length === 0);
  };

  const renderComposer = () => {
    const contextEligible = Boolean(state.contextTargetPageUrl);
    const contextReady = Boolean(state.browserContext);
    const archivesOpen = state.app === apps.archives;
    const controller = activeConversationController();
    const privateNow = controller.kind === 'private';
    const labsNow = controller.kind === 'vex-labs';
    const modelSwitching = Boolean(state.models?.switching);
    const modelSwitchHeld =
      Boolean(state.models?.switchPending) &&
      state.models?.lastOutcome?.controlRef === {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlUse)}} &&
      state.models?.lastOutcome?.state === 'FAILED';
    // Stop belongs to the canonical ConversationTurn Family only; private and Vex Labs
    // composers keep their own in-flight bookkeeping and never project canonical Stop.
    const canonicalNow = controller.kind === 'canonical';
    const turnDisplay = canonicalNow ? (state.conversationTurn?.display ?? null) : null;
    const turnControlRef = turnDisplay?.primaryControlRef ?? null;
    const turnActive = Boolean(turnDisplay?.active);
    const turnCancelling = Boolean(turnDisplay?.cancelling);
    const sendLawful = turnControlRef === conversationTurn.control.send;
    const stopLawful = turnControlRef === conversationTurn.control.stop;
    const firstLocalStartPending =
      canonicalNow &&
      Boolean(state.conversationTurn?.initialPromptPreparationPendingForNextTurn) &&
      !turnActive &&
      !turnCancelling;
    const firstLocalStartTurn =
      canonicalNow &&
      Boolean(state.conversationTurn?.initialPromptPreparationForActiveTurn) &&
      (turnActive || turnCancelling);
    const firstLocalStartVisible = firstLocalStartPending || firstLocalStartTurn;
    const followUpReadiness =
      canonicalNow ? (state.conversationTurn?.followUpReadiness ?? null) : null;
    const followUpState = String(followUpReadiness?.state ?? '');
    const followUpVisible =
      canonicalNow &&
      !firstLocalStartVisible &&
      Boolean(followUpState) &&
      followUpState !== 'UNAVAILABLE';
    ui.responseProgress.hidden = !(firstLocalStartVisible || followUpVisible);
    if (firstLocalStartVisible) {
      ui.responseProgress.dataset.state = 'FirstLocalStart';
      ui.responseProgress.removeAttribute('data-follow-up-state');
      ui.responseProgressTitle.textContent = workspaceText('workspace.heading.first-local-start');
      ui.responseProgressDetail.textContent = workspaceText(
        firstLocalStartTurn
          ? 'workspace.description.first-local-start-sent'
          : 'workspace.description.first-local-start-ready-to-send'
      );
    } else if (followUpVisible) {
      const detailKey =
        followUpState === 'LOWER_MEMORY_REALIZATION'
          ? 'workspace.label.model-cache-level-1'
          : followUpState === 'NOT_YET_PREPARED'
            ? 'workspace.description.follow-up-readiness-will-prepare'
            : followUpState === 'PREPARING'
              ? 'workspace.description.follow-up-readiness-preparing'
              : followUpState === 'SUCCESSOR_RESET'
                ? 'workspace.description.follow-up-readiness-successor-reset'
                : followUpState === 'FASTER_FOLLOWUPS_ENABLED'
                  ? 'workspace.label.model-cache-level-2'
                  : null;
      ui.responseProgress.dataset.state = 'FollowUpReadiness';
      ui.responseProgress.dataset.followUpState = followUpState;
      ui.responseProgressTitle.textContent =
        workspaceText('workspace.label.model-prompt-cache-entries');
      ui.responseProgressDetail.textContent =
        detailKey ? workspaceText(detailKey) : '';
    } else {
      ui.responseProgress.removeAttribute('data-state');
      ui.responseProgress.removeAttribute('data-follow-up-state');
      ui.responseProgressTitle.textContent = '';
      ui.responseProgressDetail.textContent = '';
    }
    const canInclude = !archivesOpen && controller.pageContextAllowed && (contextEligible || contextReady);
    ui.contextShare.disabled = !canInclude || state.contextLoading;
    ui.contextShare.dataset.state = state.contextLoading
      ? 'Loading'
      : contextReady
        ? 'Ready'
        : contextEligible
          ? 'Available'
          : 'Unavailable';
    ui.contextShare.setAttribute('aria-pressed', String(state.includePage && contextReady));
    ui.contextShareLabel.textContent = state.contextLoading
      ? workspaceText('workspace.status.context-share-reading')
      : state.includePage && contextReady
        ? workspaceText('workspace.status.context-share-included')
        : workspaceText('workspace.button.context-share');
    ui.composerHold.textContent = turnActive
      ? resolveText(turnDisplay.status)
      : modelSwitching
      ? resolveText(state.models.switching.message)
      : modelSwitchHeld
        ? resolveText(state.models.lastOutcome.message)
        : controller.holdText
          ? controller.holdText
        : state.contextLoading
        ? workspaceText('workspace.description.composer-reading-context')
      : archivesOpen
        ? workspaceText('workspace.description.composer-archives-hidden')
      : !canInclude
        ? workspaceText('workspace.description.composer-context-unavailable')
        : contextEligible && !contextReady
          ? workspaceText('workspace.description.composer-context-on-demand')
          : state.pending && !state.sendInFlight
            ? workspaceText('workspace.description.composer-send-unresolved')
            : currentFailedAttempts().length
              ? workspaceText('workspace.description.composer-send-failed-preserved')
              : '';
    // Family projection owns which Control is lawful. sendInFlight is only transport
    // bookkeeping while the service is being re-observed.
    ui.send.hidden = canonicalNow && (state.sendInFlight || (turnDisplay !== null && !sendLawful));
    ui.stop.hidden = !(turnActive || turnCancelling);
    const sendLabel = sendLawful && turnDisplay?.primaryLabel
      ? resolveText(turnDisplay.primaryLabel)
      : workspaceText('workspace.button.conversation-send');
    ui.send.textContent = sendLabel;
    ui.send.setAttribute('aria-label', sendLabel);
    ui.send.title = sendLabel;
    const stopLabel = stopLawful && turnDisplay?.primaryLabel
      ? resolveText(turnDisplay.primaryLabel)
      : workspaceText('workspace.button.conversation-stop');
    ui.stop.textContent = stopLabel;
    ui.stop.setAttribute('aria-label', stopLabel);
    ui.stop.title = stopLabel;
    ui.stop.disabled = !stopLawful || state.sendCancelInFlight;
    const attachmentResourcesReady =
      state.attachmentDraft?.display?.requestResourcesReady !== false &&
      state.attachmentUploads.size === 0;
    ui.send.disabled = modelSwitching || modelSwitchHeld ||
      controller.inFlight ||
      (canonicalNow
        ? (turnDisplay !== null && !sendLawful) ||
          !attachmentResourcesReady ||
          (!state.pending && !ui.draft.value.trim())
        : !ui.draft.value.trim());
    renderTicket();
    renderAttachments({ canonicalNow, sendLawful, turnActive, turnCancelling });
    ui.contextShare.hidden = !controller.pageContextAllowed;
    ui.voiceInput.hidden = !controller.voiceAllowed;
    renderVoiceInput();
  };

