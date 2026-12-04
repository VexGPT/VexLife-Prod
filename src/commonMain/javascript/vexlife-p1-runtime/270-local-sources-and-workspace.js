//! Owner: VexLifeLocalSourcesFamily + Workspace Effects/Checks/Runs Families
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const setMeter = (meter, parts, text, label, known = true) => {
    if (!meter) return;
    meter.dataset.known = String(known);
    meter.setAttribute('aria-label', label);
    parts.forEach(([node, share]) => { if (node) node.style.width = Math.max(0, Math.min(1, share)) * 100 + '%'; });
    const textNode = meter.querySelector('.meter-text');
    if (textNode) textNode.textContent = text;
  };

  const formatBytes = (value) => {
    if (value === null || value === undefined || value === '') return workspaceText('workspace.label.resources-unknown-value');
    const bytes = Number(value);
    if (!Number.isFinite(bytes) || bytes < 0) return workspaceText('workspace.label.resources-unknown-value');
    const units = ['B', 'KB', 'MB', 'GB', 'TB'];
    let scaled = bytes;
    let unit = 0;
    while (scaled >= 1024 && unit < units.length - 1) {
      scaled /= 1024;
      unit += 1;
    }
    const digits = unit >= 3 ? 1 : (unit === 0 ? 0 : 1);
    return scaled.toFixed(digits) + ' ' + units[unit];
  };

  const renderLocalSources = () => {
    if (!ui.localSourcesList || !ui.localSourcesAdd) return;
    const projection = state.localSources;
    const display = projection?.display ?? null;
    ui.localSourcesList.replaceChildren();

    for (const grant of display?.grants ?? []) {
      const item = document.createElement('li');
      item.className = 'local-source';

      const main = document.createElement('span');
      main.className = 'local-source-main';

      const name = document.createElement('span');
      name.className = 'local-source-name';
      name.textContent = String(grant.name ?? 'Folder');

      const path = document.createElement('span');
      path.className = 'local-source-path';
      path.textContent = String(grant.path ?? '');
      path.title = path.textContent;

      main.append(name, path);

      const currentWorkspaceGrant =
        (state.workspaceEffects?.grants ?? [])
          .find((candidate) => candidate.sourceRef === grant.sourceRef) ?? null;

      const authority = document.createElement('span');
      authority.className = 'local-source-authority';
      authority.textContent = currentWorkspaceGrant
        ? workspaceText('workspace.status.workspace-effects-writable')
        : workspaceText('workspace.status.workspace-effects-read-only');

      const authorityControl = document.createElement('button');
      authorityControl.type = 'button';
      authorityControl.className = 'outline-button';
      authorityControl.dataset.sourceRef = String(grant.sourceRef ?? '');
      authorityControl.dataset.controlRef = currentWorkspaceGrant
        ? workspaceEffects.control.revoke
        : workspaceEffects.control.allow;
      authorityControl.setAttribute(
        'data-vex-ref',
        currentWorkspaceGrant ? workspaceEffects.revokeRef : workspaceEffects.allowRef
      );
      authorityControl.textContent = currentWorkspaceGrant
        ? workspaceText('workspace.button.workspace-effects-revoke')
        : workspaceText('workspace.button.workspace-effects-allow');
      authorityControl.disabled =
        state.localSourcesInFlight ||
        state.workspaceEffectsInFlight ||
        state.workspaceChecksInFlight ||
        state.workspaceRunsInFlight ||
        !grant.sourceRef;

      const currentCheckGrant =
        (state.workspaceChecks?.grants ?? [])
          .find((candidate) => candidate.sourceRef === grant.sourceRef) ?? null;

      const checkAuthority = document.createElement('span');
      checkAuthority.className = 'local-source-authority';
      checkAuthority.textContent = currentCheckGrant
        ? workspaceText('workspace.status.workspace-checks-allowed')
        : workspaceText('workspace.status.workspace-checks-not-allowed');

      const checkControl = document.createElement('button');
      checkControl.type = 'button';
      checkControl.className = 'outline-button';
      checkControl.dataset.sourceRef = String(grant.sourceRef ?? '');
      checkControl.dataset.controlRef = currentCheckGrant
        ? workspaceChecks.control.revoke
        : workspaceChecks.control.allow;
      checkControl.setAttribute(
        'data-vex-ref',
        currentCheckGrant ? workspaceChecks.revokeRef : workspaceChecks.allowRef
      );
      checkControl.textContent = currentCheckGrant
        ? workspaceText('workspace.button.workspace-checks-revoke')
        : workspaceText('workspace.button.workspace-checks-allow');
      checkControl.disabled =
        state.localSourcesInFlight ||
        state.workspaceChecksInFlight ||
        state.workspaceRunsInFlight ||
        !grant.sourceRef;

      const currentRunGrant =
        (state.workspaceRuns?.grants ?? [])
          .find((candidate) => candidate.sourceRef === grant.sourceRef) ?? null;

      const runAuthority = document.createElement('span');
      runAuthority.className = 'local-source-authority';
      runAuthority.textContent = currentRunGrant
        ? workspaceText('workspace.status.workspace-runs-allowed')
        : workspaceText('workspace.status.workspace-runs-not-allowed');

      const runControl = document.createElement('button');
      runControl.type = 'button';
      runControl.className = 'outline-button';
      runControl.dataset.sourceRef = String(grant.sourceRef ?? '');
      runControl.dataset.controlRef = currentRunGrant
        ? workspaceRuns.control.revoke
        : workspaceRuns.control.allow;
      runControl.setAttribute(
        'data-vex-ref',
        currentRunGrant ? workspaceRuns.revokeRef : workspaceRuns.allowRef
      );
      runControl.textContent = currentRunGrant
        ? workspaceText('workspace.button.workspace-runs-revoke')
        : workspaceText('workspace.button.workspace-runs-allow');
      runControl.disabled =
        state.localSourcesInFlight ||
        state.workspaceRunsInFlight ||
        !grant.sourceRef;

      const remove = document.createElement('button');
      remove.type = 'button';
      remove.className = 'outline-button';
      remove.dataset.controlRef = String(grant.removeControlRef ?? '');
      remove.dataset.sourceRef = String(grant.sourceRef ?? '');
      remove.textContent = grant.removeLabel
        ? resolveText(grant.removeLabel)
        : workspaceText('workspace.button.local-sources-remove');
      remove.disabled =
        state.localSourcesInFlight ||
        grant.removeControlRef !== localSources.control.remove;

      item.append(
        main,
        authority,
        authorityControl,
        checkAuthority,
        checkControl,
        runAuthority,
        runControl,
        remove
      );
      ui.localSourcesList.append(item);
    }

    const addLabel =
      display?.addLabel
        ? resolveText(display.addLabel)
        : workspaceText('workspace.button.local-sources-add');
    ui.localSourcesAdd.textContent = addLabel;
    ui.localSourcesAdd.setAttribute('aria-label', addLabel);
    ui.localSourcesAdd.title = addLabel;
    ui.localSourcesAdd.disabled =
      state.localSourcesInFlight ||
      state.workspaceChecksInFlight ||
        state.workspaceRunsInFlight ||
      display?.addControlRef !== localSources.control.add;

    if (display?.limitStatus && !state.localSourcesInFlight) {
      ui.localSourcesStatus.textContent = resolveText(display.limitStatus);
    } else if (!state.localSourcesInFlight && ui.localSourcesStatus.dataset.transient !== 'true') {
      ui.localSourcesStatus.textContent = '';
    }
  };

  const loadLocalSources = async (renderNow = true) => {
    const response = await productFetch(service.localSourcesPath, {
      headers: { accept: 'application/json' },
      cache: 'no-store'
    });
    state.localSources = await readJson(response);
    if (renderNow) renderLocalSources();
    return state.localSources;
  };

  const loadWorkspaceEffects = async (renderNow = true) => {
    const response = await productFetch(service.workspaceEffectsPath, {
      headers: { accept: 'application/json' },
      cache: 'no-store'
    });
    state.workspaceEffects = await readJson(response);
    if (renderNow) renderLocalSources();
    return state.workspaceEffects;
  };

  const applyWorkspaceEffectsControl = async (controlRef, sourceRef) => {
    if (!controlRef || !sourceRef || state.workspaceEffectsInFlight) return;
    state.workspaceEffectsInFlight = true;
    renderLocalSources();
    try {
      const response = await effectFetch(service.workspaceEffectsControlPath, {
        method: 'POST',
        headers: { accept: 'application/json', 'content-type': 'application/json' },
        body: JSON.stringify({ controlRef, sourceRef })
      });
      const result = await readJson(response);
      state.workspaceEffects = result.effects ?? state.workspaceEffects;
      const key = typeof result.reasonKey === 'string' ? result.reasonKey : null;
      const fallback =
        controlRef === workspaceEffects.control.allow
          ? workspaceText('workspace.status.workspace-effects-granted')
          : workspaceText('workspace.status.workspace-effects-revoked');
      ui.localSourcesStatus.dataset.transient = 'true';
      ui.localSourcesStatus.textContent = key ? workspaceText(key) : fallback;
    } catch (error) {
      ui.localSourcesStatus.dataset.transient = 'true';
      ui.localSourcesStatus.textContent =
        error instanceof Error
          ? error.message
          : workspaceText('workspace.status.workspace-effects-source-not-current');
    } finally {
      state.workspaceEffectsInFlight = false;
      renderLocalSources();
    }
  };


  const loadWorkspaceChecks = async (renderNow = true) => {
    const response = await productFetch(service.workspaceChecksPath, {
      headers: { accept: 'application/json' },
      cache: 'no-store'
    });
    state.workspaceChecks = await readJson(response);
    if (renderNow) renderLocalSources();
    return state.workspaceChecks;
  };

  const applyWorkspaceChecksControl = async (controlRef, sourceRef) => {
    if (!controlRef || !sourceRef || state.workspaceChecksInFlight) return;
    state.workspaceChecksInFlight = true;
    renderLocalSources();
    try {
      const response = await effectFetch(service.workspaceChecksControlPath, {
        method: 'POST',
        headers: { accept: 'application/json', 'content-type': 'application/json' },
        body: JSON.stringify({ controlRef, sourceRef })
      });
      const result = await readJson(response);
      state.workspaceChecks = result.checks ?? state.workspaceChecks;
      const key = typeof result.reasonKey === 'string' ? result.reasonKey : null;
      const fallback =
        controlRef === workspaceChecks.control.allow
          ? workspaceText('workspace.status.workspace-checks-granted')
          : workspaceText('workspace.status.workspace-checks-revoked');
      ui.localSourcesStatus.dataset.transient = 'true';
      ui.localSourcesStatus.textContent = key ? workspaceText(key) : fallback;
    } catch (error) {
      ui.localSourcesStatus.dataset.transient = 'true';
      ui.localSourcesStatus.textContent =
        error instanceof Error
          ? error.message
          : workspaceText('workspace.status.workspace-checks-source-not-current');
    } finally {
      state.workspaceChecksInFlight = false;
      renderLocalSources();
    }
  };

  const loadWorkspaceRuns = async (renderNow = true) => {
    const response = await productFetch(service.workspaceRunsPath, {
      headers: { accept: 'application/json' },
      cache: 'no-store'
    });
    state.workspaceRuns = await readJson(response);
    if (renderNow) renderLocalSources();
    return state.workspaceRuns;
  };

  const applyWorkspaceRunsControl = async (controlRef, sourceRef) => {
    if (!controlRef || !sourceRef || state.workspaceRunsInFlight) return;
    state.workspaceRunsInFlight = true;
    renderLocalSources();
    try {
      const response = await effectFetch(service.workspaceRunsControlPath, {
        method: 'POST',
        headers: { accept: 'application/json', 'content-type': 'application/json' },
        body: JSON.stringify({ controlRef, sourceRef })
      });
      const result = await readJson(response);
      state.workspaceRuns = result.runs ?? state.workspaceRuns;
      const key = typeof result.reasonKey === 'string' ? result.reasonKey : null;
      const fallback =
        controlRef === workspaceRuns.control.allow
          ? workspaceText('workspace.status.workspace-runs-granted')
          : workspaceText('workspace.status.workspace-runs-revoked');
      ui.localSourcesStatus.dataset.transient = 'true';
      ui.localSourcesStatus.textContent = key ? workspaceText(key) : fallback;
    } catch (error) {
      ui.localSourcesStatus.dataset.transient = 'true';
      ui.localSourcesStatus.textContent =
        error instanceof Error
          ? error.message
          : workspaceText('workspace.status.workspace-runs-source-not-current');
    } finally {
      state.workspaceRunsInFlight = false;
      renderLocalSources();
    }
  };

  const applyLocalSourcesControl = async (controlRef, sourceRef = null) => {
    if (!controlRef || state.localSourcesInFlight) return;
    state.localSourcesInFlight = true;
    ui.localSourcesStatus.dataset.transient = 'false';
    ui.localSourcesStatus.textContent =
      controlRef === localSources.control.add
        ? workspaceText('workspace.status.local-sources-choosing-folder')
        : '';
    renderLocalSources();

    try {
      const response = await effectFetch(service.localSourcesControlPath, {
        method: 'POST',
        headers: { accept: 'application/json', 'content-type': 'application/json' },
        body: JSON.stringify({ controlRef, sourceRef })
      });
      const result = await readJson(response);
      state.localSources = result.sources ?? state.localSources;
      const key = typeof result.reasonKey === 'string' ? result.reasonKey : null;
      const fallback =
        result.outcome === localSources.outcome.realized
          ? controlRef === localSources.control.add
            ? workspaceText('workspace.status.local-sources-added')
            : workspaceText('workspace.status.local-sources-removed')
          : result.outcome === localSources.outcome.cancelled
            ? workspaceText('workspace.status.local-sources-cancelled')
            : result.outcome === localSources.outcome.unavailable
              ? workspaceText('workspace.status.local-sources-picker-unavailable')
              : workspaceText('workspace.status.local-sources-refused-not-granted');
      ui.localSourcesStatus.dataset.transient = 'true';
      ui.localSourcesStatus.textContent =
        key
          ? workspaceText(key)
          : String(result.message ?? fallback);
    } catch (error) {
      ui.localSourcesStatus.dataset.transient = 'true';
      ui.localSourcesStatus.textContent =
        error instanceof Error
          ? error.message
          : workspaceText('workspace.status.local-sources-picker-unavailable');
    } finally {
      state.localSourcesInFlight = false;
      await loadWorkspaceEffects(false).catch(() => {});
      await loadWorkspaceChecks(false).catch(() => {});
      await loadWorkspaceRuns(false).catch(() => {});
      renderLocalSources();
    }
  };

