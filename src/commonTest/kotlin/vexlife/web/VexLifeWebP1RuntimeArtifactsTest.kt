package vexlife.web

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import vexlife.browser.VexLifeProdBrowserContract
import vexlife.companion.DirectPersonalCompanionExperienceEdge
import vexlife.companion.DirectPersonalCompanionExperienceRef
import vexlife.localasr.VexLifeLocalAsrModelsFamily
import vexlife.model.VexLifeModelsFamily
import vexlife.conversation.VexLifeConversationHistoricalReachFamily
import vexlife.conversation.VexLifeConversationNavigationFamily
import vexlife.conversation.VexLifeConversationRetirementFamily
import vexlife.conversation.VexLifeConversationTitleFamily
import vexlife.conversation.VexLifeConversationTurnFamily
import vexlife.service.VexLifeProdServiceContract
import vexlife.sources.VexLifeLocalSourcesFamily
import vexlife.workspace.VexLifeSourceTemplate
import vexlife.workspace.VexLifeWorkspaceBlueprint
import vexlife.workspace.VexLifeWorkspaceChecksFamily
import vexlife.workspace.VexLifeWorkspaceRunsFamily

class VexLifeWebP1RuntimeArtifactsTest {
    @Test
    fun browserProductRequestsCarryExactPresentationSourceAndReloadWhenServiceMoves() {
        val sourceSha = "a".repeat(40)
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate(
                    presentationSourceSha = sourceSha,
                )
                .javascript

        assertTrue(javascript.contains("presentationSourceSha: \"$sourceSha\""))
        assertTrue(
            javascript.contains(
                "headers.set(service.presentationSourceHeader, service.presentationSourceSha)"
            )
        )
        assertTrue(javascript.contains("value?.code === service.stalePresentationCode"))
        assertTrue(javascript.contains("workspaceText('workspace.status.product-reloading')"))
        assertTrue(javascript.contains("window.setTimeout(() => window.location.reload(), 2500)"))
        assertTrue(javascript.contains("const productFetch = async"))
        assertTrue(javascript.contains("const effectFetch = productFetch"))
        assertFalse(
            javascript.contains(
                "fetch(service.",
            ),
            "every browser Product API observation must carry presentation-source currentness",
        )
        assertTrue(javascript.contains("productFetch(service.settingsPath"))
        assertTrue(javascript.contains("productFetch(service.localAsrPath"))
        assertTrue(javascript.contains("productFetch(service.conversationWindowPath"))
        assertTrue(
            javascript.contains(
                "service.conversationWindowTurnLimitHeader",
            ) &&
                javascript.contains(
                    "headers.set(",
                ),
            "canonical browser history must use the bounded Conversation read contract",
        )
        val postEffects =
            Regex("method: 'POST'")
                .findAll(
                    javascript,
                )
                .toList()
        assertTrue(
            postEffects.isNotEmpty(),
        )
        postEffects.forEach {
            match ->
            val prefix =
                javascript.substring(
                    maxOf(
                        0,
                        match.range.first -
                            320,
                    ),
                    match.range.first,
                )
            assertTrue(
                prefix.contains(
                    "effectFetch(",
                ) ||
                    prefix.contains(
                        "productFetch(",
                    ),
                "every browser POST observation/effect must carry presentation-source currentness",
            )
        }
        assertTrue(
            javascript.contains(
                "productFetch(service.companionSafetyNoticePath",
            ),
            "Companion safety is a read/projection POST and must use the Product currentness boundary without pretending to be an effect",
        )
        assertFalse(
            javascript.contains(
                "effectFetch(service.companionSafetyNoticePath",
            ),
            "Companion safety notice observation must not be mislabeled as a Product effect",
        )
        assertTrue(
            javascript.contains(
                "effectFetch(service.localAsrComposerOutputPath",
            ),
            "Composer-output mutation must use the same source-current effect boundary",
        )
        assertFalse(
            javascript.contains(
                "fetch(service.localAsrComposerOutputPath",
            ),
            "Composer-output mutation must not bypass presentation-source currentness",
        )
    }

    @Test
    fun productOwnedDownloadsCrossPresentationCurrentnessBridge() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate(
                    presentationSourceSha = "a".repeat(40),
                )
                .javascript

