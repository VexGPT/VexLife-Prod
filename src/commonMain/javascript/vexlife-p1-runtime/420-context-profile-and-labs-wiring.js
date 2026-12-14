//! Owner: Context Profile + Vex Labs wiring
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const markContextProfileDirty = () => {
    state.contextProfileDirty = true;
    renderContextProfile();
  };
  ui.contextProfileChoice.addEventListener('change', () => {
    const profileRef = ui.contextProfileChoice.value;
    const active = currentContextProfile();
    if (!profileRef || profileRef === active?.profileRef) return;
    if (state.contextProfileDirty && !window.confirm(workspaceText('workspace.description.context-profile-confirm-switch-discard'))) {
      ui.contextProfileChoice.value = active?.profileRef ?? '';
      return;
    }
    void contextProfileControl(
      profileRef === 'profile.vexlife.context.product-default' ? 'RESTORE_PRODUCT_DEFAULT' : 'USE',
      profileRef === 'profile.vexlife.context.product-default' ? {} : { profileRef }
    )
      .then((result) => {
        if (result) notify(workspaceText('workspace.status.context-profile-selected').replace('{name}', String(result.profiles.active.definition.name ?? '')));
      })
      .catch((error) => notify(error instanceof Error ? error.message : workspaceText('workspace.status.context-profile-select-failed')));
  });
  ui.contextProfileName.addEventListener('input', markContextProfileDirty);
  ui.contextProfileFoundationText.addEventListener('input', () => {
    if (
      ui.contextProfileFoundationMode.value ===
        {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PRODUCT_DEFAULT.name)}}
    ) {
      ui.contextProfileFoundationMode.value =
        {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PERSONAL_FOUNDATION.name)}};
      ui.contextProfileFoundationMode.dataset.previousValue =
        {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PERSONAL_FOUNDATION.name)}};
    }
    markContextProfileDirty();
  });
  ui.contextProcessRetentionSelect.addEventListener('change', () => {
    state.contextProcessRetention =
      ui.contextProcessRetentionSelect.value === 'PREVIOUS_TURN'
        ? 'PREVIOUS_TURN'
        : 'SESSION_ONLY';
    renderVexContext();
  });
  ui.contextProfileFoundationMode.addEventListener('change', () => {
    const previousMode =
      ui.contextProfileFoundationMode.dataset.previousValue ||
      currentContextProfile()?.definition?.foundationMode ||
      {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PRODUCT_DEFAULT.name)}};
    const nextMode = ui.contextProfileFoundationMode.value;
    const productFoundation = currentProductFoundationText();
    const draft = String(ui.contextProfileFoundationText.value ?? '').trim();

    if (
      nextMode ===
        {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PERSONAL_FOUNDATION.name)}}
    ) {
      if (
        previousMode ===
          {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)}}
      ) {
        ui.contextProfileFoundationText.value =
          [productFoundation, draft].filter(Boolean).join('\n\n');
      } else if (!draft) {
        ui.contextProfileFoundationText.value = productFoundation;
      }
    } else if (
      nextMode ===
        {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PRODUCT_DEFAULT.name)}}
    ) {
      ui.contextProfileFoundationText.value = productFoundation;
    } else if (
      nextMode ===
        {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)}} &&
      previousMode !==
        {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)}}
    ) {
      ui.contextProfileFoundationText.value = '';
    }

    ui.contextProfileFoundationMode.dataset.previousValue = nextMode;
    state.contextProfileDirty = true;
    ui.contextProfileFoundationField.hidden = false;
    renderContextProfile();
  });
  ui.contextProfileSave.addEventListener('click', () => void saveContextProfile(false));
  ui.contextProfileSaveAs.addEventListener('click', () => void saveContextProfile(true));
  ui.contextProfileExport?.addEventListener('click', (event) => {
    event.preventDefault();
    void downloadProductArtifact(
      service.contextProfileExportPath,
      'vex-context.vexcontext.json'
    ).catch((error) => {
      notify(
        error instanceof Error
          ? error.message
          : workspaceText('workspace.status.local-service-not-ready')
      );
    });
  });
  ui.contextProfileRestore.addEventListener('click', () => {
    if (!window.confirm(workspaceText('workspace.description.context-profile-confirm-restore-default'))) return;
    void contextProfileControl('RESTORE_PRODUCT_DEFAULT')
      .then((result) => {
        if (result) notify(workspaceText('workspace.status.context-profile-restored-default'));
      })
      .catch((error) => notify(error instanceof Error ? error.message : workspaceText('workspace.status.context-profile-restore-failed')));
  });
  ui.contextProfileHome.addEventListener('click', () => {
    void effectFetch(service.contextProfileHomeRevealPath, {
      method: 'POST',
      headers: { accept: 'application/json' }
    })
      .then(readJson)
      .then((result) => {
        if (result?.outcome !== 'REALIZED') notify(workspaceText('workspace.status.context-profile-home-reveal-unavailable'));
      })
      .catch((error) => notify(error instanceof Error ? error.message : workspaceText('workspace.status.context-profile-home-open-failed')));
  });
  ui.contextProfileImport.addEventListener('change', () => {
    void importContextProfile(ui.contextProfileImport.files?.[0] ?? null);
  });

  ui.vexLabsTest.addEventListener('click', () => {
    state.companionMode = 'LAB';
    ui.companionMode.value = 'LAB';
    render();
    ui.vexLabsNote.textContent = workspaceText('workspace.status.vex-labs-configuration-armed');
    ui.draft.focus();
  });
  ui.vexLabsSaveSupported.addEventListener('click', () => {
    void saveVexLabsSupportedSettings();
  });
  ui.vexLabsRestore.addEventListener('click', () => {
    void vexLabsControl('control.vexlife-prod.vex-labs.restore-defaults', true);
  });
  ui.vexLabsReload.addEventListener('click', () => {
    void vexLabsControl('control.vexlife-prod.vex-labs.reload-current-conversation', false);
  });
  ui.vexLabsClear.addEventListener('click', () => {
    void vexLabsControl('control.vexlife-prod.vex-labs.clear-conversation', false);
  });
  ui.vexLabsInputBudget.addEventListener('input', () => {
    const draft = ensureVexLabsDraft();
    const value = Number(ui.vexLabsInputBudget.value);
    if (Number.isFinite(value) && value > 0) draft.inputTokenBudget = Math.floor(value);
    renderVexLabs();
  });
  ui.vexLabsMemoryBudget.addEventListener('input', () => {
    const draft = ensureVexLabsDraft();
    const value = Number(ui.vexLabsMemoryBudget.value);
    if (Number.isFinite(value) && value >= 0) draft.maximumMemoryTokens = Math.floor(value);
    renderVexLabs();
  });
  ui.vexLabsMemoryMode.addEventListener('change', () => {
    const draft = ensureVexLabsDraft();
    draft.memoryMode = ui.vexLabsMemoryMode.value === 'NONE' ? 'NONE' : 'CURRENT';
    void vexLabsControl(
      draft.memoryMode === 'NONE'
        ? 'control.vexlife-prod.vex-labs.memory-none'
        : 'control.vexlife-prod.vex-labs.memory-current',
      false
    );
  });
  ui.vexLabsFields.addEventListener('click', (event) => {
    const edit = event.target.closest('.vex-labs-field-edit');
    if (!edit) return;
    const fieldRef = String(edit.dataset.fieldRef ?? '');
    const target =
      fieldRef === vexLabsProfileBudgetFieldRef
        ? ui.vexLabsInputBudget
        : fieldRef === vexLabsMemoryBudgetFieldRef
          ? ui.vexLabsMemoryBudget
          : null;
    if (target) {
      target.focus();
      target.select();
    }
  });

