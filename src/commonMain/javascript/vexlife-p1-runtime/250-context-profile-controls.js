//! Owner: Context Profile + Vex Labs loads and controls
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const loadContextProfiles = async () => {
    const response = await productFetch(service.contextProfilesPath, {
      headers: { accept: 'application/json' },
      cache: 'no-store'
    });
    state.contextProfiles = await readJson(response);
    state.contextProfileDirty = false;
    renderVexContext();
    return state.contextProfiles;
  };

  const loadFoundationalField = async () => {
    const response = await productFetch(service.foundationalFieldPath, {
      headers: { accept: 'application/json' },
      cache: 'no-store'
    });
    state.foundationalField = await readJson(response);
    renderVexContext();
    return state.foundationalField;
  };

  const contextProfileControl = async (controlRef, body = {}) => {
    if (state.contextProfileInFlight) return null;
    state.contextProfileInFlight = true;
    renderContextProfile();
    try {
      const response = await effectFetch(service.contextProfilesControlPath, {
        method: 'POST',
        headers: { 'content-type': 'application/json', accept: 'application/json' },
        body: JSON.stringify({ controlRef, ...body })
      });
      const result = await readJson(response);
      state.contextProfiles = result.profiles;
      state.contextProfileDirty = false;
      renderVexContext();
      return result;
    } finally {
      state.contextProfileInFlight = false;
      renderContextProfile();
    }
  };

  const loadVexLabs = async (resetDraft = false) => {
    const response = await productFetch(service.vexLabsPath, {
      headers: { accept: 'application/json' },
      cache: 'no-store'
    });
    state.vexLabs = await readJson(response);
    if (resetDraft || !state.vexLabsDraft) {
      const defaults = state.vexLabs.defaults;
      state.vexLabsDraft = {
        inputTokenBudget: Number(defaults.inputTokenBudget),
        maximumMemoryTokens: Number(defaults.maximumMemoryTokens),
        memoryMode: String(state.vexLabs.memoryMode ?? defaults.memoryMode)
      };
    }
    renderVexLabs();
    if (isVexLabs()) renderTimeline();
    return state.vexLabs;
  };

  const vexLabsControl = async (controlRef, resetDraft = false) => {
    if (state.vexLabsInFlight) return null;
    state.vexLabsInFlight = true;
    renderVexLabs();
    try {
      const response = await effectFetch(service.vexLabsControlPath, {
        method: 'POST',
        headers: { 'content-type': 'application/json', accept: 'application/json' },
        body: JSON.stringify({ controlRef })
      });
      const result = await readJson(response);
      state.vexLabs = result.projection;
      state.vexLabsLastResult = null;
      if (resetDraft) {
        const defaults = state.vexLabs.defaults;
        state.vexLabsDraft = {
          inputTokenBudget: Number(defaults.inputTokenBudget),
          maximumMemoryTokens: Number(defaults.maximumMemoryTokens),
          memoryMode: String(state.vexLabs.memoryMode ?? defaults.memoryMode)
        };
      }
      return result;
    } finally {
      state.vexLabsInFlight = false;
      renderVexLabs();
      renderTimeline();
      renderComposer();
    }
  };

  const saveVexLabsSupportedSettings = async () => {
    const draft = ensureVexLabsDraft();
    if (!vexLabsDraftMatchesLastTest()) {
      notify(workspaceText('workspace.status.vex-labs-test-before-save'));
      return;
    }
    const active = currentContextProfile();
    if (!active) {
      notify(workspaceText('workspace.status.vex-labs-profile-not-loaded'));
      return;
    }
    const definition = {
      ...active.definition,
      schemaVersion: 'vexlife-prod.context-profile/v3',
      inputTokenBudget: Number(draft.inputTokenBudget)
    };
    const saveAs = Boolean(active.productDefault);
    if (saveAs) {
      const name = window.prompt(
        workspaceText('workspace.description.vex-labs-save-name-prompt'),
        workspaceText('workspace.label.vex-labs-save-name-default')
          .replace(
            '{budget}',
            Number(draft.inputTokenBudget)
              .toLocaleString(document.documentElement.lang || undefined)
          )
      );
      if (!name) return;
      definition.name = name.trim();
    }
    try {
      const result = await contextProfileControl(
        saveAs ? 'SAVE_AS' : 'SAVE',
        saveAs
          ? { definition }
          : { profileRef: active.profileRef, definition }
      );
      if (!result) return;
      await loadVexLabs(true);
      notify(
        workspaceText('workspace.status.vex-labs-saved-supported')
          .replace('{name}', String(result.profiles.active.definition.name ?? ''))
      );
    } catch (error) {
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.vex-labs-save-failed'));
    }
  };

  const sendVexLabs = async () => {
    if (state.vexLabsInFlight) return;
    const content = ui.draft.value.trim();
    if (!content) return;
    const draft = ensureVexLabsDraft();
    state.vexLabsInFlight = true;
    state.vexLabsPending = content;
    ui.draft.value = '';
    renderTimeline();
    renderComposer();
    renderVexLabs();
    try {
      const response = await effectFetch(service.vexLabsSendPath, {
        method: 'POST',
        headers: { 'content-type': 'application/json', accept: 'application/json' },
        body: JSON.stringify({
          content,
          inputTokenBudget: Number(draft.inputTokenBudget),
          maximumMemoryTokens: Number(draft.maximumMemoryTokens),
          memoryMode: String(draft.memoryMode)
        })
      });
      const result = await readJson(response);
      state.vexLabs = result.projection;
      if (result.realConversationMutationPerformed || result.realMemoryMutationPerformed) {
        throw new Error(workspaceText('workspace.status.vex-labs-real-state-mutation'));
      }
      if (result.state === 'HELD_CONTEXT_BUDGET') {
        state.vexLabsLastResult = null;
        ui.draft.value = content;
        sizeDraft();
        const detail = vexLabsAdmissionText(result.admission);
        notify(detail || workspaceText('workspace.status.vex-labs-context-budget-held'));
      } else {
        state.vexLabsLastResult = result;
      }
    } catch (error) {
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.vex-labs-turn-failed'));
    } finally {
      state.vexLabsPending = null;
      state.vexLabsInFlight = false;
      renderVexLabs();
      renderTimeline();
      renderComposer();
      ui.draft.focus();
    }
  };

  const saveContextProfile = async (saveAs) => {
    const definition = profileDefinitionFromForm();
    if (
      definition.foundationMode !== {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PRODUCT_DEFAULT.name)}} &&
      !definition.foundationText
    ) {
      notify(workspaceText('workspace.status.context-profile-foundation-required'));
      return;
    }
    const active = currentContextProfile();
    const createNew = Boolean(saveAs || active?.productDefault);
    if (createNew) {
      const name = window.prompt(
        workspaceText('workspace.description.context-profile-name-prompt'),
        definition.name === 'VexLife Default'
          ? workspaceText('workspace.label.context-profile-new-name-default')
          : definition.name
      );
      if (!name) return;
      definition.name = name.trim();
    }
    try {
      const result = await contextProfileControl(
        createNew ? 'SAVE_AS' : 'SAVE',
        createNew
          ? { definition }
          : { profileRef: active?.profileRef, definition }
      );
      if (!result) return;
      const profile = result.profiles.active;
      notify(
        workspaceText('workspace.status.context-profile-saved')
          .replace('{name}', String(profile.definition.name ?? '')) +
        (definition.foundationMode === {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)}}
          ? ' ' + workspaceText('workspace.description.context-profile-saved-extension')
          : '')
      );
    } catch (error) {
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.context-profile-save-failed'));
    }
  };

  const importContextProfile = async (file) => {
    if (!file) return;
    try {
      const portable = JSON.parse(await file.text());
      const name = String(portable.name ?? workspaceText('workspace.label.context-profile-imported-fallback'));
      const mode = String(portable.foundationMode ?? '');
      const modeLabel =
        mode === {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PERSONAL_FOUNDATION.name)}}
          ? workspaceText('workspace.label.context-profile-foundation-text')
          : mode === {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)}}
            ? workspaceText('workspace.label.context-profile-foundation-extended')
            : mode === {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PRODUCT_DEFAULT.name)}}
              ? workspaceText('workspace.label.context-profile-foundation-product')
              : mode;
      if (!window.confirm(
        workspaceText('workspace.description.context-profile-import-confirm')
          .replace('{name}', name)
          .replace('{mode}', modeLabel)
      )) return;
      const result = await contextProfileControl('IMPORT', { portable });
      if (result) {
        notify(
          workspaceText('workspace.status.context-profile-imported')
            .replace('{name}', String(result.profiles.active.definition.name ?? ''))
        );
      }
    } catch (error) {
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.context-profile-import-invalid'));
    } finally {
      ui.contextProfileImport.value = '';
    }
  };

