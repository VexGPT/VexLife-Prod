//! Owner: Startup + header/private wiring
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  loadThoughtVisibility();
  applyTheme();
  initializeQuickActions();
  renderQuickActions();
  applySplit();
  render();

  ui.addressForm.addEventListener('submit', (event) => {
    event.preventDefault();
    try {
      navigate(ui.query.value);
      ui.query.blur();
      ui.addressError.hidden = true;
    } catch (error) {
      ui.addressError.textContent = error instanceof Error ? error.message : workspaceText('workspace.status.browser-open-failed');
      ui.addressError.hidden = false;
    }
  });
  ui.query.addEventListener('input', () => { ui.addressError.hidden = true; });
  ui.reload.addEventListener('click', () => {
    try { navigate(ui.query.value); } catch (error) { notify(error.message); }
  });
  ui.appSelector.addEventListener('change', () => chooseApp(ui.appSelector.value));
  ui.replyLanguage.addEventListener('change', () => void chooseLanguage('replyLanguage', ui.replyLanguage.value));
  ui.screenLanguage.addEventListener('change', () => void chooseLanguage('screenLanguage', ui.screenLanguage.value));
  ui.privateMode.addEventListener('click', () => void togglePrivate());
  ui.privatePropose.addEventListener('click', () => {
    void privatePost(service.privateNoteProposePath, {}).catch((error) =>
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.private-note-propose-failed')));
  });
  ui.privateKeep.addEventListener('click', () => {
    const text = state.privateMode?.proposedNoteOrNull;
    if (!text) return;
    void privatePost(service.privateNoteKeepPath, { text }).catch((error) =>
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.private-note-keep-failed')));
  });
  ui.privateDecline.addEventListener('click', () => {
    void privatePost(service.privateNoteDeclinePath, {}).catch(() => {});
  });
  ui.archivesTimeline.addEventListener('click', (event) => {
    const text = event.target.closest('.archives-entry p');
    if (text) text.dataset.open = String(text.dataset.open !== 'true');
  });

