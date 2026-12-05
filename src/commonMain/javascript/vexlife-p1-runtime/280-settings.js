//! Owner: Settings rendering
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const renderSettings = () => {
    renderLocalSources();
    const prompt = state.context?.promptContext ?? null;
    if (prompt) {
      const hard = Number(prompt.hardTokenLimit) || 0;
      const used = Number(prompt.providerMaterializedInputTokenEstimate) || 0;
      const reserved = Number(prompt.reservedOutputTokens) || 0;
      const coreShare = hard > 0 ? Math.min(1, used / hard) : 0;
      const reservedShare = hard > 0 ? Math.min(1 - coreShare, reserved / hard) : 0;
      setMeter(
        ui.contextWindow,
        [[ui.contextCore, coreShare], [ui.contextUsed, reservedShare]],
        hard > 0
          ? workspaceText('workspace.label.settings-context-meter')
              .replace('{used}', used.toLocaleString(document.documentElement.lang || undefined))
              .replace('{reserved}', reserved.toLocaleString(document.documentElement.lang || undefined))
              .replace('{remaining}', Math.max(0, hard - used - reserved).toLocaleString(document.documentElement.lang || undefined))
          : workspaceText('workspace.status.settings-context-measured'),
        workspaceText('workspace.description.settings-context-current'),
        hard > 0
      );
      const priorCount = Array.isArray(prompt.selectedConversationEventRefs) ? prompt.selectedConversationEventRefs.length : 0;
      const memoryCount = Array.isArray(prompt.memorySourceRefs) ? prompt.memorySourceRefs.length : 0;
      const gaps = Number(prompt.privateConversationsNotRemembered) || 0;
      const field = prompt.foundationalField ?? null;
      const fieldParts = field && Array.isArray(field.carriedModules) ? field.carriedModules.length : 0;
      const fieldLeftOut = field && Array.isArray(field.omittedModuleRefs) ? field.omittedModuleRefs.length : 0;
      const recordExchanges = prompt.priorCompletedExchangeCount ?? null;
      const contextNotes = [
        workspaceText('workspace.description.settings-context-selected-events')
          .replace('{count}', priorCount.toLocaleString(document.documentElement.lang || undefined)),
        recordExchanges === null
          ? null
          : workspaceText('workspace.description.settings-context-record-events')
              .replace(
                '{count}',
                (Number(recordExchanges) * 2).toLocaleString(document.documentElement.lang || undefined)
              ),
        workspaceText('workspace.description.settings-context-whole-history')
          .replace(
            '{value}',
            workspaceText(prompt.wholeHistoryEventEnumerationPerformed
              ? 'workspace.label.settings-context-yes'
              : 'workspace.label.settings-context-no')
          ),
        prompt.replyLanguageName
          ? workspaceText('workspace.description.settings-context-reply-language')
              .replace('{language}', String(prompt.replyLanguageName))
          : null,
        gaps
          ? workspaceText('workspace.description.settings-context-private-gaps')
              .replace('{count}', gaps.toLocaleString(document.documentElement.lang || undefined))
          : null,
        field
          ? field.state === 'HELD'
            ? workspaceText('workspace.description.settings-context-foundation-held')
                .replace(
                  '{reason}',
                  String(field.heldReason ?? 'UNKNOWN').replaceAll('_', ' ').toLowerCase()
                )
            : workspaceText('workspace.description.settings-context-foundation-carried')
                .replace('{version}', String(field.fieldVersion ?? ''))
                .replace('{parts}', fieldParts.toLocaleString(document.documentElement.lang || undefined))
                .replace('{omitted}', fieldLeftOut.toLocaleString(document.documentElement.lang || undefined))
                .replace(
                  '{tokens}',
                  (Number(field.estimatedSystemMessageTokens) || 0)
                    .toLocaleString(document.documentElement.lang || undefined)
                )
          : null
      ].filter(Boolean);
      ui.contextNote.textContent = contextNotes.join(' ');
      ui.memoryNote.textContent = prompt.memoryIncluded
        ? workspaceText('workspace.description.settings-memory-included')
            .replace('{count}', memoryCount.toLocaleString(document.documentElement.lang || undefined))
        : workspaceText('workspace.description.settings-memory-none');
    } else {
      setMeter(
        ui.contextWindow,
        [[ui.contextCore, 0], [ui.contextUsed, 0]],
        workspaceText('workspace.status.settings-context-no-receipt'),
        workspaceText('workspace.description.settings-context-no-receipt'),
        false
      );
      ui.contextNote.textContent = workspaceText('workspace.description.settings-context-awaiting-turn');
      ui.memoryNote.textContent = workspaceText('workspace.description.settings-memory-awaiting-turn');
    }

    const current = state.currentState;
    if (current) {
      const totalMemory = Number(current.totalMemoryBytes);
      const minimumMemory = Number(current.modelMinimumMemoryBytes);
      const memoryKnown = Number.isFinite(totalMemory) && totalMemory > 0;
      const minimumKnown = Number.isFinite(minimumMemory) && minimumMemory >= 0;
      const minimumShare = memoryKnown && minimumKnown
        ? Math.max(0, Math.min(1, minimumMemory / totalMemory))
        : 0;
      const systemMemoryLabel =
        memoryKnown
          ? minimumKnown
            ? workspaceText('workspace.label.system-memory-known')
                .replace('{total}', formatBytes(totalMemory))
                .replace('{minimum}', formatBytes(minimumMemory))
            : workspaceText('workspace.label.system-memory-minimum-unknown')
                .replace('{total}', formatBytes(totalMemory))
          : workspaceText('workspace.label.system-memory-unknown');
      setMeter(
        ui.memory,
        [[ui.memoryUsed, minimumShare], [ui.memoryRemaining, memoryKnown ? 1 - minimumShare : 0]],
        systemMemoryLabel,
        workspaceText('workspace.description.system-memory-current'),
        memoryKnown
      );

      const freeStorage = formatBytes(current.freeStorageBytes);
      const modelTotal = formatBytes(current.modelArtifactTotalBytes);
      const modelPresent = formatBytes(current.modelArtifactPresentBySizeBytes);
      const modelLabel = current.activeModelRef ?? workspaceText('workspace.label.resources-no-model-selected');
      const modelStorage =
        current.modelArtifactTotalBytes === null || current.modelArtifactTotalBytes === undefined
          ? workspaceText('workspace.description.resources-no-model-requirement')
          : workspaceText('workspace.description.resources-model-files')
              .replace('{present}', modelPresent)
              .replace('{total}', modelTotal)
              .replace('{state}', String(current.modelArtifactState ?? 'UNKNOWN').replaceAll('_', ' ').toLowerCase());
      ui.resourceNote.textContent =
        workspaceText('workspace.description.resources-summary')
          .replace('{free}', freeStorage)
          .replace('{model}', String(modelLabel))
          .replace('{storage}', modelStorage)
          .replace('{runtime}', String(current.runtimeState ?? 'UNKNOWN').replaceAll('_', ' ').toLowerCase())
          .replace('{currentness}', String(current.runtimeCurrentness ?? 'UNKNOWN').replaceAll('_', ' ').toLowerCase());
      ui.homeCurrentState.textContent =
        workspaceText('workspace.status.home-current')
          .replace('{path}', String(current.homePath ?? workspaceText('workspace.label.home-unknown-value')))
          .replace('{disposition}', String(current.homeDisposition ?? 'UNKNOWN').replaceAll('_', ' ').toLowerCase())
          .replace('{ref}', String(current.homeRef ?? workspaceText('workspace.label.home-unknown-value')));
    } else {
      setMeter(
        ui.memory,
        [[ui.memoryUsed, 0], [ui.memoryRemaining, 0]],
        workspaceText('workspace.status.system-memory-not-measured'),
        workspaceText('workspace.description.system-memory-unavailable'),
        false
      );
      ui.resourceNote.textContent = workspaceText('workspace.description.resources-unavailable');
      ui.homeCurrentState.textContent = workspaceText('workspace.status.home-unobserved');
    }

    ui.thoughtVisibility.setAttribute('aria-checked', String(state.thoughtsVisible));
    ui.lowMemoryAlert.setAttribute('aria-checked', 'false');
    ui.lowMemoryAlert.disabled = true;
    ui.alertThreshold.textContent = workspaceText('workspace.status.low-memory-not-connected');
  };

