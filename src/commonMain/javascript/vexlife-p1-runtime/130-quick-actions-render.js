//! Owner: Quick actions rendering
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const renderQuickActions = () => {
    if (!ui.quickActions) return;

    const unreadReleaseAlerts =
      Number(state.releaseAlerts?.display?.unreadCount ?? 0) > 0;

    const trigger = byId('quick-actions-trigger');
    if (trigger) {
      trigger.setAttribute('aria-expanded', String(state.quickActionsOpen));
      trigger.setAttribute(
        'aria-label',
        workspaceText(state.quickActionsOpen
          ? 'workspace.button.quick-actions-close'
          : 'workspace.button.quick-actions-open')
      );
      trigger.dataset.attention =
        String(unreadReleaseAlerts && !state.quickActionsOpen);
    }
    ui.quickActions.dataset.open = String(state.quickActionsOpen);

    const theme = byId('theme-quick-action');
    if (theme) {
      theme.textContent = currentTheme() === 'dark' ? '🌙' : '☀️';
      theme.title = workspaceText('workspace.button.quick-theme-toggle');
      theme.setAttribute('aria-label', workspaceText('workspace.description.quick-theme-toggle'));
    }

    const speechButton = byId('speech-source');
    if (speechButton) {
      const label = workspaceText('workspace.button.quick-speech');
      speechButton.dataset.bound = 'true';
      speechButton.setAttribute('aria-label', label);
      speechButton.title = label;
      speechButton.setAttribute('aria-expanded', String(speech.open));
      speechButton.setAttribute('aria-pressed', String(speech.settings.enabled));
      speechButton.dataset.active = String(speech.settings.enabled);
    }

    const languageButton = byId('language-source');
    if (languageButton) {
      const label = workspaceText('workspace.button.quick-language');
      languageButton.dataset.bound = 'true';
      languageButton.setAttribute('aria-label', label);
      languageButton.title = label;
      languageButton.setAttribute('aria-expanded', String(state.languageOpen));
    }

    const visionButton = byId('vision-quick-access-source');
    if (visionButton) {
      const display = state.vision?.display;
      const bound = Boolean(display?.primaryControlRef);
      const label =
        display ? resolveText(display.label) : workspaceText('workspace.button.vision-quick-access');
      const primaryLabel =
        display?.primaryLabel ? resolveText(display.primaryLabel) : '';
      const working = workspaceText('workspace.status.vision-working');
      visionButton.dataset.bound = String(bound);
      visionButton.dataset.indicator = String(display?.indicatorRef ?? 'None');
      visionButton.disabled = !bound || state.visionInFlight;
      visionButton.setAttribute('aria-label', state.visionInFlight ? working : label);
      visionButton.title = state.visionInFlight
        ? working
        : label + (primaryLabel ? ' — ' + primaryLabel : '');
    }

    const releaseAlertsButton = byId('release-alerts-source');
    if (releaseAlertsButton) {
      const label = workspaceText({{kotlin:jsString(vexlife.release.VexLifeReleaseInboxFamily.KeyQuickAction)}});
      releaseAlertsButton.dataset.bound = 'true';
      releaseAlertsButton.dataset.attention =
        String(unreadReleaseAlerts && state.quickActionsOpen);
      releaseAlertsButton.setAttribute(
        'aria-expanded',
        String(state.releaseAlertsOpen)
      );
      releaseAlertsButton.setAttribute('aria-label', label);
      releaseAlertsButton.title = label;
    }

    const support = byId('support-quick-action');
    if (support) {
      support.setAttribute('aria-label', workspaceText('workspace.button.quick-support'));
      support.title = workspaceText('workspace.description.quick-support');
    }

    renderSpeech();
    renderLanguage();
  };

