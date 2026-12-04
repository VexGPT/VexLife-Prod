//! Owner: Companion status + browser frame / page context
//! One fragment of the single VexLife P1 runtime closure; see README.md in this directory.
  const setCompanionStatus = (stateName, text, model = '') => {
    if (!ui.companionStatus) return;
    ui.companionStatus.dataset.state = stateName;
    ui.companionStatusText.textContent = text;
    ui.companionStatusModel.textContent = model;
  };

  const companionStatusSnapshot = () =>
    Object.freeze({
      state: String(ui.companionStatus?.dataset.state ?? ''),
      text: String(ui.companionStatusText?.textContent ?? ''),
      model: String(ui.companionStatusModel?.textContent ?? '')
    });

  const restoreCompanionStatusIfPending = (snapshot, pendingText) => {
    if (
      !snapshot ||
      ui.companionStatus?.dataset.state !== 'Checking' ||
      String(ui.companionStatusText?.textContent ?? '') !== pendingText
    ) {
      return;
    }
    setCompanionStatus(snapshot.state, snapshot.text, snapshot.model);
  };

  const contextFrameUrlFor = (pageUrl) => {
    const page = new URL(pageUrl);
    if (page.protocol !== 'https:' || page.port || !browser.admittedHosts.includes(page.hostname)) return null;
    return 'http://' + page.hostname + browser.frameHostSuffix + ':' + browser.frameHostPort + page.pathname + page.search + page.hash;
  };

  const admitPageAddress = (value) => {
    let text = String(value ?? '').trim();
    if (!text) throw new Error(workspaceText('workspace.status.browser-address-required'));
    if (!/^[a-z][a-z0-9+.-]*:/iu.test(text)) text = 'https://' + text;
    const page = new URL(text);
    if (!browser.humanPageSchemes.includes(page.protocol)) {
      throw new Error(workspaceText('workspace.status.browser-scheme-unsupported'));
    }
    if (page.username || page.password) {
      throw new Error(workspaceText('workspace.status.browser-embedded-credentials'));
    }
    const host = page.hostname.toLowerCase();
    if (
      browser.rejectedHumanPageHosts.includes(host) ||
      host.endsWith(browser.rejectedHumanPageHostSuffix)
    ) {
      throw new Error(workspaceText('workspace.status.browser-local-service-rejected'));
    }
    return page.href;
  };

  const normalizeContext = (value) => {
    if (!value || value.type !== browser.messageType || typeof value.pageUrl !== 'string' || typeof value.text !== 'string') return null;
    try {
      const page = new URL(value.pageUrl);
      if (page.protocol !== 'https:' || page.port || !browser.admittedHosts.includes(page.hostname)) return null;
    } catch {
      return null;
    }
    const text = value.text.slice(0, browser.contextCharacterLimit).replace(/\r\n?/gu, '\n').trim();
    if (!text) return null;
    const title = typeof value.title === 'string' && value.title.length > 0
      ? value.title.slice(0, browser.maxTitleCharacters)
      : null;
    return Object.freeze({ pageUrl: value.pageUrl, title, text, capture: browser.captureRendered });
  };

  const renderFrameStatus = (text = '', stateName = '') => {
    if (!ui.frameStatus) return;
    ui.frameStatus.textContent = text;
    ui.frameStatus.dataset.frame = stateName;
    ui.frameStatus.hidden = !text;
  };

  // Product-owned navigation is the only place today where the exact identity of the
  // visible page is *earned*: the Product chose the address, so it knows it. Any context
  // captured for the previous page is invalidated because it described another page.
  const navigate = (value) => {
    const pageUrl = admitPageAddress(value);
    const contextFrameUrl = contextFrameUrlFor(pageUrl);

    if (state.browserContext) reportFact('BROWSER_CONTEXT_INVALIDATED', { by: 'navigation' });
    reportFact('BROWSER_PAGE_IDENTITY_OBSERVED', { ...pageRefs(pageUrl), via: 'product-navigation', eligible: String(Boolean(contextFrameUrl)) });
    state.browserContext = null;
    state.includePage = false;
    state.humanPageUrl = pageUrl;
    state.humanFrameLoadExpected = true;
    state.contextTargetPageUrl = contextFrameUrl ? pageUrl : null;
    state.contextLoading = false;

    ui.query.value = pageUrl;
    ui.query.placeholder = workspaceText('workspace.placeholder.browser-query');
    ui.pageFrame.src = pageUrl;
    ui.contextFrame.removeAttribute('src');
    ui.viewportEmpty.hidden = true;
    renderFrameStatus(
      contextFrameUrl
        ? workspaceText('workspace.status.browser-opening-context-available')
        : workspaceText('workspace.status.browser-opening-context-unavailable'),
      'Loading'
    );
    renderComposer();
  };

