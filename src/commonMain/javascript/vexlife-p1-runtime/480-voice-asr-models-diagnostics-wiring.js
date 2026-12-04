//! Owner: Voice Input, Local ASR, Models, Diagnostics wiring
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  observeVoiceInputCapability();
  renderVoiceInput();
  // Local ASR currentness is independent from Conversation/Context/Release startup.
  // One bounded retry covers setup/service convergence without creating stable polling.
  void loadLocalAsr().catch(() => {
    window.setTimeout(() => {
      void loadLocalAsr().catch(() => {
        observeVoiceInputCapability();
        renderVoiceInput();
      });
    }, 1000);
  });

  void loadWorkspaceStrings().catch(() => applyStaticText());
  ui.modelImportCheck?.addEventListener('click', () => { void checkModelImport(); });
  ui.modelImportUrl?.addEventListener('keydown', (event) => { if (event.key === 'Enter') { event.preventDefault(); void checkModelImport(); } });
  ui.modelImportAdd?.addEventListener('click', () => { void addModelImport(); });


  ui.localAsrSelection?.addEventListener('change', () => {
    try {
      const [providerRef, modelRef] =
        JSON.parse(ui.localAsrSelection.value);
      void selectLocalAsr(
        String(providerRef),
        String(modelRef)
      );
    } catch {
      notify(workspaceText('workspace.status.local-asr-unavailable'));
    }
  });
  ui.localAsrSpokenLanguage?.addEventListener('change', () => {
    try {
      const [mode, languageCode] =
        JSON.parse(ui.localAsrSpokenLanguage.value);
      void selectLocalAsrSpokenLanguage(
        String(mode),
        languageCode == null ? null : String(languageCode)
      );
    } catch {
      notify(workspaceText('workspace.status.local-asr-unavailable'));
    }
  });
  ui.localAsrComposerOutput?.addEventListener('change', () => {
    void selectLocalAsrComposerOutput(
      ui.localAsrComposerOutput.value
    );
  });

  ui.diagnosticsEnhanced?.addEventListener('click', () => {
    const controlRef = ui.diagnosticsEnhanced.dataset.controlRef;
    if (controlRef) void diagnosticsControl(controlRef);
  });
  ui.diagnosticsClear?.addEventListener('click', () => {
    if (window.confirm(workspaceText('workspace.description.diagnostics-clear-confirm'))) void diagnosticsControl('CLEAR_HISTORY');
  });
  ui.diagnosticsExport?.addEventListener('click', (event) => {
    event.preventDefault();
    void downloadProductArtifact(
      service.diagnosticsExportPath,
      'vexlife-debug.zip'
    ).catch((error) => {
      notify(
        error instanceof Error
          ? error.message
          : workspaceText('workspace.status.diagnostics-unavailable')
      );
    });
  });

