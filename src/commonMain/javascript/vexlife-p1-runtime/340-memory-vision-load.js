//! Owner: Memory + Vision loads
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const loadMemory = async () => {
    const response = await productFetch(service.memoryPath, { headers: { accept: 'application/json' }, cache: 'no-store' });
    state.memory = await readJson(response);
    renderMemory();
    renderVexContext();
    return state.memory;
  };

  const loadVision = async () => {
    const response = await productFetch(service.visionPath, { headers: { accept: 'application/json' }, cache: 'no-store' });
    state.vision = await readJson(response);
    root.dataset.vexVisionState = String(state.vision?.state ?? 'HELD');
    root.dataset.vexVisionRouteReachable = String(state.vision?.routeReachable === true);
    renderVision();
    return state.vision;
  };

  const activateVision = async () => {
    if (state.visionInFlight) return;
    const controlRef = state.vision?.display?.primaryControlRef;
    if (!controlRef) {
      state.view = 'conversation';
      renderCompanionHead();
      const display = state.vision?.display;
      const summary = display
        ? resolveText(display.label)
        : workspaceText('workspace.status.vision-summary')
            .replace('{vision}', workspaceText('workspace.label.vision'))
            .replace('{state}', workspaceText('workspace.status.vision-checking'));
      const detail = display ? resolveText(display.detail) : workspaceText('workspace.description.vision-checking');
      notify(summary + ' — ' + detail);
      return;
    }

    const requestRef = 'request.vexlife-prod.vision.presentation.' + crypto.randomUUID().toLowerCase();
    state.view = 'conversation';
    state.visionInFlight = true;
    renderCompanionHead();
    renderVision();

    try {
      const response = await effectFetch(service.visionControlPath, {
        method: 'POST',
        headers: { accept: 'application/json', 'content-type': 'application/json' },
        body: JSON.stringify({ controlRef, requestRef })
      });
      const result = await response.json();
      if (String(result?.requestRef ?? '') !== requestRef || !result?.vision) {
        throw new Error(workspaceText('workspace.status.vision-request-mismatch'));
      }
      state.vision = result.vision;
      if (result.outcome === {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.VisionControlNotLawfulNow)}}) {
        notify(
          workspaceText('workspace.status.vision-changed-before-action')
            .replace('{detail}', resolveText(result.vision.display.detail))
        );
      } else if (result.outcome === {{kotlin:jsString(vexlife.service.VexLifeProdServiceContract.VisionControlRuntimeRefused)}}) {
        notify(
          workspaceText('workspace.status.vision-request-not-completed')
            .replace('{label}', resolveText(result.vision.display.label))
        );
      } else {
        notify(resolveText(result.vision.display.label));
      }
    } catch (error) {
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.vision-request-failed'));
    } finally {
      state.visionInFlight = false;
      await loadVision().catch(() => {
        renderVision();
      });
    }
  };

