//! Owner: VexLifeReleaseInboxFamily
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  // Keep observation and acknowledgement projections ordered even when a focus/refresh
  // opportunity arrives while View or Dismiss is being realized.
  let releaseAlertQueue = Promise.resolve();
  const enqueueReleaseAlert = (action) => {
    const result = releaseAlertQueue.then(action);
    releaseAlertQueue = result.catch(() => {});
    return result;
  };
  const releaseAlertControl = (entry, controlRef) => enqueueReleaseAlert(async () => {
    try {
      const response = await effectFetch(service.releaseAlertsControlPath, {
        method: 'POST',
        headers: { 'content-type': 'application/json', accept: 'application/json' },
        body: JSON.stringify({
          controlRef,
          release: entry.release
        })
      });
      const result = await readJson(response);
      state.releaseAlerts = result.releaseAlerts;
      if (result.pageToOpenOrNull) {
        state.releaseAlertsOpen = false;
        renderReleaseAlerts();
        renderQuickActions();
        navigate(result.pageToOpenOrNull);
        return;
      }
      renderReleaseAlerts();
      renderQuickActions();
    } catch (error) {
      notify(error instanceof Error ? error.message : workspaceText('release-alerts.status.action-failed'));
    }
  });

  const renderReleaseAlerts = () => {
    if (!ui.releaseAlertsPanel) return;
    const display = state.releaseAlerts?.display;
    ui.releaseAlertsPanel.hidden = !state.releaseAlertsOpen;
    ui.releaseAlertsPanel.dataset.open = String(state.releaseAlertsOpen);
    if (!display) {
      ui.releaseAlertsTitle.textContent = workspaceText({{kotlin:jsString(vexlife.release.VexLifeReleaseInboxFamily.KeyHeading)}});
      ui.releaseAlertsEmpty.textContent = workspaceText({{kotlin:jsString(vexlife.release.VexLifeReleaseInboxFamily.KeyUnavailable)}});
      ui.releaseAlertsEmpty.hidden = false;
      ui.releaseAlertsList.replaceChildren();
      return;
    }
    ui.releaseAlertsTitle.textContent = resolveText(display.heading);
    ui.releaseAlertsEmpty.textContent = resolveText(display.empty);
    const items = (display.items ?? []).map((entry) => {
      const item = document.createElement('li');
      item.className = 'release-alerts-item';
      item.dataset.unread = String(entry.unread === true);

      const header = document.createElement('div');
      header.className = 'release-alerts-item-head';

      const release = document.createElement('strong');
      release.className = 'release-alerts-version';
      release.textContent = String(entry.releaseIdentifier ?? '');

      const status = document.createElement('span');
      status.className = 'release-alerts-status';
      status.textContent = resolveText(entry.status);

      const date = document.createElement('time');
      date.className = 'release-alerts-date';
      const instant = Number(entry.publishedAtEpochMillis);
      if (Number.isFinite(instant) && instant >= 0) {
        date.dateTime = new Date(instant).toISOString();
        date.textContent = new Date(instant).toLocaleDateString(
          document.documentElement.lang || undefined
        );
      }

      header.append(release, status, date);

      const controls = document.createElement('div');
      controls.className = 'release-alerts-controls';

      const view = document.createElement('button');
      view.type = 'button';
      view.className = 'release-alerts-view';
      view.textContent = resolveText(entry.viewLabel);
      view.addEventListener('click', () => {
        void releaseAlertControl(entry, entry.viewControlRef);
      });

      const dismiss = document.createElement('button');
      dismiss.type = 'button';
      dismiss.className = 'release-alerts-dismiss';
      dismiss.textContent = resolveText(entry.dismissLabel);
      dismiss.addEventListener('click', () => {
        void releaseAlertControl(entry, entry.dismissControlRef);
      });

      controls.append(view, dismiss);
      item.append(header, controls);
      return item;
    });
    ui.releaseAlertsEmpty.hidden = items.length > 0;
    ui.releaseAlertsList.replaceChildren(...items);
  };

  const loadReleaseAlerts = () => enqueueReleaseAlert(async () => {
    const response = await productFetch(service.releaseAlertsPath, {
      headers: { accept: 'application/json' },
      cache: 'no-store'
    });
    state.releaseAlerts = await readJson(response);
    renderReleaseAlerts();
    renderQuickActions();
    return state.releaseAlerts;
  });

