//! Owner: Memory + Vision rendering
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  // Vision copy, state and the one lawful Control come from the Product (VexLifeVisionFamily);
  // this renderer only shows them and sends the Control back for fresh resolution.
  const renderMemory = () => {
    const display = state.memory?.display;
    ui.vexMemoryLabel.textContent =
      display ? resolveText(display.label) : workspaceText('workspace.status.memory-checking');
    ui.vexMemoryDetail.textContent =
      display ? resolveText(display.detail) : workspaceText('workspace.description.memory-checking');
    root.dataset.vexMemoryState = String(state.memory?.state ?? '');
  };

  const renderVision = () => {
    if (!ui.visionControl) return;
    const display = state.vision?.display;
    const checking = workspaceText('workspace.status.vision-checking');
    const working = workspaceText('workspace.status.vision-working');
    const stateLabel = display ? resolveText(display.stateLabel) : checking;
    const summary = display
      ? resolveText(display.label)
      : workspaceText('workspace.status.vision-summary')
          .replace('{vision}', workspaceText('workspace.label.vision'))
          .replace('{state}', checking);
    const stateNode = ui.visionControl.querySelector('.vision-state');
    if (stateNode) stateNode.textContent = state.visionInFlight ? working : stateLabel;
    ui.visionControl.dataset.indicator = String(display?.indicatorRef ?? 'None');
    ui.visionControl.disabled = !display?.primaryControlRef || state.visionInFlight;
    ui.visionControl.setAttribute('aria-disabled', String(ui.visionControl.disabled));
    ui.visionControl.title = state.visionInFlight
      ? workspaceText('workspace.status.vision-summary')
          .replace('{vision}', workspaceText('workspace.label.vision'))
          .replace('{state}', working)
      : summary;
    if (ui.visionControlStatus) {
      ui.visionControlStatus.textContent =
        display ? resolveText(display.detail) : workspaceText('workspace.description.vision-checking');
    }
    renderQuickActions();
  };

