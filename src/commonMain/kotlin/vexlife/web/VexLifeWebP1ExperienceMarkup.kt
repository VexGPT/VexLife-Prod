package vexlife.web

import vexlife.release.VexLifeReleaseInboxFamily
import vexlife.workspace.VexLifeWorkspaceApp

/**
 * Canonical VexLife-Prod product presentation template.
 *
 * The DOM follows the A003 nested-browser experience directly. Stable identities come only from
 * the current Blueprint/VexWeb source; this file does not own Conversation, Memory, Context,
 * Heretic/runtime, browser admission, or effect authority.
 *
 * Presentation fidelity is intentional: a product-specific renderer is allowed to preserve the
 * product's lived composition rather than forcing that composition through generic HTML shapes.
 */
internal object VexLifeWebP1ExperienceMarkup {
    /**
     * The canonical Vextreme family mark, carried at the VexLife Product Brand coordinate. Geometry
     * is copied (not fetched) from `vgong24/Vextreme@460df846b181e4673de512ba54f2c412ad8de362`
     * `assets/logo/vextreme-mark.svg` (120x120 viewBox, 5-unit round stroke in currentColor). The
     * product name stays VexLife; the family header/rail is a later, separately earned relationship.
     */
    const val FamilyMarkPath =
        "M 51.89 109.32 A 50 50 0 1 1 68.11 109.32 L 39.73 35.68 L 60 65.41 L 80.27 35.68 Z"

