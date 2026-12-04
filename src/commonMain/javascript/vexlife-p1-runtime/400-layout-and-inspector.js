//! Owner: Draft sizing, Browser/Companion split, inspector
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const sizeDraft = () => {
    ui.draft.style.height = 'auto';
    ui.draft.style.height = Math.min(ui.draft.scrollHeight + 2, 220) + 'px';
    renderComposer();
  };

  // Browser + Companion keep one allocation/collapse relationship across responsive
  // manifestations. Wide screens place the Seam left/right; narrow screens manifest the
  // same relationship top/bottom. Responsive orientation is renderer-owned and does not
  // create a second spatial state machine.
  const NARROW_BROWSER_DEFAULT_SHARE = 0.34;
  const narrowWorkspace = () => window.matchMedia('(max-width: 860px)').matches;
  const currentSplitShare = (narrow = narrowWorkspace()) =>
    state.allocation ??
    (narrow ? NARROW_BROWSER_DEFAULT_SHARE : browser.authoredBrowserShare);

  const applySplit = () => {
    const narrow = narrowWorkspace();
    // Preserve the lived narrow composition until the human explicitly resizes. Once an
    // allocation is chosen, the same value carries across both renderer orientations.
    const share = currentSplitShare(narrow);
    const percent = Math.round(share * 100);
    const browserCollapsed = state.collapsed === 'before';
    const companionCollapsed = state.collapsed === 'after';
    ui.frame.dataset.collapsed = state.collapsed ?? 'none';
    ui.frame.style.setProperty('--before', (share * 100).toFixed(2) + '%');
    ui.seam.setAttribute('aria-orientation', narrow ? 'horizontal' : 'vertical');
    ui.seam.setAttribute('aria-valuenow', String(percent));
    ui.seam.setAttribute(
      'aria-valuetext',
      browserCollapsed
        ? workspaceText('workspace.status.browser-collapsed')
        : companionCollapsed
          ? workspaceText('workspace.status.companion-collapsed')
          : workspaceText(narrow ? 'workspace.status.browser-height' : 'workspace.status.browser-width')
              .replace('{percent}', String(percent))
    );
    const browserAction = workspaceText(
      browserCollapsed ? 'workspace.button.browser-show' : 'workspace.button.browser-hide'
    );
    const companionAction = workspaceText(
      companionCollapsed ? 'workspace.button.companion-show' : 'workspace.button.companion-hide'
    );
    ui.collapseBefore.setAttribute('aria-label', browserAction);
    ui.collapseBefore.title = browserAction;
    ui.collapseAfter.setAttribute('aria-label', companionAction);
    ui.collapseAfter.title = companionAction;
  };

  const setSplitFromPointer = (clientX, clientY) => {
    const rect = ui.frame.getBoundingClientRect();
    const narrow = narrowWorkspace();
    const span = narrow ? rect.height : rect.width;
    if (span <= 0) return;
    const position = narrow ? (clientY - rect.top) : (clientX - rect.left);
    state.allocation = Math.min(0.85, Math.max(0.15, position / span));
    state.collapsed = 'none';
    applySplit();
  };

  const showInspector = (title, facts, text) => {
    ui.inspectorTitle.textContent = title;
    ui.inspectorFacts.replaceChildren(...facts.flatMap(([term, value]) => {
      const dt = document.createElement('dt');
      dt.textContent = term;
      const dd = document.createElement('dd');
      dd.textContent = value;
      return [dt, dd];
    }));
    ui.inspectorText.textContent = text;
    ui.inspector.showModal();
  };

  const openCurrentContext = () => {
    if (!state.browserContext) return;
    showInspector(
      workspaceText('workspace.heading.context-inspector-captured-page'),
      [
        [workspaceText('workspace.label.context-inspector-page'), state.browserContext.pageUrl],
        [workspaceText('workspace.label.context-inspector-title'), state.browserContext.title || workspaceText('workspace.label.context-inspector-none')],
        [workspaceText('workspace.label.context-inspector-read-from'), workspaceText('workspace.label.context-inspector-context-provider')]
      ],
      state.browserContext.text
    );
  };

