//! Owner: Reply/screen language selection
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const LANGUAGE_FLAGS = Object.freeze({
    en: '🇺🇸',
    ja: '🇯🇵',
    es: '🇪🇸',
    fr: '🇫🇷',
    de: '🇩🇪',
    pt: '🇧🇷',
    zh: '🇨🇳',
    ko: '🇰🇷',
    ar: '🇸🇦',
    hi: '🇮🇳'
  });

  const presentationLanguageCode = (code) => {
    const value = String(code ?? '').trim();
    if (!value) return '';
    if (value === 'zh-Hans' || value === 'zh-Hant') return 'zh';
    return value.split('-')[0].toLowerCase();
  };

  const languageFlagFor = (code) =>
    LANGUAGE_FLAGS[presentationLanguageCode(code)] ?? '🏳';

  // This is intentionally a projection seam, not selection ownership. The application-
  // language owner is now current (VexLifeLanguageFamily), so the Swirl shows the
  // language VexLife's screens are shown in; the title names both choices.
  const currentSwirlLanguage = () => {
    const code = state.settings?.screenLanguageShown ?? state.settings?.replyLanguage ?? 'en';
    const name =
      (state.settings?.screenLanguages ?? [])
        .find((language) => language.code === code)
        ?.name ?? code;
    return Object.freeze({
      code,
      name,
      meaning: 'VexLife screen language'
    });
  };

  // Two Home settings, each with its own responsibility (VexLifePersonSettings): the
  // language Vex replies in (told on every message; Speech and dictation follow it) and
  // the language VexLife's own screens are written in. Choosing one never moves the other.
  const choiceName = (languages, code) =>
    (languages ?? []).find((language) => language.code === code)?.name ?? code;
  const fillChoice = (select, options, current) => {
    if (!select) return;
    select.replaceChildren(...options.map(([value, label]) => {
      const option = document.createElement('option');
      option.value = value;
      option.textContent = label;
      option.selected = value === current;
      return option;
    }));
  };
  const renderLanguage = () => {
    if (!ui.languagePanel) return;
    ui.languagePanel.hidden = !state.languageOpen;
    ui.languagePanel.dataset.open = String(state.languageOpen);
    const settings = state.settings ?? {};
    const reply = settings.replyLanguage ?? 'en';
    const replyName = choiceName(settings.languages, reply);
    const shownName = choiceName(settings.screenLanguages, settings.screenLanguageShown ?? 'en');
    const action = ui.quickActions?.querySelector('.quick-action[data-action="language"]');
    if (action) {
      const swirlLanguage = currentSwirlLanguage();
      action.classList.add('quick-action-glyph');
      action.textContent = languageFlagFor(swirlLanguage.code);
      action.setAttribute('aria-expanded', String(state.languageOpen));
      action.title =
        workspaceText('workspace.label.reply-language') + ' ' + replyName + ' · ' +
        workspaceText('workspace.label.screen-language') + ' ' + shownName;
      action.setAttribute('aria-label', action.title);
    }
    fillChoice(ui.replyLanguage, (settings.languages ?? []).map((language) => [language.code, language.name]), reply);
    const follow = {{kotlin:jsString(vexlife.person.VexLifePersonSettings.FollowReplyLanguage)}};
    fillChoice(
      ui.screenLanguage,
      [
        [follow, workspaceText('workspace.label.screen-language-follow').replace('{language}', shownName)],
        ...(settings.screenLanguages ?? []).map((language) => [language.code, language.name])
      ],
      settings.screenLanguage ?? follow
    );
  };

  const loadSettings = async () => {
    const response = await productFetch(service.settingsPath, { headers: { accept: 'application/json' }, cache: 'no-store' });
    state.settings = await readJson(response);
    renderLanguage();
    renderSpeechVoices();
    renderSpeech();
    observeVoiceInputCapability();
    renderVoiceInput();
    return state.settings;
  };

  // kind is 'replyLanguage' or 'screenLanguage': the update names exactly one choice.
  const chooseLanguage = async (kind, code) => {
    try {
      const response = await effectFetch(service.settingsPath, {
        method: 'POST',
        headers: { 'content-type': 'application/json', accept: 'application/json' },
        body: JSON.stringify({ [kind]: code })
      });
      state.settings = await readJson(response);
      // Screens follow the reply language until one is chosen, so either change may move them.
      await loadWorkspaceStrings().catch(() => applyStaticText());
      renderLanguage();
      if (kind === 'replyLanguage') {
        renderSpeechVoices();
        renderSpeech();
        await loadLocalAsr().catch(() => {
          observeVoiceInputCapability();
          renderVoiceInput();
        });
        renderVexContext();
        notify(workspaceText('workspace.status.reply-language-changed').replace('{language}', choiceName(state.settings.languages, code)));
      } else {
        notify(workspaceText('workspace.status.screen-language-changed').replace('{language}', choiceName(state.settings.screenLanguages, state.settings.screenLanguageShown)));
      }
    } catch (error) {
      renderLanguage();
      notify(error instanceof Error ? error.message : workspaceText('workspace.status.language-change-failed'));
    }
  };

