//! Owner: VexLifePrivateModeFamily
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  // Private mode: semantics and copy come from the service (VexLifePrivateModeFamily). The
  // private transcript exists only in the running service; this renderer only shows it.
  const isPrivate = () => state.privateMode?.state === {{kotlin:jsString(vexlife.continuity.VexLifePrivateModeFamily.StatePrivate)}};

  const renderPrivate = () => {
    const display = state.privateMode?.display;
    const privateNow = isPrivate();
    renderCompanionHead();
    ui.privateMode.setAttribute('aria-pressed', String(privateNow));
    ui.privateMode.dataset.private = String(privateNow);
    const privateLabel =
      display ? resolveText(display.label) : workspaceText('workspace.status.private-kept');
    ui.privateModeLabel.textContent = privateLabel;
    const detail = display ? resolveText(display.detail) : workspaceText('workspace.description.private-kept');
    const primaryLabel = display ? resolveText(display.primaryLabel) : workspaceText('workspace.button.private-begin');
    ui.privateMode.title = detail + ' (' + primaryLabel + ')';
    ui.privateMode.setAttribute(
      'aria-label',
      workspaceText('workspace.label.conversation-persistence') + ': ' + privateLabel + '. ' + primaryLabel + '.'
    );
    ui.privateMode.disabled = !display || state.privateInFlight;
    root.dataset.vexPrivate = String(privateNow);
    ui.privateBanner.hidden = !privateNow;
    if (!privateNow) return;
    ui.privateBannerText.textContent =
      display?.banner ? resolveText(display.banner) : workspaceText('workspace.description.private-banner');
    const notes = (state.privateMode?.keptNotes ?? []).map((note) => {
      const item = document.createElement('li');
      item.textContent = workspaceText('workspace.label.private-note-kept').replace('{note}', String(note));
      return item;
    });
    ui.privateNotes.replaceChildren(...notes);
    const proposal = state.privateMode?.proposedNoteOrNull;
    ui.privateProposal.hidden = !proposal;
    ui.privateProposalText.textContent = proposal
      ? workspaceText('workspace.label.private-note-proposal').replace('{note}', String(proposal))
      : '';
    ui.privatePropose.hidden = Boolean(proposal);
    ui.privatePropose.disabled = state.privateInFlight || !(state.privateMode?.exchanges ?? []).length;
    ui.privateKeep.disabled = state.privateInFlight;
    ui.privateDecline.disabled = state.privateInFlight;
  };

  const loadPrivate = async () => {
    const response = await productFetch(service.privatePath, { headers: { accept: 'application/json' }, cache: 'no-store' });
    const wasPrivate = isPrivate();
    state.privateMode = await readJson(response);
    renderPrivate();
    if (wasPrivate !== isPrivate()) renderTimeline();
    if (state.app === apps.archives) renderArchives();
    return state.privateMode;
  };

  const privatePost = async (path, body) => {
    state.privateInFlight = true;
    renderPrivate();
    try {
      const response = await effectFetch(path, {
        method: 'POST',
        headers: { 'content-type': 'application/json', accept: 'application/json' },
        body: JSON.stringify(body ?? {})
      });
      const value = await readJson(response);
      state.privateMode = value?.private ?? value;
    } finally {
      state.privateInFlight = false;
    }
    renderPrivate();
    renderTimeline();
    renderComposer();
    if (state.app === apps.archives) renderArchives();
  };

  const togglePrivate = async () => {
    const controlRef = state.privateMode?.display?.primaryControlRef;
    if (!controlRef || state.privateInFlight || state.sendInFlight) return;
    try {
      await privatePost(service.privateControlPath, {
        controlRef,
        requestRef: 'request.vexlife-prod.private.' + crypto.randomUUID().toLowerCase()
      });
      notify(workspaceText(isPrivate()
        ? 'workspace.status.private-enabled-notice'
        : 'workspace.status.private-disabled-notice'));
    } catch (error) {
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.private-change-failed'));
      await loadPrivate().catch(() => {});
    }
  };

  const sendPrivate = async () => {
    const content = ui.draft.value.trim();
    if (!content || state.privateInFlight) return;
    state.privatePending = content;
    ui.draft.value = '';
    sizeDraft();
    renderTimeline();
    try {
      if (speech.settings.enabled) audioContext();
      await privatePost(service.privateSendPath, { content });
      const exchanges = state.privateMode?.exchanges ?? [];
      if (speech.settings.enabled && exchanges.length) {
        enqueueSpeech(exchanges[exchanges.length - 1].vex, 'private.' + exchanges.length * 2);
      }
    } catch (error) {
      if (!ui.draft.value) ui.draft.value = content;
      sizeDraft();
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.private-send-failed'));
    } finally {
      state.privatePending = null;
      renderTimeline();
      renderComposer();
    }
  };