    fun render(): String =
        """
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="color-scheme" content="light dark">
<title>VexLife</title>
<link rel="stylesheet" href="vexweb.css">
<script type="module" src="vexweb.js"></script>
</head>
<body>
<div class="workspace" id="workspace" data-vex-screen="${VexLifeWebP1.Surface.screenRef}" data-vex-structural-ref="${VexLifeWebP1.Refs.WorkspaceFrame.value}">

  <header class="chrome" data-vex-ref="${VexLifeWebP1.Header.identity.ref}" data-vex-structural-ref="${VexLifeWebP1.Refs.HeaderRegion.value}">
    <a class="brand" data-vex-ref="${VexLifeWebP1.Brand.identity.ref}" href="/" aria-label="VexLife">
      <span class="brand-mark" aria-hidden="true">
        <svg viewBox="0 0 120 120"><path d="$FamilyMarkPath"/></svg>
      </span>
      <span class="brand-name">VexLife</span>
    </a>
    <span class="brand-ai" data-vex-ref="${VexLifeWebP1.AiIdentityDisclosure.identity.ref}" data-vex-text="workspace.label.ai-companion-not-human">workspace.label.ai-companion-not-human</span>

    <form class="address" id="address-form" autocomplete="off">
      <label class="visually-hidden" for="query" data-vex-text="workspace.label.browser-page-address">workspace.label.browser-page-address</label>
      <input id="query" data-vex-ref="${VexLifeWebP1.BrowserQuery.identity.ref}" type="text" list="page-suggestions" spellcheck="false"
        inputmode="url" data-vex-placeholder="workspace.placeholder.browser-query" placeholder="workspace.placeholder.browser-query" title="">
      <datalist id="page-suggestions">
        <option value="vgong24.github.io/Vextreme/pages/terrain-map.html" data-vex-text="workspace.label.browser-suggestion-vextreme-terrain">workspace.label.browser-suggestion-vextreme-terrain</option>
        <option value="vexgpt.github.io/VexWork/orientation.html" data-vex-text="workspace.label.browser-suggestion-vexwork-orientation">workspace.label.browser-suggestion-vexwork-orientation</option>
        <option value="vexgpt.github.io/VexWork/" data-vex-text="workspace.label.browser-suggestion-vexwork-navigator">workspace.label.browser-suggestion-vexwork-navigator</option>
        <option value="vgong24.github.io/VexLife/">VexLife</option>
      </datalist>
      <button class="icon-button" type="button" data-vex-ref="${VexLifeWebP1.BrowserReload.identity.ref}" id="reload" data-vex-aria-label="workspace.button.browser-reload" data-vex-title="workspace.button.browser-reload" aria-label="workspace.button.browser-reload" title="workspace.button.browser-reload">
        <svg viewBox="0 0 20 20" aria-hidden="true"><path d="M15.5 8.2A5.8 5.8 0 1 0 15.8 12"/><path d="M15.9 3.8v4.6h-4.6"/></svg>
      </button>
      <p class="address-error" data-vex-ref="${VexLifeWebP1.BrowserQueryError.identity.ref}" id="address-error" role="status" hidden></p>
    </form>

    <label class="app-selector">
      <span class="visually-hidden" data-vex-text="workspace.label.app-selector">workspace.label.app-selector</span>
      <select id="app-selector" data-vex-ref="${VexLifeWebP1.AppSelector.identity.ref}">
${VexLifeWorkspaceApp.entries.joinToString("\n") { "        <option value=\"${it.key}\" data-vex-text=\"${it.label.key}\">${it.label.key}</option>" }}
      </select>
    </label>

    <div class="utilities" data-vex-ref="${VexLifeWebP1.Utilities.identity.ref}">
      <ul class="quick-actions" data-vex-ref="${VexLifeWebP1.QuickActions.identity.ref}" id="quick-actions" data-vex-aria-label="workspace.nav.quick-actions" aria-label="workspace.nav.quick-actions" data-open="false"><li hidden data-vex-ref="${VexLifeWebP1.VexSummon.identity.ref}"><button type="button" id="vex-summon" hidden></button></li><li class="quick-action-item" data-vex-ref="${VexLifeWebP1.Speech.identity.ref}"><button type="button" id="speech-source" class="quick-action quick-action-glyph" data-vex-aria-label="workspace.button.quick-speech" data-vex-title="workspace.button.quick-speech" aria-label="workspace.button.quick-speech" title="workspace.button.quick-speech">🔊</button></li><li class="quick-action-item" data-vex-ref="${VexLifeWebP1.Language.identity.ref}"><button type="button" id="language-source" class="quick-action quick-action-glyph" data-vex-aria-label="workspace.button.quick-language" data-vex-title="workspace.button.quick-language" aria-label="workspace.button.quick-language" title="workspace.button.quick-language">🌐</button></li><li class="quick-action-item" data-vex-ref="${VexLifeWebP1.VisionQuickAccess.identity.ref}"><button type="button" id="vision-quick-access-source" class="quick-action quick-action-glyph" data-vex-aria-label="workspace.button.vision-quick-access" data-vex-title="workspace.button.vision-quick-access" aria-label="workspace.button.vision-quick-access" title="workspace.button.vision-quick-access">◉</button></li><li class="quick-action-item" data-vex-ref="${VexLifeWebP1.Theme.identity.ref}"><button type="button" id="theme-quick-action" class="quick-action quick-action-glyph" data-vex-aria-label="workspace.description.quick-theme-toggle" data-vex-title="workspace.button.quick-theme-toggle" aria-label="workspace.description.quick-theme-toggle" title="workspace.button.quick-theme-toggle">☀️</button></li><li class="quick-action-item" data-vex-ref="${VexLifeWebP1.ReleaseAlerts.identity.ref}"><button type="button" id="release-alerts-source" class="quick-action quick-action-glyph" data-vex-aria-label="${VexLifeReleaseInboxFamily.KeyQuickAction}" data-vex-title="${VexLifeReleaseInboxFamily.KeyQuickAction}" aria-label="${VexLifeReleaseInboxFamily.KeyQuickAction}" title="${VexLifeReleaseInboxFamily.KeyQuickAction}">🔔</button></li><li class="quick-action-item" data-vex-ref="${VexLifeWebP1.Support.identity.ref}"><a id="support-quick-action" class="quick-action quick-action-glyph" data-vex-aria-label="workspace.button.quick-support" data-vex-title="workspace.description.quick-support" aria-label="workspace.button.quick-support" title="workspace.description.quick-support">🫴</a></li><li class="quick-action-trigger-item" data-vex-ref="${VexLifeWebP1.QuickActionsTrigger.identity.ref}"><button type="button" class="quick-action quick-action-trigger quick-action-glyph" id="quick-actions-trigger" data-vex-aria-label="workspace.button.quick-actions-open" aria-label="workspace.button.quick-actions-open" aria-expanded="false">🌀</button></li></ul>
      <section class="release-alerts-panel" data-vex-ref="${VexLifeWebP1.ReleaseAlertsPanel.identity.ref}" id="release-alerts-panel" aria-labelledby="release-alerts-title" data-open="false" hidden>
        <p class="release-alerts-title" id="release-alerts-title"></p>
        <p class="release-alerts-empty" id="release-alerts-empty"></p>
        <ol class="release-alerts-list" data-vex-ref="${VexLifeWebP1.ReleaseAlertsList.identity.ref}" id="release-alerts-list"></ol>
      </section>
      <section class="language-panel" data-vex-ref="${VexLifeWebP1.LanguagePanel.identity.ref}" id="language-panel" aria-labelledby="reply-language-label" data-open="false" hidden>
        <label class="language-field" data-vex-ref="${VexLifeWebP1.ReplyLanguageChoice.identity.ref}">
          <span class="language-title" id="reply-language-label" data-vex-text="workspace.label.reply-language">workspace.label.reply-language</span>
          <select id="reply-language"></select>
        </label>
        <p class="language-note" data-vex-text="workspace.description.reply-language">workspace.description.reply-language</p>
        <label class="language-field" data-vex-ref="${VexLifeWebP1.ScreenLanguageChoice.identity.ref}">
          <span class="language-title" data-vex-text="workspace.label.screen-language">workspace.label.screen-language</span>
          <select id="screen-language"></select>
        </label>
        <p class="language-note" data-vex-text="workspace.description.screen-language">workspace.description.screen-language</p>
      </section>
      <section class="speech" data-vex-ref="${VexLifeWebP1.SpeechPanel.identity.ref}" id="speech" data-vex-aria-label="workspace.label.speech-panel" aria-label="workspace.label.speech-panel" data-open="false" hidden>
        <div class="speech-head">
          <span class="speech-title" data-vex-text="workspace.button.speech-enabled">workspace.button.speech-enabled</span>
          <button class="switch" type="button" role="switch" data-vex-ref="${VexLifeWebP1.SpeechEnabled.identity.ref}" id="speech-switch" aria-checked="false" data-vex-aria-label="workspace.button.speech-enabled" aria-label="workspace.button.speech-enabled"><span></span></button>
        </div>
        <p class="speech-status" id="speech-status" role="status" data-vex-text="workspace.status.speech-off">workspace.status.speech-off</p>
        <label class="speech-field"><span data-vex-text="workspace.label.speech-voice">workspace.label.speech-voice</span><select data-vex-ref="${VexLifeWebP1.SpeechVoice.identity.ref}" id="speech-voice"></select></label>
        <label class="speech-check"><input type="checkbox" data-vex-ref="${VexLifeWebP1.SpeechReadThoughts.identity.ref}" id="speech-thoughts"> <span data-vex-text="workspace.label.speech-read-thoughts">workspace.label.speech-read-thoughts</span></label>
        <label class="speech-field"><span data-vex-text="workspace.label.speech-speed">workspace.label.speech-speed</span><input type="range" data-vex-ref="${VexLifeWebP1.SpeechRate.identity.ref}" id="speech-rate" min="0.7" max="1.6" step="0.1" value="1"><output id="speech-rate-value">1.0×</output></label>
        <div class="speech-controls">
          <button class="icon-button" type="button" data-vex-ref="${VexLifeWebP1.SpeechPrevious.identity.ref}" id="speech-previous" data-vex-aria-label="workspace.button.speech-previous" data-vex-title="workspace.button.speech-previous" aria-label="workspace.button.speech-previous" title="workspace.button.speech-previous"><svg viewBox="0 0 20 20" aria-hidden="true"><path d="M14 4.5 7 10l7 5.5z"/><path class="glyph-line" d="M5.5 4.5v11"/></svg></button>
          <button class="icon-button speech-play" type="button" data-vex-ref="${VexLifeWebP1.SpeechPlayPause.identity.ref}" id="speech-play" data-vex-aria-label="workspace.button.speech-play" data-vex-title="workspace.button.speech-play" aria-label="workspace.button.speech-play" title="workspace.button.speech-play"><svg viewBox="0 0 20 20" aria-hidden="true"><path class="glyph-play" d="M6.5 4.5 15 10l-8.5 5.5z"/><path class="glyph-pause" d="M7 4.5v11M13 4.5v11"/></svg></button>
          <button class="icon-button" type="button" data-vex-ref="${VexLifeWebP1.SpeechStop.identity.ref}" id="speech-stop" data-vex-aria-label="workspace.button.speech-stop" data-vex-title="workspace.button.speech-stop" aria-label="workspace.button.speech-stop" title="workspace.button.speech-stop"><svg viewBox="0 0 20 20" aria-hidden="true"><rect x="5.5" y="5.5" width="9" height="9" rx="1"/></svg></button>
          <button class="icon-button" type="button" data-vex-ref="${VexLifeWebP1.SpeechNext.identity.ref}" id="speech-next" data-vex-aria-label="workspace.button.speech-next" data-vex-title="workspace.button.speech-next" aria-label="workspace.button.speech-next" title="workspace.button.speech-next"><svg viewBox="0 0 20 20" aria-hidden="true"><path d="M6 4.5 13 10l-7 5.5z"/><path class="glyph-line" d="M14.5 4.5v11"/></svg></button>
          <button class="quiet-button" type="button" data-vex-ref="${VexLifeWebP1.SpeechChooseStart.identity.ref}" id="speech-choose" aria-pressed="false" data-vex-text="workspace.button.speech-choose-start">workspace.button.speech-choose-start</button>
        </div>
      </section>
    </div>
  </header>

  <main class="frame" id="frame" data-vex-structural-ref="${VexLifeWebP1.Refs.BodyFrame.value}" data-vex-structural-parent="${VexLifeWebP1.Refs.BodyRegion.value}">
    <section class="region region-browser" data-vex-ref="${VexLifeWebP1.Browser.identity.ref}" data-vex-structural-ref="${VexLifeWebP1.Refs.BrowserRegion.value}" data-vex-aria-label="workspace.label.browser" aria-label="workspace.label.browser">
      <p class="frame-status" data-vex-ref="${VexLifeWebP1.BrowserFrameStatus.identity.ref}" id="frame-status" role="status" hidden></p>
      <div class="viewport" data-vex-ref="${VexLifeWebP1.BrowserViewport.identity.ref}">
        <iframe id="page-frame" data-vex-title="workspace.label.browser-viewport-opened-page" title="workspace.label.browser-viewport-opened-page" referrerpolicy="no-referrer"
          sandbox="allow-scripts allow-same-origin allow-forms allow-popups allow-popups-to-escape-sandbox allow-downloads allow-modals"></iframe>
        <iframe id="context-frame" class="context-frame" data-vex-title="workspace.label.browser-context-provider" title="workspace.label.browser-context-provider" referrerpolicy="no-referrer"
          sandbox="allow-scripts allow-same-origin" aria-hidden="true" tabindex="-1"></iframe>
        <div class="viewport-empty" id="viewport-empty"><p data-vex-text="workspace.description.browser-viewport-empty">workspace.description.browser-viewport-empty</p></div>
      </div>
      <section class="archives" data-vex-ref="${VexLifeWebP1.Archives.identity.ref}" id="archives" aria-labelledby="archives-heading" hidden>
        <header class="archives-head">
          <h2 id="archives-heading" data-vex-text="workspace.heading.archives">workspace.heading.archives</h2>
          <p class="archives-summary" id="archives-summary" data-vex-text="workspace.status.archives-checking">workspace.status.archives-checking</p>
        </header>
        <section class="archives-thread-directory" aria-labelledby="archives-threads-heading">
          <h3 id="archives-threads-heading" data-vex-text="workspace.label.companion-mode-conversation">workspace.label.companion-mode-conversation</h3>
          <ol class="archives-threads" data-vex-ref="${VexLifeWebP1.ArchivesThreads.identity.ref}" id="archives-threads" data-vex-aria-label="workspace.heading.archives" aria-label="workspace.heading.archives"></ol>
        </section>
        <ol class="archives-timeline" data-vex-ref="${VexLifeWebP1.ArchivesTimeline.identity.ref}" id="archives-timeline" data-vex-aria-label="workspace.nav.archives-timeline" aria-label="workspace.nav.archives-timeline" hidden></ol>
      </section>
      <section class="vex-context" data-vex-ref="${VexLifeWebP1.VexContext.identity.ref}" id="vex-context" aria-labelledby="vex-context-heading" hidden>
        <header class="vex-context-head">
          <div>
            <h2 id="vex-context-heading" data-vex-text="workspace.heading.vex-context">workspace.heading.vex-context</h2>
            <p data-vex-text="workspace.description.vex-context">workspace.description.vex-context</p>
          </div>
          <span class="context-profile-badge" data-vex-ref="${VexLifeWebP1.VexContextProfileBadge.identity.ref}" id="context-profile-badge" data-vex-text="workspace.label.context-profile-product-default">workspace.label.context-profile-product-default</span>
        </header>

        <section class="context-profile-card" data-vex-ref="${VexLifeWebP1.VexContextProfile.identity.ref}" aria-labelledby="context-profile-heading">
          <div class="context-profile-title">
            <div>
              <h3 id="context-profile-heading" data-vex-text="workspace.heading.context-profile">workspace.heading.context-profile</h3>
              <p data-vex-ref="${VexLifeWebP1.VexContextProfileSummary.identity.ref}" id="context-profile-summary" data-vex-text="workspace.description.context-profile-checking">workspace.description.context-profile-checking</p>
            </div>
            <button class="quiet-button" type="button" data-vex-ref="${VexLifeWebP1.VexContextProfileHome.identity.ref}" id="context-profile-home" data-vex-text="workspace.button.context-profile-view-in-home">workspace.button.context-profile-view-in-home</button>
          </div>
          <label class="context-profile-field" data-vex-ref="${VexLifeWebP1.VexContextProfileUse.identity.ref}">
            <span data-vex-text="workspace.label.context-profile-saved-profile">workspace.label.context-profile-saved-profile</span>
            <select id="context-profile-choice"></select>
          </label>
          <label class="context-profile-field" data-vex-ref="${VexLifeWebP1.VexContextProfileName.identity.ref}">
            <span data-vex-text="workspace.label.context-profile-name">workspace.label.context-profile-name</span>
            <input id="context-profile-name" maxlength="80" value="">
          </label>
          <label class="context-profile-field" data-vex-ref="${VexLifeWebP1.VexContextProfileFoundationMode.identity.ref}">
            <span data-vex-text="workspace.label.context-profile-foundation-mode">workspace.label.context-profile-foundation-mode</span>
            <select id="context-profile-foundation-mode">
              <option value="PRODUCT_DEFAULT" data-vex-text="workspace.label.context-profile-foundation-product">workspace.label.context-profile-foundation-product</option>
              <option value="PERSONAL_FOUNDATION" data-vex-text="workspace.label.context-profile-foundation-text">workspace.label.context-profile-foundation-text</option>
              <option value="EXTEND_PRODUCT_DEFAULT" data-vex-text="workspace.label.context-profile-foundation-extended">workspace.label.context-profile-foundation-extended</option>
            </select>
          </label>
          <label class="context-profile-field context-profile-foundation-text" data-vex-ref="${VexLifeWebP1.VexContextProfileFoundationText.identity.ref}" id="context-profile-foundation-field" hidden>
            <span data-vex-text="workspace.label.context-profile-foundation-text">workspace.label.context-profile-foundation-text</span>
            <textarea id="context-profile-foundation-text" rows="7" maxlength="16000" data-vex-placeholder="workspace.placeholder.context-profile-foundation-text" placeholder="workspace.placeholder.context-profile-foundation-text"></textarea>
            <small data-vex-text="workspace.description.context-profile-foundation-text">workspace.description.context-profile-foundation-text</small>
          </label>
          <div class="context-profile-actions">
            <button class="outline-button" type="button" data-vex-ref="${VexLifeWebP1.VexContextProfileSave.identity.ref}" id="context-profile-save" data-vex-text="workspace.button.context-profile-save">workspace.button.context-profile-save</button>
            <button class="quiet-button" type="button" data-vex-ref="${VexLifeWebP1.VexContextProfileSaveAs.identity.ref}" id="context-profile-save-as" data-vex-text="workspace.button.context-profile-save-as">workspace.button.context-profile-save-as</button>
            <button class="quiet-button" type="button" data-vex-ref="${VexLifeWebP1.VexContextProfileRestore.identity.ref}" id="context-profile-restore" data-vex-text="workspace.button.context-profile-restore-default">workspace.button.context-profile-restore-default</button>
            <a class="quiet-button context-profile-export" data-vex-ref="${VexLifeWebP1.VexContextProfilePortability.identity.ref}" id="context-profile-export" href="/api/v1/context-profiles/export" download data-vex-text="workspace.button.context-profile-export">workspace.button.context-profile-export</a>
            <label class="quiet-button context-profile-import" data-vex-ref="${VexLifeWebP1.VexContextProfileImport.identity.ref}" for="context-profile-import" data-vex-text="workspace.button.context-profile-import">workspace.button.context-profile-import</label>
            <input id="context-profile-import" type="file" accept=".json,.vexcontext.json,application/json" hidden>
          </div>
          <p class="context-profile-note" id="context-profile-note" role="status" aria-live="polite"></p>
        </section>

        <section class="context-changes" data-vex-ref="${VexLifeWebP1.VexContextChanges.identity.ref}" aria-labelledby="context-changes-heading">
          <h3 id="context-changes-heading" data-vex-text="workspace.heading.context-changes">workspace.heading.context-changes</h3>
          <div id="context-changes-list" class="context-change-list">
            <p class="context-empty" data-vex-text="workspace.description.context-changes-empty">workspace.description.context-changes-empty</p>
          </div>
        </section>

          <div class="context-stack context-labs-stack">
            <details class="context-section context-labs" data-vex-ref="${VexLifeWebP1.VexContextLabs.identity.ref}" data-context-kind="vex-labs" open>
              <summary>
                <span data-vex-text="workspace.heading.vex-labs">workspace.heading.vex-labs</span>
                <small data-vex-ref="${VexLifeWebP1.VexContextLabsStatus.identity.ref}" id="vex-labs-status" data-vex-text="workspace.status.vex-labs-scratch">workspace.status.vex-labs-scratch</small>
              </summary>
              <div class="context-section-body vex-labs-body">
                <p class="vex-labs-intro" data-vex-text="workspace.description.vex-labs-intro">workspace.description.vex-labs-intro</p>
                <div class="vex-labs-actions">
                  <button class="outline-button" type="button" data-vex-ref="${VexLifeWebP1.VexContextLabsTest.identity.ref}" id="vex-labs-test" data-vex-text="workspace.button.vex-labs-test">workspace.button.vex-labs-test</button>
                  <button class="outline-button" type="button" data-vex-ref="${VexLifeWebP1.VexContextLabsSaveSupported.identity.ref}" id="vex-labs-save-supported" data-vex-text="workspace.button.vex-labs-save-supported">workspace.button.vex-labs-save-supported</button>
                  <button class="outline-button" type="button" data-vex-ref="${VexLifeWebP1.VexContextLabsRestore.identity.ref}" id="vex-labs-restore" data-vex-text="workspace.button.vex-labs-restore">workspace.button.vex-labs-restore</button>
                  <button class="outline-button" type="button" data-vex-ref="${VexLifeWebP1.VexContextLabsReload.identity.ref}" id="vex-labs-reload" data-vex-text="workspace.button.vex-labs-reload">workspace.button.vex-labs-reload</button>
                  <button class="outline-button" type="button" data-vex-ref="${VexLifeWebP1.VexContextLabsClear.identity.ref}" id="vex-labs-clear" data-vex-text="workspace.button.vex-labs-clear">workspace.button.vex-labs-clear</button>
                </div>
                <div class="vex-labs-quick-config">
                  <label data-vex-ref="${VexLifeWebP1.VexContextLabsInputBudget.identity.ref}">
                    <span data-vex-text="workspace.label.vex-labs-active-context">workspace.label.vex-labs-active-context</span>
                    <input id="vex-labs-input-budget" type="number" min="1" step="1024" inputmode="numeric">
                    <small data-vex-text="workspace.description.vex-labs-active-context">workspace.description.vex-labs-active-context</small>
                  </label>
                  <label data-vex-ref="${VexLifeWebP1.VexContextLabsMemoryMode.identity.ref}">
                    <span data-vex-text="workspace.label.vex-labs-memory-mode">workspace.label.vex-labs-memory-mode</span>
                    <select id="vex-labs-memory-mode">
                      <option value="CURRENT" data-vex-text="workspace.label.vex-labs-memory-current">workspace.label.vex-labs-memory-current</option>
                      <option value="NONE" data-vex-text="workspace.label.vex-labs-memory-none">workspace.label.vex-labs-memory-none</option>
                    </select>
                    <small data-vex-text="workspace.description.vex-labs-memory-mode">workspace.description.vex-labs-memory-mode</small>
                  </label>
                  <label data-vex-ref="${VexLifeWebP1.VexContextLabsMemoryBudget.identity.ref}">
                    <span data-vex-text="workspace.label.vex-labs-memory-depth">workspace.label.vex-labs-memory-depth</span>
                    <input id="vex-labs-memory-budget" type="number" min="0" step="1024" inputmode="numeric">
                    <small data-vex-text="workspace.description.vex-labs-memory-depth">workspace.description.vex-labs-memory-depth</small>
                  </label>
                </div>
                <p class="vex-labs-note" data-vex-ref="${VexLifeWebP1.VexContextLabsNote.identity.ref}" id="vex-labs-note" role="status" aria-live="polite"></p>
                <div class="vex-labs-fields" data-vex-ref="${VexLifeWebP1.VexContextLabsFields.identity.ref}" id="vex-labs-fields"></div>
                <details class="vex-labs-request" data-vex-ref="${VexLifeWebP1.VexContextLabsLastRequest.identity.ref}" id="vex-labs-request" hidden>
                  <summary data-vex-text="workspace.heading.vex-labs-last-request">workspace.heading.vex-labs-last-request</summary>
                  <p id="vex-labs-request-sha"></p>
                  <pre id="vex-labs-request-body"></pre>
                </details>
              </div>
            </details>
          </div>


        <section class="context-causal" aria-labelledby="context-causal-heading">
          <div class="context-causal-heading">
            <div>
              <h3 id="context-causal-heading" data-vex-text="workspace.heading.vex-context-causal">workspace.heading.vex-context-causal</h3>
              <p id="vex-context-turn-summary" data-vex-text="workspace.status.vex-context-no-turn">workspace.status.vex-context-no-turn</p>
            </div>
            <span id="vex-context-budget" class="context-budget"></span>
          </div>

          <div class="context-stack" data-vex-ref="${VexLifeWebP1.VexContextInput.identity.ref}">
            <details class="context-section context-foundation" data-vex-ref="${VexLifeWebP1.VexContextInputFoundation.identity.ref}" data-context-kind="foundation" open>
              <summary><span data-vex-text="workspace.heading.context-input-foundation">workspace.heading.context-input-foundation</span><small id="context-foundation-status" data-vex-text="workspace.status.context-input-foundation-standing">workspace.status.context-input-foundation-standing</small></summary>
              <div class="context-section-body" id="context-foundation-body"></div>
            </details>
            <details class="context-section context-memory" data-vex-ref="${VexLifeWebP1.VexContextInputMemory.identity.ref}" data-context-kind="memory">
              <summary><span data-vex-text="workspace.heading.context-input-memory">workspace.heading.context-input-memory</span><small id="context-memory-status" data-vex-text="workspace.status.context-input-checking">workspace.status.context-input-checking</small></summary>
              <div class="context-section-body" id="context-memory-body"></div>
            </details>
            <details class="context-section context-continuity" data-vex-ref="${VexLifeWebP1.VexContextInputContinuity.identity.ref}" data-context-kind="continuity">
              <summary><span data-vex-text="workspace.heading.context-input-continuity">workspace.heading.context-input-continuity</span><small id="context-continuity-status" data-vex-text="workspace.status.context-input-continuity-checking">workspace.status.context-input-continuity-checking</small></summary>
              <div class="context-section-body" id="context-continuity-body"></div>
            </details>
            <details class="context-section context-conversation" data-vex-ref="${VexLifeWebP1.VexContextInputConversation.identity.ref}" data-context-kind="conversation" hidden>
              <summary><span data-vex-text="workspace.heading.context-input-conversation">workspace.heading.context-input-conversation</span><small id="context-conversation-status" data-vex-text="workspace.status.context-input-conversation-checking">workspace.status.context-input-conversation-checking</small></summary>
              <div class="context-section-body" id="context-conversation-body"></div>
            </details>
            <details class="context-section context-browser" data-vex-ref="${VexLifeWebP1.VexContextInputBrowser.identity.ref}" data-context-kind="browser">
              <summary><span data-vex-text="workspace.heading.context-input-browser">workspace.heading.context-input-browser</span><small id="context-browser-status" data-vex-text="workspace.status.context-input-browser-checking">workspace.status.context-input-browser-checking</small></summary>
              <div class="context-section-body" id="context-browser-body"></div>
            </details>
            <details class="context-section context-request" data-vex-ref="${VexLifeWebP1.VexContextInputRequest.identity.ref}" data-context-kind="request" open>
              <summary><span data-vex-text="workspace.heading.context-input-request">workspace.heading.context-input-request</span><small id="context-request-status" data-vex-text="workspace.status.context-input-request-current">workspace.status.context-input-request-current</small></summary>
              <div class="context-section-body" id="context-request-body"></div>
            </details>
            <details class="context-section context-exact" data-vex-ref="${VexLifeWebP1.VexContextInputComponents.identity.ref}" data-context-kind="exact">
              <summary><span data-vex-text="workspace.heading.context-input-components">workspace.heading.context-input-components</span><small data-vex-text="workspace.status.context-input-components-order">workspace.status.context-input-components-order</small></summary>
              <ol class="context-component-list" id="context-component-list"></ol>
            </details>
          </div>

          <div class="context-flow-arrow" aria-hidden="true">↓</div>

          <details class="context-section context-process" data-vex-ref="${VexLifeWebP1.VexContextProcess.identity.ref}" data-context-kind="process" open>
            <summary><span data-vex-text="workspace.heading.context-process">workspace.heading.context-process</span><small id="context-process-status" data-vex-text="workspace.status.context-process-session">workspace.status.context-process-session</small></summary>
            <label class="context-process-setting" data-vex-ref="${VexLifeWebP1.VexContextProcessRetention.identity.ref}">
              <span data-vex-text="workspace.label.context-process-retention">workspace.label.context-process-retention</span>
              <select id="context-process-retention">
                <option value="SESSION_ONLY" data-vex-text="workspace.label.context-process-session-only">workspace.label.context-process-session-only</option>
                <option value="PREVIOUS_TURN" data-vex-text="workspace.label.context-process-previous-turn">workspace.label.context-process-previous-turn</option>
              </select>
            </label>
            <div class="context-section-body" id="context-process-body"></div>
          </details>

          <div class="context-flow-arrow" aria-hidden="true">↓</div>

          <details class="context-section context-output" data-vex-ref="${VexLifeWebP1.VexContextOutput.identity.ref}" data-context-kind="output" open>
            <summary><span data-vex-text="workspace.heading.context-output">workspace.heading.context-output</span><small data-vex-text="workspace.status.context-output-exact">workspace.status.context-output-exact</small></summary>
            <div class="context-section-body" id="context-output-body"></div>
          </details>

          <div class="context-flow-arrow" aria-hidden="true">↓</div>

          <details class="context-section context-after" data-vex-ref="${VexLifeWebP1.VexContextAfter.identity.ref}" data-context-kind="after">
            <summary><span data-vex-text="workspace.heading.context-after">workspace.heading.context-after</span><small data-vex-text="workspace.status.context-after-stayed">workspace.status.context-after-stayed</small></summary>
            <div class="context-section-body" id="context-after-body"></div>
          </details>
        </section>
      </section>
    </section>

    <div class="seam" id="seam" data-vex-structural-ref="${VexLifeWebP1.BrowserCompanionHandle.identity.ref}" role="separator" aria-orientation="vertical" tabindex="0"
      data-vex-aria-label="workspace.label.browser-companion-resize" aria-label="workspace.label.browser-companion-resize" aria-valuemin="15" aria-valuemax="85">
      <button class="seam-collapse seam-collapse-before" type="button" id="collapse-before" data-vex-aria-label="workspace.button.browser-hide" data-vex-title="workspace.button.browser-hide" aria-label="workspace.button.browser-hide" title="workspace.button.browser-hide">
        <svg viewBox="0 0 12 12" aria-hidden="true"><path d="M7.5 2 3.5 6l4 4"/></svg>
      </button>
      <span class="seam-grip" aria-hidden="true">
        <svg viewBox="0 0 24 12"><path d="M2 6h20M6 2 2 6l4 4M18 2l4 4-4 4"/></svg>
      </span>
      <button class="seam-collapse seam-collapse-after" type="button" id="collapse-after" data-vex-aria-label="workspace.button.companion-hide" data-vex-title="workspace.button.companion-hide" aria-label="workspace.button.companion-hide" title="workspace.button.companion-hide">
        <svg viewBox="0 0 12 12" aria-hidden="true"><path d="m4.5 2 4 4-4 4"/></svg>
      </button>
    </div>

    <section class="region region-companion" data-vex-ref="${VexLifeWebP1.Companion.identity.ref}" data-vex-structural-ref="${VexLifeWebP1.Refs.CompanionRegion.value}" aria-labelledby="companion-title">
      <div class="companion-head" data-vex-structural-ref="${VexLifeWebP1.Refs.CompanionHeader.value}">
        <div class="companion-mode-shell">
          <h1 class="companion-title" id="companion-title" data-vex-text="workspace.heading.companion-conversation">workspace.heading.companion-conversation</h1>
          <label class="visually-hidden" for="companion-mode" data-vex-text="workspace.label.companion-mode">workspace.label.companion-mode</label>
          <select class="companion-mode" data-vex-ref="${VexLifeWebP1.CompanionMode.identity.ref}" id="companion-mode" data-vex-aria-label="workspace.label.companion-mode" aria-label="workspace.label.companion-mode">
            <option value="CONVERSATION" data-vex-text="workspace.label.companion-mode-conversation">workspace.label.companion-mode-conversation</option>
            <option value="PRIVATE" data-vex-text="workspace.status.private-active">workspace.status.private-active</option>
            <option value="LAB" data-vex-text="workspace.label.companion-mode-labs">workspace.label.companion-mode-labs</option>
          </select>
          <div class="conversation-navigation" id="conversation-navigation" hidden>
            <label class="visually-hidden" for="conversation-choice" data-vex-text="workspace.label.conversation-switch">workspace.label.conversation-switch</label>
            <select class="conversation-choice" data-vex-ref="${VexLifeWebP1.ConversationSelection.identity.ref}" id="conversation-choice" data-vex-aria-label="workspace.label.conversation-switch" aria-label="workspace.label.conversation-switch"></select>
            <button class="outline-button conversation-new" type="button" data-vex-ref="${VexLifeWebP1.ConversationStartNew.identity.ref}" id="conversation-new" data-vex-aria-label="workspace.button.conversation-new" data-vex-title="workspace.button.conversation-new" aria-label="workspace.button.conversation-new" title="workspace.button.conversation-new"><span aria-hidden="true">＋</span><span data-vex-text="workspace.button.conversation-new">workspace.button.conversation-new</span></button>
          </div>
        </div>
        <p class="companion-status" data-vex-ref="${VexLifeWebP1.CompanionStatus.identity.ref}" id="companion-status" role="status" aria-live="polite">
          <span class="status-dot" aria-hidden="true"></span>
          <span id="companion-status-text" data-vex-text="workspace.status.companion-not-checked">workspace.status.companion-not-checked</span>
          <span class="status-model" id="companion-status-model"></span>
        </p>
        <button class="quiet-button" type="button" data-vex-legacy="CompanionCheck" id="companion-check" hidden data-vex-text="workspace.button.companion-check">workspace.button.companion-check</button>
        <button class="outline-button private-mode" type="button" data-vex-ref="${VexLifeWebP1.PrivateMode.identity.ref}" id="private-mode" hidden aria-pressed="false" data-vex-title="workspace.description.private-kept" title="workspace.description.private-kept">
          <span class="private-mode-kind" data-vex-text="workspace.label.conversation-persistence">workspace.label.conversation-persistence</span><span class="private-mode-state" id="private-mode-label" data-vex-text="workspace.status.private-kept">workspace.status.private-kept</span>
        </button>
        <button class="outline-button vision-control" type="button" data-vex-ref="${VexLifeWebP1.Vision.identity.ref}" id="vision-control" hidden
          aria-describedby="vision-control-status" aria-disabled="true" disabled data-vex-title="workspace.description.vision-checking" title="workspace.description.vision-checking">
          <svg class="vision-mark" viewBox="0 0 20 20" aria-hidden="true"><path d="M2.4 10s2.8-4.3 7.6-4.3 7.6 4.3 7.6 4.3-2.8 4.3-7.6 4.3S2.4 10 2.4 10Z"/><circle cx="10" cy="10" r="2.3"/></svg>
          <span data-vex-text="workspace.label.vision">workspace.label.vision</span>
          <span class="vision-state" data-vex-text="workspace.status.vision-checking">workspace.status.vision-checking</span>
        </button>
        <span class="visually-hidden" id="vision-control-status" data-vex-text="workspace.description.vision-checking">workspace.description.vision-checking</span>
        <button class="outline-button view-switch" type="button" data-vex-ref="${VexLifeWebP1.CompanionViewSwitch.identity.ref}" id="view-switch" aria-controls="view-settings" aria-expanded="false" data-vex-text="workspace.button.companion-settings">workspace.button.companion-settings</button>
      </div>

      <div class="conversation" data-vex-ref="${VexLifeWebP1.Conversation.identity.ref}" data-vex-structural-parent="${VexLifeWebP1.Refs.CompanionContent.value}" id="view-conversation">
        <section class="private-banner" data-vex-ref="${VexLifeWebP1.PrivateBanner.identity.ref}" id="private-banner" aria-live="polite" hidden>
          <p class="private-banner-text" id="private-banner-text"></p>
          <ul class="private-notes" id="private-notes"></ul>
          <div class="private-proposal" id="private-proposal" hidden>
            <p class="private-proposal-text" id="private-proposal-text"></p>
            <div class="private-proposal-actions">
              <button class="outline-button" type="button" data-vex-ref="${VexLifeWebP1.PrivateNoteKeep.identity.ref}" id="private-keep" data-vex-text="workspace.button.private-note-keep">workspace.button.private-note-keep</button>
              <button class="quiet-button" type="button" data-vex-ref="${VexLifeWebP1.PrivateNoteDecline.identity.ref}" id="private-decline" data-vex-text="workspace.button.private-note-decline">workspace.button.private-note-decline</button>
            </div>
          </div>
          <button class="quiet-button" type="button" data-vex-ref="${VexLifeWebP1.PrivateNotePropose.identity.ref}" id="private-propose" data-vex-text="workspace.button.private-note-propose">workspace.button.private-note-propose</button>
        </section>
        <button class="conversation-day-jump" type="button" id="conversation-day-jump" hidden aria-live="polite"></button>
        <ol class="timeline" data-vex-ref="${VexLifeWebP1.ConversationTimeline.identity.ref}" id="timeline" data-vex-aria-label="workspace.nav.conversation-timeline" aria-label="workspace.nav.conversation-timeline"></ol>
        <button class="outline-button jump-latest" type="button" data-vex-ref="${VexLifeWebP1.ConversationJumpLatest.identity.ref}" id="jump-latest" hidden data-vex-text="workspace.button.conversation-jump-latest">workspace.button.conversation-jump-latest</button>

        <div class="composer" data-vex-ref="${VexLifeWebP1.Composer.identity.ref}">
          <section class="response-progress" data-vex-ref="${VexLifeWebP1.ResponseProgress.identity.ref}" id="response-progress" role="status" aria-live="polite" aria-labelledby="response-progress-title" hidden>
            <p class="response-progress-title" id="response-progress-title" data-vex-text="workspace.heading.first-local-start">workspace.heading.first-local-start</p>
            <p class="response-progress-detail" id="response-progress-detail" data-vex-text="workspace.description.first-local-start-ready-to-send">workspace.description.first-local-start-ready-to-send</p>
          </section>

          <div class="ticket" data-vex-ref="${VexLifeWebP1.ContextReceipt.identity.ref}" id="ticket" hidden>
            <div class="ticket-body">
              <p class="ticket-title" id="ticket-title"></p>
              <p class="ticket-line" id="ticket-line"></p>
              <p class="ticket-source"><span id="ticket-url"></span> <span class="ticket-hash" id="ticket-hash"></span></p>
              <p class="ticket-diverged" id="ticket-diverged" hidden data-vex-text="workspace.description.context-receipt-diverged">workspace.description.context-receipt-diverged</p>
            </div>
            <button class="ticket-view" type="button" data-vex-ref="${VexLifeWebP1.ContextReceiptView.identity.ref}" id="ticket-view" data-vex-text="workspace.button.context-receipt-view">workspace.button.context-receipt-view</button>
          </div>

          <div class="composer-controls">
            <button class="share" type="button" data-vex-ref="${VexLifeWebP1.ContextShare.identity.ref}" id="context-share" aria-pressed="false">
              <span class="share-box" aria-hidden="true"></span>
              <span id="context-share-label" data-vex-text="workspace.button.context-share">workspace.button.context-share</span>
            </button>
            <p class="composer-hold" id="composer-hold" role="status"></p>
          </div>

          <ul class="composer-attachments" data-vex-ref="${VexLifeWebP1.ComposerAttachments.identity.ref}" id="composer-attachments" aria-live="polite" hidden></ul>
          <form class="compose-row" id="compose-form">
            <button class="attach" type="button" data-vex-ref="${VexLifeWebP1.Attach.identity.ref}" id="attach" data-vex-aria-label="workspace.button.attach" aria-label="workspace.button.attach">
              <svg viewBox="0 0 24 24" aria-hidden="true"><path d="M8.5 12.5l6-6a3 3 0 0 1 4.2 4.2l-7.4 7.4a5 5 0 0 1-7.1-7.1l6.7-6.7"/></svg>
            </button>
            <input class="visually-hidden" type="file" id="attach-input" multiple tabindex="-1" aria-hidden="true">
            <label class="visually-hidden" for="draft" data-vex-text="workspace.label.composer">workspace.label.composer</label>
            <textarea id="draft" rows="1" data-vex-placeholder="workspace.placeholder.composer" placeholder="workspace.placeholder.composer" enterkeyhint="send"></textarea>
            <div class="voice-input-shell">
              <button class="voice-input" type="button" data-vex-ref="${VexLifeWebP1.VoiceInput.identity.ref}" id="voice-input" aria-pressed="false" aria-expanded="false" data-vex-aria-label="workspace.button.voice-input-start" aria-label="workspace.button.voice-input-start">
                <svg viewBox="0 0 24 24" aria-hidden="true"><rect x="9" y="3.5" width="6" height="11" rx="3"/><path d="M6.5 10.5a5.5 5.5 0 0 0 11 0M12 16v4M9 20h6"/></svg>
              </button>
              <div class="voice-input-overlay" id="voice-input-overlay" hidden>
                <canvas id="voice-waveform" width="112" height="44" aria-hidden="true"></canvas>
                <p id="voice-input-status" role="status" aria-live="polite"></p>
              </div>
            </div>
            <button class="send" type="submit" data-vex-ref="${VexLifeWebP1.Send.identity.ref}" id="send" data-vex-text="workspace.button.conversation-send" data-vex-aria-label="workspace.button.conversation-send" aria-label="workspace.button.conversation-send"></button>
            <button class="stop" type="button" data-vex-ref="${VexLifeWebP1.Stop.identity.ref}" id="stop" data-vex-text="workspace.button.conversation-stop" data-vex-aria-label="workspace.button.conversation-stop" aria-label="workspace.button.conversation-stop" hidden></button>
          </form>
        </div>
      </div>

      <div class="settings" data-vex-ref="${VexLifeWebP1.Settings.identity.ref}" data-vex-structural-parent="${VexLifeWebP1.Refs.CompanionContent.value}" id="view-settings" hidden>
        <section class="setting" data-vex-ref="${VexLifeWebP1.SettingsContext.identity.ref}" aria-labelledby="context-heading">
          <div class="setting-row">
            <h2 id="context-heading" data-vex-text="workspace.heading.settings-context">workspace.heading.settings-context</h2>
            <ul class="legend" aria-hidden="true">
              <li class="legend-core" data-vex-text="workspace.legend.context-window-input">workspace.legend.context-window-input</li><li class="legend-used" data-vex-text="workspace.legend.context-window-reserved">workspace.legend.context-window-reserved</li><li class="legend-remaining" data-vex-text="workspace.legend.context-window-remaining">workspace.legend.context-window-remaining</li>
            </ul>
          </div>
          <div class="meter" data-vex-ref="${VexLifeWebP1.ContextWindow.identity.ref}" id="context-window" role="img" data-vex-aria-label="workspace.label.context-window-not-measured" aria-label="workspace.label.context-window-not-measured">
            <span class="meter-core" id="context-core"></span>
            <span class="meter-used" id="context-used"></span>
            <span class="meter-remaining" id="context-remaining"></span>
            <span class="meter-text" id="context-text" data-vex-text="workspace.status.context-window-not-exposed">workspace.status.context-window-not-exposed</span>
          </div>
          <p class="setting-note-line" id="context-note"></p>
        </section>

        <section class="setting" data-vex-ref="${VexLifeWebP1.SettingsResources.identity.ref}" aria-labelledby="memory-heading">
          <h2 id="memory-heading" data-vex-text="workspace.heading.settings-resources">workspace.heading.settings-resources</h2>
          <div class="meter" data-vex-ref="${VexLifeWebP1.MemoryResource.identity.ref}" id="memory" role="img" data-vex-aria-label="workspace.label.system-memory-not-measured" aria-label="workspace.label.system-memory-not-measured">
            <span class="meter-used" id="memory-used"></span>
            <span class="meter-remaining" id="memory-remaining"></span>
            <span class="meter-text" id="memory-text" data-vex-text="workspace.status.system-memory-measuring">workspace.status.system-memory-measuring</span>
          </div>
          <p class="setting-note-line" id="resource-note" data-vex-text="workspace.description.resources-unobserved">workspace.description.resources-unobserved</p>

          <div class="toggle-row">
            <span class="toggle-label" id="thoughts-label" data-vex-text="workspace.label.thought-visibility">workspace.label.thought-visibility</span>
            <button class="switch" type="button" role="switch" data-vex-ref="${VexLifeWebP1.ThoughtVisibility.identity.ref}" id="thought-visibility" aria-checked="true" aria-labelledby="thoughts-label"><span></span></button>
          </div>
          <div class="toggle-row">
            <span class="toggle-label" id="alert-label" data-vex-text="workspace.label.low-memory-alert">workspace.label.low-memory-alert</span>
            <span class="toggle-detail" id="alert-threshold" data-vex-text="workspace.status.low-memory-not-connected">workspace.status.low-memory-not-connected</span>
            <button class="switch" type="button" role="switch" data-vex-ref="${VexLifeWebP1.LowMemoryAlert.identity.ref}" id="low-memory-alert" aria-checked="true" aria-labelledby="alert-label alert-threshold"><span></span></button>
          </div>
        </section>

        <section class="setting" data-vex-ref="${VexLifeWebP1.SettingsHome.identity.ref}" aria-labelledby="home-heading">
          <h2 id="home-heading" data-vex-text="workspace.heading.settings-home">workspace.heading.settings-home</h2>
          <p class="setting-note-line" id="home-current-state" data-vex-text="workspace.status.home-unobserved">workspace.status.home-unobserved</p>
          <div class="home-row">
            <button class="outline-button wide" type="button" data-vex-ref="${VexLifeWebP1.HomeDirectories.identity.ref}" id="home-directories" disabled data-vex-text="workspace.button.home-directories">workspace.button.home-directories</button>
            <button class="outline-button" type="button" data-vex-ref="${VexLifeWebP1.HomeAddDirectory.identity.ref}" id="home-add" disabled data-vex-text="workspace.button.home-add-directory">workspace.button.home-add-directory</button>
          </div>
          <p class="setting-note-line" data-vex-text="workspace.description.home-boundary">workspace.description.home-boundary</p>
        </section>

        <section class="setting" data-vex-ref="${VexLifeWebP1.SettingsLocalSources.identity.ref}" aria-labelledby="local-sources-heading">
          <div class="setting-row">
            <div>
              <h2 id="local-sources-heading" data-vex-text="workspace.heading.local-sources">workspace.heading.local-sources</h2>
              <p class="setting-note-line local-sources-description" data-vex-text="workspace.description.local-sources">workspace.description.local-sources</p>
            </div>
            <button class="outline-button" type="button" data-vex-ref="${VexLifeWebP1.LocalSourcesAdd.identity.ref}" id="local-sources-add" data-vex-text="workspace.button.local-sources-add">workspace.button.local-sources-add</button>
          </div>
          <ul class="local-sources" data-vex-ref="${VexLifeWebP1.LocalSourcesList.identity.ref}" id="local-sources-list"></ul>
          <p class="setting-note-line" id="local-sources-status" role="status" aria-live="polite"></p>
        </section>

        <section class="setting" data-vex-ref="${VexLifeWebP1.SettingsContinuity.identity.ref}" aria-labelledby="continuity-heading">
          <h2 id="continuity-heading" data-vex-text="workspace.heading.settings-continuity">workspace.heading.settings-continuity</h2>
          <div class="memory-state" data-vex-ref="${VexLifeWebP1.ContinuityMemory.identity.ref}" id="vex-memory">
            <p class="memory-label" id="vex-memory-label" data-vex-text="workspace.status.memory-checking">workspace.status.memory-checking</p>
            <p class="setting-note-line" id="vex-memory-detail" data-vex-text="workspace.description.memory-checking">workspace.description.memory-checking</p>
            <p class="setting-note-line" id="memory-note"></p>
          </div>
          <div class="home-row">
            <span class="home-label" data-vex-text="workspace.label.continuity-mode">workspace.label.continuity-mode</span>
            <button class="outline-button state" type="button" data-vex-ref="${VexLifeWebP1.ContinuityMode.identity.ref}" id="continuity-mode" disabled data-vex-text="workspace.button.continuity-mode-unavailable">workspace.button.continuity-mode-unavailable</button>
            <span class="home-label" data-vex-text="workspace.label.dream-sync">workspace.label.dream-sync</span>
            <button class="outline-button state" type="button" data-vex-ref="${VexLifeWebP1.DreamSync.identity.ref}" id="dream-sync" disabled data-vex-text="workspace.button.dream-sync-unavailable">workspace.button.dream-sync-unavailable</button>
          </div>
          <p class="setting-note-line" data-vex-text="workspace.description.continuity-future">workspace.description.continuity-future</p>
        </section>


        <section class="setting" data-vex-ref="${VexLifeWebP1.SettingsModels.identity.ref}" aria-labelledby="models-heading">
          <h2 id="models-heading" data-vex-text="workspace.heading.models"></h2>
          <p class="setting-note-line" data-vex-text="workspace.description.models"></p>

          <div class="model-import-card">
            <p class="memory-label" data-vex-text="workspace.heading.model-import"></p>
            <p class="setting-note-line" data-vex-text="workspace.description.model-import"></p>
            <label class="model-import-field">
              <span data-vex-text="workspace.label.model-import-url"></span>
              <input id="model-import-url" type="url" inputmode="url" autocomplete="off" spellcheck="false">
            </label>
            <div class="model-import-actions">
              <button class="outline-button" id="model-import-check" type="button" data-vex-text="workspace.button.model-import-check"></button>
              <button class="outline-button" id="model-import-add" type="button" data-vex-text="workspace.button.model-import-add" hidden></button>
            </div>
            <p class="setting-note-line" id="model-import-result" role="status" aria-live="polite"></p>
            <p class="model-import-facts" id="model-import-facts"></p>
          </div>

          <div class="partner-api-card" id="partner-api-card">
            <div class="partner-api-heading">
              <div>
                <p class="memory-label" data-vex-text="workspace.heading.partner-api"></p>
                <p class="setting-note-line" data-vex-text="workspace.description.partner-api"></p>
              </div>
              <span class="partner-api-state" id="partner-api-state"></span>
            </div>
            <div class="partner-api-fields">
              <label class="partner-api-field">
                <span data-vex-text="workspace.label.partner-api-provider"></span>
                <select id="partner-api-provider" disabled></select>
              </label>
              <label class="partner-api-field">
                <span data-vex-text="workspace.label.partner-api-key"></span>
                <input id="partner-api-credential" type="password" autocomplete="off" autocapitalize="off" spellcheck="false" disabled>
              </label>
              <label class="partner-api-field" id="partner-api-workspace-field" hidden>
                <span data-vex-text="workspace.label.partner-api-workspace"></span>
                <input id="partner-api-workspace" type="text" autocomplete="off" autocapitalize="off" spellcheck="false" disabled>
              </label>
            </div>
            <div class="partner-api-actions">
              <button class="outline-button" id="partner-api-connect" type="button" data-vex-text="workspace.button.partner-api-connect" disabled></button>
            </div>
            <p class="setting-note-line partner-api-status" id="partner-api-status" role="status" aria-live="polite"></p>
            <p class="setting-note-line partner-api-note" id="partner-api-note"></p>
          </div>

          <div class="model-state-card" data-vex-ref="${VexLifeWebP1.ModelsState.identity.ref}" id="models-state">
            <p class="memory-label" data-vex-text="workspace.heading.model-swap-process"></p>
            <p class="setting-note-line" id="models-current-state"></p>
          </div>

          <div class="model-choice-field" data-vex-ref="${VexLifeWebP1.ModelChoice.identity.ref}">
            <span class="home-label" id="model-choice-label" data-vex-text="workspace.label.model-choice"></span>
            <div class="model-choice-row">
              <select id="model-choice" aria-labelledby="model-choice-label"></select>
              <div class="model-choice-actions" data-vex-ref="${VexLifeWebP1.ModelsList.identity.ref}" id="models-list"></div>
            </div>
            <p class="model-choice-facts" id="model-choice-facts"></p>
            <p class="model-choice-notes" id="model-choice-notes"></p>
          </div>

          <div class="model-configuration" data-vex-ref="${VexLifeWebP1.ModelConfiguration.identity.ref}" id="model-configuration">
            <div>
              <p class="memory-label" data-vex-text="workspace.heading.model-configuration"></p>
              <p class="setting-note-line" id="model-configuration-recommendation"></p>
            </div>
            <label class="model-cache-field" data-vex-ref="${VexLifeWebP1.ModelPromptCacheEntries.identity.ref}">
              <span data-vex-text="workspace.label.model-prompt-cache-entries"></span>
              <select id="model-prompt-cache-entries"></select>
            </label>
            <p class="setting-note-line" data-vex-text="workspace.description.model-prompt-cache-entries"></p>
            <div class="model-configuration-actions">
              <button class="outline-button" data-vex-ref="${VexLifeWebP1.ModelUseRecommended.identity.ref}" id="model-use-recommended" type="button" data-vex-text="workspace.button.model-use-recommended"></button>
            </div>
            <div class="model-activation">
              <p class="model-activation-title" data-vex-text="workspace.heading.model-activation"></p>
              <p class="setting-note-line" data-vex-text="workspace.description.model-start-effect"></p>
              <button class="model-start-button" data-vex-ref="${VexLifeWebP1.ModelStart.identity.ref}" id="model-start" type="button" data-vex-text="workspace.button.model-start"></button>
            </div>
          </div>

          <p class="setting-note-line" id="models-note"></p>
        </section>

        <section class="setting" data-vex-ref="${VexLifeWebP1.SettingsLocalAsr.identity.ref}" aria-labelledby="local-asr-heading">
          <h2 id="local-asr-heading" data-vex-text="workspace.heading.local-asr"></h2>
          <p class="setting-note-line" data-vex-text="workspace.description.local-asr"></p>
          <div class="local-asr-row">
            <label for="local-asr-selection" data-vex-text="workspace.label.local-asr-selection"></label>
            <select id="local-asr-selection" data-vex-ref="${VexLifeWebP1.LocalAsrSelection.identity.ref}" disabled></select>
          </div>
          <div class="models-list" id="local-asr-models-list" data-vex-ref="${VexLifeWebP1.LocalAsrModelsList.identity.ref}"></div>
          <div class="local-asr-row">
            <label for="local-asr-spoken-language" data-vex-text="workspace.label.local-asr-spoken-language"></label>
            <select id="local-asr-spoken-language" data-vex-ref="${VexLifeWebP1.LocalAsrSpokenLanguage.identity.ref}" disabled></select>
          </div>
          <p class="setting-note-line" data-vex-text="workspace.description.local-asr-spoken-language-note"></p>
          <div class="local-asr-row">
            <label for="local-asr-composer-output" data-vex-text="workspace.label.local-asr-composer-output"></label>
            <select id="local-asr-composer-output" data-vex-ref="${VexLifeWebP1.LocalAsrComposerOutput.identity.ref}" disabled></select>
          </div>
          <p class="setting-note-line" data-vex-text="workspace.description.local-asr-composer-output-note"></p>
          <p class="setting-note-line" data-vex-ref="${VexLifeWebP1.LocalAsrStatus.identity.ref}" id="local-asr-status" role="status"></p>
          <p class="setting-note-line" id="local-asr-note" data-vex-text="workspace.description.local-asr-note"></p>
          <p class="setting-note-line" id="local-asr-storage-note" data-vex-ref="${VexLifeWebP1.LocalAsrStorageNote.identity.ref}"></p>
        </section>

        <section class="setting" data-vex-ref="${VexLifeWebP1.SettingsDiagnostics.identity.ref}" aria-labelledby="diagnostics-heading">
          <h2 id="diagnostics-heading" data-vex-text="workspace.heading.diagnostics"></h2>
          <div class="memory-state" data-vex-ref="${VexLifeWebP1.DiagnosticsTrace.identity.ref}" id="diagnostics-trace">
            <p class="memory-label" id="diagnostics-status"></p>
            <p class="setting-note-line" id="diagnostics-capture"></p>
            <p class="setting-note-line" id="diagnostics-records"></p>
          </div>
          <p class="setting-note-line" data-vex-text="workspace.description.diagnostics"></p>
          <div class="home-row">
            <button class="outline-button" type="button" data-vex-ref="${VexLifeWebP1.DiagnosticsEnhancedCapture.identity.ref}" id="diagnostics-enhanced" data-vex-text="workspace.button.diagnostics-start-enhanced" disabled></button>
            <button class="outline-button" type="button" data-vex-ref="${VexLifeWebP1.DiagnosticsClearHistory.identity.ref}" id="diagnostics-clear" data-vex-text="workspace.button.diagnostics-clear-history" disabled></button>
            <a class="outline-button" data-vex-ref="${VexLifeWebP1.DiagnosticsExport.identity.ref}" id="diagnostics-export" href="/api/v1/diagnostics/export" download data-vex-text="workspace.button.diagnostics-export"></a>
          </div>
          <p class="setting-note-line" data-vex-text="workspace.description.diagnostics-enhanced-note"></p>
          <p class="setting-note-line" data-vex-text="workspace.description.diagnostics-export-note"></p>
        </section>

        <section class="setting" data-vex-ref="${VexLifeWebP1.SettingsAboutLegal.identity.ref}" aria-labelledby="about-legal-heading">
          <h2 id="about-legal-heading" data-vex-text="workspace.heading.about-legal">workspace.heading.about-legal</h2>
          <p class="setting-note-line" data-vex-ref="${VexLifeWebP1.AboutLegalAiIdentity.identity.ref}" data-vex-text="workspace.description.about-legal-ai">workspace.description.about-legal-ai</p>
          <p class="setting-note-line" data-vex-ref="${VexLifeWebP1.AboutLegalLocalFirst.identity.ref}" data-vex-text="workspace.description.about-legal-local">workspace.description.about-legal-local</p>
          <p class="setting-note-line" data-vex-ref="${VexLifeWebP1.AboutLegalExternalProviders.identity.ref}" data-vex-text="workspace.description.about-legal-external">workspace.description.about-legal-external</p>
          <p class="setting-note-line" data-vex-ref="${VexLifeWebP1.AboutLegalMinors.identity.ref}" data-vex-text="workspace.description.about-legal-minors">workspace.description.about-legal-minors</p>
          <div class="home-row">
            <a class="outline-button" data-vex-ref="${VexLifeWebP1.AboutLegalTrust.identity.ref}" href="${VexLifeWebP1.Refs.LegalTrustHref}" target="_blank" rel="noopener noreferrer" data-vex-text="workspace.button.legal-trust">workspace.button.legal-trust</a>
          </div>
        </section>

        <section class="setting setting-renderer">
          <p class="setting-note-line" id="setting-renderer"></p>
        </section>
      </div>
    </section>
  </main>

  <dialog class="sheet" data-vex-ref="${VexLifeWebP1.ContextInspector.identity.ref}" id="inspector" aria-labelledby="inspector-title">
    <div class="sheet-head">
      <h2 id="inspector-title" data-vex-text="workspace.heading.context-inspector">workspace.heading.context-inspector</h2>
      <button class="quiet-button" type="button" data-vex-ref="${VexLifeWebP1.ContextInspectorClose.identity.ref}" id="inspector-close" data-vex-text="workspace.button.context-inspector-close">workspace.button.context-inspector-close</button>
    </div>
    <dl class="facts" id="inspector-facts"></dl>
    <pre class="inspector-text" id="inspector-text"></pre>
  </dialog>

  <dialog class="sheet companion-safety-alert" data-vex-ref="${VexLifeWebP1.CompanionSafetyAlert.identity.ref}" id="companion-safety-alert" aria-labelledby="companion-safety-alert-title">
    <div class="sheet-head">
      <h2 id="companion-safety-alert-title"></h2>
    </div>
    <div class="companion-safety-alert-body">
      <p id="companion-safety-alert-primary"></p>
      <p id="companion-safety-alert-secondary"></p>
      <a class="outline-button companion-safety-alert-action" id="companion-safety-alert-action" target="_blank" rel="noopener noreferrer" hidden></a>
      <div class="companion-safety-alert-decisions">
        <button class="outline-button" type="button" data-vex-ref="${VexLifeWebP1.CompanionSafetyAlertNeedTime.identity.ref}" id="companion-safety-alert-need-time" data-vex-text="workspace.button.companion-safety-need-time">workspace.button.companion-safety-need-time</button>
        <button class="primary-button" type="button" data-vex-ref="${VexLifeWebP1.CompanionSafetyAlertGoodNow.identity.ref}" id="companion-safety-alert-good-now" data-vex-text="workspace.button.companion-safety-good-now">workspace.button.companion-safety-good-now</button>
      </div>
    </div>
  </dialog>


  <div class="overlay" id="overlay-root" data-vex-structural-ref="${VexLifeWebP1.Refs.OverlayRoot.value}">
    <p class="snackbar" id="snackbar" data-vex-structural-ref="${VexLifeWebP1.Refs.Snackbar.value}" role="status" aria-live="polite" hidden></p>
  </div>

  <p class="binding-failure" id="binding-failure" role="alert" hidden></p>
</div>
</body>
</html>
        """.trimIndent() +
            "\n"
}

// [VXG RealForever]