        assertTrue(
            javascript.contains(
                "diagnosticsExportPath: \"${VexLifeProdServiceContract.DiagnosticsExportPath}\"",
            ),
        )
        assertTrue(
            javascript.contains(
                "const downloadProductArtifact = async (path, fallbackName) =>",
            ) &&
                javascript.contains(
                    "const response = await productFetch(path",
                ) &&
                javascript.contains(
                    "URL.createObjectURL(blob)",
                ),
            "downloadable Product bytes must cross productFetch so presentation-source currentness is preserved",
        )
        assertTrue(
            javascript.contains(
                "ui.diagnosticsExport?.addEventListener('click', (event) =>",
            ) &&
                javascript.contains(
                    "service.diagnosticsExportPath",
                ),
            "Debug ZIP download must not navigate directly around the Product request bridge",
        )
        assertTrue(
            javascript.contains(
                "ui.contextProfileExport?.addEventListener('click', (event) =>",
            ) &&
                javascript.contains(
                    "service.contextProfileExportPath",
                ),
            "Context Profile export has the same Product-currentness requirement as Debug ZIP",
        )
    }

    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.CANCELLATION_WINS,
        DirectPersonalCompanionExperienceEdge.STOPPED_SELECT_CONVERSATION,
        DirectPersonalCompanionExperienceEdge.SWITCH_LOADS_READY_CONVERSATION,
        DirectPersonalCompanionExperienceEdge.SWITCH_LOADS_STOPPED_CONVERSATION,
    )
    @Test
    fun failedAttemptPresentationIsScopedToExactConversationAddress() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        assertTrue(
            javascript.contains(
                "failedAttemptsByConversation: new Map()",
            ),
            "stopped/failed presentation must be browser-session state partitioned by Conversation address",
        )
        assertTrue(
            javascript.contains(
                "const currentFailedAttempts = () =>",
            ) &&
                javascript.contains(
                    "state.failedAttemptsByConversation.get(",
                ) &&
                javascript.contains(
                    "selectedConversationAddressKey()",
                ),
            "A -> B must project only B's failed tail, while returning to A may still show A's own session-only failure",
        )
        assertTrue(
            javascript.contains(
                "const sendConversationKey = selectedConversationAddressKey();",
            ) &&
                javascript.contains(
                    "state.failedAttemptsByConversation.set(",
                ) &&
                javascript.contains(
                    "sendConversationKey,",
                ),
            "a terminal attempt must remain bound to the Conversation in which that Send was admitted",
        )
    }

    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.STOPPED_SEND_NEW_MESSAGE,
        DirectPersonalCompanionExperienceEdge.ACTIVE_COMPLETES,
        DirectPersonalCompanionExperienceEdge.DRAINING_SETTLES,
    )
    @Test
    fun completedCanonicalSendConsumesPriorSessionOnlyFailedTail() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val completion =
            javascript
                .substringAfter(
                    "const completeCanonicalSend = async",
                )
                .substringBefore(
                    "const reconcileSendOutcome = async",
                )

        assertTrue(
            completion.contains(
                "state.failedAttemptsByConversation.delete(conversationKey);",
            ),
            "a later durable canonical completion must consume only that Conversation's session-only Stopped/Try Again tail",
        )
    }

    @Test
    fun modelsChooserObservesSourceRowsAndRoutesOnlySelectUseThroughSourceControl() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        assertTrue(
            javascript.contains(
                "modelsSourcesPath: \"/api/v1/models/sources\"",
            ),
        )
        assertTrue(
            javascript.contains(
                "modelsSourcesControlPath: \"/api/v1/models/sources/control\"",
            ),
        )
        assertTrue(
            javascript.contains(
                "productFetch(service.modelsSourcesPath",
            ),
            "Models observation must refresh the provider-neutral source projection",
        )
        assertTrue(
            javascript.contains(
                "controlRef === \"USE_MODEL\" ||",
            ),
        )
        assertTrue(
            javascript.contains(
                "controlRef === \"SELECT_MODEL\";",
            ),
        )
        assertTrue(
            javascript.contains(
                "? service.modelsSourcesControlPath",
            ),
            "Select/Use must cross the source-aware Models control boundary",
        )
        assertTrue(
            javascript.contains(
                ": service.modelsControlPath",
            ),
            "Local artifact/runtime/configuration controls must remain on the Local Models owner",
        )
        assertTrue(
            javascript.contains(
                "row.sourceKind === 'LOCAL'",
            ),
            "Local storage/runtime detail must remain distinguishable from Partner rows",
        )
        assertTrue(
            javascript.contains(
                "selectedSource?.sourceKind === 'PARTNER'",
            ),
            "the existing chooser must render the Partner selection path explicitly",
        )
    }

    @Test
    fun ContextFailureDoesNotGateIndependentProductSurfaces() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val startupDependencies =
            javascript
                .substringAfter(
                    "void Promise.all([",
                )
                .substringBefore(
                    "])",
                )

        assertFalse(
            startupDependencies.contains(
                "loadContext()",
            ),
            "Context must not gate Models, diagnostics, Memory or other independent startup projections",
        )
        assertTrue(
            javascript.contains(
                "void loadContext().catch((error) =>",
            ),
            "Context should continue as an independent projection after the core presentation is usable",
        )
        assertTrue(
            javascript.contains(
                "workspaceText('workspace.status.context-unsupported-detail')",
            ),
            "an unsupported durable Context generation should explain the scoped hold instead of collapsing the Product",
        )
        assertTrue(
            javascript.contains(
                "contextHeldUnsupportedState",
            ),
        )
    }

    @Test
    fun failedAttemptTryAgainUsesCurrentBrowserContextSelection() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val retryBlock =
            javascript
                .substringAfter(
                    "const retryFailed = event.target.closest('.failed-attempt-retry');",
                )
                .substringBefore(
                    "const liveToggle = event.target.closest('.live-process-toggle');",
                )

        assertTrue(
            retryBlock.contains(
                "browserContext: state.includePage ? state.browserContext : null",
            ),
            "Try Again is a new Send and must re-read the current explicit Include-page choice",
        )
        assertFalse(
            retryBlock.contains(
                "failed.browserContext",
            ),
            "a failed attempt must not carry stale page bytes into a fresh Send after browser navigation/currentness changed",
        )
    }

    @Test
    fun productPresentationKeepsA003InteractionContractOverCurrentOwners() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts.generate()

        assertTrue(
            bundle.semanticManifest.contains(
                "\"type\":\"CAPABILITY\",\"capabilityRef\":\"conversation.send\"",
            ),
        )
        assertTrue(
            bundle.semanticManifest.contains(
                "\"type\":\"CAPABILITY\",\"capabilityRef\":\"conversation.cancel\"",
            ),
        )
        assertTrue(
            bundle.semanticManifest.contains(
                "\"type\":\"CAPABILITY\",\"capabilityRef\":\"vision.selected-scope\"",
            ),
        )

        val rowRuntimeCoordinates =
            setOf(
                VexLifeWorkspaceBlueprint.LocalSourceAllowChanges.ref,
                VexLifeWorkspaceBlueprint.LocalSourceStopChanges.ref,
                VexLifeWorkspaceBlueprint.LocalSourceAllowChecks.ref,
                VexLifeWorkspaceBlueprint.LocalSourceStopChecks.ref,
                VexLifeWorkspaceBlueprint.LocalSourceAllowTests.ref,
                VexLifeWorkspaceBlueprint.LocalSourceStopTests.ref,
                VexLifeWorkspaceBlueprint.ArchivesDeleteConversation.ref,
            )
        VexLifeWorkspaceBlueprint.elements.forEach { element ->
            if (
                element.ref in
                    rowRuntimeCoordinates
            ) {
                assertTrue(
                    bundle.javascript.contains(
                        element.ref,
                    ),
                    "missing row-runtime Blueprint coordinate from product runtime: ${element.ref}",
                )
            } else {
                assertTrue(
                    bundle.html.contains(
                        "data-vex-ref=\"${element.ref}\"",
                    ),
                    "missing current Blueprint coordinate from product template: ${element.ref}",
                )
            }
        }

        assertTrue(
            bundle.html.contains(
                "class=\"workspace\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "class=\"frame\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "id=\"collapse-before\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "id=\"collapse-after\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "enterkeyhint=\"send\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "id=\"page-frame\" data-vex-title=\"workspace.label.browser-viewport-opened-page\" title=\"workspace.label.browser-viewport-opened-page\" referrerpolicy=\"no-referrer\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "id=\"context-frame\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "sandbox=\"allow-scripts allow-same-origin\"",
            ),
        )

        assertTrue(
            bundle.html.contains(
                "data-vex-placeholder=\"workspace.placeholder.browser-query\"",
            ) &&
                bundle.html.contains(
                    "placeholder=\"workspace.placeholder.browser-query\"",
                ),
            "browser placeholder should be keyed until the selected-language catalog resolves it",
        )
        assertTrue(
            bundle.javascript.contains(
                "['data-vex-placeholder', 'placeholder']",
            ) &&
                bundle.javascript.contains(
                    "['data-vex-aria-label', 'aria-label']",
                ) &&
                bundle.javascript.contains(
                    "['data-vex-title', 'title']",
                ),
            "static text, placeholder, accessibility and title bindings must share one catalog resolver",
        )
        assertTrue(
            bundle.javascript.contains(
                "workspaceText('workspace.placeholder.browser-query-unlocated')",
            ),
            "runtime browser unlocation must not replace the keyed placeholder with English",
        )
        assertTrue(
            bundle.html.contains(
                "data-vex-text=\"workspace.description.browser-viewport-empty\"",
            ),
        )
        assertFalse(
            bundle.html.contains(
                "placeholder=\"Type a Vex-owned web address\"",
            ),
        )

        assertTrue(
            bundle.css.contains(
                "grid-template-columns: minmax(0, var(--before)) 12px minmax(0, 1fr)",
            ),
        )
        assertTrue(
            bundle.css.contains(
                ".quick-actions { display: flex",
            ),
        )
        assertTrue(
            bundle.css.contains(
                ".message-vex .bubble",
            ),
        )
        assertTrue(
            bundle.css.contains(
                ".composer {",
            ),
        )
        assertTrue(
            bundle.css.contains(
                "grid-row: 2;",
            ),
            "the composer must remain outside the independently scrolling Conversation viewport",
        )
        assertTrue(
            bundle.css.contains(
                "padding: var(--space-2) 14px 14px",
            ),
        )
        assertTrue(
            bundle.css.contains(
                ".switch[aria-checked=\"true\"] span",
            ),
        )

        assertTrue(
            bundle.javascript.contains(
                VexLifeProdServiceContract.ConversationSendPath,
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                VexLifeProdServiceContract.ConversationPath,
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                VexLifeProdServiceContract.ContextPath,
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                VexLifeProdServiceContract.SourceCurrentnessPath,
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                VexLifeProdServiceContract.CurrentStatePath,
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                VexLifeProdServiceContract.VisionPath,
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                VexLifeProdServiceContract.VisionControlPath,
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                VexLifeProdBrowserContract.InitialPageUrl,
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "const contextFrameUrlFor = (pageUrl) =>",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "ui.pageFrame.src = pageUrl",
            ),
        )
        // The generated script is trimIndent()-ed, so assert adjacency, not source indentation.
        assertTrue(
            Regex("""ui\.pageFrame\.src = pageUrl;\s*ui\.contextFrame\.removeAttribute\('src'\);""")
                .containsMatchIn(bundle.javascript),
            "ordinary navigation must not eagerly load the Vex context proxy",
        )
        assertTrue(
            bundle.javascript.contains(
                "const contextFrameUrl = contextFrameUrlFor(state.contextTargetPageUrl);",
            ) &&
                bundle.javascript.contains(
                    "state.contextLoading = true;",
                ) &&
                bundle.javascript.contains(
                    "ui.contextFrame.src = contextFrameUrl;",
                ),
            "the context provider should load only after explicit Include-page intent",
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.description.context-receipt-next-turn",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.label.context-inspector-context-provider",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "event.source !== ui.contextFrame.contentWindow",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "state.contextTargetPageUrl",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.placeholder.browser-query-unlocated",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "ui.query.value = ''",
            ),
            "an unobservable child navigation must not leave the prior URL displayed as current",
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.status.browser-scheme-unsupported",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.status.browser-local-service-rejected",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.description.composer-context-unavailable",
            ),
        )
        assertFalse(
            bundle.javascript.contains(
                "ui.pageFrame.src = frameUrlFor(pageUrl)",
            ),
        )
        assertFalse(
            bundle.javascript.contains(
                "This page is outside the admitted Vex-owned public boundary.",
            ),
        )

        assertTrue(
            bundle.javascript.contains(
                "event.key === 'Enter' && !event.shiftKey && !event.isComposing",
            ),
        )
        assertFalse(
            bundle.javascript.contains(
                "event.metaKey || event.ctrlKey",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "state.pending = pending",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "presentation.pending.",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "browserContext: state.includePage ? state.browserContext : null",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "const send = async (newAttemptSeed = null) =>",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "const retryingExactAttempt = state.pending !== null && newAttemptSeed === null",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "idempotencyKey: 'send.' + crypto.randomUUID().toLowerCase()",
            ),
            "Try Again must form a new Send identity instead of replaying a failed key",
        )
        assertTrue(
            bundle.javascript.contains(
                "retrySameSendAttemptAllowed",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "let retireAttempt = status === 400 || retryAllowed === false",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "const interruptedProcess = snapshotLiveProcess()",
            ) &&
                bundle.javascript.contains(
                    "sendConversationKey",
                ),
            "reconciliation must preserve the process the human already watched",
        )
        assertTrue(
            bundle.javascript.contains(
                "failedAttempts.push",
            ) &&
                bundle.javascript.contains(
                    "state.failedAttemptsByConversation.set(",
                ) &&
                bundle.javascript.contains(
                    "processEntries: interruptedProcess",
                ) &&
                bundle.javascript.contains(
                    "exactNextSafeRoute",
                ),
            "terminal failure must retain process history and the canonical continuation route",
        )
        assertTrue(
            bundle.javascript.contains(
                "className = 'thought-toggle failed-attempt-retry'",
            ) &&
                bundle.javascript.contains(
                    "void send({",
                ),
            "failed-attempt presentation must expose an explicit fresh-Send Try Again",
        )
        assertFalse(
            bundle.javascript.contains(
                "if (!ui.draft.value) ui.draft.value = pending.content",
            ),
            "terminal failure must not silently turn an already-attempted Send back into a draft",
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.status.context-refresh-failed",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.description.settings-memory-included",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.description.settings-context-whole-history",
            ),
        )
        assertFalse(
            bundle.javascript.contains(
                "const QUICK_ACTIONS = [",
            ),
            "the renderer must not recreate a second quick-action registry",
        )
        assertFalse(
            bundle.javascript.contains(
                "Journeys",
            ),
            "held Journeys must not be presented as a connected quick action",
        )
        assertFalse(
            bundle.javascript.contains(
                "Evolution",
            ),
            "held Evolution must not be presented as a connected quick action",
        )
        assertTrue(
            bundle.javascript.contains(
                "configureSourceQuickAction",
            ),
            "typed source Controls should be mounted into the Product Spiral",
        )
        assertTrue(bundle.javascript.contains("byId('speech-source')"))
        assertTrue(bundle.javascript.contains("byId('language-source')"))
        assertTrue(bundle.javascript.contains("const currentSwirlLanguage = () =>"))
        // The application-language owner is current: the Swirl projects the screen language.
        // Each language choice is a typed labelled field; the runtime fills the select inside it,
        // never the field itself (filling the label would replace its title and select).
        for (choice in listOf(VexLifeWebP1.ReplyLanguageChoice, VexLifeWebP1.ScreenLanguageChoice)) {
            assertTrue(
                bundle.javascript.contains("byRef(\"${choice.identity.ref}\")?.querySelector('select')") ||
                    bundle.javascript.contains("byRef('${choice.identity.ref}')?.querySelector('select')"),
                "${choice.identity.ref} is filled through its select",
            )
            assertTrue(
                Regex("""data-vex-ref="${Regex.escape(choice.identity.ref)}"[^>]*>\s*<span[^>]*>[^<]*</span>\s*<select """).containsMatchIn(bundle.html),
                "${choice.identity.ref} wraps exactly one select",
            )
        }
        assertTrue(bundle.javascript.contains("meaning: 'VexLife screen language'"))
        assertTrue(bundle.javascript.contains("state.settings?.screenLanguageShown ?? state.settings?.replyLanguage ?? 'en'"))
        assertTrue(bundle.javascript.contains("const LANGUAGE_FLAGS = Object.freeze({"))
        assertTrue(bundle.javascript.contains("en: '🇺🇸'"))
        assertTrue(bundle.javascript.contains("zh: '🇨🇳'"))
        assertTrue(bundle.javascript.contains("return value.split('-')[0].toLowerCase();"))
        assertTrue(bundle.javascript.contains("action.textContent = languageFlagFor(swirlLanguage.code);"))
        assertTrue(bundle.javascript.contains("workspaceText('workspace.label.reply-language') + ' ' + replyName + ' · ' +"))
        assertTrue(bundle.javascript.contains("byId('vision-quick-access-source')"))
        assertTrue(bundle.javascript.contains("byId('release-alerts-source')"))
        assertTrue(
            bundle.javascript.contains(
                "ui.visionControl?.click();",
            ),
            "VisionQuickAccess should realize its authored LocalInteraction instead of bypassing Vision",
        )
        assertTrue(
            bundle.javascript.contains(
                "if (!event.isTrusted) return;",
            ),
            "synthetic LocalInteraction activation must not be mistaken for outside-click dismissal",
        )
        assertTrue(bundle.javascript.contains("'theme-quick-action'"))
        assertTrue(bundle.javascript.contains("'support-quick-action'"))
        assertTrue(bundle.javascript.contains("https://vgong24.github.io/Vextreme/pages/vex-support.html"))
        assertTrue(bundle.javascript.contains("'quick-actions-trigger'"))
        assertTrue(bundle.javascript.contains("configureSourceGlyphQuickAction"))
        assertTrue(bundle.javascript.contains("configureSourceSupportQuickAction"))
        assertTrue(bundle.javascript.contains("configureSourceQuickActionsTrigger"))
        assertFalse(bundle.javascript.contains("document.createElement('button');\n                button.id = 'theme-quick-action'"))
        assertFalse(bundle.javascript.contains("support.id = 'support-quick-action'"))
        assertTrue(bundle.html.contains("""data-vex-ref="${VexLifeWebP1.Theme.identity.ref}""""))
        assertTrue(bundle.html.contains("""data-vex-ref="${VexLifeWebP1.Support.identity.ref}""""))
        assertTrue(bundle.html.contains("""data-vex-ref="${VexLifeWebP1.QuickActionsTrigger.identity.ref}""""))
        assertTrue(bundle.html.contains("""data-vex-ref="${VexLifeWebP1.SpeechPanel.identity.ref}""""))
        assertTrue(bundle.html.contains("""data-vex-ref="${VexLifeWebP1.LanguagePanel.identity.ref}""""))
        assertTrue(bundle.html.contains("""data-vex-ref="${VexLifeWebP1.ReleaseAlertsPanel.identity.ref}""""))
        for (ref in listOf(
            VexLifeWebP1.SpeechEnabled.identity.ref,
            VexLifeWebP1.SpeechVoice.identity.ref,
            VexLifeWebP1.SpeechReadThoughts.identity.ref,
            VexLifeWebP1.SpeechRate.identity.ref,
            VexLifeWebP1.SpeechPrevious.identity.ref,
            VexLifeWebP1.SpeechPlayPause.identity.ref,
            VexLifeWebP1.SpeechStop.identity.ref,
            VexLifeWebP1.SpeechNext.identity.ref,
            VexLifeWebP1.SpeechChooseStart.identity.ref,
        )) {
            assertTrue(bundle.html.contains("""data-vex-ref="$ref""""))
        }
        assertTrue(bundle.javascript.contains("ui.speech.dataset.open = String(speech.open)"))
        assertTrue(bundle.javascript.contains("ui.languagePanel.dataset.open = String(state.languageOpen)"))
        assertTrue(bundle.javascript.contains("ui.releaseAlertsPanel.dataset.open = String(state.releaseAlertsOpen)"))
        val spiralMount =
            bundle.javascript
                .substringAfter("ui.quickActions.replaceChildren(")
                .substringBefore(");")
        val expectedSwirlOrder =
            listOf(
                "speechAction.item",
                "languageAction.item",
                "visionAction.item",
                "themeAction.item",
                "releaseAlertsAction.item",
                "supportAction.item",
                "triggerAction.item",
            )
        assertTrue(
            expectedSwirlOrder.zipWithNext().all { (before, after) ->
                spiralMount.indexOf(before) in 0 until spiralMount.indexOf(after)
            },
            "expanded Swirl order must stay Speech -> Language -> Vision -> Theme -> Alerts -> Support -> Swirl",
        )
        assertTrue(bundle.javascript.contains("state.quickActionsOpen"))
        assertTrue(bundle.javascript.contains("if (!state.quickActionsOpen) {"))
        assertTrue(bundle.javascript.contains("speech.choosing = false;"))
        assertTrue(
            bundle.javascript.contains(
                "unreadReleaseAlerts && !state.quickActionsOpen",
            ),
            "collapsed Spiral should own release attention",
        )
        assertTrue(
            bundle.javascript.contains(
                "unreadReleaseAlerts && state.quickActionsOpen",
            ),
            "expanded Spiral should move release attention to Alerts",
        )
        assertTrue(bundle.css.contains(".quick-actions[data-open=\"false\"] > .quick-action-item"))
        assertTrue(bundle.css.contains(".quick-action-trigger[aria-expanded=\"true\"]"))

        assertTrue(
            bundle.html.contains(
                "data-vex-text=\"workspace.heading.settings-resources\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "id=\"resource-note\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "id=\"home-current-state\"",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.description.resources-summary",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "current.runtimeCurrentness",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "current.modelArtifactPresentBySizeBytes",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.description.resources-model-files",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "data-vex-title=\"workspace.description.private-kept\"",
            ) &&
                bundle.html.contains(
                    "data-vex-text=\"workspace.label.conversation-persistence\"",
                ) &&
                bundle.html.contains(
                    "data-vex-text=\"workspace.status.private-kept\"",
                ) &&
                !bundle.html.contains(
                    "class=\"private-dot\"",
                ),
            "Private mode must keep its keyed relationship/state identities without borrowing the runtime-status dot metaphor",
        )
        assertTrue(
            bundle.html.contains(
                "data-vex-text=\"workspace.heading.context-inspector\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "id=\"vision-control\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "data-vex-text=\"workspace.label.vision\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "class=\"vision-state\" data-vex-text=\"workspace.status.vision-checking\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "aria-disabled=\"true\" disabled",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "data-vex-title=\"workspace.description.vision-checking\"",
            ) &&
                bundle.html.contains(
                    "data-vex-text=\"workspace.description.vision-checking\"",
                ),
            "Vision checking copy must stay keyed in both title and described status",
        )
        assertTrue(
            bundle.javascript.contains(
                "const loadVision = async () =>",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "const activateVision = async () =>",
            ),
        )
        // Memory is projected by the service's Memory Family; the renderer only shows its DisplayState.
        assertTrue(bundle.javascript.contains("const loadMemory = async () =>"))
        // Read aloud reads the Conversation projection (or the private one) and offers only on-device voices.
        assertTrue(bundle.javascript.contains(": (state.conversation?.messages ?? []))"))
        // A private message goes only to the private route.
        assertTrue(bundle.javascript.contains("await sendPrivate();"))
        assertTrue(bundle.javascript.contains(".filter((voice) => voice.localService)"))

        // VoiceInput is a local drafting path over one selected Local-ASR provider.
        assertTrue(bundle.html.contains("id=\"voice-input\""))
        assertTrue(bundle.html.contains("id=\"voice-waveform\""))
        assertTrue(bundle.html.contains("id=\"local-asr-models-list\""))
        assertTrue(bundle.html.contains("id=\"local-asr-spoken-language\""))
        assertTrue(bundle.html.contains("id=\"local-asr-composer-output\""))
        assertTrue(bundle.html.contains("id=\"local-asr-storage-note\""))
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.LocalAsrPath))
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.LocalAsrSpokenLanguagePath))
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.LocalAsrComposerOutputPath))
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.LocalAsrModelControlPath))
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.LocalAsrPreparePath))
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.LocalAsrTranscribePath))
        assertTrue(bundle.javascript.contains("state.localAsr?.resolvedSpokenLanguageCode"))
        assertTrue(bundle.javascript.contains("composerOutputChoices"))
        assertTrue(bundle.javascript.contains("const selectLocalAsrComposerOutput = async (mode) =>"))
        assertTrue(bundle.javascript.contains("if (language === 'zh-Hans')"))
        assertTrue(bundle.javascript.contains("if (language === 'zh-Hant')"))
        assertTrue(bundle.javascript.contains("const bestPreference = Math.min("))
        assertTrue(bundle.javascript.contains("entry.preference === bestPreference"))
        assertTrue(bundle.javascript.contains("code === 'auto'"))
        assertTrue(bundle.javascript.contains("localAsrAvailableForLanguage"))
        assertTrue(bundle.javascript.contains("const voiceInputSessionOwnsState = () =>"))
        assertTrue(bundle.javascript.contains("const observeVoiceInputCapability = (force = false) =>"))
        assertTrue(bundle.javascript.contains("if (!force && voiceInputSessionOwnsState()) return;"))
        assertTrue(bundle.javascript.contains("observeVoiceInputCapability(true);"))
        assertTrue(bundle.javascript.contains("const prepareLocalAsr = async () =>"))
        assertTrue(bundle.javascript.contains("const providerReady = prepareLocalAsr();"))
        assertTrue(bundle.javascript.contains("await providerReady;"))
        assertTrue(bundle.javascript.contains("const maybeProgressiveTranscription = () =>"))
        assertTrue(bundle.javascript.contains("dictation.progressiveTimer = window.setInterval"))
        assertTrue(bundle.javascript.contains("periodicWhileSpeaking"))
        assertTrue(bundle.javascript.contains("refineThinkingPause"))
        assertTrue(bundle.javascript.contains("silenceAfterResult >= 900"))
        assertTrue(bundle.javascript.contains("silenceAfterResult >= 2600"))
        assertTrue(bundle.javascript.contains("dictation.stableHypothesisPasses >= 2"))
        assertTrue(bundle.javascript.contains("dictation.interimTranscript = transcript"))
        assertTrue(bundle.javascript.contains("clearCapturedPcm(true)"))
        assertTrue(bundle.javascript.contains("dictation.speechSinceLastCommit"))
        assertTrue(bundle.javascript.contains("'x-vexlife-language': language.code"))
        assertTrue(
            bundle.javascript.contains(
                VexLifeProdServiceContract.LocalAsrDictationPassHeader,
            ),
        )
        assertTrue(bundle.javascript.contains("for (const control of option.controls ?? [])"))
        assertTrue(bundle.javascript.contains(VexLifeLocalAsrModelsFamily.ControlUse))
        assertTrue(bundle.javascript.contains(VexLifeLocalAsrModelsFamily.ControlRemove))
        assertFalse(
            bundle.javascript.contains(
                "const code = state.settings?.replyLanguage ?? voiceInput.defaultLanguage;",
            ),
            "microphone language must not stay permanently coupled to Vex reply language",
        )
        assertTrue(
            bundle.javascript.contains(
                "Local ASR currentness is independent from Conversation/Context/Release startup",
            ),
        )

        // Speech follows the stream and runs Kokoro off the main thread.
        assertTrue(bundle.javascript.contains("followStreamSpeech(true);"))
        assertTrue(bundle.javascript.contains("new Worker(url, { type: 'module' })"))
        assertTrue(bundle.javascript.contains("state.memory?.display"))
        assertFalse(bundle.html.contains(">Not connected</button>"), "unbuilt controls say what they are, not 'Not connected'")
        assertTrue(
            bundle.javascript.contains(
                "state.visionInFlight",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "request.vexlife-prod.vision.presentation.",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "state.vision = result.vision;",
            ),
        )
        assertFalse(
            bundle.html.contains(
                "screen permission and capture are not connected yet.",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.description.conversation-empty",
            ),
        )

        assertFalse(
            bundle.javascript.contains(
                "127.0.0.1:8765",
            ),
        )
        assertFalse(
            bundle.javascript.contains(
                "/v1/chat/completions",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "vision-control",
            ),
        )
        assertFalse(
            bundle.javascript.contains(
                "getDisplayMedia",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "navigator.mediaDevices.getUserMedia",
            ),
            "VoiceInput may use the microphone API; Vision still must not use browser screen capture",
        )
        assertFalse(
            bundle.javascript.contains(
                "ScreenCaptureKit",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "sandbox=\"allow-scripts allow-same-origin allow-forms allow-popups allow-popups-to-escape-sandbox allow-downloads allow-modals\"",
            ),
            "the human Browser frame should retain ordinary in-pane web interaction without top-navigation authority",
        )
        assertTrue(
            bundle.html.contains(
                "id=\"context-frame\"",
            ) &&
                bundle.html.contains(
                    "sandbox=\"allow-scripts allow-same-origin\"",
                ),
            "the Vex context provider must remain stricter than the human Browser frame",
        )
        assertFalse(
            bundle.html.contains(
                "allow-top-navigation",
            ),
        )
    }

    @Test
    fun modelSettingsKeepSelectionConfigurationAndActivationAsSeparateControls() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts.generate()
        val javascript =
            bundle.javascript

        assertTrue(
            bundle.html.contains(
                "id=\"model-choice\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "<select id=\"model-prompt-cache-entries\">",
            ),
            "three discrete performance levels should be presented as named choices, not a numeric slider",
        )
        assertTrue(
            bundle.html.contains(
                "id=\"model-start\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "class=\"model-start-button\"",
            ),
            "runtime activation must have its own visually primary presentation",
        )
        assertTrue(
            bundle.html.contains(
                "id=\"model-choice-facts\"",
            ) &&
                bundle.html.contains(
                    "id=\"model-choice-notes\"",
                ),
            "the selected target should carry one compact summary instead of one card per model",
        )
        val modelsRenderer =
            javascript
                .substringAfter(
                    "const renderModels = () => {",
                )
                .substringBefore(
                    "const localAsrSelectionValue =",
                )
        assertFalse(
            modelsRenderer.contains(
                "row.className = 'model-row'",
            ),
            "the old large Models per-model card renderer must not compete with the dropdown",
        )
        assertTrue(
            javascript.contains(
                "row.className = 'model-storage-row'",
            ) &&
                javascript.contains(
                    "models.filter((model) => model.presentBytes > 0 || model.imported)",
                ) &&
                javascript.contains(
                    "modelControl(control.controlRef, model.handle)",
                ),
            "storage controls must remain bound to each model's projected lawfulness instead of only the dropdown target",
        )
        assertFalse(
            modelsRenderer.contains(
                "workspace.label.model-cache-level-1",
            ) ||
                modelsRenderer.contains(
                    "workspace.label.model-cache-level-2",
                ) ||
                modelsRenderer.contains(
                    "workspace.label.model-cache-level-3",
                ),
            "Settings → Models must not own the human meaning of runtime-configuration values; ResponseProgress may borrow source-owned readiness labels",
        )
        assertTrue(
            javascript.contains(
                "modelControl(\"${VexLifeModelsFamily.ControlSelect}\", handle)",
            ),
            "choosing a target must return the Select Control rather than start it",
        )
        assertTrue(
            javascript.contains(
                "choice.controlRef",
            ) &&
                javascript.contains(
                    "choice.promptCacheEntries",
                ),
            "the performance choice must return the Control projected by Models DisplayState",
        )
        assertTrue(
            javascript.contains(
                "modelControl(startControl.controlRef, selected.handle)",
            ),
            "explicit Start must return the activation Control projected by Models DisplayState",
        )
        assertFalse(
            javascript.contains(
                "modelChoice.onchange = () => { void modelControl(\"${VexLifeModelsFamily.ControlUse}\"",
            ),
            "target selection must never imply runtime activation",
        )
        assertFalse(
            javascript.contains("value === 1 ?") ||
                javascript.contains("value > 1") ||
                javascript.contains("selected.serving && selected.runtimeConfigurationPending"),
            "VexWeb must render Models DisplayState instead of reconstructing performance or activation meaning",
        )
        assertTrue(
            javascript.contains("display.runtimeConfigurationChoices") &&
                javascript.contains("[resolveText(choice.label), resolveText(choice.standing)]") &&
                javascript.contains(".filter(Boolean)") &&
                javascript.contains("resolveText(display.runtimeConfigurationSummary)") &&
                javascript.contains("resolveText(startControl.label)"),
            "runtime configuration and optional standing wording must arrive through the Models projection",
        )
        assertTrue(
            javascript.contains("model?.capabilities?.displayFacts") &&
                javascript.contains("resolveText(fact.label)") &&
                javascript.contains("resolveText(fact.status)") &&
                javascript.contains("...modelCapabilityFacts(selected)"),
            "local capability wording must arrive through the effective capability projection and be manifested by Models",
        )
        assertFalse(
            javascript.contains("fact.standing ===") ||
                javascript.contains("capabilities.vexReach ===") ||
                javascript.contains("capabilities.providerNativeTools ===") ||
                javascript.contains("capabilities.visualInput ==="),
            "VexWeb must not become a second capability-standing policy owner",
        )
    }

    @Test
    fun partnerApiSettingsStayVisibleButEffectHeldByServiceFundingGate() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts.generate()
        val javascript =
            bundle.javascript

        assertTrue(
            bundle.html.contains(
                "id=\"partner-api-card\"",
            ) &&
                bundle.html.contains(
                    "id=\"partner-api-provider\" disabled",
                ) &&
                bundle.html.contains(
                    "id=\"partner-api-credential\" type=\"password\"",
                ) &&
                bundle.html.contains(
                    "id=\"partner-api-connect\"",
                ),
            "Settings must expose the Partner API connection surface while keeping effect controls fail-safe disabled in markup",
        )
        assertTrue(
            javascript.contains(
                VexLifeProdServiceContract.PartnerConnectionsPath,
            ) &&
                javascript.contains(
                    VexLifeProdServiceContract.PartnerConnectionsControlPath,
                ) &&
                javascript.contains(
                    VexLifeProdServiceContract.PartnerConnectionAvailabilityHeldFunding,
                ),
            "the UI gate must consume Product service availability rather than invent a browser-only readiness flag",
        )
        assertTrue(
            javascript.contains(
                "ui.partnerApiCard.dataset.state = 'held'",
            ) &&
                javascript.contains(
                    "ui.partnerApiState.dataset.state = 'held'",
                ) &&
                bundle.css.contains(
                    ".partner-api-card[data-state=\"held\"]",
                ) &&
                bundle.css.contains(
                    ".partner-api-state[data-state=\"held\"]",
                ) &&
                bundle.css.contains(
                    "var(--status-caution)",
                ),
            "the funding-held Partner API surface must visibly present caution without collapsing the hold into an error",
        )
        assertTrue(
            javascript.contains(
                "state.partnerConnectionAvailability?.connectEnabled !== true",
            ) &&
                javascript.contains(
                    "ui.partnerApiConnect.disabled = !enabled || !hasCredential",
                ),
            "Connect must remain held until the service explicitly opens the live effect gate",
        )
        assertTrue(
            javascript.contains(
                "new TextEncoder().encode(secretText)",
            ) &&
                javascript.contains(
                    "secretBytes.fill(0)",
                ) &&
                javascript.contains(
                    "ui.partnerApiCredential.value = ''",
                ),
            "the future enabled route must clear the DOM value and encoded credential bytes after the loopback effect",
        )
        assertFalse(
            javascript.contains(
                "localStorage.setItem('partner-api",
            ) ||
                javascript.contains(
                    "URLSearchParams(secret",
                ),
            "Partner credentials may not gain browser persistence or URL carriage",
        )
        assertTrue(
            javascript.contains(
                "partnerConnectionStanding !== 'NEEDS_CREDENTIAL'",
            ) &&
                javascript.contains(
                    "partnerConnectionControlReplace",
                ) &&
                javascript.contains(
                    "partnerConnectionControlConnect",
                ),
            "the wired future action must converge through the existing CONNECT/REPLACE service contract",
        )
        listOf(
            "workspace.heading.partner-api",
            "workspace.description.partner-api",
            "workspace.status.partner-api-held-funding",
            "workspace.description.partner-api-held-funding",
            "workspace.button.partner-api-connect",
        ).forEach {
            key ->
            assertTrue(
                bundle.html.contains(
                    key,
                ) ||
                    javascript.contains(
                        key,
                    ),
                "Partner API presentation is missing localized key $key",
            )
        }
    }

    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.READY_SEND_NEW_MESSAGE,
        DirectPersonalCompanionExperienceEdge.ACTIVE_COMPLETES,
        DirectPersonalCompanionExperienceEdge.DRAINING_SETTLES,
    )
    @Test
    fun vexTextPresentationMapsRepliesAndThinkingWithoutTakingTruthOrScrollOwnership() {
        val bundle = VexLifeWebP1RuntimeArtifacts.generate()
        val javascript = bundle.javascript
        val presentation =
            javascript.substring(
                javascript.indexOf("const markdownElement = "),
                javascript.indexOf("const messageNode = "),
            )

        assertTrue(!presentation.contains("innerHTML"), "TextPresentation builds DOM nodes, never markup")
        assertTrue(presentation.contains("/^(https?:\\/\\/|mailto:)/i"), "only web and mail links are linked")
        assertTrue(
            javascript.contains("bubble.append(textPresentationBody(message.content));"),
            "completed Vex replies should use the shared TextPresentation relationship",
        )
        assertTrue(
            javascript.contains(
                "const ephemeralConversationSurface = ({",
            ) &&
                javascript.contains(
                    "const activeConversationSurface = () => {",
                ) &&
                javascript.contains(
                    "surface.messages.map(messageNode);",
                ) &&
                javascript.contains(
                    "canonicalConversationNodes(surface.messages)",
                ),
            "canonical, Private, and Lab conversations should reuse messageNode/TextPresentation while canonical history adds only bounded DOM residency",
        )
        assertTrue(
            javascript.contains("box.append(textPresentationBody(entry.text));"),
            "human-visible process reasoning should use the same TextPresentation relationship",
        )
        assertTrue(
            javascript.contains("box.append(textPresentationBody(reasoning));"),
            "response-local reasoning fallback should use TextPresentation too",
        )
        assertTrue(
            javascript.contains("paragraph.textContent = String(message.content ?? '');"),
            "the person's message is shown exactly as written",
        )

        // The frame queue is presentation-local and can carry both live reply and live reasoning
        // surfaces without turning either one into the other's scroll owner.
        assertTrue(javascript.contains("const liveTextPresentationQueue = new Map();"))
        assertTrue(
            javascript.contains(
                "scheduleLiveTextPresentation(body, state.streamedContent, () => applyTimelineViewport(false));",
            ),
        )
        assertTrue(
            javascript.contains("applyReasoningViewport(node, viewportKey, true, false);") &&
                javascript.contains("applyTimelineViewport(false);"),
            "reasoning geometry should notify its own viewport and the independent timeline owner",
        )
        assertTrue(
            javascript.contains("applyTextPresentationChildren(container, markdownBlockNodes(text, 0));"),
        )
        assertTrue(
            javascript.contains("applyTextPresentationChildren(current, Array.from(projected.childNodes));"),
        )
        assertTrue(javascript.contains("parent.insertBefore(projected, current);"))
        assertFalse(
            javascript.contains("node.textContent = entry.text"),
            "live reasoning must keep the scrollable viewport mounted instead of replacing it with raw text",
        )
        assertFalse(
            javascript.contains("container.replaceChildren(...markdownBlockNodes(text, 0));"),
            "ordinary streaming must not replace the whole TextPresentation body",
        )
        assertTrue(
            javascript.contains("container.replaceChildren(document.createTextNode(text));"),
            "presentation failure must fail open to exact owner-provided text",
        )

        assertTrue(
            bundle.css.contains(".text-presentation { min-width: 0; white-space: normal; }"),
            "shared Web manifestation styling should be owner-neutral",
        )
        assertTrue(
            bundle.css.contains(".reasoning {") &&
                bundle.css.contains("max-height: 220px; overflow-y: auto;"),
            "the reasoning viewport must remain the independent scroll owner",
        )
    }

    @Test
    fun vexLabsNativeTestExposesFieldLabAndKeepsScratchConversationSeparate() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts.generate()
        val html =
            bundle.html
        val javascript =
            bundle.javascript

        assertTrue(
            html.contains(
                "id=\"vex-labs-fields\"",
            ),
        )
        assertTrue(
            html.contains(
                "data-vex-text=\"workspace.heading.vex-labs\"",
            ),
            "Lab heading should enter static presentation as a localization identity",
        )
        assertTrue(
            html.indexOf(
                "data-context-kind=\"vex-labs\"",
            ) <
                html.indexOf(
                    "data-context-kind=\"foundation\"",
                ),
            "the Labs sibling surface may appear above canonical input without becoming one of the components Vex received",
        )
        assertTrue(
            html.contains(
                "data-vex-text=\"workspace.label.companion-mode-conversation\"",
            ) &&
                html.contains(
                    "data-vex-text=\"workspace.label.companion-mode-labs\"",
                ),
            "Companion mode choices should remain keyed presentation labels",
        )
        assertTrue(
            javascript.contains(
                "vexLabsPath: \"${VexLifeProdServiceContract.VexLabsPath}\"",
            ),
        )
        assertTrue(
            javascript.contains(
                "state.companionMode = 'LAB'",
            ),
        )
        assertTrue(
            javascript.contains(
                "const activeConversationController = () => {",
            ) &&
                javascript.contains(
                    "const submitActiveConversation = () => {",
                ) &&
                javascript.contains(
                    "submitActiveConversation();",
                ),
            "the composer should reuse one conversation controller rather than branching its Send surface per screen",
        )
        assertTrue(
            javascript.contains(
                "workspace.description.vex-labs-scratch-boundary",
            ),
        )
        assertTrue(
            javascript.contains(
                "workspace.status.vex-labs-saved-supported",
            ),
            "saved Lab feedback should resolve through the workspace catalog",
        )
        assertTrue(
            javascript.contains(
                "result.realConversationMutationPerformed || result.realMemoryMutationPerformed",
            ),
            "the presentation should fail closed if the Lab ever reports mutation of real state",
        )
        assertTrue(
            javascript.contains(
                "const vexLabsDraftMatchesLastTest = () => {",
            ) &&
                javascript.contains(
                    "workspace.status.vex-labs-test-before-save",
                ),
            "Save supported settings must be gated on one completed Lab turn with the exact current draft",
        )
        assertTrue(
            javascript.contains(
                "const vexLabsAdmissionText = (admission) => {",
            ) &&
                javascript.contains(
                    "result.state === 'HELD_CONTEXT_BUDGET'",
                ) &&
                javascript.contains(
                    "ui.draft.value = content;",
                ) &&
                javascript.contains(
                    "workspace.label.vex-labs-field-observed-floor",
                ),
            "a context-budget hold must keep the person's message available and explain the observed Prompt admission floor instead of becoming a generic failed Conversation",
        )
    }

    @Test
    fun speechQueueDoesNotCrossConversationOrEngagementSurfaceBoundaries() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        val navigation =
            javascript
                .substringAfter(
                    "const applyConversationNavigationControl = async",
                )
                .substringBefore(
                    "const applyConversationTitleControl = async",
                )
        assertTrue(
            navigation.contains(
                "stopSpeech();",
            ),
            "switch/start-fresh must retire speech queued from the previously selected Conversation",
        )

        val engagement =
            javascript
                .substringAfter(
                    "const selectEngagementMode = async",
                )
                .substringBefore(
                    "ui.companionMode.addEventListener",
                )
        assertTrue(
            engagement.contains(
                "requested !== currentEngagementMode",
            ) &&
                engagement.contains(
                    "stopSpeech();",
                ),
            "Conversation/Private/Lab source changes must retire the old speech presentation queue",
        )
    }

    @Test
    fun companionEngagementProjection() {
        val bundle = VexLifeWebP1RuntimeArtifacts.generate()
        assertTrue(bundle.html.contains("<option value=\"PRIVATE\" data-vex-text=\"workspace.status.private-active\">workspace.status.private-active</option>"))
        assertTrue(bundle.html.contains("id=\"private-mode\" hidden"))
        assertTrue(bundle.html.contains("id=\"vision-control\" hidden"))
        assertTrue(bundle.html.contains("id=\"vision-quick-access-source\""))
    }

    @Test
    fun companionEngagementControlRouting() {
        val bundle = VexLifeWebP1RuntimeArtifacts.generate()
        assertTrue(bundle.javascript.contains("requested === 'PRIVATE'") && bundle.javascript.contains("await togglePrivate();"))
        assertTrue(
            bundle.javascript.contains("display ? resolveText(display.label) : workspaceText('workspace.button.vision-quick-access')") &&
                bundle.javascript.contains("visionButton.disabled = !bound || state.visionInFlight;"),
        )
        assertFalse(bundle.javascript.contains("'Vision · Held'"))
    }

    @Test
    fun historicalSentResourcesStaySeparateFromHumanWordsAndReviewLazily() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts.generate()
        val javascript =
            bundle.javascript
        val css =
            bundle.css

        assertTrue(
            javascript.contains(
                "conversationResourceMetadataPath: \"/api/v1/conversation/resource/metadata\"",
            ) &&
                javascript.contains(
                    "conversationResourceContentPath: \"/api/v1/conversation/resource/content\"",
                ),
            "historical review must use the bounded Product service routes",
        )
        assertTrue(
            javascript.contains(
                "headers.set(service.conversationResourceEventRefHeader, String(message.eventRef ?? ''));",
            ) &&
                javascript.contains(
                    "headers.set(service.conversationResourceEventHashHeader, String(message.eventSha256 ?? ''));",
                ) &&
                javascript.contains(
                    "headers.set(service.conversationResourceSequenceHeader, String(Number(message.sequence) || 0));",
                ) &&
                javascript.contains(
                    "headers.set(service.conversationResourceRefHeader, String(resource.resourceRef ?? ''));",
                ),
            "review must bind the exact canonical message and request-local resource identity",
        )
        assertTrue(
            javascript.contains(
                "paragraph.textContent = String(message.content ?? '');",
            ) &&
                javascript.contains(
                    "const resources = sentResourcesNode(message);",
                ) &&
                javascript.contains(
                    "if (resources) bubble.append(resources);",
                ),
            "resource history must remain a sibling projection beneath the exact human words",
        )
        assertTrue(
            javascript.contains(
                "Array.isArray(message?.resources)",
            ) &&
                javascript.contains(
                    "name.textContent = String(resource.displayName ?? '');",
                ) &&
                javascript.contains(
                    "detail.hidden = true;",
                ),
            "binding truth must be visible as the exact sent display name before any local-custody inspection runs",
        )
        assertTrue(
            javascript.contains(
                "service.conversationResourceMetadataPath",
            ) &&
                javascript.contains(
                    "service.conversationResourceContentPath",
                ) &&
                javascript.contains(
                    "{ method: 'GET', headers }",
                ),
            "metadata/content inspection must remain lazy behind Product fetch currentness",
        )
        assertTrue(
            javascript.contains(
                "if (metadata?.status) return resolveText(metadata.status);",
            ) &&
                javascript.contains(
                    VexLifeProdServiceContract.ConversationResourceReviewFailedTextKey,
                ),
            "custody/review copy must resolve through VexLifeText/string-key identity rather than renderer-authored English",
        )
        listOf(
            "Sent with this message",
            "Checking local copy",
            "local copy unavailable",
            "local copy needs attention",
            "Could not review this local copy",
            "Preview of ",
        ).forEach {
            forbidden ->
            assertFalse(
                javascript.contains(
                    forbidden,
                ),
                "sent-resource renderer must not hardcode human copy: $forbidden",
            )
        }
        assertTrue(
            javascript.contains(
                "URL.createObjectURL(blob)",
            ) &&
                javascript.contains(
                    "image.loading = 'lazy';",
                ) &&
                javascript.contains(
                    "const maximumPreviewCharacters = 6000;",
                ),
            "image and text review should remain bounded presentation work",
        )
        assertTrue(
            css.contains(
                ".sent-resources {",
            ) &&
                css.contains(
                    "display: flex; flex-wrap: wrap;",
                ) &&
                css.contains(
                    ".sent-resource {",
                ) &&
                css.contains(
                    "min-width: min(180px, 100%);",
                ) &&
                css.contains(
                    "@media (max-width: 520px)",
                ),
            "sent-resource cards must wrap without creating horizontal overflow",
        )
        assertTrue(
            css.contains(
                ".sent-resource-thumbnail",
            ) &&
                css.contains(
                    ".sent-resource-text-preview",
                ),
            "review presentation should support bounded image and readable-text previews",
        )
    }


    @Test
    fun longConversationLoadsBoundedSourceWithoutDestroyingTheLiveTimeline() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        assertTrue(
            javascript.contains(
                "conversationWindowPath: \"/api/v1/conversation/window\"",
            ),
        )
        assertTrue(
            javascript.contains(
                "const CONVERSATION_WINDOW_DEVELOPMENT_TURNS = 32;",
            ),
            "the initial browser request bound is provisional presentation tuning, not Conversation truth",
        )
        assertTrue(
            javascript.contains(
                "const mergeExactConversationMessages = (prior, incoming) =>",
            ) &&
                javascript.contains(
                    "Conversation window disagrees with already-loaded canonical source.",
                ) &&
                javascript.contains(
                    "Conversation window returned a non-contiguous canonical source range.",
                ),
            "polling must merge exact contiguous source identity rather than replace human-loaded history",
        )
        assertTrue(
            javascript.contains(
                "const resetConversationWindow = () =>",
            ) &&
                javascript.contains(
                    "resetConversationWindow();",
                ),
            "Conversation switching must reset only browser-loaded history before re-observing the selected source",
        )
        assertTrue(
            javascript.contains(
                "const sameConversation =",
            ) &&
                javascript.contains(
                    "conversationWindowAddressKey(prior) === conversationWindowAddressKey(nextConversation)",
                ) &&
                javascript.contains(
                    "const priorMessages = sameConversation ? (prior?.messages ?? []) : [];",
                ),
            "canonical browser windows must never merge already-loaded messages across different Conversation addresses",
        )
        assertTrue(
            javascript.contains(
                "const captureTimelineAnchor = () =>",
            ) &&
                javascript.contains(
                    "restoreTimelineAnchor(anchor);",
                ),
            "older source prepend must preserve the human's visible reading anchor",
        )
        assertTrue(
            javascript.contains(
                "ui.timeline.prepend(...olderMessages.map(messageNode));",
            ),
            "older exact source must prepend without rebuilding already-mounted timeline nodes",
        )
        assertFalse(
            javascript
                .substringAfter(
                    "const loadOlderConversation = async",
                )
                .substringBefore(
                    "const loadContext = async",
                )
                .contains(
                    "renderTimeline(",
                ),
            "loading older history must not destroy the live streamed response/thought DOM",
        )
        assertTrue(
            javascript.contains(
                "state.timelineFollowTail = false;",
            ),
            "older history traversal must retain human scroll ownership",
        )
        val timelineRenderer =
            javascript
                .substringAfter(
                    "const renderTimeline = ({ restoreViewport = true } = {}) => {",
                )
                .substringBefore(
                    "const updateLiveTurn = () =>",
                )
        assertTrue(
            timelineRenderer.contains(
                "const readAnchor =",
            ) &&
                timelineRenderer.contains(
                    "!state.timelineFollowTail",
                ) &&
                timelineRenderer.contains(
                    "captureTimelineAnchor()",
                ) &&
                timelineRenderer.contains(
                    "restoreTimelineAnchor(readAnchor);",
                ),
            "rebuilding the canonical timeline for Send must preserve the exact visible reading anchor instead of restoring only raw scrollTop",
        )
        assertTrue(
            javascript.contains(
                "ui.timeline.scrollTop <= threshold",
            ),
            "normal upward scrolling should request older source without page-number UX",
        )
        assertTrue(
            javascript.contains(
                "const CONVERSATION_DOM_DEVELOPMENT_MESSAGES =",
            ) &&
                javascript.contains(
                    "const conversationSpacerNode = (direction, messageCount) =>",
                ) &&
                javascript.contains(
                    "const canonicalConversationNodes = (messages) =>",
                ),
            "mounted canonical DOM must be independently bounded from loaded Conversation history",
        )
        assertTrue(
            javascript.contains(
                "const conversationIndexForSequence = (messages, sequence) =>",
            ) &&
                javascript.contains(
                    "conversationIndexForSequence(messages, state.conversationDomStartSequence)",
                ) &&
                javascript.contains(
                    "conversationIndexForSequence(messages, anchor.sequence)",
                ),
            "scroll/residency lookup must use exact contiguous sequence arithmetic instead of scanning lifetime-loaded history",
        )
        assertFalse(
            javascript.contains(
                "[...(state.conversation?.messages ?? [])]",
            ) &&
                javascript.contains(
                    ".sort((left, right) => Number(left.sequence) - Number(right.sequence))",
                ),
            "ordinary loaded canonical access must not resort the entire revisited Conversation on every scroll",
        )
        assertFalse(
            javascript.contains(
                "...messages.map((message) => String(message.eventSha256 ?? ''))",
            ),
            "poll identity must not stringify every loaded lifetime event on every refresh",
        )
        assertTrue(
            javascript.contains(
                "if (!older.length && !newer.length) return prior;",
            ),
            "unchanged newest polling should preserve the existing loaded array instead of rebuilding lifetime history",
        )
        assertFalse(
            javascript.contains(
                "conversationMessageHeights",
            ),
            "spacer estimation must not retain one browser-side height record per revisited lifetime message",
        )
        assertTrue(
            javascript.contains(
                "conversationAverageMessageHeight: null",
            ) &&
                javascript.contains(
                    "state.conversationAverageMessageHeight * 0.75",
                ),
            "spacer estimation should remain one bounded presentation statistic",
        )
        assertTrue(
            javascript.contains(
                "state.sendInFlight ||",
            ) &&
                javascript.contains(
                    "state.pending ||",
                ) &&
                javascript.contains(
                    "currentFailedAttempts().length > 0",
                ),
            "a mounted live/failed tail after a virtual spacer must remain eligible to own true tail-follow",
        )
        assertTrue(
            javascript.contains(
                "const conversationDomInteractionPinned = () =>",
            ) &&
                javascript.contains(
                    "conversationNativeSelectionActive()",
                ) &&
                javascript.contains(
                    "timelineOwnsFocus",
                ) &&
                javascript.contains(
                    "state.sendInFlight",
                ),
            "Selection, focus, and active Send must pin interaction DOM instead of losing human custody to recycling",
        )
        assertTrue(
            javascript.contains(
                "const recycleConversationDom = (preferredAnchor = null) =>",
            ) &&
                javascript.contains(
                    "const shiftConversationDom = (direction) =>",
                ) &&
                javascript.contains(
                    "const mountConversationTail = () =>",
                ),
            "the browser should recycle, traverse already-loaded spacers, and recover the exact tail without changing Conversation source",
        )
        assertTrue(
            javascript.contains(
                "const captureConversationDomShiftAnchor = (direction) =>",
            ) &&
                javascript.contains(
                    "direction === 'newer-loaded'",
                ) &&
                javascript.contains(
                    "? items.at(-1)",
                ) &&
                javascript.contains(
                    "const conversationViewportHasMountedMessage = () =>",
                ) &&
                javascript.contains(
                    "window.requestAnimationFrame(() =>",
                ) &&
                javascript.contains(
                    "shiftConversationDom(direction);",
                ),
            "a viewport wholly inside either virtual spacer must keep advancing residency instead of stranding the human in blank presentation geometry",
        )
        assertTrue(
            javascript.contains(
                "timelineSelectionPointerId: null",
            ) &&
                javascript.contains(
                    "const timelineSelectionPointerTarget = (target) =>",
                ) &&
                javascript.contains(
                    "state.timelineSelectionPointerId = Number(event.pointerId);",
                ) &&
                javascript.contains(
                    "state.timelineSelectionPointerId !== null",
                ) &&
                javascript.contains(
                    "document.addEventListener('pointerup', releaseTimelineSelectionPointer);",
                ) &&
                javascript.contains(
                    "document.addEventListener('pointercancel', releaseTimelineSelectionPointer);",
                ),
            "a real pointer-started text Selection must pin mounted DOM before the browser forms a non-collapsed range",
        )
        assertTrue(
            javascript.contains(
                "state.timelineFollowTail =",
            ) &&
                javascript.contains(
                    "!hasUnmountedNewer && isElementAtBottom(ui.timeline);",
                ),
            "a spacer representing newer loaded history must not masquerade as the true live tail",
        )
        assertTrue(
            javascript.contains(
                "document.addEventListener('selectionchange'",
            ) &&
                javascript.contains(
                    "ui.timeline.addEventListener('focusout'",
                ),
            "temporary Selection/focus pinning must release back into ordinary bounded DOM residency",
        )
        assertTrue(
            javascript.contains(
                "const expandConversationDomInPlace = (direction) =>",
            ) &&
                javascript.contains(
                    "spacer.after(...nodes);",
                ) &&
                javascript.contains(
                    "spacer.before(...nodes);",
                ) &&
                javascript.contains(
                    "if (conversationDomInteractionPinned()) {",
                ),
            "Selection/focus/live-Send traversal must expand adjacent mounted history without replacing the nodes that own the interaction",
        )
        assertTrue(
            javascript.contains(
                "if (state.timelineFollowTail) {",
            ) &&
                javascript.contains(
                    "const mounted = mountConversationTail();",
                ) &&
                javascript.contains(
                    "if (mounted) applyTimelineViewport();",
                ),
            "ordinary recycling at the true tail must keep tail ownership rather than converting it into a reading anchor",
        )
        assertTrue(
            javascript.contains(
                "end - CONVERSATION_DOM_DEVELOPMENT_MESSAGES + 1",
            ) &&
                javascript.contains(
                    "setConversationDomRangeByIndexes(ordered, start, end);",
                ),
            "new tail polling must slide the whole mounted neighborhood instead of letting its start drift forever",
        )
    }

    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.READY_SEND_NEW_MESSAGE,
        DirectPersonalCompanionExperienceEdge.ACTIVE_STOP_REQUESTED,
        DirectPersonalCompanionExperienceEdge.CANCELLATION_WINS,
    )
    @Test
    fun conversationStopIsProjectedFromTheConversationTurnFamily() {
        val bundle = VexLifeWebP1RuntimeArtifacts.generate()
        assertTrue(bundle.html.contains("data-vex-ref=\"${VexLifeWebP1.Stop.identity.ref}\""))
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.ConversationTurnPath))
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.ConversationCancelPath))
        assertTrue(bundle.javascript.contains("body: JSON.stringify({ attemptRef })"))
        assertTrue(
            bundle.javascript.contains(
                "const turnDisplay = canonicalNow ? (state.conversationTurn?.display ?? null) : null"
            ),
            "only the canonical composer projects the ConversationTurn Family",
        )
        assertTrue(bundle.javascript.contains("ui.stop.hidden = !(turnActive || turnCancelling)"))
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.ConversationTurnEventsPath))
        assertTrue(bundle.javascript.contains(VexLifeProdServiceContract.ProductObservationEventsPath))
        assertTrue(bundle.javascript.contains("case service.conversationTurnEventsPath:"))
        assertTrue(bundle.javascript.contains("void observeProductObservations();"))
        assertFalse(bundle.javascript.contains("void observeConversationTurn();"))
        assertTrue(bundle.javascript.contains("workspace.button.conversation-send"))
        assertTrue(bundle.javascript.contains("workspace.button.conversation-stop"))
        assertFalse(
            bundle.javascript.contains("workspace.status.conversation-stopping"),
            "renderer must not re-author the Family's Cancelling status key",
        )
        VexLifeConversationTurnFamily.ControlRefs.forEach { controlRef ->
            assertTrue(
                bundle.javascript.contains(controlRef),
                "ConversationTurn Control ref must reach VexWeb: $controlRef",
            )
        }
    }
    @Test
    fun streamObservationsWinOverSnapshotsThatStartedEarlier() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val loadModels =
            javascript
                .substringAfter(
                    "const loadModels = async () => {",
                )
                .substringBefore(
                    "const checkModelImport = async",
                )
        val productObservations =
            javascript
                .substringAfter(
                    "const applyProductObservation = (sourcePath, projection) => {",
                )
                .substringBefore(
                    "const observeProductObservations = async () => {",
                )
        val modelControl =
            javascript
                .substringAfter(
                    "const modelControl = async",
                )
                .substringBefore(
                    "const localAsrSelectionValue",
                )
        val loadLocalAsr =
            javascript
                .substringAfter(
                    "const loadLocalAsr = async () => {",
                )
                .substringBefore(
                    "const observeLocalAsr = async () => {",
                )
        val observeLocalAsr =
            javascript
                .substringAfter(
                    "const observeLocalAsr = async () => {",
                )
                .substringBefore(
                    "const selectLocalAsr = async",
                )
        val localAsrModelControl =
            javascript
                .substringAfter(
                    "const localAsrModelControl = async",
                )
                .substringBefore(
                    "const selectLocalAsrSpokenLanguage = async",
                )

        assertTrue(
            loadModels.contains("const observedSequence = modelsStreamSequence;") &&
                loadModels.contains("applyModelsSnapshot(projection, observedSequence)") &&
                productObservations.contains("modelsStreamSequence += 1;") &&
                modelControl.contains("const observedSequence = modelsStreamSequence;") &&
                modelControl.contains("applyModelsSnapshot(await readJson(response), observedSequence)"),
            "a Models snapshot that started before a newer owner observation must not overwrite it",
        )
        assertTrue(
            javascript.contains("let modelSourcesRequestSequence = 0;") &&
                loadModels.contains("const sourceRequestSequence = ++modelSourcesRequestSequence;") &&
                modelControl.contains("sourceAware ? ++modelSourcesRequestSequence : null"),
            "later Models-source requests must supersede older in-flight source projections",
        )
        assertTrue(
            loadLocalAsr.contains("const observedSequence = localAsrStreamSequence;") &&
                loadLocalAsr.contains("applyLocalAsrSnapshot(") &&
                observeLocalAsr.contains("localAsrStreamSequence += 1;") &&
                localAsrModelControl.contains("const observedSequence = localAsrStreamSequence;") &&
                localAsrModelControl.contains("applyLocalAsrSnapshot(await readJson(response), observedSequence)"),
            "a Local ASR snapshot that started before a newer owner observation must not overwrite it",
        )
        assertFalse(
            javascript.contains("state.models = await readJson(response);") ||
                javascript.contains("state.localAsr = await readJson(response);"),
            "effect responses must pass through observation-aware snapshot ordering",
        )
    }
    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.DRAINING_STALLS,
        DirectPersonalCompanionExperienceEdge.RECONCILE_EXACT_TURN,
    )
    @Test
    fun turnObservationRequiresExactTerminalAttemptBeforeReconciliationWithoutPolling() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val turnObserver =
            javascript
                .substringAfter(
                    "const observeConversationTurn = async () => {",
                )
                .substringBefore(
                    "const loadAttachmentDraft = async",
                )
        val periodicIntervals =
            Regex(
                pattern =
                    """setInterval\(\(\) => \{[\s\S]*?\},\s*\d+\);""",
            )
                .findAll(
                    javascript,
                )
                .map {
                    it.value
                }
                .toList()
        val sendBlock =
            javascript
                .substringAfter(
                    "const send = async",
                )
                .substringBefore(
                    "const sizeDraft =",
                )
        val admittedStream =
            sendBlock
                .substringAfter(
                    "state.sendTransportAdmitted =",
                )
                .substringBefore(
                    "let result = null;",
                )

        assertTrue(
            javascript.contains(
                VexLifeProdServiceContract.ConversationTurnEventsPath,
            ) &&
                turnObserver.contains(
                    "accept: 'text/event-stream'",
                ) &&
                turnObserver.contains(
                    "applyConversationTurnProjection(projection);",
                ),
            "ConversationTurn owner State must reach VexWeb through the reactive turn-state stream",
        )
        assertTrue(
            javascript.contains(
                "const projectSendPresentationConvergence =",
            ) &&
                javascript.contains(
                    "const pendingAttemptRef =",
                ) &&
                javascript.contains(
                    "const terminalAttemptRef =",
                ) &&
                javascript.contains(
                    "terminalAttemptRef === pendingAttemptRef",
                ) &&
                javascript.contains(
                    "sendPresentationConvergence.reconcileExact",
                ) &&
                javascript.contains(
                    "!state.sendTerminalObserved",
                ) &&
                javascript.contains(
                    "TURN_OWNER_TERMINAL_SEND_TERMINAL_NOT_OBSERVED",
                ) &&
                javascript.contains(
                    "transport.abort();",
                ),
            "only terminal READY bound to this exact pending Send may enter immediate reconciliation; stale pre-Send READY must remain observing",
        )
        assertFalse(
            javascript.contains(
                "CONVERSATION_OWNER_READY_RECOVERY_MS",
            ) ||
                javascript.contains(
                    "sendOwnerReadyRecoveryTimer",
                ),
            "ConversationTurn/Send convergence must not encode elapsed-time State",
        )
        assertTrue(
            periodicIntervals.none {
                interval ->
                interval.contains(
                    "loadConversationTurn()",
                )
            },
            "ConversationTurn State must never be polled by any presentation interval",
        )
        assertFalse(
            javascript.contains(
                "sendOwnerReadyProgressSequence",
            ),
            "stream progress sampling must not arbitrate ConversationTurn owner State",
        )
        assertFalse(
            javascript.contains(
                "sendStreamProgressSequence",
            ),
            "model/content cadence must not become control-state currentness",
        )
        assertTrue(
            admittedStream.contains(
                "applySendPresentationConvergence();",
            ),
            "Send admission should re-evaluate the exact-attempt relationship immediately",
        )
        assertFalse(
            admittedStream.contains(
                "loadConversationTurn()",
            ),
            "Send transport admission must not sample ConversationTurn owner State before stream reading",
        )
        assertTrue(
            javascript.contains(
                "const reconciled = await reconcileSendOutcome(pending);",
            ) &&
                javascript.contains(
                    "sendConversationKey",
                ),
            "reactive owner recovery still converges through the exact-idempotency Send",
        )
    }

    @Test
    fun privateAndAttachmentDraftObserveOwnerChangesWithoutStaleSnapshotsOrPolling() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val productObservations =
            javascript
                .substringAfter(
                    "const applyProductObservation = (sourcePath, projection) => {",
                )
                .substringBefore(
                    "const observeProductObservations = async () => {",
                )

        assertTrue(
            javascript.contains(VexLifeProdServiceContract.ProductObservationEventsPath) &&
                productObservations.contains("case service.privateEventsPath:") &&
                javascript.contains("let privateStreamSequence = 0;") &&
                productObservations.contains("privateStreamSequence += 1;") &&
                javascript.contains("applyPrivateSnapshot(value?.private ?? value, observedSequence);"),
            "Private owner observations must drive VexWeb through shared carriage and beat older snapshots",
        )
        val privateProjectionApplication =
            javascript
                .substringAfter("const applyPrivateProjection = (projection) => {")
                .substringBefore("const applyPrivateSnapshot = (projection, observedSequence) => {")
        assertTrue(
            privateProjectionApplication.contains("previousPrivateExchangeCount !== privateExchangeCount") &&
                privateProjectionApplication.contains("renderTimeline();") &&
                privateProjectionApplication.contains("if (wasPrivate !== privateNow) renderComposer();"),
            "Private owner observations must refresh transcript and composer consequences",
        )
        assertTrue(
            productObservations.contains("case service.attachmentDraftEventsPath:") &&
                javascript.contains("let attachmentDraftStreamSequence = 0;") &&
                productObservations.contains("attachmentDraftStreamSequence += 1;") &&
                javascript.contains("applyAttachmentDraftSnapshot(result.draft, observedSequence);"),
            "Attachment Draft owner observations must drive VexWeb through shared carriage and beat older snapshots",
        )
        assertFalse(
            javascript.contains("state.privateMode = value?.private ?? value;") ||
                javascript.contains("state.attachmentDraft = result.draft ?? state.attachmentDraft;"),
            "effect responses must not blindly replace newer owner projections",
        )
        val periodic =
            javascript
                .substringAfterLast("setInterval(() => {")
                .substringBefore("}, 2500);")
        assertFalse(
            periodic.contains("loadPrivate()") ||
                periodic.contains("loadAttachmentDraft()"),
            "Private and Attachment Draft must not return to timed sampling",
        )
    }
    @Test
    fun conversationAndNavigationObserveChangesInsteadOfPolling() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val productObservations =
            javascript
                .substringAfter(
                    "const applyProductObservation = (sourcePath, projection) => {",
                )
                .substringBefore(
                    "const observeProductObservations = async () => {",
                )
        val conversationProjectionApply =
            javascript
                .substringAfter("const applyConversationChangeProjection = (change) => {")
                .substringBefore("const captureTimelineAnchor = () => {")
        val navigationProjectionApply =
            javascript
                .substringAfter("const applyConversationNavigationProjection = (")
                .substringBefore("const applyConversationNavigationEventProjection = (projection) => {")
        val navigationEventApply =
            javascript
                .substringAfter("const applyConversationNavigationEventProjection = (projection) => {")
                .substringBefore("const observeConversationNavigation = async")
        val periodic =
            javascript
                .substringAfter("// Vision still crosses a native/OS boundary")
                .substringBefore("}, 2500);")

        assertTrue(
            productObservations.contains("case service.conversationEventsPath:") &&
                productObservations.contains("applyConversationChangeProjection(projection);") &&
                conversationProjectionApply.contains("change?.currentConversationHeadSha256") &&
                conversationProjectionApply.contains("change?.threadRef") &&
                conversationProjectionApply.contains("change?.channelRef") &&
                conversationProjectionApply.contains("observedHead !== presentedHead") &&
                conversationProjectionApply.contains("void loadConversation().catch"),
            "Conversation currentness must carry exact address/head meaning through shared carriage",
        )
        assertTrue(
            productObservations.contains("case service.conversationNavigationEventsPath:") &&
                productObservations.contains("applyConversationNavigationEventProjection(projection);") &&
                navigationProjectionApply.contains("conversationNavigationConvergenceRelay.acceptCurrent") &&
                navigationProjectionApply.contains("state.conversationRetirementPending = null") &&
                navigationEventApply.contains("observation.changedDimensions.includes('selection')") &&
                navigationEventApply.contains("refreshSelectedConversation()"),
            "Navigation projection changes must still flow through the existing Convergence Relay",
        )
        assertTrue(
            javascript.contains("void observeProductObservations();") &&
                !javascript.contains("void observeConversationChanges();") &&
                !javascript.contains("void observeConversationNavigationEvents();"),
            "VexWeb must use one Product observation connection instead of one connection per owner",
        )
        assertFalse(
            periodic.contains("loadConversation()") ||
                periodic.contains("loadConversationNavigation()"),
            "Conversation and Navigation must not return to the 2.5-second loop",
        )
        assertTrue(periodic.contains("loadVision()"))
    }
    @Test
    fun modelsAndLocalAsrObserveOwnerChangesInsteadOfPolling() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val loadModels =
            javascript
                .substringAfter("const loadModels = async () => {")
                .substringBefore("const checkModelImport = async")
        val productObservations =
            javascript
                .substringAfter("const applyProductObservation = (sourcePath, projection) => {")
                .substringBefore("const observeProductObservations = async () => {")
        val productObservationSubscriber =
            javascript
                .substringAfter("const observeProductObservations = async () => {")
                .substringBefore("const notify = (message")
        val loadLocalAsr =
            javascript
                .substringAfter("const loadLocalAsr = async () => {")
                .substringBefore("const observeLocalAsr = async () => {")
        val observeLocalAsr =
            javascript
                .substringAfter("const observeLocalAsr = async () => {")
                .substringBefore("const selectLocalAsr = async")

        assertTrue(
            javascript.contains(VexLifeProdServiceContract.ProductObservationEventsPath) &&
                productObservations.contains("case service.modelsEventsPath:") &&
                productObservations.contains("modelsStreamSequence += 1;") &&
                javascript.contains("void observeProductObservations();"),
            "Models owner-known changes must use the single Product observation carriage",
        )
        assertTrue(
            javascript.contains(VexLifeProdServiceContract.LocalAsrEventsPath) &&
                observeLocalAsr.contains("accept: 'text/event-stream'") &&
                javascript.contains("void observeLocalAsr();"),
            "Local ASR remains on its existing capability stream",
        )
        assertFalse(
            loadModels.contains("setTimeout") ||
                javascript.contains("window.setTimeout(() => { void loadModels().catch(() => {}); }, 1000);"),
            "Models currentness must not return to polling",
        )
        assertTrue(
            productObservationSubscriber.contains("window.setTimeout(resolve, 250)") &&
                observeLocalAsr.contains("window.setTimeout(resolve, 1000)"),
            "reconnect backoff remains transport-only",
        )
    }
    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.DRAINING_STALLS,
        DirectPersonalCompanionExperienceEdge.RECONCILE_EXACT_TURN,
    )
    @Test
    fun exactReconciliationKeepsAlreadyVisibleProcessExpanded() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val completion =
            javascript
                .substringAfter(
                    "const completeCanonicalSend = async",
                )
                .substringBefore(
                    "const reconcileSendOutcome = async",
                )

        assertTrue(
            completion.contains(
                "const preservedProcessWasVisible =",
            ) &&
                completion.contains(
                    "Array.isArray(preservedProcess)",
                ) &&
                completion.contains(
                    "state.liveProcessExpanded",
                ),
            "exact reconciliation must remember whether the interrupted process was already visible to the person",
        )
        assertTrue(
            completion.contains(
                "preservedProcessWasVisible ||",
            ) &&
                completion.contains(
                    "state.expandedThoughts.add(responseKey);",
                ),
            "recovered durable truth must not collapse process/reasoning the person had already seen",
        )
    }

    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.ACTIVE_COMPLETES,
        DirectPersonalCompanionExperienceEdge.DRAINING_SETTLES,
    )
    @Test
    fun canonicalSendKeepsBrowserCustodyUntilPendingIdentityRetires() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val completion =
            javascript
                .substringAfter(
                    "const completeCanonicalSend = async",
                )
                .substringBefore(
                    "const reconcileSendOutcome = async",
                )

        val pendingRetired =
            completion.indexOf(
                "state.pending = null;",
            )
        val sendReleased =
            completion.indexOf(
                "state.sendInFlight = false;",
            )

        assertTrue(
            pendingRetired >= 0 &&
                sendReleased > pendingRetired,
            "canonical completion must retire the exact pending Send before browser Send custody is released",
        )
        assertFalse(
            completion
                .substring(
                    0,
                    pendingRetired,
                )
                .contains(
                    "state.sendInFlight = false;",
                ),
            "projection refresh must not expose Send while the completed exact pending identity is still mounted",
        )
    }

    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.ACTIVE_COMPLETES,
        DirectPersonalCompanionExperienceEdge.DRAINING_SETTLES,
    )
    @Test
    fun completedStreamEventDoesNotWaitForTransportEof() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val reader =
            javascript
                .substringAfter(
                    "const readEventStream = async",
                )
                .substringBefore(
                    "const notify =",
                )
        val sendBlock =
            javascript
                .substringAfter(
                    "const send = async",
                )
                .substringBefore(
                    "const sizeDraft =",
                )

        assertTrue(
            reader.contains(
                "if (data === '[DONE]') return true;",
            ) &&
                reader.contains(
                    "return onEvent(event, sourcePath) === true;",
                ) &&
                reader.contains(
                    "await reader.cancel();",
                ),
            "terminal SSE evidence must end browser reading without waiting for transport EOF",
        )
        assertTrue(
            sendBlock.contains(
                "if (event?.type === 'COMPLETED') {",
            ) &&
                sendBlock.contains(
                    "result = event.response ?? null;",
                ) &&
                sendBlock.contains(
                    "return true;",
                ),
            "COMPLETED must settle the exact browser Send as soon as the Product terminal projection arrives",
        )
    }

    @Test
    fun firstLocalStartStatusExplainsTheOneInitialLocalTurnWithoutOwningSend() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts.generate(
                presentationSourceSha =
                    "a".repeat(
                        40,
                    ),
            )

        assertTrue(
            bundle.html.contains(
                "data-vex-ref=\"" +
                    VexLifeWorkspaceBlueprint.ResponseProgress.ref +
                    "\"",
            ),
            "first local start reuses the existing ResponseProgress coordinate",
        )
        assertTrue(
            bundle.html.contains(
                "id=\"response-progress\"",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "initialPromptPreparationPendingForNextTurn",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "initialPromptPreparationForActiveTurn",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.heading.first-local-start",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.description.first-local-start-ready-to-send",
            ),
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.description.first-local-start-sent",
            ),
        )
        assertTrue(
            bundle.css.contains(
                ".response-progress[data-state=\"FirstLocalStart\"]",
            ),
        )
        assertTrue(
            bundle.css.contains(
                "var(--status-caution)",
            ),
            "first-local-start explanation uses the existing evidentiary caution token",
        )
        assertFalse(
            bundle.javascript.contains(
                "FirstLocalStartStatus",
            ),
            "first-local-start explanation must not create a second Blueprint/VexWeb coordinate",
        )
        assertFalse(
            bundle.javascript.contains(
                "READY_REUSABLE",
            ),
            "provider-cache state vocabulary must not leak into the browser presentation",
        )
    }

    @Test
    fun lateWorkspaceTextCurrentnessRepaintsDynamicRoleLabelsAndFollowUpReadiness() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts.generate()
                .javascript
        val workspaceLoad =
            javascript
                .substringAfter(
                    "const loadWorkspaceStrings = async () => {",
                )
                .substringBefore(
                    "// The presentation reports",
                )

        assertTrue(
            javascript.contains(
                "const workspaceText = (key) => {",
            ),
        )
        assertFalse(
            javascript.contains(
                "const t = (key) => {",
            ),
        )
        assertTrue(
            workspaceLoad.contains(
                "renderTimeline();",
            ),
        )
        assertTrue(
            workspaceLoad.contains(
                "renderComposer();",
            ),
            "ResponseProgress must repaint when async workspace localization becomes current",
        )
        assertTrue(
            workspaceLoad.contains(
                "if (state.app === apps.archives) renderArchives();",
            ),
        )
        assertTrue(
            javascript.contains(
                "human ? 'workspace.label.conversation-role-you' : 'workspace.label.conversation-role-vex'",
            ) &&
                javascript.contains(
                    "workspaceText('workspace.label.conversation-role-vex')",
                ),
            "late localization must keep both role labels keyed through workspaceText, including the shared human/Vex ternary",
        )
        assertFalse(
            javascript.contains(
                "who.textContent = 'Vex';",
            ) ||
                javascript.contains(
                    "speaker.textContent = 'Vex';",
                ),
        )
    }

    @Test
    fun followUpReadinessReusesResponseProgressWithoutProviderCacheInference() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts.generate()
        val javascript =
            bundle.javascript

        assertTrue(
            bundle.html.contains(
                "id=\"response-progress\"",
            ),
        )
        assertTrue(
            javascript.contains(
                "state.conversationTurn?.followUpReadiness",
            ),
        )
        assertTrue(
            javascript.contains(
                "ui.responseProgress.dataset.state = 'FollowUpReadiness'",
            ),
        )
        assertTrue(
            javascript.contains(
                "workspace.label.model-prompt-cache-entries",
            ) &&
                javascript.contains(
                    "workspace.label.model-cache-level-1",
                ) &&
                javascript.contains(
                    "workspace.label.model-cache-level-2",
                ),
        )
        assertTrue(
            javascript.contains(
                "workspace.description.follow-up-readiness-will-prepare",
            ) &&
                javascript.contains(
                    "workspace.description.follow-up-readiness-preparing",
                ) &&
                javascript.contains(
                    "workspace.description.follow-up-readiness-successor-reset",
                ),
        )
        assertFalse(
            javascript.contains(
                "lastCompletedProviderMeasurement",
            ),
            "browser presentation must not infer readiness from provider measurements",
        )
        assertFalse(
            javascript.contains(
                "cachedPromptTokens",
            ),
            "provider cache counters must not become human presentation vocabulary",
        )
        assertTrue(
            bundle.css.contains(
                ".response-progress[data-state=\"FollowUpReadiness\"]",
            ),
        )
        assertTrue(
            javascript.contains(
                "const wasSwitching = Boolean(state.models?.switching);",
            ) &&
                javascript.contains(
                    "if (wasSwitching && !switchingNow) {",
                ) &&
                javascript.contains(
                    "void loadConversationTurn().catch(() => {});",
                ),
            "ResponseProgress currentness must refresh when model/source switching settles",
        )
    }

    @Test
    fun localArtifactDraftIsServiceProjectedAndNeverSerializedIntoCanonicalSend() {
        val sourceSha =
            "a".repeat(
                40,
            )
        val bundle =
            VexLifeWebP1RuntimeArtifacts.generate(
                presentationSourceSha = sourceSha,
            )
        val javascript =
            bundle.javascript

        assertTrue(
            bundle.html.contains(
                "data-vex-ref=\"" +
                    VexLifeWorkspaceBlueprint.Attach.ref +
                    "\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "data-vex-ref=\"" +
                    VexLifeWorkspaceBlueprint.ComposerAttachments.ref +
                    "\"",
            ),
        )
        assertTrue(
            javascript.contains(
                "const loadAttachmentDraft = async",
            ),
        )
        assertTrue(
            javascript.contains(
                "new XMLHttpRequest()",
            ),
            "binary upload progress/cancellation must not be simulated through a finished fetch",
        )
        assertTrue(
            javascript.contains(
                "xhr.setRequestHeader(service.presentationSourceHeader, service.presentationSourceSha)",
            ),
            "binary staging is a Product effect and must carry presentation-source currentness",
        )
        assertTrue(
            javascript.contains(
                "effectFetch(service.attachmentControlPath",
            ),
            "Cancel/Remove must pass through the ordinary source-current effect boundary",
        )

        val sendBlock =
            javascript
                .substringAfter(
                    "const send = async",
                )
                .substringBefore(
                    "const sizeDraft =",
                )
        assertFalse(
            sendBlock.contains(
                "attachmentRefs",
            ),
            "browser Send must not author artifact/request-resource identity",
        )
        assertFalse(
            sendBlock.contains(
                "artifactRef",
            ),
            "browser Send must not author durable artifact identity",
        )
        assertFalse(
            sendBlock.contains(
                "projectionRef",
            ),
            "browser Send must not author derived-projection identity",
        )
        assertTrue(
            sendBlock.contains(
                "body: JSON.stringify(pending)",
            ),
        )
        assertTrue(
            javascript.contains(
                "state.attachmentDraft?.display?.requestResourcesReady === false",
            ),
            "Family projection must hold Send while a selected file is staging/held",
        )
        assertTrue(
            javascript.contains(
                "if (state.attachmentUploads.size > 0) return;",
            ),
        )
    }

    @Test
    fun localSourcesUseTheHostFolderPickerAndProjectFamilyControlsWithoutAPathTextbox() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts.generate(
                presentationSourceSha =
                    "a".repeat(
                        40,
                    ),
            )
        val javascript =
            bundle.javascript

        assertTrue(
            bundle.html.contains(
                "data-vex-ref=\"" +
                    VexLifeWorkspaceBlueprint.SettingsLocalSources.ref +
                    "\"",
            ),
        )
        assertTrue(
            bundle.html.contains(
                "data-vex-ref=\"" +
                    VexLifeWorkspaceBlueprint.LocalSourcesAdd.ref +
                    "\"",
            ),
        )
        assertFalse(
            bundle.html.contains(
                "local-sources-path",
            ),
            "ordinary Local Sources Add must use the host folder picker, not ask the person for an absolute path",
        )
        assertTrue(
            javascript.contains(
                "const loadLocalSources = async",
            ),
        )
        assertTrue(
            javascript.contains(
                "effectFetch(service.localSourcesControlPath",
            ),
            "Local Sources mutation must cross the source-current Product effect boundary",
        )
        assertTrue(
            javascript.contains(
                "body: JSON.stringify({ controlRef, sourceRef })",
            ),
        )
        assertTrue(
            javascript.contains(
                "void applyLocalSourcesControl(controlRef);",
            ),
            "Add folder must send only the Family Control; the host picker supplies the selected path",
        )
        assertFalse(
            javascript.contains(
                "localSourcesPath.value",
            ),
        )
        assertTrue(
            javascript.contains(
                VexLifeLocalSourcesFamily.ControlAddFolder,
            ),
        )
        assertTrue(
            javascript.contains(
                VexLifeLocalSourcesFamily.ControlRemove,
            ),
        )
        assertTrue(
            javascript.contains(
                VexLifeWorkspaceBlueprint.LocalSourceAllowChecks.ref,
            ),
            "Allow checks is a per-source row-runtime coordinate, not a static template element",
        )
        assertTrue(
            javascript.contains(
                VexLifeWorkspaceBlueprint.LocalSourceStopChecks.ref,
            ),
            "Stop checks is a per-source row-runtime coordinate, not a static template element",
        )
        assertTrue(
            javascript.contains(
                "workspaceChecksPath: \"/api/v1/workspace-checks\"",
            ),
        )
        assertTrue(
            javascript.contains(
                "workspaceChecksControlPath: \"/api/v1/workspace-checks/control\"",
            ),
        )
        assertTrue(
            javascript.contains(
                "const loadWorkspaceChecks = async",
            ),
        )
        assertTrue(
            javascript.contains(
                "const applyWorkspaceChecksControl = async",
            ),
        )
        assertTrue(
            javascript.contains(
                VexLifeWorkspaceChecksFamily.ControlAllow,
            ),
        )
        assertTrue(
            javascript.contains(
                VexLifeWorkspaceChecksFamily.ControlRevoke,
            ),
        )
        assertTrue(
            javascript.contains(
                VexLifeWorkspaceBlueprint.LocalSourceAllowTests.ref,
            ),
            "Allow tests is a per-source row-runtime coordinate, not a static template element",
        )
        assertTrue(
            javascript.contains(
                VexLifeWorkspaceBlueprint.LocalSourceStopTests.ref,
            ),
            "Stop tests is a per-source row-runtime coordinate, not a static template element",
        )
        assertTrue(
            javascript.contains(
                "workspaceRunsPath: \"/api/v1/workspace-runs\"",
            ),
        )
        assertTrue(
            javascript.contains(
                "workspaceRunsControlPath: \"/api/v1/workspace-runs/control\"",
            ),
        )
        assertTrue(
            javascript.contains(
                "const loadWorkspaceRuns = async",
            ),
        )
        assertTrue(
            javascript.contains(
                "const applyWorkspaceRunsControl = async",
            ),
        )
        assertTrue(
            javascript.contains(
                VexLifeWorkspaceRunsFamily.ControlAllow,
            ),
        )
        assertTrue(
            javascript.contains(
                VexLifeWorkspaceRunsFamily.ControlRevoke,
            ),
        )
    }


    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.OPEN_RESTORES_SELECTED_CONVERSATION,
    )
    @Test
    fun startupRestoresTheSelectedConversationBeforeTheFirstUsableRender() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        val startup =
            javascript
                .substringAfter("void Promise.all([")
                .substringBefore("setInterval(() =>")
        assertTrue(
            startup.contains("loadConversationNavigation(),") &&
                startup.contains("loadConversation(),") &&
                startup.contains(".then(() => {") &&
                startup.contains("render();"),
            "startup must restore Product Conversation selection + canonical Conversation before the first settled presentation",
        )
        assertTrue(
            javascript.contains("const selectedConversationAddressKey = () =>") &&
                javascript.contains("state.conversationNavigation?.selectedThreadRef") &&
                javascript.contains("state.conversationNavigation?.selectedChannelRef"),
            "presentation identity must continue to derive from Product-selected Conversation address",
        )
    }

    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.READY_OPEN_ARCHIVES,
        DirectPersonalCompanionExperienceEdge.STOPPED_OPEN_ARCHIVES,
        DirectPersonalCompanionExperienceEdge.ARCHIVES_RETURN_READY,
        DirectPersonalCompanionExperienceEdge.ARCHIVES_RETURN_STOPPED,
    )
    @Test
    fun archivesEntryAndReturnPreserveConversationAndScopedStoppedPresentation() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript
        val chooseApp =
            javascript
                .substringAfter("const chooseApp = (app) => {")
                .substringBefore("const activeConversationController = () => {")

        assertTrue(
            chooseApp.contains("state.app = app;") &&
                chooseApp.contains("renderApp();") &&
                chooseApp.contains("renderComposer();"),
            "opening/leaving Archives should remain a presentation selection",
        )
        assertFalse(
            chooseApp.contains("conversationNavigationControlPath") ||
                chooseApp.contains("failedAttemptsByConversation.delete"),
            "opening/leaving Archives must not mutate canonical Conversation selection or consume stopped presentation",
        )
        assertTrue(
            javascript.contains("const currentFailedAttempts = () =>") &&
                javascript.contains("state.failedAttemptsByConversation.get(") &&
                javascript.contains("selectedConversationAddressKey()"),
            "stopped presentation must remain scoped to the exact selected Conversation across Archives traversal",
        )
    }

    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.READY_SELECT_CONVERSATION,
        DirectPersonalCompanionExperienceEdge.STOPPED_SELECT_CONVERSATION,
        DirectPersonalCompanionExperienceEdge.SWITCH_LOADS_READY_CONVERSATION,
        DirectPersonalCompanionExperienceEdge.SWITCH_LOADS_STOPPED_CONVERSATION,
    )
    @Test
    fun conversationNavigationRefinementKeepsAuthoritativeControlsHumanLegible() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()

        assertTrue(
            bundle.html.contains(
                "data-vex-aria-label=\"workspace.label.conversation-switch\"",
            ),
            "Conversation selection should name the human action rather than reuse the engagement-mode label",
        )
        assertTrue(
            bundle.html.contains(
                "data-vex-text=\"workspace.button.conversation-new\"",
            ) &&
                bundle.html.contains(
                    "data-vex-aria-label=\"workspace.button.conversation-new\"",
                ),
            "New Conversation should retain a dedicated keyed visible/accessibility label even when its text compacts",
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.label.conversation-current-time",
            ) &&
                bundle.javascript.contains(
                    "workspace.status.conversation-switching",
                ) &&
                bundle.javascript.contains(
                    "workspace.status.conversation-starting",
                ),
            "selected and in-flight Conversation state should be human-legible",
        )
        assertTrue(
            bundle.javascript.contains(
                "workspace.heading.conversation-fresh",
            ) &&
                bundle.javascript.contains(
                    "workspace.description.conversation-fresh",
                ) &&
                bundle.javascript.contains(
                    "state.freshConversationAddressKey = selectedConversationAddressKey();",
                ),
            "START_NEW_FRESH should project a bounded fresh-state explanation without creating a new semantic owner",
        )
        assertTrue(
            bundle.javascript.contains(
                VexLifeConversationNavigationFamily.ControlSelect,
            ) &&
                bundle.javascript.contains(
                    VexLifeConversationNavigationFamily.ControlStartNewFresh,
                ),
            "presentation copy must remain wired to the canonical Navigation Family Controls",
        )
        val inFlight =
            bundle.javascript.indexOf(
                "state.conversationNavigationInFlight = true;",
            )
        val effect =
            bundle.javascript.indexOf(
                "service.conversationNavigationControlPath",
                inFlight,
            )
        val refresh =
            bundle.javascript.indexOf(
                "await refreshSelectedConversation();",
                effect,
            )
        val settled =
            bundle.javascript.indexOf(
                "state.conversationNavigationInFlight = false;",
                refresh,
            )
        assertTrue(
            inFlight >= 0 &&
                effect > inFlight &&
                refresh > effect &&
                settled > refresh,
            "visible navigation state must preserve in-flight -> Product effect -> authoritative refresh -> settled ordering",
        )
    }


    @Test
    fun archivesHistoricalReachStaysASeparateFamilyControlAndReadableSwitch() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()

        assertTrue(
            bundle.javascript.contains("workspace.label.conversation-reach") &&
                bundle.javascript.contains("workspace.status.conversation-reach-on") &&
                bundle.javascript.contains("workspace.status.conversation-reach-off"),
            "Archives should explain historical Conversation reach as its own human relationship",
        )
        assertTrue(
            bundle.javascript.contains("workspace.button.conversation-reach-enable") &&
                bundle.javascript.contains("workspace.button.conversation-reach-disable") &&
                bundle.javascript.contains(VexLifeConversationHistoricalReachFamily.ControlAllow) &&
                bundle.javascript.contains(VexLifeConversationHistoricalReachFamily.ControlExclude),
            "the switch words must remain tied to the Historical Reach Family controls",
        )
        assertTrue(
            bundle.javascript.contains("state.conversationNavigationPendingKind = 'reach';") &&
                bundle.javascript.contains("workspace.status.conversation-access-updating") &&
                bundle.javascript.contains("reach.setAttribute('aria-busy', String(reachPending));"),
            "the renderer should expose the in-flight effect without claiming returned reach truth early",
        )
        assertTrue(
            bundle.javascript.contains("select.title = String(entry.threadRef ?? '');") &&
                !bundle.javascript.contains("meta.textContent = String(entry.threadRef ?? '');"),
            "raw thread identity should remain secondary evidence rather than the primary Archives label",
        )
    }



    @Test
    fun archivesConversationNodesAreVerticalAndTitlesStayProductOwned() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()
        val javascript =
            bundle.javascript

        assertTrue(
            javascript.contains(
                "conversationTitleControlPath: \"${VexLifeProdServiceContract.ConversationTitleControlPath}\"",
            ),
            "Rename must cross the Product title service boundary",
        )
        assertTrue(
            javascript.contains(
                VexLifeConversationTitleFamily.ControlRename,
            ) &&
                javascript.contains(
                    VexLifeConversationTitleFamily.ControlClear,
                ) &&
                javascript.contains(
                    "conversationNavigationConvergenceRelay.acceptCurrent(",
                ) &&
                javascript.contains(
                    "'TITLE_CONTROL_RESPONSE'",
                ),
            "title Controls must return authoritative Product Navigation through the shared projection Convergence Relay",
        )
        assertTrue(
            javascript.contains(
                "const title = String(entry?.title ?? '').trim();",
            ) &&
                javascript.contains(
                    "return title || conversationTimeLabel(entry, minuteCollisions);",
                ),
            "a human title should lead while formed time remains the fallback",
        )
        assertTrue(
            javascript.contains(
                "actions.className = 'archives-thread-actions';",
            ) &&
                javascript.contains(
                    "menu.append(remove);",
                ) &&
                !javascript.contains(
                    "if (!current) {\n                      const remove = document.createElement('button');",
                ),
            "per-Conversation actions should stay nested while Delete remains discoverable for current and non-current Conversations",
        )
        assertTrue(
            bundle.css.contains(
                ".archives-threads {",
            ) &&
                bundle.css.contains(
                    "display: grid; gap: var(--space-2);",
                ) &&
                !bundle.css.contains(
                    "display: flex; gap: var(--space-2); overflow-x: auto;",
                ),
            "Archives Threads should be a vertical node list rather than a horizontal card rail",
        )
        assertFalse(
            javascript.contains(
                "localStorage.setItem('conversation",
            ),
            "Conversation title truth must not become browser-local storage",
        )
    }

    @Test
    fun archivesStayDirectoryOnlyAndOpenMenusSurviveStablePolling() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()
        val javascript = bundle.javascript

        assertTrue(
            javascript.contains(
                "conversationNavigationRenderIdentity",
            ) &&
                javascript.contains(
                    "priorIdentity !== nextIdentity",
                ),
            "stable navigation polling should not rebuild Archives rows every 2.5 seconds",
        )
        assertTrue(
            javascript.contains(
                "state.archivesOpenActionKey = entryKey",
            ) &&
                javascript.contains(
                    "actions.open = state.archivesOpenActionKey === entryKey",
                ),
            "an open per-Conversation action menu should survive real navigation rerenders",
        )
        assertTrue(
            javascript.contains(
                "ui.archivesTimeline.hidden = true",
            ) &&
                javascript.contains(
                    "ui.archivesTimeline.replaceChildren();",
                ) &&
                !javascript.contains(
                    "const items = [...days.entries()].reverse()",
                ),
            "Archives should remain a Conversation directory instead of duplicating the selected transcript by day",
        )
        assertTrue(
            bundle.html.contains(
                "id=\"archives-timeline\"") &&
                bundle.html.contains(
                    "id=\"archives-timeline\" data-vex-aria-label=\"workspace.nav.archives-timeline\" aria-label=\"workspace.nav.archives-timeline\" hidden",
                ),
        )
    }

    @Test
    fun archivesOrderNewestFirstAndDisambiguateSameMinuteFallbackLabels() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        assertTrue(
            javascript.contains(
                "const conversationPresentationOrder = (entries) =>",
            ) &&
                javascript.contains(
                    "if (leftValid && rightValid && leftTime !== rightTime) return rightTime - leftTime;",
                ) &&
                javascript.contains(
                    "conversationPresentationOrder(navigation?.conversations ?? [])",
                ) &&
                javascript.contains(
                    "conversationPresentationOrder(projection.conversations ?? [])",
                ),
            "Conversation directory/select presentation should be newest-first without changing canonical address identity",
        )
        assertTrue(
            javascript.contains(
                "const conversationMinuteCollisionCounts = (entries) =>",
            ) &&
                javascript.contains(
                    "options.second = '2-digit';",
                ) &&
                javascript.contains(
                    "conversationOptionLabel(entry, minuteCollisions)",
                ),
            "untitled Conversations that collide in the same displayed minute should gain second-level presentation detail",
        )
        assertTrue(
            javascript.contains(
                "const conversationAddressKey = (threadRef, channelRef) =>",
            ) &&
                javascript.contains(
                    "option.value = conversationAddressKey(entry.threadRef, entry.channelRef);",
                ) &&
                javascript.contains(
                    "actions.dataset.conversationKey = entryKey;",
                ),
            "human ordering/detail must not replace exact thread/channel identity for selection or actions",
        )
    }

    @Test
    fun conversationFloatingDayUsesSourceTimeWithoutCreatingDateTruth() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()
        val javascript = bundle.javascript

        assertTrue(
            bundle.html.contains(
                "id=\"conversation-day-jump\"",
            ) &&
                bundle.css.contains(
                    ".conversation-day-jump",
                ),
        )
        assertTrue(
            javascript.contains(
                "item.dataset.formedAt = formedAt;",
            ) &&
                javascript.contains(
                    "item.dataset.day = archiveDayKey(new Date(formedAt));",
                ) &&
                javascript.contains(
                    "const updateConversationDayJump = () =>",
                ),
            "the floating day should be derived from exact message formedAt on mounted source",
        )
        assertTrue(
            javascript.contains(
                "const jumpConversationToDayStart = async (dayKey) =>",
            ) &&
                javascript.contains(
                    "await loadOlderConversation();",
                ) &&
                javascript.contains(
                    "setConversationDomRangeByIndexes(messages, start, end);",
                ),
            "clicking the day should use existing source-window traversal and mounted residency rather than a second date index",
        )
        assertFalse(
            javascript.contains(
                "localStorage.setItem('conversation-day",
            ),
            "date navigation must remain browser presentation, not durable Conversation truth",
        )
    }

    @DirectPersonalCompanionExperienceRef(
        DirectPersonalCompanionExperienceEdge.READY_RETIRE_CONVERSATION,
        DirectPersonalCompanionExperienceEdge.STOPPED_RETIRE_CONVERSATION,
        DirectPersonalCompanionExperienceEdge.ARCHIVES_RETIRE_CONVERSATION,
        DirectPersonalCompanionExperienceEdge.RETIREMENT_CONVERGES,
    )
    @Test
    fun archivesDeleteConsumesTheRetirementFamilyWithoutCreatingClientDeletionTruth() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()
        val javascript =
            bundle.javascript

        assertTrue(
            javascript.contains(
                "conversationRetirementControlPath: \"${VexLifeProdServiceContract.ConversationRetirementControlPath}\"",
            ),
        )
        assertTrue(
            javascript.contains(
                "controlRef: \"${VexLifeConversationRetirementFamily.ControlDelete}\"",
            ),
            "Archives Delete must present the Retirement Family Control instead of inventing browser deletion meaning",
        )
        assertTrue(
            javascript.contains("workspace.button.conversation-delete") &&
                javascript.contains("workspace.description.conversation-delete-confirm") &&
                javascript.contains("workspace.status.conversation-deleting") &&
                javascript.contains("workspace.status.conversation-deleted"),
            "Delete presentation must stay keyed through Product localization",
        )
        assertTrue(
            javascript.contains(
                "'retirement.presentation.' + String(entry.threadRef ?? '')",
            ) &&
                javascript.contains(
                    "? pendingRetirement.retirementRef",
                ),
            "one exact Conversation reforms the same portable retirementRef across presentation reload and in-flight retry",
        )
        assertFalse(
            javascript.contains(
                "'retirement.presentation.' + crypto.randomUUID().toLowerCase()",
            ),
            "durable retirement recovery must not depend on a browser-session random identity",
        )
        assertTrue(
            javascript.contains(
                "conversationNavigationConvergenceRelay.acceptCurrent(",
            ) &&
                javascript.contains(
                    "'RETIREMENT_CONTROL_RESPONSE'",
                ) &&
                javascript.contains(
                    "const deleteConversationFromArchives = async (",
                ) &&
                javascript.contains(
                    "conversation-start.delete-replacement.",
                ) &&
                javascript.contains(
                    "await applyConversationNavigationControl({",
                ) &&
                javascript.contains(
                    "selectedConversationAddressKey() === targetKey",
                ) &&
                javascript.contains(
                    "await applyConversationRetirementControl(",
                ),
            "current Delete must first establish an authoritative fresh replacement, admit Product retirement Navigation through the Convergence Relay, and only then retire the original Conversation",
        )
        assertTrue(
            javascript.contains("\"IN_PROGRESS\"") &&
                javascript.contains("state.conversationRetirementPending = pending;"),
            "202 IN_PROGRESS must keep the same request identity without claiming completion",
        )
        assertTrue(
            bundle.css.contains(
                ".archives-thread-delete",
            ),
        )
    }

    @Test
    fun vexContextKeepsHumanProvenanceAboveExactEvidence() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()

        assertTrue(
            bundle.javascript.contains("workspace.label.conversation-current") &&
                bundle.javascript.contains("workspace.label.context-source-another-conversation"),
            "Vex Context should name current and cross-thread Conversation relationships in human terms",
        )
        assertTrue(
            bundle.javascript.contains("workspace.status.context-source-partial") &&
                bundle.javascript.contains("workspace.status.context-source-not-found"),
            "PARTIAL and NOT_FOUND must remain visibly distinct",
        )
        assertTrue(
            bundle.javascript.contains("workspace.description.context-memory-cross-thread-one") &&
                bundle.javascript.contains("workspace.description.context-memory-cross-thread-many"),
            "cross-thread accepted Memory should stay separate from exact Conversation source",
        )
        assertFalse(
            bundle.javascript.contains(
                "sourceThreads.join(' · ') || workspaceText('workspace.description.context-memory-evidence')",
            ),
            "raw Memory source thread refs must not lead the human presentation",
        )
        assertFalse(
            bundle.javascript.contains(
                "...federatedSourceThreads\n                    ].join(' · ')",
            ),
            "raw federated thread refs must stay in evidence disclosure rather than the first human layer",
        )
        assertTrue(
            bundle.javascript.contains("const federatedEvidence = [") &&
                bundle.javascript.contains("federatedEvidence.join('\\n')"),
            "exact source state/thread/event/frontier refs must remain available as secondary evidence",
        )
    }

    @Test
    fun conversationUxAuditUsesAuthoritativeSelectionRestoresFailureStatusAndCompactsContext() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()

        assertTrue(
            bundle.javascript.contains(
                "conversationAddressKey(entry?.threadRef, entry?.channelRef) ===",
            ) &&
                bundle.javascript.contains(
                    "selectedConversationAddressKey();",
                ),
            "Current Conversation labels should derive from the authoritative selected address, not an optional row flag",
        )
        assertTrue(
            bundle.javascript.contains("const companionStatusSnapshot = () =>") &&
                bundle.javascript.contains("restoreCompanionStatusIfPending(") &&
                bundle.javascript.contains("!navigationCompleted &&") &&
                bundle.javascript.contains("!reconciliationNeeded") &&
                bundle.javascript.contains("else if (!reachCompleted)"),
            "failed Conversation transitions should restore the last visible status instead of leaving stale pending copy",
        )
        assertTrue(
            bundle.html.contains(
                "class=\"context-section context-conversation\"",
            ) &&
                bundle.html.contains(
                    "data-context-kind=\"conversation\" hidden",
                ),
            "selected current Conversation evidence should remain addressable but not occupy a redundant primary Vex Context card",
        )
        assertTrue(
            bundle.css.contains(
                "grid-template-columns: repeat(auto-fit, minmax(min(100%, 260px), 1fr));",
            ),
            "Vex Context relationship cards should form responsive rows instead of one endless single column",
        )
    }


    @Test
    fun sourceTemplateUsesBrowserViewportWithoutDuplicateFamilyChrome() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()
        val sourceTemplateHome =
            VexLifeSourceTemplate.Members
                .first()
                .home

        assertFalse(
            bundle.html.contains("id=\"source-template-family\"") ||
                bundle.html.contains("workspace.description.source-template-family"),
            "Source Template should not add a second family/header row above the embedded page",
        )
        assertFalse(
            bundle.javascript.contains("ui.family") ||
                bundle.javascript.contains(".family-member"),
            "removed Source Template chrome must not leave DOM-owned navigation behavior behind",
        )
        assertTrue(
            bundle.javascript.contains("sourceTemplateHome: \"$sourceTemplateHome\"") &&
                bundle.javascript.contains("navigate(apps.sourceTemplateHome);"),
            "Source Template must preserve its source-owned default home without recovering it from a rendered family button",
        )
    }


    @Test
    fun conversationNavigationRetainsAccessibleTargetsAtNarrowCompanionWidths() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()

        assertTrue(
            bundle.css.contains("min-height: 36px") &&
                bundle.css.contains(".conversation-choice:focus-visible") &&
                bundle.css.contains(".conversation-new:focus-visible"),
            "Conversation navigation should have visible focus and a comfortable target floor",
        )
        assertTrue(
            bundle.css.contains("@container companion (max-width: 420px)") &&
                bundle.css.contains("grid-template-columns: minmax(0, 1fr) auto;") &&
                bundle.css.contains(".conversation-choice { width: 100%; min-width: 0; }"),
            "the selector and icon-only New control should remain usable in the narrow Companion region",
        )
        assertTrue(
            bundle.html.contains("data-vex-aria-label=\"workspace.button.conversation-new\""),
            "icon-only New must keep its keyed accessible name when visible text is hidden",
        )
    }

    @Test
    fun companionSafetyAlertLetsTheHumanControlOneThirtyMinutePresentationWindow() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()

        assertTrue(
            bundle.html.contains(
                "data-vex-ref=\"${VexLifeWebP1.CompanionSafetyAlertNeedTime.identity.ref}\"",
            ) &&
                bundle.html.contains(
                    "data-vex-ref=\"${VexLifeWebP1.CompanionSafetyAlertGoodNow.identity.ref}\"",
                ),
            "the body alert should ask the human whether they need time or are good now",
        )
        assertFalse(
            bundle.html.contains(
                "data-vex-ref=\"element.vexlife-workspace.companion.conversation.companion-safety-alert.close\"",
            ),
            "the safety alert should not collapse the human response into a generic close control",
        )
        assertTrue(
            bundle.css.contains(
                ".companion-safety-alert-decisions .primary-button",
            ) &&
                bundle.css.contains(
                    "background: var(--accent-bg);",
                ),
            "I'm good now should remain the visually primary human response",
        )
        assertTrue(
            bundle.javascript.contains("const COMPANION_SAFETY_NEED_TIME_MILLIS =") &&
                bundle.javascript.contains("1800000;") &&
                bundle.javascript.contains("Date.now() + COMPANION_SAFETY_NEED_TIME_MILLIS") &&
                bundle.javascript.contains("showCompanionSafetyAlert(notice, true)"),
            "Need time should form one thirty-minute presentation lease and one later check-in",
        )
        assertTrue(
            bundle.javascript.contains("sessionStorage.setItem(") &&
                bundle.javascript.contains(VexLifeWebP1.CompanionSafetyPresentation.SessionStorageKey) &&
                bundle.javascript.contains("sessionStorage.removeItem(COMPANION_SAFETY_CADENCE_SESSION_KEY)"),
            "notice cadence may survive a browser refresh but must remain session-only",
        )
        assertTrue(
            bundle.javascript.contains("if (companionSafetyNeedTimeActive())") &&
                bundle.javascript.contains("companionSafetyCadence.notice = notice;"),
            "qualifying requests during Need time should refresh the support projection without repeating the modal",
        )
        assertTrue(
            bundle.javascript.contains("chooseCompanionSafetyGoodNow") &&
                bundle.javascript.contains("clearCompanionSafetyCadence();"),
            "I'm good now should clear only the presentation cadence so a later qualifying request can alert again",
        )
        assertTrue(
            bundle.javascript.contains("event.preventDefault();") &&
                bundle.javascript.contains("chooseCompanionSafetyNeedTime();"),
            "platform cancel should preserve the support doorway as Need time rather than silently claiming the person is good now",
        )
    }

    @Test
    fun vexContextKeepsFullPersonalFoundationDistinctFromUnavailableProductFoundation() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()

        assertTrue(
            bundle.html.contains("value=\"PERSONAL_FOUNDATION\"") &&
                bundle.javascript.contains("const currentProductFoundationText = () =>") &&
                bundle.javascript.contains("personalFoundationSeedText") &&
                bundle.javascript.contains("personalFoundationCarried"),
            "Vex Context should expose full personal Foundation authoring and render it as carried Foundation rather than missing Product source",
        )
        assertTrue(
            bundle.javascript.contains("vexlife-prod.context-profile/v3") &&
                bundle.javascript.contains("PERSONAL_FOUNDATION"),
            "the browser authoring path must emit the schema that owns full personal Foundation meaning",
        )
    }

    @Test
    fun personalFoundationImportUsesHumanFacingModeLabel() {
        val bundle =
            VexLifeWebP1RuntimeArtifacts
                .generate()

        assertTrue(
            bundle.javascript.contains(
                "FoundationMode.PERSONAL_FOUNDATION.name",
            ) ||
                (
                    bundle.javascript.contains("PERSONAL_FOUNDATION") &&
                        bundle.javascript.contains(
                            "workspace.label.context-profile-foundation-text",
                        )
                ),
            "personal Foundation import confirmation should resolve to the existing human-facing Foundation label instead of exposing a raw enum",
        )
    }


}
// [VXG RealForever]
