//! Owner: VexLifeConversationNavigationFamily + archives
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const conversationAddressKey = (threadRef, channelRef) =>
    String(threadRef ?? '') + '|' + String(channelRef ?? '');

  const selectedConversationAddressKey = () =>
    conversationAddressKey(
      state.conversationNavigation?.selectedThreadRef,
      state.conversationNavigation?.selectedChannelRef
    );

  const conversationMinuteKey = (entry) => {
    const formedAt = String(entry?.formedAt ?? '');
    const millis = Date.parse(formedAt);
    return !formedAt || Number.isNaN(millis)
      ? ''
      : String(Math.floor(millis / 60_000));
  };

  const conversationPresentationOrder = (entries) =>
    [...(entries ?? [])].sort((left, right) => {
      const leftTime = Date.parse(String(left?.formedAt ?? ''));
      const rightTime = Date.parse(String(right?.formedAt ?? ''));
      const leftValid = !Number.isNaN(leftTime);
      const rightValid = !Number.isNaN(rightTime);
      if (leftValid && rightValid && leftTime !== rightTime) return rightTime - leftTime;
      if (leftValid !== rightValid) return leftValid ? -1 : 1;
      return conversationAddressKey(left?.threadRef, left?.channelRef)
        .localeCompare(conversationAddressKey(right?.threadRef, right?.channelRef));
    });

  const conversationMinuteCollisionCounts = (entries) => {
    const counts = new Map();
    for (const entry of entries ?? []) {
      if (String(entry?.title ?? '').trim()) continue;
      const minuteKey = conversationMinuteKey(entry);
      if (!minuteKey) continue;
      counts.set(minuteKey, Number(counts.get(minuteKey) ?? 0) + 1);
    }
    return counts;
  };

  const conversationTimeLabel = (entry, minuteCollisions = null) => {
    const formedAt = String(entry?.formedAt ?? '');
    const millis = Date.parse(formedAt);
    if (!formedAt || Number.isNaN(millis)) {
      return workspaceText('workspace.label.companion-mode-conversation');
    }
    const options = {
      month: 'short',
      day: 'numeric',
      hour: 'numeric',
      minute: '2-digit'
    };
    const minuteKey = conversationMinuteKey(entry);
    if (
      minuteKey &&
      Number(minuteCollisions?.get(minuteKey) ?? 0) > 1
    ) {
      options.second = '2-digit';
    }
    return new Date(millis).toLocaleString(
      document.documentElement.lang || undefined,
      options
    );
  };

  const conversationOptionLabel = (entry, minuteCollisions = null) => {
    const title = String(entry?.title ?? '').trim();
    return title || conversationTimeLabel(entry, minuteCollisions);
  };

  const conversationNavigationRenderIdentity = (navigation) =>
    [
      String(navigation?.state ?? ''),
      String(navigation?.selectedThreadRef ?? ''),
      String(navigation?.selectedChannelRef ?? ''),
      ...(navigation?.conversations ?? []).flatMap((entry) => [
        String(entry?.threadRef ?? ''),
        String(entry?.channelRef ?? ''),
        String(entry?.formedAt ?? ''),
        String(entry?.title ?? ''),
        String(entry?.historicalReachAllowed !== false)
      ])
    ].join('|');

  const conversationTitleDimensionRef = (threadRef, channelRef) =>
    'title:' + conversationAddressKey(threadRef, channelRef);

  const conversationHistoricalReachDimensionRef = (threadRef) =>
    'historical-reach:' + String(threadRef ?? '');

  const conversationNavigationDimensions = (navigation) => {
    const dimensions = {
      selection:
        navigation
          ? conversationAddressKey(
              navigation.selectedThreadRef,
              navigation.selectedChannelRef
            )
          : null
    };
    for (const entry of navigation?.conversations ?? []) {
      dimensions[
        conversationTitleDimensionRef(
          entry?.threadRef,
          entry?.channelRef
        )
      ] = String(entry?.title ?? '');
      dimensions[
        conversationHistoricalReachDimensionRef(
          entry?.threadRef
        )
      ] = String(entry?.historicalReachAllowed !== false);
    }
    return dimensions;
  };

  const conversationNavigationConvergenceRelay =
    createProjectionConvergenceRelay(
      'relay.vexlife.web.conversation-navigation-projection',
      () =>
        state.conversationNavigation
          ? conversationNavigationRenderIdentity(state.conversationNavigation)
          : null,
      () => conversationNavigationDimensions(state.conversationNavigation)
    );

  const archiveDayKey = (date) =>
    date.getFullYear() + '-' + String(date.getMonth() + 1).padStart(2, '0') + '-' + String(date.getDate()).padStart(2, '0');

  const conversationDayLabel = (formedAt) => {
    const date = new Date(String(formedAt ?? ''));
    if (Number.isNaN(date.getTime())) return '';
    return date.toLocaleDateString(
      document.documentElement.lang || undefined,
      { weekday: 'short', year: 'numeric', month: 'short', day: 'numeric' }
    );
  };

  const updateConversationDayJump = () => {
    if (
      !ui.conversationDayJump ||
      !ui.timeline ||
      isPrivate() ||
      isVexLabs()
    ) {
      if (ui.conversationDayJump) ui.conversationDayJump.hidden = true;
      return;
    }
    const timelineRect = ui.timeline.getBoundingClientRect();
    const visible = Array.from(
      ui.timeline.querySelectorAll('.message[data-day][data-formed-at]')
    ).find((item) => item.getBoundingClientRect().bottom >= timelineRect.top);
    const day = String(visible?.dataset.day ?? '');
    const formedAt = String(visible?.dataset.formedAt ?? '');
    if (!day || !formedAt) {
      ui.conversationDayJump.hidden = true;
      ui.conversationDayJump.textContent = '';
      ui.conversationDayJump.dataset.day = '';
      return;
    }
    const label = conversationDayLabel(formedAt);
    ui.conversationDayJump.hidden = !label;
    ui.conversationDayJump.textContent = label;
    ui.conversationDayJump.dataset.day = day;
    ui.conversationDayJump.title = label;
    ui.conversationDayJump.setAttribute('aria-label', label);
  };

  const jumpConversationToDayStart = async (dayKey) => {
    if (
      !dayKey ||
      !ui.timeline ||
      !ui.conversationDayJump ||
      isPrivate() ||
      isVexLabs()
    ) return;

    ui.conversationDayJump.setAttribute('aria-busy', 'true');
    ui.conversationDayJump.disabled = true;
    try {
      let sourceLoads = 0;
      while (
        state.conversationWindowHasOlder &&
        sourceLoads < 512
      ) {
        const loaded = loadedCanonicalMessages();
        const oldest = loaded[0] ?? null;
        if (
          !oldest ||
          Number.isNaN(Date.parse(oldest.formedAt)) ||
          archiveDayKey(new Date(oldest.formedAt)) !== dayKey
        ) {
          break;
        }
        const before = String(state.conversationWindowOldestReturned ?? '');
        await loadOlderConversation();
        sourceLoads += 1;
        if (String(state.conversationWindowOldestReturned ?? '') === before) break;
      }

      const messages = loadedCanonicalMessages();
      const targetIndex = messages.findIndex((message) =>
        !Number.isNaN(Date.parse(message.formedAt)) &&
        archiveDayKey(new Date(message.formedAt)) === dayKey
      );
      if (targetIndex < 0) return;

      const targetSequence = Number(messages[targetIndex].sequence);
      const start = Math.max(0, targetIndex - 4);
      const end = Math.min(
        messages.length - 1,
        start + CONVERSATION_DOM_DEVELOPMENT_MESSAGES - 1
      );
      state.timelineFollowTail = false;
      state.conversationDomAdjusting = true;
      try {
        setConversationDomRangeByIndexes(messages, start, end);
        renderTimeline({ restoreViewport: false });
      } finally {
        state.conversationDomAdjusting = false;
      }

      const target = Array.from(
        ui.timeline.querySelectorAll('.message[data-sequence]')
      ).find((item) => Number(item.dataset.sequence) === targetSequence);
      if (target) {
        const timelineRect = ui.timeline.getBoundingClientRect();
        const delta = target.getBoundingClientRect().top - timelineRect.top;
        ui.timeline.scrollTop += delta;
        state.timelineScrollTop = ui.timeline.scrollTop;
        ui.jumpLatest.hidden = false;
        updateConversationDayJump();
      }
    } finally {
      ui.conversationDayJump.removeAttribute('aria-busy');
      ui.conversationDayJump.disabled = false;
    }
  };

  const renderArchives = () => {
    if (!ui.archivesThreads) return;

    if (ui.archivesThreads) {
      const navigation = state.conversationNavigation;
      const conversations =
        conversationPresentationOrder(navigation?.conversations ?? []);
      const minuteCollisions =
        conversationMinuteCollisionCounts(conversations);
      const selectedKey = conversationAddressKey(
        navigation?.selectedThreadRef,
        navigation?.selectedChannelRef
      );
      const pendingRetirement =
        state.conversationRetirementPending &&
        conversations.some((entry) =>
          conversationAddressKey(entry?.threadRef, entry?.channelRef) ===
            conversationAddressKey(
              state.conversationRetirementPending.threadRef,
              state.conversationRetirementPending.channelRef
            )
        )
          ? state.conversationRetirementPending
          : null;
      const disabled =
        state.conversationNavigationInFlight ||
        state.conversationTitleRequestInFlight ||
        state.sendInFlight ||
        state.conversationTurn?.display?.active ||
        state.privateInFlight ||
        Boolean(state.vexLabsInFlight) ||
        Boolean(pendingRetirement);
      if (
        state.archivesOpenActionKey &&
        !conversations.some((entry) =>
          conversationAddressKey(entry?.threadRef, entry?.channelRef) ===
            state.archivesOpenActionKey
        )
      ) {
        state.archivesOpenActionKey = null;
      }
      const threadItems = conversations.map((entry) => {
        const item = document.createElement('li');
        item.className = 'archives-thread';
        const entryKey =
          conversationAddressKey(entry.threadRef, entry.channelRef);
        const current =
          conversationAddressKey(entry.threadRef, entry.channelRef) === selectedKey;
        const title = String(entry?.title ?? '').trim();
        const timeLabel =
          conversationTimeLabel(entry, minuteCollisions);
        const deleting =
          Boolean(pendingRetirement) &&
          conversationAddressKey(entry.threadRef, entry.channelRef) ===
            conversationAddressKey(
              pendingRetirement.threadRef,
              pendingRetirement.channelRef
            );
        item.dataset.current = String(current);

        const main = document.createElement('div');
        main.className = 'archives-thread-main';

        const select = document.createElement('button');
        select.type = 'button';
        select.className = 'archives-thread-select';
        select.dataset.threadRef = String(entry.threadRef ?? '');
        select.dataset.channelRef = String(entry.channelRef ?? '');
        select.setAttribute('aria-current', String(current));
        select.disabled = disabled || current;
        select.title = String(entry.threadRef ?? '');

        const label = document.createElement('span');
        label.className = 'archives-thread-label';
        label.textContent =
          conversationOptionLabel(entry, minuteCollisions);
        const meta = document.createElement('span');
        meta.className = 'archives-thread-meta';
        meta.textContent = current
          ? (title && timeLabel
              ? workspaceText('workspace.label.conversation-current-time')
                  .replace('{time}', timeLabel)
              : workspaceText('workspace.label.conversation-current'))
          : (title ? timeLabel : '');
        select.append(label, meta);
        select.addEventListener('click', () => {
          if (select.disabled) return;
          void applyConversationNavigationControl({
            controlRef: {{kotlin:jsString(vexlife.conversation.VexLifeConversationNavigationFamily.ControlSelect)}},
            threadRef: select.dataset.threadRef,
            channelRef: select.dataset.channelRef
          });
        });

        const actions = document.createElement('details');
        actions.className = 'archives-thread-actions';
        actions.dataset.conversationKey = entryKey;
        actions.open = state.archivesOpenActionKey === entryKey;
        actions.addEventListener('toggle', () => {
          if (actions.open) {
            state.archivesOpenActionKey = entryKey;
            for (const other of ui.archivesThreads.querySelectorAll(
              '.archives-thread-actions[open]'
            )) {
              if (other !== actions) other.open = false;
            }
          } else if (state.archivesOpenActionKey === entryKey) {
            state.archivesOpenActionKey = null;
          }
        });
        const summary = document.createElement('summary');
        summary.className = 'archives-thread-actions-trigger';
        summary.textContent = '⋯';
        summary.setAttribute(
          'aria-label',
          workspaceText('workspace.button.conversation-options')
        );
        summary.title = workspaceText('workspace.button.conversation-options');
        summary.setAttribute('aria-disabled', String(disabled));
        summary.addEventListener('click', (event) => {
          if (disabled) event.preventDefault();
        });
        const menu = document.createElement('div');
        menu.className = 'archives-thread-actions-menu';

        const rename = document.createElement('button');
        rename.type = 'button';
        rename.className = 'archives-thread-action';
        rename.dataset.vexKey = 'workspace.button.conversation-rename';
        rename.textContent = workspaceText('workspace.button.conversation-rename');
        rename.disabled = disabled;
        rename.addEventListener('click', () => {
          if (rename.disabled) return;
          const proposed = window.prompt(
            workspaceText('workspace.description.conversation-title-prompt'),
            title
          );
          if (proposed === null) return;
          const nextTitle = String(proposed).trim();
          if (!nextTitle) return;
          actions.open = false;
          void applyConversationTitleControl(
            entry,
            {{kotlin:jsString(vexlife.conversation.VexLifeConversationTitleFamily.ControlRename)}},
            nextTitle
          );
        });
        menu.append(rename);

        if (title) {
          const clearTitle = document.createElement('button');
          clearTitle.type = 'button';
          clearTitle.className = 'archives-thread-action';
          clearTitle.dataset.vexKey = 'workspace.button.conversation-title-clear';
          clearTitle.textContent = workspaceText('workspace.button.conversation-title-clear');
          clearTitle.disabled = disabled;
          clearTitle.addEventListener('click', () => {
            if (clearTitle.disabled) return;
            actions.open = false;
            void applyConversationTitleControl(
              entry,
              {{kotlin:jsString(vexlife.conversation.VexLifeConversationTitleFamily.ControlClear)}},
              null
            );
          });
          menu.append(clearTitle);
        }

        const reachAllowed = entry.historicalReachAllowed !== false;
        const reachPending =
          state.conversationNavigationPendingKind === 'reach' &&
          state.conversationNavigationPendingThreadRef === String(entry.threadRef ?? '');
        const reach = document.createElement('button');
        reach.type = 'button';
        reach.className = 'archives-thread-reach';
        reach.setAttribute('role', 'switch');
        reach.setAttribute('aria-checked', String(reachAllowed));
        reach.setAttribute('aria-busy', String(reachPending));
        reach.disabled = disabled;
        reach.dataset.vexKey = reachAllowed
          ? 'workspace.button.conversation-reach-disable'
          : 'workspace.button.conversation-reach-enable';
        const reachLabel = document.createElement('span');
        reachLabel.className = 'archives-thread-reach-label';
        reachLabel.textContent = workspaceText('workspace.label.conversation-reach');
        const reachState = document.createElement('span');
        reachState.className = 'archives-thread-reach-state';
        reachState.textContent = reachPending
          ? workspaceText('workspace.status.conversation-access-updating')
          : workspaceText(reachAllowed
              ? 'workspace.status.conversation-reach-on'
              : 'workspace.status.conversation-reach-off');
        const reachNote = document.createElement('span');
        reachNote.className = 'archives-thread-reach-note';
        reachNote.textContent = workspaceText(reachAllowed
          ? 'workspace.description.conversation-reach-on'
          : 'workspace.description.conversation-reach-off');
        const reachAction = workspaceText(reachAllowed
          ? 'workspace.button.conversation-reach-disable'
          : 'workspace.button.conversation-reach-enable');
        reach.setAttribute(
          'aria-label',
          workspaceText('workspace.label.conversation-reach') + ': ' +
            workspaceText(reachAllowed
              ? 'workspace.status.conversation-reach-on'
              : 'workspace.status.conversation-reach-off') +
            '. ' + reachAction
        );
        reach.title = reachAction;
        reach.replaceChildren(reachLabel, reachState, reachNote);
        reach.addEventListener('click', () => {
          if (reach.disabled) return;
          actions.open = false;
          void applyConversationHistoricalReachControl(
            String(entry.threadRef ?? ''),
            !reachAllowed
          );
        });
        menu.append(reach);

        const remove = document.createElement('button');
        remove.type = 'button';
        remove.className = 'archives-thread-action archives-thread-delete';
        remove.dataset.vexRef =
          {{kotlin:jsString(VexLifeWebP1.ArchivesDeleteConversation.identity.ref)}};
        remove.dataset.vexKey = 'workspace.button.conversation-delete';
        remove.setAttribute('aria-busy', String(deleting));
        remove.textContent = workspaceText(
          deleting
            ? 'workspace.status.conversation-deleting'
            : 'workspace.button.conversation-delete'
        );
        remove.disabled =
          state.conversationRetirementRequestInFlight ||
          state.conversationNavigationInFlight ||
          state.conversationTitleRequestInFlight ||
          state.sendInFlight ||
          state.conversationTurn?.display?.active ||
          state.privateInFlight ||
          Boolean(state.vexLabsInFlight) ||
          Boolean(pendingRetirement && !deleting);
        remove.addEventListener('click', () => {
          if (remove.disabled) return;
          const retirementRef =
            deleting
              ? pendingRetirement.retirementRef
              : 'retirement.presentation.' + String(entry.threadRef ?? '');
          if (
            !deleting &&
            !window.confirm(
              workspaceText('workspace.description.conversation-delete-confirm') +
                (current
                  ? '\n\n' +
                    workspaceText('workspace.button.conversation-new') +
                    ': ' +
                    workspaceText('workspace.description.conversation-fresh')
                  : '')
            )
          ) {
            return;
          }
          actions.open = false;
          remove.disabled = true;
          void deleteConversationFromArchives(
            entry,
            current,
            retirementRef
          );
        });
        menu.append(remove);

        actions.append(summary, menu);
        main.append(select, actions);
        item.append(main);
        return item;
      });
      ui.archivesThreads.replaceChildren(...threadItems);
    }

    ui.archivesSummary.textContent =
      state.conversationNavigation
        ? workspaceText('workspace.description.archives-empty')
        : workspaceText('workspace.status.archives-checking');
    if (ui.archivesTimeline) {
      ui.archivesTimeline.hidden = true;
      ui.archivesTimeline.replaceChildren();
    }
  };

