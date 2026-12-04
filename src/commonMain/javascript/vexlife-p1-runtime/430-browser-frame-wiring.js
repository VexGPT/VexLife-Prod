//! Owner: Browser frame + Vision wiring
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  // Context is admitted only from the Product-owned context frame, only for the exact page
  // whose identity is currently proven (contextTargetPageUrl). A message for any other
  // page is stale or foreign; arrival alone never makes a page eligible.
  window.addEventListener('message', (event) => {
    if (event.source !== ui.contextFrame.contentWindow) return;
    const next = normalizeContext(event.data);
    if (!next || !state.contextTargetPageUrl || next.pageUrl !== state.contextTargetPageUrl) return;
    reportFact('BROWSER_CONTEXT_READY', { ...pageRefs(next.pageUrl), characters: String(next.text.length) });
    state.browserContext = next;
    state.contextLoading = false;
    state.includePage = true;
    renderFrameStatus(workspaceText('workspace.status.browser-context-ready'), 'ContextReady');
    renderComposer();
  });

  // Why an unexpected visible-frame load clears page identity: the visible page is
  // cross-origin, so this presentation cannot observe its new address. A load it did not
  // start means the person navigated inside the page; keeping the old address (and any
  // context captured for it) would let Vex be told about a page that is no longer shown.
  // VISIBLE PAGE LOOKS ELIGIBLE != PRODUCT HAS PROVEN CURRENT PAGE IDENTITY: identity is
  // re-earned only by a Product-owned navigate(...) today. Never infer it from appearance.
  ui.pageFrame.addEventListener('load', () => {
    if (state.humanFrameLoadExpected) {
      state.humanFrameLoadExpected = false;
      if (state.contextTargetPageUrl && !state.browserContext) {
        renderFrameStatus(workspaceText('workspace.status.browser-opened-context-available'), 'Direct');
      } else if (!state.contextTargetPageUrl) {
        renderFrameStatus(workspaceText('workspace.status.browser-opened-context-unavailable'), 'Direct');
      }
    } else {
      reportFact('BROWSER_PAGE_UNLOCATED', {
        previousHost: pageRefs(state.humanPageUrl).host ?? 'none',
        contextWasReady: String(Boolean(state.browserContext)),
        contextWasLoading: String(Boolean(state.contextLoading))
      });
      state.browserContext = null;
      state.includePage = false;
      state.humanPageUrl = null;
      state.contextTargetPageUrl = null;
      state.contextLoading = false;
      ui.contextFrame.removeAttribute('src');
      ui.query.value = '';
      ui.query.placeholder = workspaceText('workspace.placeholder.browser-query-unlocated');
      renderFrameStatus(
        workspaceText('workspace.status.browser-page-unlocated'),
        'Unlocated'
      );
    }
    renderComposer();
  });

  ui.visionControl.addEventListener('click', () => {
    void activateVision();
  });

