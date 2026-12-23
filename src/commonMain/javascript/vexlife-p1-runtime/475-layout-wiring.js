//! Owner: Inspector, thought visibility, seam, resize, visibility wiring
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  ui.ticketView.addEventListener('click', openCurrentContext);
  ui.inspectorClose.addEventListener('click', () => ui.inspector.close());

  ui.thoughtVisibility.addEventListener('click', () => {
    state.thoughtsVisible = !state.thoughtsVisible;
    saveThoughtVisibility();
    renderSettings();
    renderTimeline();
  });

  ui.collapseBefore.addEventListener('click', () => {
    state.collapsed = state.collapsed === 'before' ? 'none' : 'before';
    applySplit();
  });
  ui.collapseAfter.addEventListener('click', () => {
    state.collapsed = state.collapsed === 'after' ? 'none' : 'after';
    applySplit();
  });

  ui.seam.addEventListener('pointerdown', (event) => {
    if (event.target.closest('button')) return;
    ui.seam.setPointerCapture(event.pointerId);
    ui.frame.classList.add('resizing');
  });
  ui.seam.addEventListener('pointermove', (event) => {
    if (!ui.seam.hasPointerCapture(event.pointerId)) return;
    setSplitFromPointer(event.clientX, event.clientY);
  });
  ui.seam.addEventListener('pointerup', (event) => {
    if (ui.seam.hasPointerCapture(event.pointerId)) ui.seam.releasePointerCapture(event.pointerId);
    ui.frame.classList.remove('resizing');
  });
  ui.seam.addEventListener('pointercancel', () => ui.frame.classList.remove('resizing'));
  ui.seam.addEventListener('dblclick', () => {
    state.allocation = null;
    state.collapsed = 'none';
    applySplit();
  });
  ui.seam.addEventListener('keydown', (event) => {
    const narrow = narrowWorkspace();
    const current = currentSplitShare(narrow);
    const decrease = narrow ? 'ArrowUp' : 'ArrowLeft';
    const increase = narrow ? 'ArrowDown' : 'ArrowRight';
    if (event.key === decrease || event.key === increase) {
      event.preventDefault();
      state.allocation = Math.min(0.85, Math.max(0.15, current + (event.key === decrease ? -0.05 : 0.05)));
      state.collapsed = 'none';
      applySplit();
    } else if (event.key === 'Home' || event.key === 'Enter') {
      event.preventDefault();
      state.allocation = null;
      state.collapsed = 'none';
      applySplit();
    }
  });
  window.addEventListener('resize', applySplit);
  document.addEventListener('visibilitychange', () => {
    if (document.hidden && dictation.desiredActive) {
      void applyVoiceInputControl({
        controlRef: voiceInput.control.stop,
        abort: true
      });
    } else if (!document.hidden) {
      void loadReleaseAlerts().catch(() => {});
    }
  });


  // A continuously visible workspace must also get a bounded observation opportunity.
  // This is not remote polling: the service's ReleaseRefreshPolicy retains its 12h/15m
  // freshness/retry authority. Never join the high-frequency Vision observation loop.
  window.addEventListener('online', () => {
    if (!document.hidden) void loadReleaseAlerts().catch(() => {});
  });
  window.setInterval(() => {
    if (!document.hidden) void loadReleaseAlerts().catch(() => {});
  }, {{kotlin:vexlife.release.VexLifePublishedReleaseRefreshPolicy.UnavailableRetryWindowMillis}});
