//! Owner: Quick actions configuration
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const quickActionSvg = (paths) =>
    '<svg viewBox="0 0 24 24" aria-hidden="true">' + paths + '</svg>';

  const configureSourceQuickAction = (id, action, labelKey, icon) => {
    const button = byId(id);
    const item = button?.closest('li');
    if (!button || !item) return null;
    item.hidden = false;
    item.className = 'quick-action-item';
    button.hidden = false;
    button.type = 'button';
    button.className = 'quick-action';
    button.dataset.action = action;
    button.dataset.bound = 'true';
    const label = workspaceText(labelKey);
    button.setAttribute('aria-label', label);
    button.title = label;
    button.innerHTML = quickActionSvg(icon);
    return { item, button };
  };

  const configureSourceGlyphQuickAction = (id, action, labelKey, glyph) => {
    const button = byId(id);
    const item = button?.closest('li');
    if (!button || !item) return null;
    item.hidden = false;
    item.className = 'quick-action-item';
    button.hidden = false;
    button.type = 'button';
    button.className = 'quick-action quick-action-glyph';
    button.dataset.action = action;
    button.dataset.bound = 'true';
    const label = workspaceText(labelKey);
    button.setAttribute('aria-label', label);
    button.title = label;
    button.textContent = glyph;
    return { item, button };
  };

  const configureSourceSupportQuickAction = () => {
    const link = byId('support-quick-action');
    const item = link?.closest('li');
    if (!link || !item) return null;
    item.hidden = false;
    item.className = 'quick-action-item';
    link.className = 'quick-action quick-action-glyph';
    link.dataset.action = 'support';
    link.dataset.bound = 'true';
    link.href = {{kotlin:jsString(VexLifeWebP1.Refs.SupportHref)}};
    link.target = '_blank';
    link.rel = 'noopener noreferrer';
    link.setAttribute('aria-label', workspaceText('workspace.button.quick-support'));
    link.title = workspaceText('workspace.description.quick-support');
    link.textContent = '🫴';
    return { item, link };
  };

  const configureSourceQuickActionsTrigger = () => {
    const button = byId('quick-actions-trigger');
    const item = button?.closest('li');
    if (!button || !item) return null;
    item.hidden = false;
    item.className = 'quick-action-trigger-item';
    button.hidden = false;
    button.type = 'button';
    button.className = 'quick-action quick-action-trigger quick-action-glyph';
    button.dataset.bound = 'true';
    button.setAttribute('aria-label', workspaceText('workspace.button.quick-actions-open'));
    button.setAttribute('aria-expanded', 'false');
    button.textContent = '🌀';
    return { item, button };
  };

  const initializeQuickActions = () => {
    if (!ui.quickActions || ui.quickActions.dataset.initialized === 'true') return;
    ui.quickActions.dataset.initialized = 'true';

    const sourceItems = [...ui.quickActions.children];
    const speechAction = configureSourceQuickAction(
      'speech-source',
      'speech',
      'workspace.button.quick-speech',
      '<path d="M4 9.5h3.2L11.5 6v12l-4.3-3.5H4z"/><path d="M15 9.2a4 4 0 0 1 0 5.6M17.6 6.8a7.3 7.3 0 0 1 0 10.4"/>'
    );
    const languageAction = configureSourceQuickAction(
      'language-source',
      'language',
      'workspace.button.quick-language',
      '<path d="M5 20.5V4M5 4.5h12.5l-2 3.5 2 3.5H5"/>'
    );
    const visionAction = configureSourceQuickAction(
      'vision-quick-access-source',
      'vision',
      'workspace.button.vision-quick-access',
      '<path d="M3 12s3.6-5.2 9-5.2 9 5.2 9 5.2-3.6 5.2-9 5.2S3 12 3 12Z"/><circle cx="12" cy="12" r="2.8"/>'
    );
    const releaseAlertsAction = configureSourceQuickAction(
      'release-alerts-source',
      'release-alerts',
      {{kotlin:jsString(vexlife.release.VexLifeReleaseInboxFamily.KeyQuickAction)}},
      '<path d="M7 10a5 5 0 0 1 10 0v3l2 3H5l2-3z"/><path d="M10 19h4"/>'
    );
    const themeAction = configureSourceGlyphQuickAction(
      'theme-quick-action',
      'theme',
      'workspace.description.quick-theme-toggle',
      currentTheme() === 'dark' ? '🌙' : '☀️'
    );
    const supportAction = configureSourceSupportQuickAction();
    const triggerAction = configureSourceQuickActionsTrigger();
    const trigger = triggerAction?.button;

    const visibleSourceItems = new Set(
      [
        speechAction?.item,
        languageAction?.item,
        visionAction?.item,
        themeAction?.item,
        releaseAlertsAction?.item,
        supportAction?.item,
        triggerAction?.item
      ].filter(Boolean)
    );
    const preservedSourceItems = sourceItems.filter((item) => !visibleSourceItems.has(item));
    ui.quickActions.replaceChildren(
      ...preservedSourceItems,
      ...(speechAction ? [speechAction.item] : []),
      ...(languageAction ? [languageAction.item] : []),
      ...(visionAction ? [visionAction.item] : []),
      ...(themeAction ? [themeAction.item] : []),
      ...(releaseAlertsAction ? [releaseAlertsAction.item] : []),
      ...(supportAction ? [supportAction.item] : []),
      ...(triggerAction ? [triggerAction.item] : [])
    );
    ui.quickActions.dataset.open = 'false';

    trigger?.addEventListener('click', (event) => {
      event.stopPropagation();
      state.quickActionsOpen = !state.quickActionsOpen;
      if (!state.quickActionsOpen) {
        state.languageOpen = false;
        state.releaseAlertsOpen = false;
        speech.open = false;
        speech.choosing = false;
        renderReleaseAlerts();
      }
      renderQuickActions();
    });

    themeAction?.button.addEventListener('click', (event) => {
      event.stopPropagation();
      toggleTheme();
      renderQuickActions();
    });

    speechAction?.button.addEventListener('click', (event) => {
      event.stopPropagation();
      state.languageOpen = false;
      state.releaseAlertsOpen = false;
      speech.open = !speech.open;
      if (!speech.open) speech.choosing = false;
      renderReleaseAlerts();
      renderSpeechVoices();
      renderQuickActions();
    });

    languageAction?.button.addEventListener('click', (event) => {
      event.stopPropagation();
      state.languageOpen = !state.languageOpen;
      if (state.languageOpen) {
        speech.open = false;
        speech.choosing = false;
        state.releaseAlertsOpen = false;
      }
      renderReleaseAlerts();
      renderQuickActions();
    });

    visionAction?.button.addEventListener('click', (event) => {
      event.stopPropagation();
      ui.visionControl?.click();
    });

    releaseAlertsAction?.button.addEventListener('click', (event) => {
      event.stopPropagation();
      state.releaseAlertsOpen = !state.releaseAlertsOpen;
      if (state.releaseAlertsOpen) {
        void loadReleaseAlerts().catch(() => {});
        state.languageOpen = false;
        speech.open = false;
        speech.choosing = false;
      }
      renderReleaseAlerts();
      renderQuickActions();
    });

    document.addEventListener('click', (event) => {
      if (!state.quickActionsOpen) return;
      // Authored LocalInteractions may activate an existing Product Control with a
      // synthetic click. Only a real human click outside the Spiral dismisses it.
      if (!event.isTrusted) return;
      if (
        ui.quickActions.contains(event.target) ||
        ui.speech?.contains(event.target) ||
        ui.languagePanel?.contains(event.target) ||
        ui.releaseAlertsPanel?.contains(event.target)
      ) return;
      state.quickActionsOpen = false;
      state.languageOpen = false;
      state.releaseAlertsOpen = false;
      speech.open = false;
      speech.choosing = false;
      renderReleaseAlerts();
      renderQuickActions();
    });
  };

