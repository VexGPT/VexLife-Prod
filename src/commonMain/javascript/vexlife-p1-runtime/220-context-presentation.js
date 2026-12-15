//! Owner: Vex Context presentation helpers + Context Profile rendering
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const shortIdentity = (value) => {
    const text = String(value ?? '');
    if (!text) return '';
    return text.length > 22 ? text.slice(0, 10) + '…' + text.slice(-8) : text;
  };

  const keyedText = (key, args = {}) => ({ key, args });
  const presentationText = (value) =>
    value && typeof value === 'object' && typeof value.key === 'string'
      ? resolveText(value)
      : String(value ?? '');

  const contextLine = (parent, text, strong = null) => {
    const p = document.createElement('p');
    const words = presentationText(text);
    if (strong) {
      const bold = document.createElement('strong');
      bold.textContent = presentationText(strong);
      p.append(bold, document.createTextNode(' ' + words));
    } else {
      p.textContent = words;
    }
    parent.append(p);
    return p;
  };

  const contextExactText = (parent, text) => {
    const pre = document.createElement('pre');
    pre.textContent = String(text ?? '');
    parent.append(pre);
    return pre;
  };

  const contextEvidenceDisclosure = (parent, summaryText, text) => {
    const details = document.createElement('details');
    details.className = 'context-evidence-disclosure';
    const summary = document.createElement('summary');
    summary.textContent = presentationText(summaryText);
    const pre = document.createElement('pre');
    pre.textContent = String(text ?? '');
    details.append(summary, pre);
    parent.append(details);
    return details;
  };

  const currentContextProfile = () => state.contextProfiles?.active ?? null;

  const currentProductFoundationText = () =>
    String(state.foundationalField?.personalFoundationSeedText ?? '').trim();

  const profileDefinitionFromForm = () => {
    const mode = String(ui.contextProfileFoundationMode.value || 'PRODUCT_DEFAULT');
    const foundationText =
      mode === {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PRODUCT_DEFAULT.name)}}
        ? ''
        : String(ui.contextProfileFoundationText.value ?? '').trim();
    return {
      ...(currentContextProfile()?.definition ?? { description: '' }),
      schemaVersion: 'vexlife-prod.context-profile/v3',
      name: String(ui.contextProfileName.value ?? '').trim() || workspaceText('workspace.label.context-profile-new-name-default'),
      foundationMode: mode,
      foundationText
    };
  };

  const renderContextProfile = () => {
    const projection = state.contextProfiles;
    if (!projection) {
      ui.contextProfileSummary.textContent = workspaceText('workspace.description.context-profile-checking');
      return;
    }
    const active = projection.active;
    const choices = [
      { profileRef: 'profile.vexlife.context.product-default', definition: { name: workspaceText('workspace.label.context-profile-product-default') }, productDefault: true },
      ...(projection.saved ?? [])
    ];
    ui.contextProfileChoice.replaceChildren(...choices.map((profile) => {
      const option = document.createElement('option');
      option.value = profile.profileRef;
      option.textContent = profile.productDefault
        ? profile.definition.name
        : workspaceText('workspace.label.context-profile-saved-option')
            .replace('{name}', String(profile.definition.name ?? ''))
            .replace('{revision}', String(profile.revision ?? ''));
      return option;
    }));
    ui.contextProfileChoice.value = active.profileRef;
    ui.contextProfileChoice.disabled = state.contextProfileInFlight;
    ui.contextProfileBadge.textContent = resolveText(projection.display.label);
    ui.contextProfileSummary.textContent = resolveText(projection.display.detail);
    ui.contextProfileRestore.hidden = active.productDefault;
    ui.contextProfileSave.disabled = state.contextProfileInFlight;
    ui.contextProfileSaveAs.disabled = state.contextProfileInFlight;
    ui.contextProfileRestore.disabled = state.contextProfileInFlight;
    ui.contextProfileHome.disabled = state.contextProfileInFlight;
    ui.contextProfileFoundationField.hidden = false;
    ui.contextProcessRetentionSelect.value = state.contextProcessRetention;
    if (!state.contextProfileDirty) {
      ui.contextProfileName.value = active.definition.name;
      ui.contextProfileFoundationMode.value = active.definition.foundationMode;
      ui.contextProfileFoundationMode.dataset.previousValue = active.definition.foundationMode;
      ui.contextProfileFoundationText.value =
        active.productDefault ||
        active.definition.foundationMode ===
          {{kotlin:jsString(vexlife.context.VexLifeContextProfile.FoundationMode.PRODUCT_DEFAULT.name)}}
          ? currentProductFoundationText()
          : active.definition.foundationText || '';
      ui.contextProfileFoundationField.hidden = false;
      ui.contextProfileNote.textContent =
        active.productDefault
          ? workspaceText('workspace.description.context-profile-default-note')
          : workspaceText('workspace.description.context-profile-saved-note');
    }
    const card = ui.contextProfileName.closest('.context-profile-card');
    if (card) card.dataset.dirty = String(state.contextProfileDirty);
  };

