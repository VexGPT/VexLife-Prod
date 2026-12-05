//! Owner: Vex Labs rendering
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const renderVexLabs = () => {
    if (!ui.vexLabsFields) return;
    const projection = state.vexLabs;
    if (!projection) {
      ui.vexLabsStatus.textContent = workspaceText('workspace.status.vex-labs-loading');
      ui.vexLabsFields.replaceChildren(
        Object.assign(document.createElement('p'), {
          className: 'context-empty',
          textContent: workspaceText('workspace.description.vex-labs-loading-fields')
        })
      );
      return;
    }

    const draft = ensureVexLabsDraft();
    const inputFocused = document.activeElement === ui.vexLabsInputBudget;
    const memoryFocused = document.activeElement === ui.vexLabsMemoryBudget;
    if (!inputFocused) ui.vexLabsInputBudget.value = String(draft.inputTokenBudget);
    if (!memoryFocused) ui.vexLabsMemoryBudget.value = String(draft.maximumMemoryTokens);
    ui.vexLabsMemoryMode.value = draft.memoryMode;

    const staleSnapshot =
      projection.seedConversationHeadSha256 &&
      projection.currentProductConversationHeadSha256 &&
      projection.seedConversationHeadSha256 !== projection.currentProductConversationHeadSha256;
    ui.vexLabsStatus.textContent =
      workspaceText(projection.conversationPreset === 'EMPTY'
        ? 'workspace.status.vex-labs-empty-scratch'
        : 'workspace.status.vex-labs-current-snapshot')
        .replace(
          '{count}',
          Number(projection.scratchConversationMessageCount ?? 0)
            .toLocaleString(document.documentElement.lang || undefined)
        );
    const lastAdmission = projection.lastAdmission ?? null;
    ui.vexLabsNote.textContent = state.vexLabsInFlight
      ? workspaceText('workspace.description.vex-labs-running')
      : lastAdmission
        ? vexLabsAdmissionText(lastAdmission)
      : vexLabsDraftMatchesLastTest()
        ? workspaceText('workspace.description.vex-labs-tested')
        : staleSnapshot
        ? workspaceText('workspace.description.vex-labs-stale')
        : draft.memoryMode === 'NONE'
          ? workspaceText('workspace.description.vex-labs-memory-off')
          : workspaceText('workspace.description.vex-labs-scratch-boundary');

    const busy = state.vexLabsInFlight;
    for (const button of [ui.vexLabsTest, ui.vexLabsRestore, ui.vexLabsReload, ui.vexLabsClear]) {
      if (button) button.disabled = busy;
    }
    if (ui.vexLabsSaveSupported) {
      ui.vexLabsSaveSupported.disabled = busy || !vexLabsDraftMatchesLastTest();
      ui.vexLabsSaveSupported.title =
        vexLabsDraftMatchesLastTest()
          ? workspaceText('workspace.description.vex-labs-save-supported-ready')
          : workspaceText('workspace.description.vex-labs-save-supported-blocked');
    }
    ui.vexLabsInputBudget.disabled = busy;
    ui.vexLabsMemoryBudget.disabled = busy;
    ui.vexLabsMemoryMode.disabled = busy;

    const fieldNodes = (projection.fields ?? []).map((field) => {
      const row = document.createElement('details');
      row.className = 'vex-labs-field';
      row.dataset.fieldRef = String(field.fieldRef ?? '');

      const summary = document.createElement('summary');
      const title = document.createElement('span');
      title.className = 'vex-labs-field-title';
      title.textContent = field.label
        ? resolveText(field.label)
        : String(field.fieldRef ?? '');

      const badge = document.createElement('span');
      badge.className = 'vex-labs-field-badge';
      const editable = field.labEditability === 'EDITABLE_LAB_ONLY';
      const restart = field.labEditability === 'EDITABLE_PRODUCT_CONTROL_RESTART';
      badge.dataset.state = editable ? 'edit' : field.labEditability === 'HELD' ? 'held' : 'read';
      badge.textContent = workspaceText(editable
        ? 'workspace.status.vex-labs-field-edit-test'
        : restart
          ? 'workspace.status.vex-labs-field-restart'
          : field.labEditability === 'HELD'
            ? 'workspace.status.vex-labs-field-held'
            : 'workspace.status.vex-labs-field-read-only');

      const current = document.createElement('span');
      current.className = 'vex-labs-field-value';
      const testValue =
        field.fieldRef === vexLabsProfileBudgetFieldRef
          ? draft.inputTokenBudget
          : field.fieldRef === vexLabsMemoryBudgetFieldRef
            ? draft.maximumMemoryTokens
            : null;
      const fieldValueText = (value) => {
        const words = String(value ?? workspaceText('workspace.label.vex-labs-field-not-set'));
        if (!field.unit) return words;
        return workspaceText('workspace.label.vex-labs-field-value-unit')
          .replace('{value}', words)
          .replace('{unit}', resolveText(field.unit));
      };
      const currentValue = fieldValueText(field.currentValue);
      const testValueText =
        testValue === null
          ? null
          : fieldValueText(
              Number(testValue).toLocaleString(document.documentElement.lang || undefined)
            );
      current.textContent =
        testValueText === null
          ? workspaceText('workspace.label.vex-labs-field-current')
              .replace('{value}', currentValue)
          : workspaceText('workspace.label.vex-labs-field-current-test')
              .replace('{value}', currentValue)
              .replace('{test}', testValueText);
      summary.append(title, badge, current);

      const body = document.createElement('div');
      body.className = 'vex-labs-field-body';
      const purpose = document.createElement('p');
      purpose.textContent = field.explanation ? resolveText(field.explanation) : '';
      body.append(purpose);

      const editDetail = document.createElement('p');
      editDetail.textContent = field.labEditDetail ? resolveText(field.labEditDetail) : '';
      body.append(editDetail);

      if (editable) {
        const edit = document.createElement('button');
        edit.type = 'button';
        edit.className = 'quiet-button vex-labs-field-edit';
        edit.dataset.fieldRef = String(field.fieldRef ?? '');
        edit.textContent = workspaceText('workspace.button.vex-labs-edit-test-value');
        body.append(edit);
      }

      const facts = document.createElement('div');
      facts.className = 'vex-labs-field-facts';
      const factValues = [
        field.inheritedDefaultValue != null
          ? workspaceText('workspace.label.vex-labs-field-default')
              .replace('{value}', String(field.inheritedDefaultValue))
          : null,
        field.recommendedValue != null
          ? workspaceText('workspace.label.vex-labs-field-recommended')
              .replace('{value}', String(field.recommendedValue))
          : null,
        field.minimumValue != null || field.maximumValue != null
          ? workspaceText('workspace.label.vex-labs-field-range')
              .replace('{minimum}', String(field.minimumValue ?? '…'))
              .replace('{maximum}', String(field.maximumValue ?? '…'))
          : null,
        field.labObservedMinimumValue != null
          ? workspaceText('workspace.label.vex-labs-field-observed-floor')
              .replace(
                '{value}',
                Number(field.labObservedMinimumValue)
                  .toLocaleString(document.documentElement.lang || undefined)
              )
          : null,
        field.ownerRef
          ? workspaceText('workspace.label.vex-labs-field-owner')
              .replace('{value}', String(field.ownerRef))
          : null,
        field.userApplyBoundary
          ? workspaceText('workspace.label.vex-labs-field-applies')
              .replace('{value}', String(field.userApplyBoundary).replaceAll('_', ' ').toLowerCase())
          : null
      ].filter(Boolean);
      for (const value of factValues) {
        const chip = document.createElement('span');
        chip.textContent = value;
        facts.append(chip);
      }
      if (facts.childElementCount) body.append(facts);

      if (field.increaseConsequence) {
        const line = document.createElement('p');
        line.textContent = workspaceText('workspace.description.vex-labs-field-increase')
          .replace('{detail}', resolveText(field.increaseConsequence));
        body.append(line);
      }
      if (field.decreaseConsequence) {
        const line = document.createElement('p');
        line.textContent = workspaceText('workspace.description.vex-labs-field-decrease')
          .replace('{detail}', resolveText(field.decreaseConsequence));
        body.append(line);
      }

      row.append(summary, body);
      return row;
    });
    ui.vexLabsFields.replaceChildren(...fieldNodes);

    const result = state.vexLabsLastResult;
    ui.vexLabsRequest.hidden = !result?.providerRequestBody;
    if (result?.providerRequestBody) {
      ui.vexLabsRequestSha.textContent = 'SHA-256 ' + String(result.providerRequestBodySha256 ?? '');
      ui.vexLabsRequestBody.textContent = String(result.providerRequestBody);
    } else {
      ui.vexLabsRequestSha.textContent = '';
      ui.vexLabsRequestBody.textContent = '';
    }
  };

