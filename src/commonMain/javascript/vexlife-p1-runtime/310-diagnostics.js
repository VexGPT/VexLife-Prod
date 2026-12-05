//! Owner: VexLifeDiagnosticsFamily
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  // The presentation reports only what it observed itself (what it showed, what it could
  // prove about the visible page). It never reports a Conversation or runtime outcome:
  // those facts belong to their owners. A failed report changes nothing.
  const reportFact = (fact, refs = {}) => {
    try {
      void effectFetch(service.chronologyPath, {
        method: 'POST',
        headers: { 'content-type': 'application/json' },
        body: JSON.stringify({ fact, refs })
      }).catch(() => {});
    } catch {}
  };

  const pageRefs = (pageUrl) => {
    try {
      const page = new URL(pageUrl);
      return { host: page.hostname, path: page.pathname };
    } catch {
      return {};
    }
  };

  const renderDiagnostics = () => {
    if (!ui.diagnosticsStatus) return;
    const projection = state.diagnostics;
    if (!projection) {
      ui.diagnosticsStatus.textContent = workspaceText('workspace.status.diagnostics-unavailable');
      ui.diagnosticsCapture.textContent = '';
      ui.diagnosticsRecords.textContent = '';
      ui.diagnosticsEnhanced.disabled = true;
      ui.diagnosticsClear.disabled = true;
      return;
    }
    const display = projection.display;
    ui.diagnosticsStatus.textContent = resolveText(display.status);
    ui.diagnosticsCapture.textContent = resolveText(display.capture);
    ui.diagnosticsRecords.textContent = projection.chronologyRecords > 0 && projection.oldestAt
      ? workspaceText('workspace.label.diagnostics-records')
          .replace('{count}', String(projection.chronologyRecords))
          .replace('{since}', new Date(projection.oldestAt).toLocaleString(document.documentElement.lang || undefined))
      : workspaceText('workspace.label.diagnostics-no-records');
    // Buttons carry the Family's Control refs; their words come from the Control's key.
    const enhanced = display.controls.find((control) => control.controlRef === {{kotlin:jsString(vexlife.diagnostics.VexLifeDiagnosticsFamily.ControlStartEnhanced)}} || control.controlRef === {{kotlin:jsString(vexlife.diagnostics.VexLifeDiagnosticsFamily.ControlStopEnhanced)}});
    const clear = display.controls.find((control) => control.controlRef === {{kotlin:jsString(vexlife.diagnostics.VexLifeDiagnosticsFamily.ControlClearHistory)}});
    ui.diagnosticsEnhanced.hidden = !enhanced;
    if (enhanced) {
      ui.diagnosticsEnhanced.dataset.controlRef = enhanced.controlRef;
      ui.diagnosticsEnhanced.textContent = resolveText(enhanced.label);
    }
    ui.diagnosticsEnhanced.disabled = !enhanced || state.diagnosticsInFlight;
    ui.diagnosticsClear.hidden = !clear;
    if (clear) ui.diagnosticsClear.textContent = resolveText(clear.label);
    ui.diagnosticsClear.disabled = !clear || state.diagnosticsInFlight;
  };

  const loadDiagnostics = async () => {
    const response = await productFetch(service.diagnosticsPath, { headers: { accept: 'application/json' }, cache: 'no-store' });
    state.diagnostics = await readJson(response);
    renderDiagnostics();
    return state.diagnostics;
  };

  const diagnosticsControl = async (controlRef) => {
    if (state.diagnosticsInFlight) return;
    state.diagnosticsInFlight = true;
    renderDiagnostics();
    try {
      const response = await effectFetch(service.diagnosticsControlPath, {
        method: 'POST',
        headers: { 'content-type': 'application/json', accept: 'application/json' },
        body: JSON.stringify({ controlRef })
      });
      state.diagnostics = await readJson(response);
    } catch (error) {
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.diagnostics-unavailable'));
    } finally {
      state.diagnosticsInFlight = false;
      renderDiagnostics();
    }
  };

