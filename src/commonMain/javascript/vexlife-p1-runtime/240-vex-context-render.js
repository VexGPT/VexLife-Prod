//! Owner: Vex Context rendering
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const renderVexContext = () => {
    if (!ui.vexContext) return;
    renderContextProfile();
    renderVexLabs();
    const prompt = state.context?.promptContext ?? null;
    const active = currentContextProfile();
    const messages = state.conversation?.messages ?? [];
    const latestVex =
      [...messages].reverse().find((message) =>
        message.role === 'vex' &&
        (!state.context?.turnRef || message.turnRef === state.context.turnRef)
      ) ?? null;
    const latestHuman =
      latestVex
        ? [...messages].reverse().find((message) =>
            message.role === 'human' && message.turnRef === latestVex.turnRef
          ) ?? null
        : null;
    const responseKey = String(latestVex?.messageRef ?? '');

    if (!prompt) {
      const contextHeldUnsupported =
        state.context?.state === service.contextHeldUnsupportedState;
      const heldSchema =
        String(state.context?.durablePromptReceiptSchema ?? workspaceText('workspace.label.context-unknown-schema'));
      ui.vexContextTurnSummary.textContent =
        workspaceText(
          contextHeldUnsupported
            ? 'workspace.status.context-held-completed-turn'
            : 'workspace.status.vex-context-no-turn'
        );
      ui.vexContextBudget.textContent = '';
      ui.contextChangesList.replaceChildren(
        Object.assign(document.createElement('p'), {
          className: 'context-empty',
          textContent: contextHeldUnsupported
            ? presentationText(
                keyedText(
                  'workspace.description.context-held-unsupported',
                  { schema: heldSchema }
                )
              )
            : workspaceText('workspace.description.context-beginning')
        })
      );
      for (const node of [
        ui.contextFoundationBody,
        ui.contextMemoryBody,
        ui.contextContinuityBody,
        ui.contextConversationBody,
        ui.contextBrowserBody,
        ui.contextRequestBody,
        ui.contextProcessBody,
        ui.contextOutputBody,
        ui.contextAfterBody
      ]) node.replaceChildren();
      ui.contextComponentList.replaceChildren();
      return;
    }

    const exactTurnRef = String(state.context.turnRef ?? '');
    if (state.contextConversationTurnRef !== exactTurnRef) {
      state.contextConversationTurnRef = exactTurnRef;
      state.contextConversationCollapsedByEventRef.clear();
    }
    const usedInputTokens = Number(prompt.providerMaterializedInputTokenEstimate ?? 0);
    const inputTokenBudget = Number(prompt.inputTokenBudget ?? 0);
    const priorCompletedExchanges = Number(prompt.priorCompletedExchangeCount ?? 0);
    const usedWorkingContinuity = String(prompt.contextMode ?? '').includes('WORKING_CHECKPOINT');
    ui.vexContextTurnSummary.textContent = workspaceText('workspace.status.context-last-completed-reply');
    ui.vexContextTurnSummary.title = exactTurnRef;
    ui.vexContextBudget.textContent =
      workspaceText(
        usedWorkingContinuity
          ? 'workspace.status.context-budget-condensed'
          : priorCompletedExchanges > 0
            ? 'workspace.status.context-budget-recent-fit'
            : 'workspace.status.context-budget-started'
      );
    ui.vexContextBudget.title =
      presentationText(
        keyedText(
          'workspace.label.context-input-tokens',
          {
            used: usedInputTokens.toLocaleString(document.documentElement.lang || undefined),
            budget: inputTokenBudget.toLocaleString(document.documentElement.lang || undefined)
          }
        )
      );

    const promptMemoryComponents =
      (prompt.contextComponents ?? []).filter((component) =>
        component.componentRef === 'component.vexlife-prod.prompt.memory-current-context' ||
        component.componentRef === 'component.vexlife-prod.prompt.memory-current-accepted-semantic' ||
        component.componentRef === 'component.vexlife-prod.prompt.memory-cross-thread-accepted-semantic'
      );
    const dailyMemoryUsed =
      promptMemoryComponents.some((component) =>
        component.componentRef === 'component.vexlife-prod.prompt.memory-current-context');
    const acceptedSemanticMemoryUsed =
      promptMemoryComponents.some((component) =>
        component.componentRef === 'component.vexlife-prod.prompt.memory-current-accepted-semantic');
    const crossThreadSemanticMemoryUsed =
      promptMemoryComponents.some((component) =>
        component.componentRef === 'component.vexlife-prod.prompt.memory-cross-thread-accepted-semantic');
    const anyPromptMemoryUsed = promptMemoryComponents.length > 0;

    const changes = [];
    const change = (title, detail, stateName) => {
      const item = document.createElement('div');
      item.className = 'context-change';
      item.dataset.state = stateName;
      const body = document.createElement('p');
      const strong = document.createElement('strong');
      strong.textContent = presentationText(title);
      body.append(strong, document.createTextNode(' ' + presentationText(detail)));
      item.append(body);
      changes.push(item);
    };

    if (active && prompt.contextProfileFingerprint && active.fingerprint !== prompt.contextProfileFingerprint) {
      change(
        keyedText('workspace.heading.context-change-profile-changed'),
        keyedText(
          'workspace.description.context-change-profile-changed',
          { name: String(active.definition.name ?? '') }
        ),
        'changed'
      );
    } else if (active) {
      change(
        keyedText('workspace.heading.context-change-profile-current'),
        keyedText(
          'workspace.description.context-change-profile-current',
          { name: String(active.definition.name ?? '') }
        ),
        'current'
      );
    }

    const usedReplyLanguage = String(prompt.replyLanguage ?? '');
    const currentReplyLanguage = String(state.settings?.replyLanguage ?? '');
    const languageName = (code) =>
      state.settings?.languages?.find((language) => language.code === code)?.name ??
      (code === usedReplyLanguage ? prompt.replyLanguageName : null) ??
      code;
    if (usedReplyLanguage) {
      if (currentReplyLanguage && currentReplyLanguage !== usedReplyLanguage) {
        change(
          keyedText('workspace.heading.context-change-reply-language-changed'),
          keyedText(
            'workspace.description.context-change-reply-language-changed',
            {
              used: languageName(usedReplyLanguage),
              current: languageName(currentReplyLanguage)
            }
          ),
          'changed'
        );
      } else {
        change(
          keyedText('workspace.heading.context-change-reply-language-current'),
          keyedText(
            'workspace.description.context-change-reply-language-current',
            { language: languageName(usedReplyLanguage) }
          ),
          'current'
        );
      }
    }

    if (usedWorkingContinuity) {
      change(
        keyedText('workspace.heading.context-change-continuity-condensed'),
        keyedText('workspace.description.context-change-continuity-condensed'),
        'changed'
      );
    } else if (priorCompletedExchanges > 0) {
      change(
        keyedText('workspace.heading.context-change-conversation-recent'),
        keyedText('workspace.description.context-change-conversation-recent'),
        'current'
      );
    } else {
      change(
        keyedText('workspace.heading.context-change-conversation-started'),
        keyedText('workspace.description.context-change-conversation-started'),
        'current'
      );
    }

    if (acceptedSemanticMemoryUsed) {
      change(
        keyedText('workspace.heading.context-change-memory-shaped'),
        keyedText(
          dailyMemoryUsed
            ? 'workspace.description.context-change-memory-daily-and-semantic'
            : 'workspace.description.context-change-memory-semantic-only'
        ),
        'current'
      );
    } else if (dailyMemoryUsed) {
      const currentMemory = state.memory?.memoryContextFingerprint ?? null;
      const rememberedCount = Number(state.memory?.rememberedCount ?? 0);
      if (currentMemory && prompt.memoryContextFingerprint && currentMemory !== prompt.memoryContextFingerprint) {
        change(
          keyedText('workspace.heading.context-change-memory-changed'),
          keyedText('workspace.description.context-change-memory-changed'),
          'changed'
        );
      } else {
        change(
          keyedText('workspace.heading.context-change-memory-current'),
          keyedText(
            'workspace.description.context-change-memory-current',
            { count: rememberedCount.toLocaleString(document.documentElement.lang || undefined) }
          ),
          'current'
        );
      }
    } else {
      change(
        keyedText('workspace.heading.context-change-memory-current'),
        keyedText('workspace.description.context-change-memory-none'),
        'current'
      );
    }
    ui.contextChangesList.replaceChildren(...changes);

    // Foundation: the exact prompt may use Product default, Product + extension, or one full personal revision.
    ui.contextFoundationBody.replaceChildren();
    const productField = prompt.foundationalField;
    const profileMode = prompt.contextProfileFoundationMode ?? 'PRODUCT_DEFAULT';
    const personalFoundationCarried =
      profileMode ===
        {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PERSONAL_FOUNDATION.name)}} &&
      prompt.profileFoundationState === 'CARRIED';
    ui.contextFoundationStatus.textContent =
      personalFoundationCarried
        ? workspaceText('workspace.label.context-foundation-personal')
        : productField?.state === 'CARRIED' || productField?.state === 'CARRIED_PARTIAL'
          ? workspaceText('workspace.status.context-foundation-carried')
              .replace('{version}', String(productField.fieldVersion ?? ''))
          : workspaceText('workspace.status.context-foundation-unavailable');
    if (productField) {
      const omittedFoundationParts = Number(productField.omittedModuleRefs?.length ?? 0);
      contextLine(
        ui.contextFoundationBody,
        omittedFoundationParts > 0
          ? keyedText(
              'workspace.description.context-foundation-included-omitted',
              { count: String(omittedFoundationParts) }
            )
          : keyedText('workspace.description.context-foundation-included'),
        keyedText('workspace.label.context-foundation-built-in')
      );
      const liveField = state.foundationalField;
      if (
        liveField?.kernelText &&
        liveField?.foundationalField?.bodySha256 === productField.bodySha256
      ) {
        contextEvidenceDisclosure(
          ui.contextFoundationBody,
          keyedText('workspace.button.context-foundation-show-exact'),
          liveField.kernelText
        );
      } else {
        contextLine(
          ui.contextFoundationBody,
          keyedText('workspace.description.context-foundation-historical'),
          keyedText('workspace.label.context-foundation-exact-evidence')
        );
      }
    }
    if (prompt.contextProfileRef) {
      contextLine(
        ui.contextFoundationBody,
        profileMode === {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PERSONAL_FOUNDATION.name)}}
          ? keyedText('workspace.label.context-foundation-personal')
          : profileMode === {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)}}
            ? keyedText('workspace.description.context-foundation-profile-extension')
            : keyedText('workspace.description.context-foundation-product-only'),
        keyedText('workspace.label.context-foundation-profile-for-reply')
      );
    }
    if (
      prompt.profileFoundationState === 'CARRIED' &&
      active &&
      active.fingerprint === prompt.contextProfileFingerprint &&
      active.definition.foundationText
    ) {
      contextEvidenceDisclosure(
        ui.contextFoundationBody,
        keyedText('workspace.button.context-foundation-show-profile'),
        active.definition.foundationText
      );
    } else if (prompt.profileFoundationState === 'CARRIED') {
      contextLine(
        ui.contextFoundationBody,
        keyedText('workspace.description.context-foundation-profile-historical'),
        keyedText('workspace.label.context-foundation-personal')
      );
    }

    // Structured Memory.
    ui.contextMemoryBody.replaceChildren();
    const rememberedCount = Number(state.memory?.rememberedCount ?? 0);
    ui.contextMemoryStatus.textContent =
      acceptedSemanticMemoryUsed
        ? workspaceText(dailyMemoryUsed
            ? 'workspace.status.context-memory-daily-and-semantic'
            : 'workspace.status.context-memory-semantic')
        : dailyMemoryUsed
          ? workspaceText('workspace.status.context-memory-daily')
              .replace('{count}', rememberedCount.toLocaleString(document.documentElement.lang || undefined))
          : workspaceText('workspace.status.context-memory-not-used');
    if (anyPromptMemoryUsed) {
      if (dailyMemoryUsed) {
        contextLine(
          ui.contextMemoryBody,
          prompt.memoryContextFingerprint === state.memory?.memoryContextFingerprint
            ? keyedText('workspace.description.context-memory-daily-current')
            : keyedText('workspace.description.context-memory-daily-historical'),
          keyedText('workspace.label.context-memory-daily-currentness')
        );
        contextEvidenceDisclosure(
          ui.contextMemoryBody,
          keyedText('workspace.button.context-memory-show-reference'),
          String(prompt.memoryContextRef ?? '')
        );
      }
      if (acceptedSemanticMemoryUsed) {
        contextLine(
          ui.contextMemoryBody,
          dailyMemoryUsed
            ? keyedText('workspace.description.context-memory-semantic-with-daily')
            : keyedText('workspace.description.context-memory-semantic-without-daily'),
          keyedText('workspace.label.context-memory-accepted-semantic')
        );
      }
      if (crossThreadSemanticMemoryUsed) {
        const sourceThreads = (prompt.crossThreadMemorySourceThreadRefs ?? []).map(String);
        const sourceStatements = (prompt.crossThreadMemoryStatementRefs ?? []).map(String);
        const crossThreadMemoryCount = sourceStatements.length;
        contextLine(
          ui.contextMemoryBody,
          crossThreadMemoryCount === 1
            ? keyedText('workspace.description.context-memory-cross-thread-one')
            : crossThreadMemoryCount > 1
              ? keyedText(
                  'workspace.description.context-memory-cross-thread-many',
                  {
                    count: crossThreadMemoryCount.toLocaleString(
                      document.documentElement.lang || undefined
                    )
                  }
                )
              : keyedText('workspace.description.context-memory-evidence'),
          keyedText('workspace.label.context-memory-accepted-semantic')
        );
        const crossThreadMemoryEvidence = [
          ...sourceThreads,
          ...sourceStatements
        ].filter(Boolean);
        if (crossThreadMemoryEvidence.length > 0) {
          contextEvidenceDisclosure(
            ui.contextMemoryBody,
            keyedText('workspace.label.context-memory-evidence'),
            crossThreadMemoryEvidence.join('\n')
          );
        }
      }
      contextLine(
        ui.contextMemoryBody,
        keyedText('workspace.description.context-memory-evidence'),
        keyedText('workspace.label.context-memory-evidence')
      );
    } else {
      contextLine(
        ui.contextMemoryBody,
        state.memory?.display
          ? resolveText(state.memory.display.detail)
          : keyedText('workspace.description.context-memory-none')
      );
    }

    // Working continuity / rollover.
    ui.contextContinuityBody.replaceChildren();
    ui.contextContinuityStatus.textContent =
      workspaceText(prompt.workingContinuityIncluded
        ? 'workspace.status.context-continuity-carried'
        : 'workspace.status.context-continuity-not-needed');
    if (prompt.workingContinuityIncluded) {
      contextLine(
        ui.contextContinuityBody,
        keyedText('workspace.description.context-continuity-carried')
      );
      contextEvidenceDisclosure(
        ui.contextContinuityBody,
        keyedText('workspace.button.context-continuity-show-reference'),
        String(prompt.workingContinuityContextRef ?? '')
      );
    } else {
      contextLine(
        ui.contextContinuityBody,
        keyedText('workspace.description.context-continuity-not-needed')
      );
    }

    // Exact selected Conversation.
    ui.contextConversationBody.replaceChildren();
    const selectedRefs = new Set(prompt.selectedConversationEventRefs ?? []);
    const selectedMessages = messages.filter((message) => selectedRefs.has(message.eventRef));
    ui.contextConversationStatus.textContent =
      selectedMessages.length === 0
        ? workspaceText('workspace.status.context-conversation-none')
        : selectedMessages.length === 1
          ? workspaceText('workspace.status.context-conversation-one')
          : workspaceText('workspace.status.context-conversation-many')
              .replace('{count}', selectedMessages.length.toLocaleString(document.documentElement.lang || undefined));
    contextLine(
      ui.contextConversationBody,
      priorCompletedExchanges === 0
        ? keyedText('workspace.description.context-conversation-started')
        : keyedText(
            'workspace.description.context-conversation-selection',
            {
              exchanges: priorCompletedExchanges.toLocaleString(document.documentElement.lang || undefined),
              messages: selectedMessages.length.toLocaleString(document.documentElement.lang || undefined)
            }
          ),
      keyedText('workspace.label.conversation-current')
    );
    for (const message of selectedMessages) {
      const card = document.createElement('div');
      card.className = 'context-exact-message';
      card.dataset.role = message.role;

      const header = document.createElement('div');
      header.className = 'context-exact-message-head';
      const meta = document.createElement('small');
      meta.textContent = workspaceText(message.role === 'human'
        ? 'workspace.label.context-conversation-human-exact'
        : 'workspace.label.context-conversation-vex-exact');
      header.append(meta);

      const messageRef = String(message.eventRef ?? '');
      const content = String(message.content ?? '');
      const collapsible =
        content.length > 480 ||
        content.split('\n').length > 8;
      const collapsed =
        collapsible &&
        state.contextConversationCollapsedByEventRef.get(messageRef) === true;

      if (collapsible) {
        const toggle = document.createElement('button');
        toggle.type = 'button';
        toggle.className = 'context-message-toggle';
        toggle.textContent = workspaceText(collapsed
          ? 'workspace.button.context-conversation-show'
          : 'workspace.button.context-conversation-collapse');
        toggle.setAttribute('aria-expanded', String(!collapsed));
        toggle.addEventListener('click', () => {
          state.contextConversationCollapsedByEventRef.set(messageRef, !collapsed);
          renderVexContext();
        });
        header.append(toggle);
      }

      const body = document.createElement('p');
      body.textContent = content;
      body.hidden = collapsed;
      card.dataset.collapsed = String(collapsed);
      card.append(header, body);
      ui.contextConversationBody.append(card);
    }

    const federatedSourceThreads =
      (prompt.federatedConversationSourceThreadRefs ?? []).map(String);
    const federatedSourceEvents =
      (prompt.federatedConversationSourceEventRefs ?? []).map(String);
    const federatedBoundedTurns =
      (prompt.federatedConversationSourceBoundedOutTurnRefs ?? []).map(String);
    const federatedBoundedThreads =
      (prompt.federatedConversationSourceBoundedOutThreadRefs ?? []).map(String);
    const federatedFrontierThreads =
      (prompt.federatedConversationSourceFrontierThreadRefs ?? []).map(String);
    const federatedFallbackThreads =
      (prompt.federatedConversationSourceFallbackThreadRefs ?? []).map(String);
    const federatedGapThreads =
      (prompt.federatedConversationSourceGapThreadRefs ?? []).map(String);
    const federatedSourceState =
      String(prompt.federatedConversationSourceState ?? '');
    const federatedExactMessageCount = federatedSourceEvents.length;
    if (
      federatedExactMessageCount > 0 &&
      (federatedSourceState === 'RETURNED' || federatedSourceState === 'PARTIAL')
    ) {
      contextLine(
        ui.contextConversationBody,
        federatedExactMessageCount === 1
          ? keyedText('workspace.description.context-source-another-conversation-one')
          : keyedText(
              'workspace.description.context-source-another-conversation-many',
              {
                count: federatedExactMessageCount.toLocaleString(
                  document.documentElement.lang || undefined
                )
              }
            ),
        keyedText('workspace.label.context-source-another-conversation')
      );
    }
    if (federatedSourceState === 'PARTIAL') {
      contextLine(
        ui.contextConversationBody,
        keyedText('workspace.description.context-source-partial'),
        keyedText('workspace.status.context-source-partial')
      );
    } else if (federatedSourceState === 'NOT_FOUND') {
      contextLine(
        ui.contextConversationBody,
        keyedText('workspace.description.context-source-not-found'),
        keyedText('workspace.status.context-source-not-found')
      );
    }
    if (federatedSourceState) {
      const federatedEvidence = [
        federatedSourceState,
        ...federatedSourceThreads,
        ...federatedSourceEvents,
        ...federatedBoundedThreads,
        ...federatedBoundedTurns,
        ...federatedFrontierThreads,
        ...federatedFallbackThreads,
        ...federatedGapThreads
      ].filter(Boolean);
      if (federatedEvidence.length > 0) {
        contextEvidenceDisclosure(
          ui.contextConversationBody,
          keyedText('workspace.label.context-memory-evidence'),
          federatedEvidence.join('\n')
        );
      }
    }

    // Browser / reached context: exact historical content is intentionally not reconstructed.
    ui.contextBrowserBody.replaceChildren();
    ui.contextBrowserStatus.textContent = workspaceText(prompt.browserContextIncluded
      ? 'workspace.status.context-browser-used'
      : 'workspace.status.context-browser-not-used');
    if (prompt.browserContextIncluded) {
      contextLine(
        ui.contextBrowserBody,
        prompt.browserTitle || prompt.browserPageUrl || workspaceText('workspace.label.context-browser-page'),
        keyedText('workspace.label.context-browser-context')
      );
      contextLine(
        ui.contextBrowserBody,
        keyedText(
          'workspace.description.context-browser-amount',
          {
            count: Number(prompt.browserContextCharacters ?? 0)
              .toLocaleString(document.documentElement.lang || undefined),
            capture: prompt.browserContextCapture ?? workspaceText('workspace.label.context-browser-captured-text')
          }
        ),
        keyedText('workspace.label.context-browser-amount')
      );
      contextLine(
        ui.contextBrowserBody,
        keyedText('workspace.description.context-browser-receipt'),
        keyedText('workspace.label.context-browser-afterward')
      );
    } else {
      contextLine(
        ui.contextBrowserBody,
        keyedText('workspace.description.context-browser-none')
      );
    }
    const reaches = latestVex ? (state.reachesByResponse.get(String(latestVex.messageRef)) ?? []) : [];
    for (const reach of reaches) {
      contextLine(
        ui.contextBrowserBody,
        String(reach.handle ?? '') + ':' + String(reach.action ?? '') +
          (reach.target ? ' · ' + reach.target : '') +
          ' · ' + String(reach.state ?? ''),
        keyedText('workspace.label.context-browser-reached')
      );
    }

    // The current request is not part of selected prior Conversation; show its exact
    // canonical event separately so the causal stack never skips the human cause.
    ui.contextRequestBody.replaceChildren();
    ui.contextRequestStatus.textContent = workspaceText(latestHuman
      ? 'workspace.status.context-request-exact'
      : 'workspace.status.context-request-unavailable');
    if (latestHuman) {
      contextExactText(ui.contextRequestBody, latestHuman.content);
    } else {
      contextLine(
        ui.contextRequestBody,
        keyedText('workspace.description.context-request-unavailable')
      );
    }

    // Exact provider component order remains available, but human meaning is primary.
    const componentLabels = Object.freeze({
      'foundational-field': 'workspace.label.context-component-foundation',
      'memory-current-context': 'workspace.label.context-component-memory-daily',
      'memory-current-accepted-semantic': 'workspace.label.context-component-memory-semantic',
      'memory-cross-thread-accepted-semantic': 'workspace.label.context-memory-accepted-semantic',
      'federated-conversation-source': 'workspace.label.context-conversation-source',
      'capability-frame': 'workspace.label.context-component-capability-guide',
      'current-state-envelope': 'workspace.label.context-component-current-state',
      'capability-frame-current': 'workspace.label.context-component-capabilities-current',
      'person-context': 'workspace.label.context-component-person-settings',
      'conversation-extent': 'workspace.label.context-component-conversation-extent',
      'working-continuity': 'workspace.label.context-component-continuity',
      'browser-context': 'workspace.label.context-component-browser',
      'source-return-protocol': 'workspace.label.context-component-source-return',
      'current-request': 'workspace.label.context-component-current-request'
    });
    const placementLabels = Object.freeze({
      SYSTEM_PREFIX: 'workspace.label.context-placement-standing',
      LIVE_TAIL: 'workspace.label.context-placement-current',
      CURRENT_REQUEST: 'workspace.label.context-placement-request'
    });
    const componentItems = (prompt.contextComponents ?? []).map((component) => {
      const item = document.createElement('li');
      const exactRef = component.componentRef.replace('component.vexlife-prod.prompt.', '');
      const name = document.createElement('span');
      name.textContent = componentLabels[exactRef]
        ? workspaceText(componentLabels[exactRef])
        : exactRef.replaceAll('-', ' ');
      name.title = component.componentRef;
      const detail = document.createElement('span');
      const placement =
        placementLabels[component.placementClass]
          ? workspaceText(placementLabels[component.placementClass])
          : component.placementClass.toLowerCase().replaceAll('_', ' ');
      const arrival =
        exactRef === 'person-context'
          ? workspaceText('workspace.description.context-component-person-arrival')
          : '';
      detail.textContent = ' · ' + placement + arrival;
      detail.title =
        component.stabilityClass + ' · ' + component.placementClass +
        ' · provider message ' + component.providerMessageIndex;
      item.append(name, detail);
      return item;
    });
    const providerRequests =
      responseKey
        ? (state.providerRequestsByResponse.get(responseKey) ?? [])
        : [];
    const modelViewItem = document.createElement('li');
    modelViewItem.className = 'context-model-view';
    const modelView = document.createElement('details');
    modelView.className = 'context-evidence-disclosure';
    const modelSummary = document.createElement('summary');
    modelSummary.textContent =
      providerRequests.length
        ? workspaceText(providerRequests.length === 1
            ? 'workspace.label.context-model-view-one'
            : 'workspace.label.context-model-view-many')
        : workspaceText('workspace.status.context-model-view-unavailable');
    modelView.append(modelSummary);
    if (providerRequests.length) {
      for (const request of providerRequests) {
        const stage = document.createElement('div');
        stage.className = 'context-model-stage';
        const label = document.createElement('small');
        label.textContent =
          workspaceText('workspace.label.context-model-stage')
            .replace('{stage}', String(request.stageIndex))
            .replace('{sha}', String(request.requestBodySha256));
        const pre = document.createElement('pre');
        let visible = String(request.requestBody ?? '');
        try {
          visible = JSON.stringify(JSON.parse(visible), null, 2);
        } catch {}
        pre.textContent = visible;
        stage.append(label, pre);
        modelView.append(stage);
      }
      const note = document.createElement('p');
      note.className = 'context-empty';
      note.textContent = workspaceText('workspace.description.context-model-view-session');
      modelView.append(note);
    } else {
      const note = document.createElement('p');
      note.className = 'context-empty';
      note.textContent =
        state.context?.finalProviderRequestBodySha256
          ? workspaceText('workspace.description.context-model-view-final-hash')
              .replace('{sha}', String(state.context.finalProviderRequestBodySha256))
          : workspaceText('workspace.description.context-model-view-none');
      modelView.append(note);
    }
    modelViewItem.append(modelView);
    componentItems.push(modelViewItem);
    ui.contextComponentList.replaceChildren(...componentItems);

    // Session process and exact output.
    ui.contextProcessBody.replaceChildren();
    const reasoning = responseKey ? state.humanReasoningByResponse.get(responseKey) : null;
    ui.contextProcessStatus.textContent =
      workspaceText(reasoning
        ? 'workspace.status.context-process-visible-session'
        : 'workspace.status.context-process-not-kept');
    if (reasoning) {
      contextExactText(ui.contextProcessBody, reasoning);
    } else {
      contextLine(
        ui.contextProcessBody,
        workspaceText('workspace.description.context-process-not-kept')
      );
    }
    if (reaches.length) {
      contextLine(
        ui.contextProcessBody,
        reaches.length === 1
          ? keyedText('workspace.description.context-process-reach-one')
          : keyedText(
              'workspace.description.context-process-reach-many',
              { count: reaches.length.toLocaleString(document.documentElement.lang || undefined) }
            )
      );
    }

    ui.contextOutputBody.replaceChildren();
    if (latestVex) {
      contextExactText(ui.contextOutputBody, latestVex.content);
    } else {
      contextLine(ui.contextOutputBody, keyedText('workspace.description.context-output-unavailable'));
    }

    ui.contextAfterBody.replaceChildren();
    contextLine(
      ui.contextAfterBody,
      keyedText('workspace.description.context-after-conversation'),
      keyedText('workspace.label.context-after-conversation')
    );
    contextLine(
      ui.contextAfterBody,
      keyedText('workspace.description.context-after-evidence'),
      keyedText('workspace.label.context-after-evidence')
    );
    contextLine(
      ui.contextAfterBody,
      keyedText('workspace.description.context-after-process'),
      keyedText('workspace.label.context-after-process')
    );
    contextLine(
      ui.contextAfterBody,
      active
        ? keyedText(
            'workspace.description.context-after-next-profile',
            { name: String(active.definition.name ?? '') }
          )
        : keyedText('workspace.description.context-after-next-default'),
      keyedText('workspace.label.context-after-next-turn')
    );
  };

