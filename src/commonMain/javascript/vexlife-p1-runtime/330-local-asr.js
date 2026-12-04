//! Owner: VexLifeLocalAsrModelsFamily
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const localAsrSelectionValue = (option) =>
    JSON.stringify([option.providerRef, option.modelRef]);

  const localAsrSpokenLanguageValue = (choice) =>
    JSON.stringify([choice.mode, choice.languageCode ?? null]);

  const localAsrSpokenLanguageLabel = (choice) => {
    if (choice.labelKey) {
      return workspaceText(choice.labelKey)
        .replace('{language}', String(choice.languageLabel ?? ''));
    }
    return String(choice.languageLabel ?? choice.languageCode ?? '');
  };

  const localAsrArtifactStatusText = (option) => {
    if (option.downloadedBytes != null) {
      return workspaceText('workspace.status.model-downloading')
        .replace('{done}', gibText(option.downloadedBytes))
        .replace('{total}', gibText(option.modelBytes));
    }
    switch (option.artifactState) {
      case {{kotlin:jsString(vexlife.localasr.VexLifeLocalAsrModelsFamily.ArtifactPresent)}}:
        return workspaceText('workspace.status.model-on-this-mac');
      case {{kotlin:jsString(vexlife.localasr.VexLifeLocalAsrModelsFamily.ArtifactPartial)}}:
        return workspaceText('workspace.status.model-partly-downloaded');
      case {{kotlin:jsString(vexlife.localasr.VexLifeLocalAsrModelsFamily.ArtifactDamaged)}}:
        return workspaceText('workspace.status.model-damaged');
      default:
        return workspaceText('workspace.status.model-not-downloaded');
    }
  };

  const renderLocalAsr = () => {
    if (!ui.localAsrSelection) return;
    const projection = state.localAsr;
    ui.localAsrSelection.replaceChildren();
    ui.localAsrModelsList?.replaceChildren();
    ui.localAsrSpokenLanguage?.replaceChildren();
    ui.localAsrComposerOutput?.replaceChildren();
    if (!projection) {
      ui.localAsrSelection.disabled = true;
      if (ui.localAsrSpokenLanguage) {
        ui.localAsrSpokenLanguage.disabled = true;
      }
      if (ui.localAsrComposerOutput) {
        ui.localAsrComposerOutput.disabled = true;
      }
      if (ui.localAsrStatus) {
        ui.localAsrStatus.textContent = workspaceText('workspace.status.local-asr-unavailable');
      }
      observeVoiceInputCapability();
      renderVoiceInput();
      return;
    }

    for (const option of projection.options ?? []) {
      const node = document.createElement('option');
      node.value = localAsrSelectionValue(option);
      node.textContent =
        option.providerLabel + ' · ' + option.modelLabel + ' · ' +
        localAsrArtifactStatusText(option);
      node.selected =
        option.providerRef === projection.selectedProviderRef &&
        option.modelRef === projection.selectedModelRef;
      node.disabled =
        !node.selected &&
        !(option.controls ?? []).some(
          (control) =>
            control.controlRef ===
            {{kotlin:jsString(vexlife.localasr.VexLifeLocalAsrModelsFamily.ControlUse)}}
        );
      ui.localAsrSelection.append(node);

      if (ui.localAsrModelsList) {
        const row = document.createElement('div');
        row.className = 'model-row';
        row.dataset.chosen = String(Boolean(option.selected));

        const name = document.createElement('div');
        name.className = 'model-name';
        name.textContent = option.providerLabel + ' · ' + option.modelLabel;

        const facts = document.createElement('div');
        facts.className = 'model-facts';
        facts.textContent =
          localAsrArtifactStatusText(option) +
          ' · ' +
          formatBytes(option.modelBytes);

        const notes = document.createElement('div');
        notes.className = 'model-notes';
        notes.textContent =
          option.selected
            ? workspaceText('workspace.label.model-chosen')
            : '';

        const controls = document.createElement('div');
        controls.className = 'model-controls';
        for (const control of option.controls ?? []) {
          const button = document.createElement('button');
          button.type = 'button';
          button.className = 'outline-button';
          button.textContent = workspaceText(control.labelKey);
          button.disabled = state.localAsrInFlight || voiceInputSessionOwnsState();
          button.addEventListener('click', () => {
            void localAsrModelControl(control.controlRef, option.modelRef);
          });
          controls.append(button);
        }

        row.append(name, facts, notes, controls);
        ui.localAsrModelsList.append(row);
      }
    }

    if (ui.localAsrStorageNote) {
      ui.localAsrStorageNote.textContent =
        projection.freeStorageBytes == null
          ? ''
          : workspaceText('workspace.label.local-asr-free-space')
              .replace('{free}', gibText(projection.freeStorageBytes));
    }

    if (ui.localAsrSpokenLanguage) {
      for (const choice of projection.spokenLanguageChoices ?? []) {
        const node = document.createElement('option');
        node.value = localAsrSpokenLanguageValue(choice);
        node.textContent = localAsrSpokenLanguageLabel(choice);
        node.selected = Boolean(choice.selected);
        node.disabled = !choice.supportedBySelectedModel && !choice.selected;
        ui.localAsrSpokenLanguage.append(node);
      }
    }

    if (ui.localAsrComposerOutput) {
      for (const choice of projection.composerOutputChoices ?? []) {
        const node = document.createElement('option');
        node.value = String(choice.mode);
        node.textContent = workspaceText(choice.labelKey);
        node.selected = Boolean(choice.selected);
        node.disabled = !choice.supportedBySelectedModel && !choice.selected;
        ui.localAsrComposerOutput.append(node);
      }
    }

    const selected = selectedLocalAsrOption();
    ui.localAsrSelection.disabled =
      state.localAsrInFlight ||
      voiceInputSessionOwnsState() ||
      !(projection.options ?? []).length;
    if (ui.localAsrSpokenLanguage) {
      ui.localAsrSpokenLanguage.disabled =
        state.localAsrInFlight ||
        voiceInputSessionOwnsState() ||
        !(projection.spokenLanguageChoices ?? []).length;
    }
    if (ui.localAsrComposerOutput) {
      ui.localAsrComposerOutput.disabled =
        state.localAsrInFlight ||
        voiceInputSessionOwnsState() ||
        !(projection.composerOutputChoices ?? []).length;
    }

    if (ui.localAsrStatus) {
      if (!selected) {
        ui.localAsrStatus.textContent = workspaceText('workspace.status.local-asr-unavailable');
      } else if (selected.currentState === 'READY') {
        ui.localAsrStatus.textContent =
          workspaceText('workspace.status.local-asr-ready')
            .replace('{provider}', selected.providerLabel)
            .replace('{model}', selected.modelLabel)
            .replace('{size}', formatBytes(selected.modelBytes));
      } else {
        const statusKey =
          selected.currentDetailRef === 'PROVIDER_SOURCE_NOT_CURRENT'
            ? 'workspace.status.local-asr-provider-not-current'
            : selected.currentDetailRef === 'PROVIDER_EXECUTABLE_UNAVAILABLE'
              ? 'workspace.status.local-asr-runtime-unavailable'
              : selected.currentDetailRef === 'MODEL_UNAVAILABLE'
                ? 'workspace.status.local-asr-model-unavailable'
                : selected.currentDetailRef === 'MODEL_DIGEST_NOT_CURRENT'
                  ? 'workspace.status.local-asr-model-not-current'
                  : 'workspace.status.local-asr-unavailable';
        ui.localAsrStatus.textContent = workspaceText(statusKey);
      }
    }

    observeVoiceInputCapability();
    renderVoiceInput();
  };

  // Presentation-local ordering only; Local ASR meaning remains in its owners.
  let localAsrStreamSequence = 0;

  const applyLocalAsrProjection = (projection) => {
    state.localAsr = projection;
    renderLocalAsr();
    return projection;
  };

  const applyLocalAsrSnapshot = (projection, observedSequence) => {
    if (localAsrStreamSequence !== observedSequence) return projection;
    return applyLocalAsrProjection(projection);
  };

  const loadLocalAsr = async () => {
    const observedSequence = localAsrStreamSequence;
    const response = await productFetch(service.localAsrPath, {
      headers: { accept: 'application/json' },
      cache: 'no-store'
    });
    return applyLocalAsrSnapshot(
      await readJson(response),
      observedSequence
    );
  };

  const observeLocalAsr = async () => {
    for (;;) {
      try {
        const response = await productFetch(service.localAsrEventsPath, {
          headers: { accept: 'text/event-stream' },
          cache: 'no-store'
        });
        if (!response.ok) {
          await readJson(response);
          throw new Error(workspaceText('workspace.status.local-asr-unavailable'));
        }
        await readEventStream(response, (projection) => {
          localAsrStreamSequence += 1;
          applyLocalAsrProjection(projection);
          return false;
        });
      } catch {
        // Local ASR owners retain current state. Reconnect this presentation
        // subscription rather than rediscovering download progress every second.
      }
      await new Promise((resolve) => window.setTimeout(resolve, 1000));
    }
  };

  const selectLocalAsr = async (providerRef, modelRef) => {
    if (state.localAsrInFlight) return;
    if (voiceInputSessionOwnsState()) {
      if (dictation.desiredActive) {
        await applyVoiceInputControl({
          controlRef: voiceInput.control.stop,
          abort: true
        });
      }
      if (voiceInputSessionOwnsState()) return;
    }
    state.localAsrInFlight = true;
    renderLocalAsr();
    try {
      const observedSequence = localAsrStreamSequence;
      const response = await effectFetch(service.localAsrPath, {
        method: 'POST',
        headers: {
          'content-type': 'application/json',
          accept: 'application/json'
        },
        body: JSON.stringify({ providerRef, modelRef })
      });
      const projection = await readJson(response);
      applyLocalAsrSnapshot(projection, observedSequence);
      const selected = selectedLocalAsrOption(projection);
      notify(
        selected
          ? workspaceText('workspace.status.local-asr-selected')
              .replace('{provider}', selected.providerLabel)
              .replace('{model}', selected.modelLabel)
          : workspaceText('workspace.status.local-asr-unavailable')
      );
    } catch (error) {
      notify(
        error instanceof Error
          ? error.message
          : workspaceText('workspace.status.local-asr-unavailable')
      );
    } finally {
      state.localAsrInFlight = false;
      renderLocalAsr();
    }
  };

  const localAsrModelControl = async (controlRef, modelRef) => {
    if (state.localAsrInFlight) return;
    if (
      controlRef ===
        {{kotlin:jsString(vexlife.localasr.VexLifeLocalAsrModelsFamily.ControlRemove)}} &&
      !window.confirm(workspaceText('workspace.button.model-remove') + '?')
    ) {
      return;
    }
    if (voiceInputSessionOwnsState()) {
      if (dictation.desiredActive) {
        await applyVoiceInputControl({
          controlRef: voiceInput.control.stop,
          abort: true
        });
      }
      if (voiceInputSessionOwnsState()) return;
    }
    state.localAsrInFlight = true;
    renderLocalAsr();
    try {
      const observedSequence = localAsrStreamSequence;
      const response = await effectFetch(service.localAsrModelControlPath, {
        method: 'POST',
        headers: {
          'content-type': 'application/json',
          accept: 'application/json'
        },
        body: JSON.stringify({
          controlRef: String(controlRef),
          modelRef: String(modelRef)
        })
      });
      applyLocalAsrSnapshot(await readJson(response), observedSequence);
      observeVoiceInputCapability();
    } catch (error) {
      notify(
        error instanceof Error
          ? error.message
          : workspaceText('workspace.status.model-control-not-lawful')
      );
    } finally {
      state.localAsrInFlight = false;
      renderLocalAsr();
    }
  };

  const selectLocalAsrSpokenLanguage = async (mode, languageCode) => {
    if (state.localAsrInFlight) return;
    if (voiceInputSessionOwnsState()) {
      if (dictation.desiredActive) {
        await applyVoiceInputControl({
          controlRef: voiceInput.control.stop,
          abort: true
        });
      }
      if (voiceInputSessionOwnsState()) return;
    }
    state.localAsrInFlight = true;
    renderLocalAsr();
    try {
      const observedSequence = localAsrStreamSequence;
      const response = await effectFetch(service.localAsrSpokenLanguagePath, {
        method: 'POST',
        headers: {
          'content-type': 'application/json',
          accept: 'application/json'
        },
        body: JSON.stringify({
          mode: String(mode),
          languageCode: languageCode == null ? null : String(languageCode)
        })
      });
      applyLocalAsrSnapshot(await readJson(response), observedSequence);
      observeVoiceInputCapability();
    } catch (error) {
      notify(
        error instanceof Error
          ? error.message
          : workspaceText('workspace.status.local-asr-unavailable')
      );
    } finally {
      state.localAsrInFlight = false;
      renderLocalAsr();
    }
  };

  const selectLocalAsrComposerOutput = async (mode) => {
    if (state.localAsrInFlight) return;
    if (voiceInputSessionOwnsState()) {
      if (dictation.desiredActive) {
        await applyVoiceInputControl({
          controlRef: voiceInput.control.stop,
          abort: true
        });
      }
      if (voiceInputSessionOwnsState()) return;
    }
    state.localAsrInFlight = true;
    renderLocalAsr();
    try {
      const observedSequence = localAsrStreamSequence;
      const response = await effectFetch(service.localAsrComposerOutputPath, {
        method: 'POST',
        headers: {
          'content-type': 'application/json',
          accept: 'application/json'
        },
        body: JSON.stringify({ mode: String(mode) })
      });
      applyLocalAsrSnapshot(await readJson(response), observedSequence);
      observeVoiceInputCapability();
    } catch (error) {
      notify(
        error instanceof Error
          ? error.message
          : workspaceText('workspace.status.local-asr-unavailable')
      );
    } finally {
      state.localAsrInFlight = false;
      renderLocalAsr();
    }
  };

