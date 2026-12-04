//! Owner: VexLifeModelsFamily + partner API connections
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const gibText = (bytes) => (Number(bytes) / 1073741824).toFixed(1);

  const sourceRows = () =>
    state.modelSources?.models?.rows || [];

  const sourceRowLabel = (row) => {
    if (!row) return '';
    const local =
      (state.models?.models || []).find((model) => model.handle === row.handle);
    return local?.label ?? String(row.modelRef ?? row.handle ?? '');
  };

  const servingSourceRow = () => {
    const serving = state.modelSources?.inference?.serving ?? null;
    return serving
      ? sourceRows().find((row) => row.handle === serving.handle) ?? null
      : null;
  };

  const selectedSourceRow = () =>
    sourceRows().find((row) => row.targeted) ?? null;

  const servingModelLabel = () =>
    sourceRowLabel(servingSourceRow()) ||
    (state.models?.models || []).find((model) => model.serving)?.label ||
    '';

  const selectedModel = () => {
    const selected = selectedSourceRow();
    if (!selected || selected.sourceKind !== 'LOCAL') return null;
    return (state.models?.models || []).find((model) => model.handle === selected.handle) ?? null;
  };

  const modelHasControl = (model, controlRef) =>
    (model?.display?.controls || []).some((control) => control.controlRef === controlRef);

  const modelResourceFacts = (model) =>
    model.recommendedMemoryBytes == null
      ? workspaceText('workspace.label.model-facts-memory-unestablished').replace('{size}', gibText(model.totalBytes))
      : workspaceText('workspace.label.model-facts')
          .replace('{size}', gibText(model.totalBytes))
          .replace('{memory}', gibText(model.recommendedMemoryBytes))
          .replace('{fit}', workspaceText(model.fitsThisMac === true ? 'workspace.label.model-fits' : model.fitsThisMac === false ? 'workspace.label.model-tight' : 'workspace.label.model-memory-unestablished'));

  const modelCapabilityFacts = (model) =>
    (model?.capabilities?.displayFacts || []).map((fact) =>
      [resolveText(fact.label), resolveText(fact.status)]
        .filter(Boolean)
        .join(': ')
    );

  const partnerProviderConfigured = (providerRef) =>
    (state.modelSources?.models?.rows || []).some(
      (row) =>
        row.sourceKind === 'PARTNER' &&
        row.providerRef === providerRef &&
        row.partnerConnectionStanding &&
        row.partnerConnectionStanding !== 'NEEDS_CREDENTIAL'
    );

  const renderPartnerApiConnection = () => {
    if (!ui.partnerApiProvider || !ui.partnerApiConnect) return;
    const availability = state.partnerConnectionAvailability;
    const currentProvider =
      partnerProviders.find((provider) => provider.providerRef === ui.partnerApiProvider.value) ??
      partnerProviders[0] ??
      null;
    const selectedProviderRef = currentProvider?.providerRef ?? '';
    const options = partnerProviders.map((provider) => {
      const option = document.createElement('option');
      option.value = provider.providerRef;
      option.textContent = provider.label;
      option.selected = provider.providerRef === selectedProviderRef;
      return option;
    });
    ui.partnerApiProvider.replaceChildren(...options);

    const enabled =
      availability?.connectEnabled === true &&
      !state.partnerConnectionInFlight;
    const selected =
      partnerProviders.find((provider) => provider.providerRef === ui.partnerApiProvider.value) ??
      partnerProviders[0] ??
      null;

    ui.partnerApiProvider.disabled = !enabled;
    if (ui.partnerApiCredential) {
      ui.partnerApiCredential.disabled = !enabled;
    }
    if (ui.partnerApiWorkspaceField) {
      ui.partnerApiWorkspaceField.hidden = selected?.workspaceOptional !== true;
    }
    if (ui.partnerApiWorkspace) {
      ui.partnerApiWorkspace.disabled = !enabled || selected?.workspaceOptional !== true;
    }

    const hasCredential =
      Boolean(String(ui.partnerApiCredential?.value ?? ''));
    ui.partnerApiConnect.disabled = !enabled || !hasCredential;
    ui.partnerApiConnect.onclick = () => {
      if (!ui.partnerApiConnect.disabled) void connectPartnerApi();
    };
    ui.partnerApiProvider.onchange = () => renderPartnerApiConnection();
    if (ui.partnerApiCredential) {
      ui.partnerApiCredential.oninput = () => renderPartnerApiConnection();
    }

    if (availability?.state === service.partnerConnectionHeldFunding) {
      if (ui.partnerApiCard) ui.partnerApiCard.dataset.state = 'held';
      if (ui.partnerApiState) {
        ui.partnerApiState.dataset.state = 'held';
        ui.partnerApiState.textContent = workspaceText('workspace.status.partner-api-held-funding');
      }
      if (ui.partnerApiStatus) {
        ui.partnerApiStatus.textContent = workspaceText('workspace.status.partner-api-held-funding');
      }
      if (ui.partnerApiNote) {
        ui.partnerApiNote.textContent = workspaceText('workspace.description.partner-api-held-funding');
      }
    } else if (availability?.connectEnabled === true) {
      if (ui.partnerApiCard) ui.partnerApiCard.dataset.state = 'ready';
      if (ui.partnerApiState) {
        ui.partnerApiState.dataset.state = 'ready';
        ui.partnerApiState.textContent = workspaceText('workspace.status.partner-api-ready');
      }
      if (ui.partnerApiStatus) {
        const row =
          (state.modelSources?.models?.rows || []).find(
            (candidate) =>
              candidate.sourceKind === 'PARTNER' &&
              candidate.providerRef === selected?.providerRef
          ) ?? null;
        ui.partnerApiStatus.textContent =
          row?.partnerConnectionStanding
            ? workspaceText('workspace.status.partner-api-ready') + ' · ' + row.partnerConnectionStanding
            : workspaceText('workspace.status.partner-api-ready');
      }
      if (ui.partnerApiNote) ui.partnerApiNote.textContent = '';
    } else {
      if (ui.partnerApiCard) ui.partnerApiCard.dataset.state = 'unavailable';
      if (ui.partnerApiState) {
        ui.partnerApiState.dataset.state = 'unavailable';
        ui.partnerApiState.textContent = workspaceText('workspace.status.partner-api-unavailable');
      }
      if (ui.partnerApiStatus) {
        ui.partnerApiStatus.textContent = workspaceText('workspace.status.partner-api-unavailable');
      }
      if (ui.partnerApiNote) ui.partnerApiNote.textContent = '';
    }
  };

  const loadPartnerConnectionAvailability = async () => {
    const response = await productFetch(
      service.partnerConnectionsPath,
      { headers: { accept: 'application/json' }, cache: 'no-store' }
    );
    state.partnerConnectionAvailability = await readJson(response);
    renderPartnerApiConnection();
    return state.partnerConnectionAvailability;
  };

  const connectPartnerApi = async () => {
    if (state.partnerConnectionInFlight) return;
    if (state.partnerConnectionAvailability?.connectEnabled !== true) return;
    const provider =
      partnerProviders.find(
        (candidate) => candidate.providerRef === ui.partnerApiProvider?.value
      ) ?? null;
    if (!provider || !ui.partnerApiCredential) return;

    let secretText = String(ui.partnerApiCredential.value ?? '');
    if (!secretText) return;
    const secretBytes = new TextEncoder().encode(secretText);
    secretText = '';
    ui.partnerApiCredential.value = '';

    const headers = new Headers({
      'content-type': 'application/octet-stream',
      accept: 'application/json'
    });
    headers.set(service.partnerConnectionControlHeader, partnerProviderConfigured(provider.providerRef)
      ? service.partnerConnectionControlReplace
      : service.partnerConnectionControlConnect);
    headers.set(service.partnerConnectionProviderRefHeader, provider.providerRef);
    const workspaceId = String(ui.partnerApiWorkspace?.value ?? '').trim();
    if (provider.workspaceOptional && workspaceId) {
      headers.set(service.partnerConnectionWorkspaceIdHeader, workspaceId);
    }

    state.partnerConnectionInFlight = true;
    renderPartnerApiConnection();
    try {
      const response = await effectFetch(
        service.partnerConnectionsControlPath,
        { method: 'POST', headers, body: secretBytes }
      );
      await readJson(response);
      notify(workspaceText('workspace.status.partner-api-connected'));
      await Promise.all([
        loadPartnerConnectionAvailability(),
        loadModels()
      ]);
    } catch (error) {
      notify(workspaceText('workspace.status.partner-api-unavailable'));
      if (ui.partnerApiStatus) {
        ui.partnerApiStatus.textContent =
          error instanceof Error
            ? error.message
            : workspaceText('workspace.status.partner-api-unavailable');
      }
    } finally {
      secretBytes.fill(0);
      state.partnerConnectionInFlight = false;
      renderPartnerApiConnection();
    }
  };

  // Settings -> Models. Selection, launch configuration and activation remain separate
  // Controls. The renderer never turns a selection/config edit into a runtime effect.
  const renderModels = () => {
    if (!ui.modelsList) return;
    ui.modelsList.textContent = '';
    const projection = state.models;
    if (!projection) return;

    const models = projection.models || [];
    const sourceProjection = state.modelSources?.models ?? null;
    const rows = sourceProjection?.rows ?? [];
    const selectedSource = selectedSourceRow();
    const servingSource = servingSourceRow();
    const selected = selectedModel();
    const serving =
      servingSource?.sourceKind === 'LOCAL'
        ? models.find((model) => model.handle === servingSource.handle) ?? null
        : null;
    const modelImport = projection.modelImport ?? null;

    if (ui.modelImportCheck) ui.modelImportCheck.disabled = state.modelImportInFlight;
    if (ui.modelImportUrl) ui.modelImportUrl.disabled = state.modelImportInFlight;
    if (ui.modelImportResult) {
      ui.modelImportResult.textContent = modelImport?.message ? resolveText(modelImport.message) : '';
    }
    if (ui.modelImportFacts) {
      ui.modelImportFacts.textContent =
        modelImport && modelImport.state !== 'HELD' && modelImport.totalBytes != null
          ? workspaceText('workspace.label.model-import-facts')
              .replace('{size}', gibText(modelImport.totalBytes))
              .replace('{license}', modelImport.providerLicense ?? '')
              .replace('{revision}', String(modelImport.providerRevision ?? '').slice(0, 12))
          : '';
    }
    if (ui.modelImportAdd) {
      ui.modelImportAdd.hidden = modelImport?.state !== 'READY';
      ui.modelImportAdd.disabled = state.modelImportInFlight || modelImport?.state !== 'READY';
      ui.modelImportAdd.dataset.importRef = modelImport?.importRef ?? '';
    }

    if (ui.modelsCurrentState) {
      const stateParts = [
        workspaceText('workspace.label.model-state-serving').replace(
          '{model}',
          servingSource ? sourceRowLabel(servingSource) : workspaceText('workspace.label.model-none')
        )
      ];
      if (
        selectedSource &&
        (!servingSource || selectedSource.handle !== servingSource.handle)
      ) {
        stateParts.push(
          workspaceText('workspace.label.model-state-selected')
            .replace('{model}', sourceRowLabel(selectedSource))
        );
      }
      if (projection.switching) {
        stateParts.push(resolveText(projection.switching.message));
      } else if (selected?.runtimeConfigurationPending) {
        stateParts.push(workspaceText('workspace.status.model-runtime-configuration-pending'));
      }
      ui.modelsCurrentState.textContent = stateParts.join(' · ');
    }

    if (ui.modelChoice) {
      const options = rows.map((row) => {
        const option = document.createElement('option');
        option.value = row.handle;
        const local =
          row.sourceKind === 'LOCAL'
            ? models.find((model) => model.handle === row.handle) ?? null
            : null;
        const standing =
          local
            ? resolveText(local.display.status)
            : [row.providerRef, row.partnerConnectionStanding, row.partnerSupportStanding]
                .filter(Boolean)
                .join(' · ');
        option.textContent =
          [sourceRowLabel(row), standing]
            .filter(Boolean)
            .join(' · ');
        option.selected = Boolean(row.targeted);
        return option;
      });
      ui.modelChoice.replaceChildren(...options);
      ui.modelChoice.disabled =
        state.modelsInFlight ||
        Boolean(projection.switching) ||
        rows.length === 0;
      ui.modelChoice.onchange = () => {
        const handle = ui.modelChoice.value;
        const row = rows.find((candidate) => candidate.handle === handle);
        if (row && !row.targeted) {
          void modelControl({{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlSelect)}}, handle);
        }
      };
    }

    if (selected) {
      const status = selected.downloadedBytes != null
        ? workspaceText('workspace.status.model-downloading')
            .replace('{done}', gibText(selected.downloadedBytes))
            .replace('{total}', gibText(selected.totalBytes))
        : resolveText(selected.display.status);

      if (ui.modelChoiceFacts) {
        ui.modelChoiceFacts.textContent = status + ' · ' + modelResourceFacts(selected);
      }

      if (ui.modelChoiceNotes) {
        ui.modelChoiceNotes.textContent = [
          ...(selected.display.notes || []).map(resolveText),
          ...modelCapabilityFacts(selected),
          selected.imported ? workspaceText('workspace.label.model-imported') : '',
          selected.standing === 'CANDIDATE' && !selected.imported ? workspaceText('workspace.label.model-candidate') : ''
        ].filter(Boolean).join(' · ');
      }
    } else if (selectedSource?.sourceKind === 'PARTNER') {
      if (ui.modelChoiceFacts) {
        ui.modelChoiceFacts.textContent = [
          selectedSource.providerRef,
          selectedSource.modelRef,
          selectedSource.partnerConnectionStanding,
          selectedSource.partnerSupportStanding
        ].filter(Boolean).join(' · ');
      }
      if (ui.modelChoiceNotes) {
        ui.modelChoiceNotes.textContent =
          selectedSource.liveValidationDisclosureRequired
            ? String(selectedSource.partnerSupportStanding ?? '')
            : '';
      }
    } else {
      if (ui.modelChoiceFacts) ui.modelChoiceFacts.textContent = '';
      if (ui.modelChoiceNotes) ui.modelChoiceNotes.textContent = '';
    }

    const storageModels =
      models.filter((model) => model.presentBytes > 0 || model.imported);
    for (const model of storageModels) {
      const row = document.createElement('div');
      row.className = 'model-storage-row';

      const copy = document.createElement('div');
      copy.className = 'model-storage-copy';

      const label = document.createElement('span');
      label.className = 'model-storage-label';
      label.textContent = model.label;

      const detail = document.createElement('span');
      detail.className = 'model-storage-detail';
      detail.textContent = [
        resolveText(model.display.status),
        modelResourceFacts(model),
        ...(model.display.notes || []).map(resolveText),
        model.imported ? workspaceText('workspace.label.model-imported') : ''
      ].filter(Boolean).join(' · ');

      copy.append(label, detail);

      const actions = document.createElement('div');
      actions.className = 'model-storage-controls';

      for (const control of model.display.controls || []) {
        if (![
          {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlDownload)}},
          {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlRedownload)}},
          {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlRemove)}},
          {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlForgetImportedModel)}}
        ].includes(control.controlRef)) continue;
        const button = document.createElement('button');
        button.type = 'button';
        const forgetting =
          control.controlRef === {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlForgetImportedModel)}};
        button.className = forgetting ? 'model-forget-button' : 'outline-button';
        if (forgetting) {
          button.textContent = '×';
          button.title = resolveText(control.label);
          button.setAttribute('aria-label', resolveText(control.label));
        } else {
          button.textContent = resolveText(control.label);
        }
        button.disabled = state.modelsInFlight || Boolean(projection.switching);
        button.addEventListener('click', () => {
          void modelControl(control.controlRef, model.handle);
        });
        actions.append(button);
      }

      row.append(copy, actions);
      ui.modelsList.append(row);
    }

    if (ui.modelConfiguration) ui.modelConfiguration.hidden = !selectedSource;
    if (selected) {
      const display = selected.display;
      if (ui.modelConfigurationRecommendation) {
        ui.modelConfigurationRecommendation.textContent = [
          resolveText(display.runtimeConfigurationSummary),
          resolveText(display.runtimeConfigurationRecommendation)
        ].filter(Boolean).join(' ');
      }
      if (ui.modelPromptCacheEntries) {
        const choices = display.runtimeConfigurationChoices || [];
        const options = choices.map((choice) => {
          const option = document.createElement('option');
          option.value = String(choice.promptCacheEntries);
          option.textContent =
            [resolveText(choice.label), resolveText(choice.standing)]
              .filter(Boolean)
              .join(' · ');
          option.selected = Boolean(choice.selected);
          option.disabled = !choice.selected && !choice.controlRef;
          return option;
        });
        ui.modelPromptCacheEntries.replaceChildren(...options);
        ui.modelPromptCacheEntries.disabled =
          state.modelsInFlight ||
          !choices.some((choice) => Boolean(choice.controlRef));
        ui.modelPromptCacheEntries.onchange = () => {
          const value = Number(ui.modelPromptCacheEntries.value);
          const choice =
            choices.find((candidate) => candidate.promptCacheEntries === value);
          if (!choice?.controlRef) return;
          void modelControl(
            choice.controlRef,
            selected.handle,
            choice.promptCacheEntries
          );
        };
      }
      if (ui.modelUseRecommended) {
        const useRecommendedControl =
          (display.controls || []).find(
            (control) =>
              control.controlRef ===
              {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlUseRecommendedRuntimeConfiguration)}}
          ) ?? null;
        ui.modelUseRecommended.hidden = !useRecommendedControl;
        ui.modelUseRecommended.disabled =
          state.modelsInFlight || !useRecommendedControl;
        ui.modelUseRecommended.onclick = () => {
          if (!useRecommendedControl) return;
          void modelControl(
            useRecommendedControl.controlRef,
            selected.handle
          );
        };
      }
      if (ui.modelStart) {
        const startControl =
          (display.controls || []).find(
            (control) =>
              control.controlRef === {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlUse)}}
          ) ?? null;
        ui.modelStart.disabled = state.modelsInFlight || !startControl;
        ui.modelStart.onclick = () => {
          if (!startControl) return;
          void modelControl(startControl.controlRef, selected.handle);
        };
        ui.modelStart.textContent =
          startControl
            ? resolveText(startControl.label)
            : workspaceText('workspace.button.model-start');
      }
    } else if (selectedSource?.sourceKind === 'PARTNER') {
      if (ui.modelConfigurationRecommendation) {
        ui.modelConfigurationRecommendation.textContent = [
          selectedSource.providerRef,
          selectedSource.partnerConnectionStanding,
          selectedSource.partnerSupportStanding
        ].filter(Boolean).join(' · ');
      }
      if (ui.modelPromptCacheEntries) {
        ui.modelPromptCacheEntries.replaceChildren();
        ui.modelPromptCacheEntries.disabled = true;
        ui.modelPromptCacheEntries.onchange = null;
      }
      if (ui.modelUseRecommended) {
        ui.modelUseRecommended.hidden = true;
        ui.modelUseRecommended.disabled = true;
        ui.modelUseRecommended.onclick = null;
      }
      if (ui.modelStart) {
        const mayUse =
          selectedSource.targeted &&
          !selectedSource.serving &&
          !projection.switching;
        ui.modelStart.hidden = false;
        ui.modelStart.disabled = state.modelsInFlight || !mayUse;
        ui.modelStart.onclick = () => {
          if (!mayUse) return;
          void modelControl(
            {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlUse)}},
            selectedSource.handle
          );
        };
        ui.modelStart.textContent = workspaceText('workspace.button.model-start');
      }
    }

    const lines = [];
    if (projection.switching) {
      lines.push(resolveText(projection.switching.message));
    } else if (projection.lastOutcome) {
      lines.push(resolveText(projection.lastOutcome.message));
    }
    if (projection.switchPending && !projection.switching) {
      lines.push(workspaceText('workspace.status.models-switch-pending'));
    }
    if (projection.freeStorageBytes != null) {
      lines.push(workspaceText('workspace.label.model-free-space').replace('{free}', gibText(projection.freeStorageBytes)));
    }
    if (ui.modelsNote) ui.modelsNote.textContent = lines.join(' ');
    renderPartnerApiConnection();
    if (projection.switching) {
      setCompanionStatus(
        'Checking',
        resolveText(projection.switching.message),
        servingModelLabel() || ui.companionStatusModel.textContent
      );
    } else if (ui.companionStatus?.dataset.state !== 'Unavailable') {
      setCompanionStatus(
        'Ready',
        workspaceText('workspace.status.companion-ready'),
        servingModelLabel() || ui.companionStatusModel.textContent
      );
    }
    renderComposer();
  };

  // Presentation-local ordering only. A stream observation that arrives after a
  // snapshot starts must win over that older response; these counters are not State.
  let modelsStreamSequence = 0;
  let modelSourcesRequestSequence = 0;

  const applyModelsProjection = (projection) => {
    const wasSwitching = Boolean(state.models?.switching);
    state.models = projection;
    const switchingNow = Boolean(state.models?.switching);
    renderModels();
    if (wasSwitching && !switchingNow) {
      void loadConversationTurn().catch(() => {});
      void loadModelSources().catch(() => {});
    }
    return projection;
  };

  const applyModelsSnapshot = (projection, observedSequence) => {
    if (modelsStreamSequence !== observedSequence) return projection;
    return applyModelsProjection(projection);
  };

  const applyModelSourcesSnapshot = (projection, requestSequence) => {
    if (modelSourcesRequestSequence !== requestSequence) return projection;
    state.modelSources = projection;
    renderModels();
    return projection;
  };

  const loadModelSources = async () => {
    const requestSequence = ++modelSourcesRequestSequence;
    const response = await productFetch(service.modelsSourcesPath, {
      headers: { accept: 'application/json' },
      cache: 'no-store'
    });
    return applyModelSourcesSnapshot(
      await readJson(response),
      requestSequence
    );
  };

  const loadModels = async () => {
    const observedSequence = modelsStreamSequence;
    const sourceRequestSequence = ++modelSourcesRequestSequence;
    const [localResponse, sourceResponse] = await Promise.all([
      productFetch(service.modelsPath, {
        headers: { accept: 'application/json' },
        cache: 'no-store'
      }),
      productFetch(service.modelsSourcesPath, {
        headers: { accept: 'application/json' },
        cache: 'no-store'
      })
    ]);
    const projection = await readJson(localResponse);
    applyModelSourcesSnapshot(
      await readJson(sourceResponse),
      sourceRequestSequence
    );
    return applyModelsSnapshot(projection, observedSequence);
  };

  const observeModels = async () => {
    for (;;) {
      try {
        const response = await productFetch(service.modelsEventsPath, {
          headers: { accept: 'text/event-stream' },
          cache: 'no-store'
        });
        if (!response.ok) {
          await readJson(response);
          throw new Error(workspaceText('workspace.status.models-unavailable'));
        }
        await readEventStream(response, (projection) => {
          modelsStreamSequence += 1;
          applyModelsProjection(projection);
          return false;
        });
      } catch {
        // Owner-known Models changes are retained by service-lifetime observation.
        // Reconnect the presentation subscriber; do not sample Models on a timer.
      }
      await new Promise((resolve) => window.setTimeout(resolve, 250));
    }
  };

  const checkModelImport = async () => {
    if (state.modelImportInFlight) return;
    const sourceUrl = String(ui.modelImportUrl?.value ?? '').trim();
    if (!sourceUrl) return;
    state.modelImportInFlight = true;
    renderModels();
    try {
      const observedSequence = modelsStreamSequence;
      const response = await effectFetch(service.modelsImportCheckPath, { method: 'POST', headers: { 'content-type': 'application/json', accept: 'application/json' }, body: JSON.stringify({ sourceUrl }) });
      applyModelsSnapshot(await readJson(response), observedSequence);
    } catch { notify(workspaceText('workspace.status.model-import-unavailable')); }
    finally { state.modelImportInFlight = false; renderModels(); }
  };

  const addModelImport = async () => {
    if (state.modelImportInFlight) return;
    const importRef = String(ui.modelImportAdd?.dataset.importRef ?? '');
    if (!importRef) return;
    state.modelImportInFlight = true;
    renderModels();
    try {
      const observedSequence = modelsStreamSequence;
      const response = await effectFetch(service.modelsImportAddPath, { method: 'POST', headers: { 'content-type': 'application/json', accept: 'application/json' }, body: JSON.stringify({ importRef }) });
      applyModelsSnapshot(await readJson(response), observedSequence);
      await loadModels();
    } catch { notify(workspaceText('workspace.status.model-import-unavailable')); }
    finally { state.modelImportInFlight = false; renderModels(); }
  };

  const modelControl = async (controlRef, handle, promptCacheEntries = null) => {
    if (state.modelsInFlight) return;
    if (controlRef === {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlRemove)}} && !window.confirm(workspaceText('workspace.button.model-remove') + '?')) return;
    if (controlRef === {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlForgetImportedModel)}} && !window.confirm(workspaceText('workspace.button.model-forget') + '?')) return;
    state.modelsInFlight = true;
    renderModels();
    try {
      const body = { controlRef, handle };
      if (promptCacheEntries !== null) body.promptCacheEntries = promptCacheEntries;
      const sourceAware =
        controlRef === {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlUse)}} ||
        controlRef === {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlSelect)}};
      const observedSequence = modelsStreamSequence;
      const sourceRequestSequence =
        sourceAware ? ++modelSourcesRequestSequence : null;
      const response = await effectFetch(
        sourceAware
          ? service.modelsSourcesControlPath
          : service.modelsControlPath,
        {
          method: 'POST',
          headers: { 'content-type': 'application/json', accept: 'application/json' },
          body: JSON.stringify(body)
        }
      );
      if (sourceAware) {
        applyModelSourcesSnapshot(
          await readJson(response),
          sourceRequestSequence
        );
        await loadModels();
      } else {
        applyModelsSnapshot(await readJson(response), observedSequence);
      }
      if (
        controlRef === {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlUse)}} ||
        controlRef === {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlSelect)}} ||
        controlRef === {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlUseRecommendedRuntimeConfiguration)}} ||
        controlRef === {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlSetPromptCacheEntries)}} ||
        controlRef === {{kotlin:jsString(vexlife.model.VexLifeModelsFamily.ControlForgetImportedModel)}}
      ) {
        const message = state.models?.switching?.message ?? state.models?.lastOutcome?.message;
        if (message) notify(resolveText(message));
      }
    } catch (error) {
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.models-unavailable'));
    } finally {
      state.modelsInFlight = false;
      renderModels();
    }
  };

