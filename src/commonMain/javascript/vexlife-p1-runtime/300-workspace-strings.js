//! Owner: Keyed workspace strings
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  // Keyed words of the workspace scope, in the person's language. Until they arrive an
  // element shows its key, never an English string written here (localization law).
  const workspaceText = (key) => {
    const words = state.workspaceStrings?.[key];
    return typeof words === 'string' ? words : key;
  };

  // Resolves a Family-authored VexLifeText {key, args, gib, parts} in the person's language.
  const resolveText = (text) => {
    if (!text || typeof text.key !== 'string') return '';
    const args = text.args || {};
    const gib = text.gib || {};
    const parts = text.parts || {};
    return workspaceText(text.key).replace(/\{([a-zA-Z0-9]+)\}/gu, (whole, name) => {
      if (name in args) {
        // Formatting is presentation: an ISO instant is shown in the person's locale.
        const value = String(args[name]);
        return /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}/u.test(value)
          ? new Date(value).toLocaleString(document.documentElement.lang || undefined)
          : value;
      }
      if (name in parts) return resolveText(parts[name]);
      if (name in gib) return (Number(gib[name]) / 1073741824).toFixed(1);
      return whole;
    });
  };

  const applyStaticText = () => {
    const bindings = [
      ['data-vex-text', null],
      ['data-vex-placeholder', 'placeholder'],
      ['data-vex-aria-label', 'aria-label'],
      ['data-vex-title', 'title']
    ];
    for (const [binding, attribute] of bindings) {
      for (const element of root.querySelectorAll('[' + binding + ']')) {
        const words = workspaceText(element.getAttribute(binding));
        if (attribute === null) element.textContent = words;
        else element.setAttribute(attribute, words);
      }
    }
  };

  const loadWorkspaceStrings = async () => {
    const [workspaceResponse, releaseAlertsResponse] = await Promise.all([
      productFetch(service.workspaceStringsPath, { headers: { accept: 'application/json' }, cache: 'no-store' }),
      productFetch(service.releaseAlertsStringsPath, { headers: { accept: 'application/json' }, cache: 'no-store' })
    ]);
    const workspace = await readJson(workspaceResponse);
    const releaseAlerts = await readJson(releaseAlertsResponse);
    state.workspaceStrings = {
      ...(workspace?.strings ?? {}),
      ...(releaseAlerts?.strings ?? {})
    };
    // The page is written in the screen language (not the reply language): it names the
    // page's lang for assistive technology and for locale formatting.
    if (workspace?.language) document.documentElement.lang = workspace.language;
    applyStaticText();
    renderLanguage();
    renderDiagnostics();
    renderReleaseAlerts();
    renderQuickActions();
    renderLocalAsr();
    renderVoiceInput();
    renderConversationNavigation();
    renderTimeline();
    renderComposer();
    if (state.app === apps.archives) renderArchives();
  };

