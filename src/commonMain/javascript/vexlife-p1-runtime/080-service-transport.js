//! Owner: Local Product service transport (fetch, event stream, notify)
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const readJson = async (response) => {
    const value = await response.json();
    if (!response.ok) {
      const error = new Error(String(value?.message ?? ('HTTP ' + response.status)));
      error.vexStatus = response.status;
      error.vexResponse = value;
      throw error;
    }
    return value;
  };

  const productFetch = async (path, init = {}) => {
    const headers = new Headers(init.headers || {});
    if (service.presentationSourceSha) {
      headers.set(service.presentationSourceHeader, service.presentationSourceSha);
    }
    const response = await fetch(path, { ...init, headers });
    if (response.status === 409) {
      let value = null;
      try { value = await response.clone().json(); } catch {}
      if (value?.code === service.stalePresentationCode) {
        notify(String(value?.message ?? workspaceText('workspace.status.product-updated')) + ' ' + workspaceText('workspace.status.product-reloading'));
        window.setTimeout(() => window.location.reload(), 2500);
      }
    }
    return response;
  };

  const effectFetch = productFetch;

  const downloadProductArtifact = async (path, fallbackName) => {
    const response = await productFetch(path, {
      headers: { accept: 'application/octet-stream, application/json' },
      cache: 'no-store'
    });
    if (!response.ok) {
      return readJson(response);
    }

    const disposition = String(response.headers.get('content-disposition') ?? '');
    const filenameMatch =
      /filename="([^"]+)"/iu.exec(disposition) ??
      /filename=([^;]+)/iu.exec(disposition);
    const filename =
      String(filenameMatch?.[1] ?? fallbackName)
        .trim()
        .replace(/^"|"$/gu, '');
    const blob = await response.blob();
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = filename || fallbackName;
    link.hidden = true;
    document.body.append(link);
    try {
      link.click();
    } finally {
      link.remove();
      window.setTimeout(() => URL.revokeObjectURL(url), 0);
    }
  };

  const readEventStream = async (response, onEvent) => {
    if (!response.ok) return readJson(response);
    if (!response.body) throw new Error(workspaceText('workspace.status.conversation-stream-body-unavailable'));
    const reader = response.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';

    const consume = (raw) => {
      const lines = raw.split(/\r?\n/gu);
      const sourcePath =
        lines
          .find((line) => line.startsWith('event:'))
          ?.slice(6)
          .trimStart() ?? '';
      const data = lines
        .filter((line) => line.startsWith('data:'))
        .map((line) => line.slice(5).trimStart())
        .join('\n');
      if (!data) return false;
      if (data === '[DONE]') return true;
      let event;
      try { event = JSON.parse(data); }
      catch { throw new Error(workspaceText('workspace.status.conversation-stream-invalid-json')); }
      return onEvent(event, sourcePath) === true;
    };

    try {
      for (;;) {
        const next = await reader.read();
        if (next.done) break;
        buffer += decoder.decode(next.value, { stream: true });
        for (;;) {
          const match = buffer.match(/\r?\n\r?\n/u);
          if (!match || match.index === undefined) break;
          const raw = buffer.slice(0, match.index);
          buffer = buffer.slice(match.index + match[0].length);
          if (consume(raw)) {
            try { await reader.cancel(); } catch {}
            return;
          }
        }
      }
      buffer += decoder.decode();
      if (buffer.trim() && consume(buffer)) {
        try { await reader.cancel(); } catch {}
      }
    } catch (error) {
      try { await reader.cancel(error); } catch {}
      throw error;
    }
  };


  const applyProductObservation = (sourcePath, projection) => {
    switch (sourcePath) {
      case service.conversationTurnEventsPath:
        applyConversationTurnProjection(projection);
        return;
      case service.conversationEventsPath:
        applyConversationChangeProjection(projection);
        return;
      case service.conversationNavigationEventsPath:
        applyConversationNavigationEventProjection(projection);
        return;
      case service.attachmentDraftEventsPath:
        attachmentDraftStreamSequence += 1;
        applyAttachmentDraftProjection(projection);
        return;
      case service.privateEventsPath:
        privateStreamSequence += 1;
        applyPrivateProjection(projection);
        return;
      case service.modelsEventsPath:
        modelsStreamSequence += 1;
        applyModelsProjection(projection);
        return;
      default:
        throw new Error('PRODUCT_OBSERVATION_SOURCE_UNKNOWN:' + String(sourcePath ?? ''));
    }
  };

  const observeProductObservations = async () => {
    for (;;) {
      try {
        const response =
          await productFetch(service.productObservationEventsPath, {
            headers: { accept: 'text/event-stream' },
            cache: 'no-store'
          });
        if (!response.ok) {
          await readJson(response);
          throw new Error(
            workspaceText('workspace.status.local-service-not-ready')
          );
        }
        await readEventStream(
          response,
          (projection, sourcePath) => {
            applyProductObservation(sourcePath, projection);
            return false;
          }
        );
      } catch {
        // Reconnect carriage only. Semantic currentness remains with each existing owner.
      }
      await new Promise((resolve) => window.setTimeout(resolve, 250));
    }
  };

  const notify = (message, durationMillis = 4800, categoryRef = '') => {
    if (!ui.snackbar) return;
    ui.snackbar.textContent = message;
    if (categoryRef) ui.snackbar.dataset.noticeCategory = categoryRef;
    else delete ui.snackbar.dataset.noticeCategory;
    ui.snackbar.hidden = false;
    clearTimeout(notify.timer);
    notify.timer = setTimeout(
      () => {
        ui.snackbar.hidden = true;
        delete ui.snackbar.dataset.noticeCategory;
      },
      durationMillis
    );
  };

  const COMPANION_SAFETY_NEED_TIME_MILLIS =
    {{kotlin:VexLifeWebP1.CompanionSafetyPresentation.NeedTimeWindowMillis}};
  const COMPANION_SAFETY_CADENCE_SESSION_KEY =
    {{kotlin:jsString(VexLifeWebP1.CompanionSafetyPresentation.SessionStorageKey)}};
  let companionSafetyReminderTimer = null;
  let companionSafetyCadence = {
    needTimeUntil: null,
    notice: null
  };

  const persistCompanionSafetyCadence = () => {
    try {
      if (
        companionSafetyCadence.notice &&
        Number.isFinite(companionSafetyCadence.needTimeUntil)
      ) {
        sessionStorage.setItem(
          COMPANION_SAFETY_CADENCE_SESSION_KEY,
          JSON.stringify({
            needTimeUntil: companionSafetyCadence.needTimeUntil,
            notice: companionSafetyCadence.notice
          })
        );
      } else {
        sessionStorage.removeItem(COMPANION_SAFETY_CADENCE_SESSION_KEY);
      }
    } catch {}
  };

  const companionSafetyNeedTimeActive = () =>
    Boolean(
      companionSafetyCadence.notice &&
        Number.isFinite(companionSafetyCadence.needTimeUntil) &&
        Date.now() < companionSafetyCadence.needTimeUntil
    );

  const clearCompanionSafetyCadence = () => {
    clearTimeout(companionSafetyReminderTimer);
    companionSafetyReminderTimer = null;
    companionSafetyCadence = {
      needTimeUntil: null,
      notice: null
    };
    try {
      sessionStorage.removeItem(COMPANION_SAFETY_CADENCE_SESSION_KEY);
    } catch {}
  };

  const showCompanionSafetyAlert = (notice, reminder = false) => {
    if (!ui.companionSafetyAlert) return;
    companionSafetyCadence.notice = notice;
    ui.companionSafetyAlertTitle.textContent =
      notice.title ? resolveText(notice.title) : '';
    ui.companionSafetyAlertPrimary.textContent =
      reminder
        ? workspaceText({{kotlin:jsString(VexLifeWebP1.CompanionSafetyPresentation.KeyReminder)}})
        : resolveText(notice.message);
    const secondary = notice.secondaryMessage ?? null;
    ui.companionSafetyAlertSecondary.textContent =
      secondary ? resolveText(secondary) : '';
    ui.companionSafetyAlertSecondary.hidden = !secondary;

    const action = notice.action ?? null;
    if (action?.href && action?.label) {
      ui.companionSafetyAlertAction.href = String(action.href);
      ui.companionSafetyAlertAction.textContent = resolveText(action.label);
      ui.companionSafetyAlertAction.hidden = false;
    } else {
      ui.companionSafetyAlertAction.removeAttribute('href');
      ui.companionSafetyAlertAction.textContent = '';
      ui.companionSafetyAlertAction.hidden = true;
    }

    ui.companionSafetyAlert.dataset.noticeCategory =
      String(notice.categoryRef ?? '');
    ui.companionSafetyAlert.dataset.noticeRequestRef =
      String(notice.requestRef ?? '');
    ui.companionSafetyAlert.dataset.reminder = String(reminder);

    if (!ui.companionSafetyAlert.open) {
      ui.companionSafetyAlert.showModal();
    }
  };

  const scheduleCompanionSafetyReminder = () => {
    clearTimeout(companionSafetyReminderTimer);
    companionSafetyReminderTimer = null;
    if (
      !companionSafetyCadence.notice ||
      !Number.isFinite(companionSafetyCadence.needTimeUntil)
    ) {
      return;
    }
    const delayMillis = Math.max(
      0,
      companionSafetyCadence.needTimeUntil - Date.now()
    );
    companionSafetyReminderTimer = window.setTimeout(() => {
      companionSafetyReminderTimer = null;
      const notice = companionSafetyCadence.notice;
      if (!notice) return;
      companionSafetyCadence.needTimeUntil = null;
      persistCompanionSafetyCadence();
      showCompanionSafetyAlert(notice, true);
    }, delayMillis);
  };

  const chooseCompanionSafetyNeedTime = () => {
    if (!companionSafetyCadence.notice) return;
    companionSafetyCadence.needTimeUntil =
      Date.now() + COMPANION_SAFETY_NEED_TIME_MILLIS;
    persistCompanionSafetyCadence();
    scheduleCompanionSafetyReminder();
    if (ui.companionSafetyAlert?.open) {
      ui.companionSafetyAlert.close('need-time');
    }
  };

  const chooseCompanionSafetyGoodNow = () => {
    clearCompanionSafetyCadence();
    if (ui.companionSafetyAlert?.open) {
      ui.companionSafetyAlert.close('good-now');
    }
  };

  const restoreCompanionSafetyCadence = () => {
    let restored = null;
    try {
      restored = JSON.parse(
        sessionStorage.getItem(COMPANION_SAFETY_CADENCE_SESSION_KEY) ?? 'null'
      );
    } catch {}
    const notice = restored?.notice ?? null;
    const needTimeUntil = Number(restored?.needTimeUntil);
    if (!notice || !Number.isFinite(needTimeUntil)) {
      clearCompanionSafetyCadence();
      return;
    }
    companionSafetyCadence = {
      needTimeUntil,
      notice
    };
    if (Date.now() < needTimeUntil) {
      scheduleCompanionSafetyReminder();
      return;
    }
    companionSafetyCadence.needTimeUntil = null;
    persistCompanionSafetyCadence();
    window.setTimeout(
      () => showCompanionSafetyAlert(notice, true),
      0
    );
  };

  ui.companionSafetyAlertNeedTime?.addEventListener(
    'click',
    chooseCompanionSafetyNeedTime
  );
  ui.companionSafetyAlertGoodNow?.addEventListener(
    'click',
    chooseCompanionSafetyGoodNow
  );
  ui.companionSafetyAlert?.addEventListener('cancel', (event) => {
    if (!companionSafetyCadence.notice) return;
    event.preventDefault();
    chooseCompanionSafetyNeedTime();
  });
  ui.companionSafetyAlert?.addEventListener('close', () => {
    delete ui.companionSafetyAlert.dataset.noticeCategory;
    delete ui.companionSafetyAlert.dataset.noticeRequestRef;
    delete ui.companionSafetyAlert.dataset.reminder;
  });

  const observeCompanionSafetyNotice = async (requestRef, content) => {
    const response = await productFetch(service.companionSafetyNoticePath, {
      method: 'POST',
      headers: { accept: 'application/json', 'content-type': 'application/json' },
      body: JSON.stringify({ requestRef, content })
    });
    const projection = await readJson(response);
    const notice = projection?.display?.notice ?? null;
    if (!notice || String(notice.requestRef ?? '') !== String(requestRef)) return;
    if (String(notice.presentation ?? '') === 'ALERT_DIALOG') {
      if (companionSafetyNeedTimeActive()) {
        companionSafetyCadence.notice = notice;
        persistCompanionSafetyCadence();
        return;
      }
      showCompanionSafetyAlert(notice);
      return;
    }
    notify(
      resolveText(notice.message),
      Number(notice.durationMillis ?? 4800),
      String(notice.categoryRef ?? '')
    );
  };

  restoreCompanionSafetyCadence();

  const COMPANION_BREAK_REMINDER_MILLIS = 3 * 60 * 60 * 1000;
  const COMPANION_BREAK_REMINDER_SESSION_KEY =
    'vexlife-prod.presentation.companion-break-reminder-started-at';

  // California BPC §22602(c), as effective during 2026, asks for an AI + take-a-break
  // reminder at least every three hours for a user the operator knows is a minor.
  // VexLife applies this lightweight reminder to every person instead of creating an
  // age-surveillance owner. SB 1119 (Ch. 190, Stats. 2026) deletes §22602(c) when its
  // non-urgency amendment takes effect in 2027; keeping/removing this universal Product
  // reminder after that is therefore a Product decision, not permanent statutory truth.
  const scheduleCompanionBreakAiReminder = () => {
    let lastReminderAt = Date.now();
    try {
      const stored = Number(sessionStorage.getItem(COMPANION_BREAK_REMINDER_SESSION_KEY));
      if (Number.isFinite(stored) && stored > 0) {
        lastReminderAt = stored;
      } else {
        sessionStorage.setItem(
          COMPANION_BREAK_REMINDER_SESSION_KEY,
          String(lastReminderAt)
        );
      }
    } catch {}

    const scheduleNext = () => {
      const elapsed = Math.max(0, Date.now() - lastReminderAt);
      const remaining = Math.max(0, COMPANION_BREAK_REMINDER_MILLIS - elapsed);
      window.setTimeout(() => {
        if (document.hidden) {
          window.setTimeout(scheduleNext, 60 * 1000);
          return;
        }
        notify(
          workspaceText('workspace.status.companion-ai-break-reminder'),
          15000
        );
        lastReminderAt = Date.now();
        try {
          sessionStorage.setItem(
            COMPANION_BREAK_REMINDER_SESSION_KEY,
            String(lastReminderAt)
          );
        } catch {}
        scheduleNext();
      }, remaining);
    };

    scheduleNext();
  };

