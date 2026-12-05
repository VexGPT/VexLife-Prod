package vexlife.web

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import vexlife.workspace.VexLifeWorkspaceBlueprint

class VexLifeWebP1Test {
    @Test
    fun p1ManifestsEveryCurrentBlueprintCoordinateWithTypedCapabilityBinding() {
        val manifested =
            VexLifeWebP1.Surface
                .coordinates()
                .map {
                    it.ref
                }
                .toSet()
        val blueprint =
            VexLifeWorkspaceBlueprint
                .elements
                .map {
                    it.ref
                }
                .toSet()

        assertEquals(
            158,
            blueprint.size,
        )

        // The language quick action only opens its panel; each choice in it binds its own setting.
        val coordinates = VexLifeWebP1.Surface.coordinates().associateBy { it.ref }
        assertEquals(
            VexLifeWorkspaceBlueprint.LanguagePanel.ref,
            (coordinates.getValue(VexLifeWorkspaceBlueprint.Language.ref).binding as VexWeb.Binding.LocalInteraction).target.ref,
        )
        assertEquals(
            VexLifeWebP1.Refs.ReplyLanguageCapability,
            (coordinates.getValue(VexLifeWorkspaceBlueprint.ReplyLanguageChoice.ref).binding as VexWeb.Binding.Capability).capabilityRef,
        )
        assertEquals(
            VexLifeWebP1.Refs.ScreenLanguageCapability,
            (coordinates.getValue(VexLifeWorkspaceBlueprint.ScreenLanguageChoice.ref).binding as VexWeb.Binding.Capability).capabilityRef,
        )

        assertEquals(
            VexLifeWorkspaceBlueprint.BrowserQuery.ref,
            coordinates.getValue(VexLifeWorkspaceBlueprint.BrowserQueryError.ref).containerRef,
            "Browser query validation belongs beneath the addressed query field",
        )

        assertEquals(
            VexLifeWebP1.Refs.AttachmentDraftCapability,
            (coordinates.getValue(VexLifeWorkspaceBlueprint.Attach.ref).binding as VexWeb.Binding.Capability).capabilityRef,
        )
        assertEquals(
            VexLifeWorkspaceBlueprint.ArchivesThreads.ref,
            coordinates.getValue(VexLifeWorkspaceBlueprint.ArchivesDeleteConversation.ref).containerRef,
            "Archive Delete remains a child of the Threads collection",
        )
        assertEquals(
            VexLifeWebP1.Refs.ConversationDeleteCapability,
            (coordinates.getValue(VexLifeWorkspaceBlueprint.ArchivesDeleteConversation.ref).binding as VexWeb.Binding.Capability).capabilityRef,
            "Archive Delete manifests the typed Conversation retirement doorway",
        )

        assertEquals(
            VexLifeWebP1.Refs.LocalSourcesCapability,
            (coordinates.getValue(VexLifeWorkspaceBlueprint.LocalSourcesAdd.ref).binding as VexWeb.Binding.Capability).capabilityRef,
        )

        for (
            ref in
                listOf(
                    VexLifeWorkspaceBlueprint.LocalSourceAllowChanges.ref,
                    VexLifeWorkspaceBlueprint.LocalSourceStopChanges.ref,
                )
        ) {
            assertEquals(
                VexLifeWebP1.Refs.WorkspaceEffectsCapability,
                (coordinates.getValue(ref).binding as VexWeb.Binding.Capability).capabilityRef,
                ref,
            )
        }


        for (
            ref in
                listOf(
                    VexLifeWorkspaceBlueprint.LocalSourceAllowChecks.ref,
                    VexLifeWorkspaceBlueprint.LocalSourceStopChecks.ref,
                )
        ) {
            assertEquals(
                VexLifeWebP1.Refs.WorkspaceChecksCapability,
                (coordinates.getValue(ref).binding as VexWeb.Binding.Capability).capabilityRef,
                ref,
            )
        }

        val profileCapabilities =
            mapOf(
                VexLifeWorkspaceBlueprint.VexContextProfileUse.ref to VexLifeWebP1.Refs.ContextProfileUseCapability,
                VexLifeWorkspaceBlueprint.VexContextProfileSave.ref to VexLifeWebP1.Refs.ContextProfileSaveCapability,
                VexLifeWorkspaceBlueprint.VexContextProfileSaveAs.ref to VexLifeWebP1.Refs.ContextProfileSaveAsCapability,
                VexLifeWorkspaceBlueprint.VexContextProfileRestore.ref to VexLifeWebP1.Refs.ContextProfileRestoreCapability,
                VexLifeWorkspaceBlueprint.VexContextProfileImport.ref to VexLifeWebP1.Refs.ContextProfileImportCapability,
            )
        profileCapabilities.forEach { (ref, capability) ->
            assertEquals(
                capability,
                (coordinates.getValue(ref).binding as VexWeb.Binding.Capability).capabilityRef,
                ref,
            )
        }
        assertEquals(
            VexWeb.Interaction.Change,
            coordinates
                .getValue(
                    VexLifeWorkspaceBlueprint.CompanionMode.ref,
                )
                .interactions
                .single(),
            "Companion mode is one typed presentation change",
        )
        assertEquals(
            VexWeb.Interaction.Change,
            coordinates
                .getValue(
                    VexLifeWorkspaceBlueprint.VexContextProcessRetention.ref,
                )
                .interactions
                .single(),
            "process retention is one typed presentation change",
        )

        assertEquals(
            VexLifeWorkspaceBlueprint.VexContext.ref,
            coordinates.getValue(VexLifeWorkspaceBlueprint.VexContextLabs.ref).containerRef,
            "Labs is a Vex Context sibling, not canonical prompt input",
        )
        assertEquals(
            VexLifeWorkspaceBlueprint.VexContext.ref,
            coordinates.getValue(VexLifeWorkspaceBlueprint.VexContextInput.ref).containerRef,
            "What Vex received remains a separate Vex Context sibling",
        )
        for (
            ref in
                listOf(
                    VexLifeWorkspaceBlueprint.VexContextLabsStatus.ref,
                    VexLifeWorkspaceBlueprint.VexContextLabsTest.ref,
                    VexLifeWorkspaceBlueprint.VexContextLabsSaveSupported.ref,
                    VexLifeWorkspaceBlueprint.VexContextLabsRestore.ref,
                    VexLifeWorkspaceBlueprint.VexContextLabsReload.ref,
                    VexLifeWorkspaceBlueprint.VexContextLabsClear.ref,
                    VexLifeWorkspaceBlueprint.VexContextLabsInputBudget.ref,
                    VexLifeWorkspaceBlueprint.VexContextLabsMemoryMode.ref,
                    VexLifeWorkspaceBlueprint.VexContextLabsMemoryBudget.ref,
                    VexLifeWorkspaceBlueprint.VexContextLabsNote.ref,
                    VexLifeWorkspaceBlueprint.VexContextLabsFields.ref,
                    VexLifeWorkspaceBlueprint.VexContextLabsLastRequest.ref,
                )
        ) {
            assertEquals(
                VexLifeWorkspaceBlueprint.VexContextLabs.ref,
                coordinates.getValue(ref).containerRef,
                ref,
            )
        }

        for (
            ref in
                listOf(
                    VexLifeWorkspaceBlueprint.VexContextInputFoundation.ref,
                    VexLifeWorkspaceBlueprint.VexContextInputMemory.ref,
                    VexLifeWorkspaceBlueprint.VexContextInputContinuity.ref,
                    VexLifeWorkspaceBlueprint.VexContextInputConversation.ref,
                    VexLifeWorkspaceBlueprint.VexContextInputBrowser.ref,
                    VexLifeWorkspaceBlueprint.VexContextInputRequest.ref,
                    VexLifeWorkspaceBlueprint.VexContextInputComponents.ref,
                )
        ) {
            assertEquals(
                VexLifeWorkspaceBlueprint.VexContextInput.ref,
                coordinates.getValue(ref).containerRef,
                ref,
            )
            assertEquals(
                VexWeb.Binding.None,
                coordinates.getValue(ref).binding,
                "$ref is read-only presentation, not a Control",
            )
        }
        assertTrue(
            manifested.containsAll(
                blueprint,
            ),
        )

        val vexSummon =
            VexLifeWebP1.Surface
                .coordinates()
                .single {
                    it.ref ==
                        VexLifeWorkspaceBlueprint.VexSummon.ref
                }
        assertTrue(
            VexWeb.Interaction.Activate in
                vexSummon.interactions,
        )
        val vexSummonBinding =
            vexSummon.binding as
                VexWeb.Binding.LocalInteraction
        assertEquals(
            VexLifeWebP1.Companion.identity.ref,
            vexSummonBinding.target.ref,
        )

        val visionQuickAccess =
            VexLifeWebP1.Surface
                .coordinates()
                .single {
                    it.ref ==
                        VexLifeWorkspaceBlueprint.VisionQuickAccess.ref
                }
        assertTrue(
            VexWeb.Interaction.Activate in
                visionQuickAccess.interactions,
        )
        val visionQuickAccessBinding =
            visionQuickAccess.binding as
                VexWeb.Binding.LocalInteraction
        assertEquals(
            VexLifeWebP1.Vision.identity.ref,
            visionQuickAccessBinding.target.ref,
        )

        val speechBinding =
            coordinates.getValue(VexLifeWorkspaceBlueprint.Speech.ref).binding as VexWeb.Binding.LocalInteraction
        assertEquals(VexLifeWorkspaceBlueprint.SpeechPanel.ref, speechBinding.target.ref)

        val themeBinding =
            coordinates.getValue(VexLifeWorkspaceBlueprint.Theme.ref).binding as VexWeb.Binding.PresentationAction
        assertEquals(VexLifeWebP1.Refs.ColorModeToggleAction, themeBinding.actionRef)

        val supportBinding =
            coordinates.getValue(VexLifeWorkspaceBlueprint.Support.ref).binding as VexWeb.Binding.ExternalNavigation
        assertEquals(VexLifeWebP1.Refs.SupportHref, supportBinding.href)

        val legalBinding =
            coordinates.getValue(VexLifeWorkspaceBlueprint.AboutLegalTrust.ref).binding as VexWeb.Binding.ExternalNavigation
        assertEquals(VexLifeWebP1.Refs.LegalTrustHref, legalBinding.href)
        assertEquals(
            VexLifeWorkspaceBlueprint.SettingsAboutLegal.ref,
            coordinates.getValue(VexLifeWorkspaceBlueprint.AboutLegalTrust.ref).containerRef,
        )

        val triggerBinding =
            coordinates.getValue(VexLifeWorkspaceBlueprint.QuickActionsTrigger.ref).binding as VexWeb.Binding.LocalInteraction
        assertEquals(VexLifeWorkspaceBlueprint.QuickActions.ref, triggerBinding.target.ref)

        for (panelRef in listOf(
            VexLifeWorkspaceBlueprint.SpeechPanel.ref,
            VexLifeWorkspaceBlueprint.LanguagePanel.ref,
            VexLifeWorkspaceBlueprint.ReleaseAlertsPanel.ref,
        )) {
            val panel = coordinates.getValue(panelRef)
            assertEquals(VexWeb.Placement.Overlay, panel.placement)
            assertEquals(VexWeb.Depth.Transient, panel.depth)
        }

        val speechActions =
            listOf(
                Triple(VexLifeWorkspaceBlueprint.SpeechEnabled.ref, VexLifeWebP1.Refs.SpeechEnabledToggleAction, VexWeb.Interaction.Activate),
                Triple(VexLifeWorkspaceBlueprint.SpeechVoice.ref, VexLifeWebP1.Refs.SpeechVoiceChangeAction, VexWeb.Interaction.Change),
                Triple(VexLifeWorkspaceBlueprint.SpeechReadThoughts.ref, VexLifeWebP1.Refs.SpeechReadThoughtsChangeAction, VexWeb.Interaction.Change),
                Triple(VexLifeWorkspaceBlueprint.SpeechRate.ref, VexLifeWebP1.Refs.SpeechRateChangeAction, VexWeb.Interaction.Change),
                Triple(VexLifeWorkspaceBlueprint.SpeechPrevious.ref, VexLifeWebP1.Refs.SpeechPreviousAction, VexWeb.Interaction.Activate),
                Triple(VexLifeWorkspaceBlueprint.SpeechPlayPause.ref, VexLifeWebP1.Refs.SpeechPlayPauseAction, VexWeb.Interaction.Activate),
                Triple(VexLifeWorkspaceBlueprint.SpeechStop.ref, VexLifeWebP1.Refs.SpeechStopAction, VexWeb.Interaction.Activate),
                Triple(VexLifeWorkspaceBlueprint.SpeechNext.ref, VexLifeWebP1.Refs.SpeechNextAction, VexWeb.Interaction.Activate),
                Triple(VexLifeWorkspaceBlueprint.SpeechChooseStart.ref, VexLifeWebP1.Refs.SpeechChooseStartAction, VexWeb.Interaction.Activate),
            )
        for ((ref, actionRef, interaction) in speechActions) {
            val coordinate = coordinates.getValue(ref)
            assertTrue(interaction in coordinate.interactions)
            assertEquals(actionRef, (coordinate.binding as VexWeb.Binding.LocalAction).actionRef)
            assertEquals(VexLifeWorkspaceBlueprint.SpeechPanel.ref, coordinate.sourceParentRef)
        }

        val releaseAlerts =
            VexLifeWebP1.Surface
                .coordinates()
                .single {
                    it.ref ==
                        VexLifeWorkspaceBlueprint.ReleaseAlerts.ref
                }
        assertTrue(
            VexWeb.Interaction.Activate in
                releaseAlerts.interactions,
        )
        val releaseAlertsBinding =
            releaseAlerts.binding as
                VexWeb.Binding.LocalInteraction
        assertEquals(
            VexLifeWebP1.ReleaseAlertsPanel.identity.ref,
            releaseAlertsBinding.target.ref,
        )

        val privateMode =
            VexLifeWebP1.Surface
                .coordinates()
                .single {
                    it.ref ==
                        VexLifeWorkspaceBlueprint.PrivateMode.ref
                }
        assertTrue(VexWeb.Interaction.Activate in privateMode.interactions)
        assertTrue(privateMode.binding is VexWeb.Binding.Capability)
        assertEquals(
            VexLifeWebP1.Refs.ConversationPrivateCapability,
            (privateMode.binding as VexWeb.Binding.Capability).capabilityRef,
        )
        assertEquals(VexLifeWebP1.Refs.CompanionHeader.value, privateMode.containerRef)

        val vision =
            VexLifeWebP1.Surface
                .coordinates()
                .single {
                    it.ref ==
                        VexLifeWorkspaceBlueprint.Vision.ref
                }
        assertTrue(
            VexWeb.Interaction.Activate in
                vision.interactions,
        )
        assertTrue(
            vision.binding is
                VexWeb.Binding.Capability,
        )
        assertEquals(
            VexLifeWebP1.Refs.VisionSelectedScopeCapability,
            (
                vision.binding as
                    VexWeb.Binding.Capability
            ).capabilityRef,
        )
        assertEquals(VexLifeWebP1.Refs.CompanionHeader.value, vision.containerRef)

        val viewSwitch =
            VexLifeWebP1.Surface
                .coordinates()
                .single {
                    it.ref ==
                        VexLifeWorkspaceBlueprint.CompanionViewSwitch.ref
                }
        assertTrue(
            VexWeb.Interaction.Activate in
                viewSwitch.interactions,
        )
        val viewSwitchBinding =
            viewSwitch.binding as
                VexWeb.Binding.LocalInteraction
        assertEquals(
            VexLifeWebP1.Settings.identity.ref,
            viewSwitchBinding.target.ref,
        )

        val contextShare =
            VexLifeWebP1.Surface
                .coordinates()
                .single {
                    it.ref ==
                        VexLifeWorkspaceBlueprint.ContextShare.ref
                }
        assertTrue(
            VexWeb.Interaction.Activate in
                contextShare.interactions,
        )
        val contextShareBinding =
            contextShare.binding as
                VexWeb.Binding.LocalInteraction
        assertEquals(
            VexLifeWebP1.ContextReceipt.identity.ref,
            contextShareBinding.target.ref,
        )

        val jumpLatest =
            VexLifeWebP1.Surface
                .coordinates()
                .single {
                    it.ref ==
                        VexLifeWorkspaceBlueprint.ConversationJumpLatest.ref
                }
        assertTrue(
            VexWeb.Interaction.Activate in
                jumpLatest.interactions,
        )
        val jumpLatestBinding =
            jumpLatest.binding as
                VexWeb.Binding.LocalInteraction
        assertEquals(
            VexLifeWebP1.ConversationTimeline.identity.ref,
            jumpLatestBinding.target.ref,
        )

        val artifacts =
            VexWebArtifacts.generate(
                VexLifeWebP1.Surface,
            )
        assertTrue(
            artifacts.html.contains(
                "data-vex-binding=\"local-interaction\"",
            ),
        )
        assertTrue(
            artifacts.semanticManifest.contains(
                "\"type\":\"LOCAL_INTERACTION\",\"target\":\"${VexLifeWebP1.ConversationTimeline.identity.ref}\"",
            ),
        )
        assertTrue(
            artifacts.semanticManifest.contains(
                "\"type\":\"LOCAL_ACTION\",\"actionRef\":\"${VexLifeWebP1.Refs.SpeechPlayPauseAction}\"",
            ),
        )
        assertTrue(
            artifacts.semanticManifest.contains(
                "\"type\":\"PRESENTATION_ACTION\",\"actionRef\":\"${VexLifeWebP1.Refs.ColorModeToggleAction}\"",
            ),
        )
        assertTrue(
            artifacts.semanticManifest.contains(
                "\"type\":\"EXTERNAL_NAVIGATION\",\"href\":\"${VexLifeWebP1.Refs.SupportHref}\"",
            ),
        )
        assertTrue(
            artifacts.semanticManifest.contains(
                "\"type\":\"EXTERNAL_NAVIGATION\",\"href\":\"${VexLifeWebP1.Refs.LegalTrustHref}\"",
            ),
        )
        val experienceHtml = VexLifeWebP1ExperienceMarkup.render()
        assertTrue(experienceHtml.contains("workspace.label.ai-companion-not-human"))
        assertTrue(experienceHtml.contains("workspace.heading.about-legal"))
        assertTrue(experienceHtml.contains(VexLifeWebP1.Refs.LegalTrustHref))

        val runtimeArtifacts =
            VexLifeWebP1RuntimeArtifacts.generate()
        assertTrue(runtimeArtifacts.javascript.contains("contextConversationCollapsedByEventRef"))
        assertTrue(runtimeArtifacts.javascript.contains("workspace.button.context-conversation-collapse"))
        assertTrue(runtimeArtifacts.javascript.contains("workspace.button.context-conversation-show"))
        assertTrue(runtimeArtifacts.javascript.contains("workspace.heading.context-change-reply-language-changed"))
        assertTrue(runtimeArtifacts.javascript.contains("workspace.description.context-component-person-arrival"))
        assertTrue(runtimeArtifacts.javascript.contains("workspace.description.context-component-person-arrival"))
        assertTrue(runtimeArtifacts.javascript.contains("providerRequestsByResponse"))
        assertTrue(runtimeArtifacts.javascript.contains("workspace.label.context-model-view-one"))
        assertTrue(runtimeArtifacts.javascript.contains("workspace.description.context-model-view-final-hash"))
        assertTrue(runtimeArtifacts.javascript.contains("workspace.description.context-model-view-session"))
        assertTrue(runtimeArtifacts.javascript.contains("memory-current-accepted-semantic"))
        assertTrue(runtimeArtifacts.javascript.contains("workspace.description.context-memory-evidence"))
        assertTrue(runtimeArtifacts.javascript.contains("workspace.status.context-held-completed-turn"))

        val voiceInput =
            VexLifeWebP1.Surface
                .coordinates()
                .single {
                    it.ref ==
                        VexLifeWorkspaceBlueprint.VoiceInput.ref
                }
        assertTrue(
            VexWeb.Interaction.Activate in
                voiceInput.interactions,
        )
        val voiceInputBinding =
            voiceInput.binding as
                VexWeb.Binding.LocalInteraction
        assertEquals(
            VexLifeWebP1.Composer.identity.ref,
            voiceInputBinding.target.ref,
        )

        val send =
            VexLifeWebP1.Surface
                .coordinates()
                .single {
                    it.ref ==
                        VexLifeWorkspaceBlueprint.Send.ref
                }

        assertTrue(
            send.binding is
                VexWeb.Binding.Capability,
        )
        assertEquals(
            VexLifeWebP1.Refs.ConversationSendCapability,
            (
                send.binding as
                    VexWeb.Binding.Capability
            ).capabilityRef,
        )

        val stop =
            VexLifeWebP1.Surface
                .coordinates()
                .single {
                    it.ref ==
                        VexLifeWorkspaceBlueprint.Stop.ref
                }
        assertTrue(
            VexWeb.Interaction.Activate in
                stop.interactions,
        )
        assertTrue(
            stop.binding is
                VexWeb.Binding.Capability,
        )
        assertEquals(
            VexLifeWebP1.Refs.ConversationCancelCapability,
            (
                stop.binding as
                    VexWeb.Binding.Capability
            ).capabilityRef,
        )

        assertTrue(
            artifacts.semanticManifest.contains(
                "\"type\":\"CAPABILITY\",\"capabilityRef\":\"conversation.send\"",
            ),
        )
        assertTrue(
            artifacts.semanticManifest.contains(
                "\"type\":\"CAPABILITY\",\"capabilityRef\":\"vision.selected-scope\"",
            ),
        )
    }

    @Test
    fun companionCompositionMakesHeadingContentFeedAndContextBoundariesSourceVisible() {
        val coordinates =
            VexLifeWebP1.Surface
                .coordinates()
                .associateBy {
                    it.ref
                }

        assertEquals(
            VexLifeWebP1.Companion.identity.ref,
            coordinates
                .getValue(
                    VexLifeWebP1.Refs.CompanionHeader.value,
                )
                .containerRef,
        )
        assertEquals(
            VexLifeWebP1.Companion.identity.ref,
            coordinates
                .getValue(
                    VexLifeWebP1.Refs.CompanionContent.value,
                )
                .containerRef,
        )
        assertEquals(
            VexLifeWebP1.Refs.CompanionContent.value,
            coordinates
                .getValue(
                    VexLifeWebP1.Conversation.identity.ref,
                )
                .containerRef,
        )
        assertEquals(
            VexLifeWebP1.Refs.CompanionContent.value,
            coordinates
                .getValue(
                    VexLifeWebP1.Settings.identity.ref,
                )
                .containerRef,
        )
        assertEquals(
            VexLifeWebP1.Composer.identity.ref,
            coordinates
                .getValue(
                    VexLifeWebP1.ContextReceipt.identity.ref,
                )
                .containerRef,
        )
        assertEquals(
            VexLifeWebP1.Composer.identity.ref,
            coordinates
                .getValue(
                    VexLifeWebP1.ContextShare.identity.ref,
                )
                .containerRef,
        )
        assertEquals(
            VexLifeWebP1.Composer.identity.ref,
            coordinates
                .getValue(
                    VexLifeWebP1.VoiceInput.identity.ref,
                )
                .containerRef,
        )
        assertEquals(
            VexLifeWebP1.SettingsContext.identity.ref,
            coordinates
                .getValue(
                    VexLifeWebP1.ContextWindow.identity.ref,
                )
                .containerRef,
        )
    }

    @Test
    fun p1RestoresPeerBrowserAndCompanionRegionsAroundOneSeam() {
        val regions =
            VexLifeWebP1.Surface
                .spatialRegions()

        assertEquals(
            setOf(
                VexLifeWebP1.Refs.HeaderRegion.value,
                VexLifeWebP1.Refs.BodyRegion.value,
                VexLifeWebP1.Refs.BrowserRegion.value,
                VexLifeWebP1.Refs.CompanionRegion.value,
            ),
            regions
                .map {
                    it.ref
                }
                .toSet(),
        )

        val artifacts =
            VexWebArtifacts.generate(
                VexLifeWebP1.Surface,
            )

        assertTrue(
            artifacts.css.contains(
                "[data-vex-ref=\"${VexLifeWebP1.Refs.HeaderRegion.value}\"]{left:0%;top:0%;width:100%;height:8.333333%;}",
            ),
        )
        assertTrue(
            artifacts.css.contains(
                "[data-vex-ref=\"${VexLifeWebP1.Refs.BodyRegion.value}\"]{left:0%;top:8.333333%;width:100%;height:91.666666%;}",
            ),
        )
        assertTrue(
            artifacts.css.contains(
                "[data-vex-ref=\"${VexLifeWebP1.Refs.BrowserRegion.value}\"]{left:0%;top:0%;width:50%;height:100%;}",
            ),
        )
        assertTrue(
            artifacts.css.contains(
                "[data-vex-ref=\"${VexLifeWebP1.Refs.CompanionRegion.value}\"]{left:50%;top:0%;width:50%;height:100%;}",
            ),
        )
        assertTrue(
            artifacts.semanticManifest.contains(
                "\"ref\":\"${VexLifeWebP1.Refs.BodyRegion.value}\",\"startBoundary\":\"FRAME_START\",\"endBoundary\":\"FRAME_END\",\"topBoundary\":\"SEAM:${VexLifeWebP1.Refs.HeaderBodySeam.value}\",\"bottomBoundary\":\"FRAME_BOTTOM\",\"start\":{\"numerator\":0,\"denominator\":1,\"percent\":\"0%\"},\"end\":{\"numerator\":1,\"denominator\":1,\"percent\":\"100%\"},\"top\":{\"numerator\":1,\"denominator\":12,\"percent\":\"8.333333%\"},\"bottom\":{\"numerator\":1,\"denominator\":1,\"percent\":\"100%\"}",
            ),
        )
        assertTrue(
            artifacts.semanticManifest.contains(
                "\"ref\":\"${VexLifeWebP1.Refs.BrowserRegion.value}\",\"startBoundary\":\"FRAME_START\",\"endBoundary\":\"SEAM:${VexLifeWebP1.Refs.BrowserCompanionSeam.value}\"",
            ),
        )
        assertTrue(
            artifacts.semanticManifest.contains(
                "\"ref\":\"${VexLifeWebP1.Refs.CompanionRegion.value}\",\"nodeKind\":\"REGION\",\"blueprintKind\":null,\"sourceParentRef\":null,\"containerRef\":\"${VexLifeWebP1.Refs.BodyFrame.value}\",\"placement\":\"FillAvailable\",\"depth\":\"Content\"",
            ),
        )
    }

    @Test
    fun processProjectionUsesExistingSendFactsInsteadOfProviderStages() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        assertTrue(
            javascript.contains(
                "liveProcessEntries: []",
            ),
        )
        assertTrue(
            javascript.contains(
                "processEntriesByResponse: new Map()",
            ),
        )
        assertTrue(
            javascript.contains(
                "appendProcessReasoning(event.delta);",
            ),
        )
        assertTrue(
            javascript.contains(
                "projectProcessReach(use);",
            ),
        )
        assertTrue(
            javascript.contains(
                "const completedProcess =",
            ) &&
                javascript.contains(
                    "state.processEntriesByResponse.set(responseKey, completedProcess)",
                ),
            "completed presentation must attach the process snapshot selected before transient live state is cleared",
        )
        assertTrue(
            javascript.contains(
                "label.textContent = workspaceText(expanded ? 'workspace.button.process-hide' : 'workspace.button.process-view');",
            ),
        )
        assertFalse(
            javascript.contains(
                "providerStageIndex",
            ),
            "the browser must project meaningful consequences rather than expose provider invocation numbering",
        )
        assertFalse(
            javascript.contains(
                "providerModelRef",
            ),
            "model identity remains diagnostics/runtime truth rather than primary process UX",
        )
    }

    @Test
    fun ambiguousStreamEndingReconcilesExactSendBeforeShowingUnresolved() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        val reconciliation =
            javascript.indexOf(
                "await reconcileSendOutcome(pending)",
            )
        val unresolved =
            javascript.indexOf(
                "setCompanionStatus('Unavailable', workspaceText('workspace.status.companion-send-unresolved'), '')",
            )

        assertTrue(
            javascript.contains(
                "headers: { accept: 'application/json', 'content-type': 'application/json' }",
            ),
        )
        val reconciliationCompletion =
            javascript
                .substringAfter(
                    "const reconciled = await reconcileSendOutcome(pending);",
                )
                .substringBefore(
                    "return;",
                )
        assertTrue(
            javascript.contains(
                "const interruptedProcess = snapshotLiveProcess()",
            ) &&
                reconciliationCompletion.contains(
                    "await completeCanonicalSend(",
                ) &&
                reconciliationCompletion.contains(
                    "reconciled,",
                ) &&
                reconciliationCompletion.contains(
                    "interruptedProcess,",
                ) &&
                reconciliationCompletion.contains(
                    "sendConversationKey",
                ),
            "ambiguous stream reconciliation must carry forward both the process the human already observed and the exact Conversation identity that admitted the Send",
        )
        assertTrue(
            reconciliation >=
                0,
        )
        assertTrue(
            unresolved >
                reconciliation,
        )
    }

    @Test
    fun ambiguousConversationRetirementReconcilesTheSameProductIdentityBeforeFailure() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        val unresolvedClassification =
            javascript.indexOf(
                "const outcomeUnresolved =",
            )
        val failureNotice =
            javascript.indexOf(
                "workspace.status.conversation-delete-failed",
                unresolvedClassification,
            )

        assertTrue(
            javascript.contains(
                "applyConversationRetirementControl = async (address, retirementRef, reconciliationAttempt = 0)",
            ),
        )
        assertTrue(
            javascript.contains(
                "code === 'CONVERSATION_RETIREMENT_NOT_LAWFUL_NOW'",
            ) &&
                javascript.contains(
                    "code === 'CONVERSATION_RETIREMENT_CANCELLED'",
                ),
            "recovery-safe Product outcomes stay unresolved instead of becoming browser-authored failure",
        )
        assertTrue(
            javascript.contains(
                "current.retirementRef !== pending.retirementRef",
            ) &&
                javascript.contains(
                    "void applyConversationRetirementControl(",
                ) &&
                javascript.contains(
                    "current.retirementRef,",
                ) &&
                javascript.contains(
                    "reconciliationAttempt === 0",
                ),
            "automatic reconciliation must preserve the exact Product retirement identity and remain bounded",
        )
        assertTrue(
            javascript.contains(
                "protocolFailure.vexRetirementProtocolFailure = true",
            ) &&
                javascript.contains(
                    "const protocolFailure =",
                ) &&
                javascript.contains(
                    "!protocolFailure &&",
                ) &&
                javascript.contains(
                    "const terminalProductOutcome =",
                ) &&
                javascript.contains(
                    "Boolean(code) &&",
                ) &&
                javascript.contains(
                    "if (protocolFailure || terminalProductOutcome)",
                ),
            "protocol contradictions and explicit terminal Product outcomes must clear stale Delete-pending presentation instead of entering ambiguity reconciliation",
        )
        assertTrue(
            unresolvedClassification >=
                0,
        )
        assertTrue(
            failureNotice >
                unresolvedClassification,
            "ambiguous/recovery-safe classification must occur before any Delete-failed presentation",
        )
    }


    @Test
    fun conversationNavigationUsesProjectionConvergenceRelayAndRetriesTheExactControlOnce() {
        val javascript =
            VexLifeWebP1RuntimeArtifacts
                .generate()
                .javascript

        assertTrue(
            javascript.contains(
                "const createProjectionConvergenceRelay =",
            ) &&
                javascript.contains(
                    "const conversationNavigationConvergenceRelay =",
                ) &&
                javascript.contains(
                    "relay.vexlife.web.conversation-navigation-projection",
                ) &&
                javascript.contains(
                    "selection:",
                ) &&
                javascript.contains(
                    "const conversationTitleDimensionRef =",
                ) &&
                javascript.contains(
                    "'title:' + conversationAddressKey(threadRef, channelRef)",
                ) &&
                javascript.contains(
                    "conversationNavigationDimensions(state.conversationNavigation)",
                ) &&
                javascript.contains(
                    "const conversationHistoricalReachDimensionRef =",
                ) &&
                javascript.contains(
                    "'historical-reach:' + String(threadRef ?? '')",
                ),
            "Conversation Navigation currentness must be one explicit Relay-shaped relationship with bounded selection, Title and Historical Reach dimensions",
        )
        assertTrue(
            javascript.contains(
                "const observeConversationNavigation = async",
            ) &&
                javascript.contains(
                    "conversationNavigationConvergenceRelay.observe(",
                ) &&
                javascript.contains(
                    "'PRODUCT_GET'",
                ),
            "Product GET re-observation must enter the Navigation projection Convergence Relay",
        )
        assertTrue(
            javascript.contains(
                "conversationNavigationConvergenceRelay.acceptCurrent(",
            ) &&
                javascript.contains(
                    "'NAVIGATION_CONTROL_RESPONSE'",
                ) &&
                javascript.contains(
                    "'TITLE_CONTROL_RESPONSE'",
                ) &&
                javascript.contains(
                    "'RETIREMENT_CONTROL_RESPONSE'",
                ) &&
                javascript.contains(
                    "'HISTORICAL_REACH_CONTROL_RESPONSE'",
                ),
            "authoritative Product responses that already carry Navigation truth must admit that truth through the same Relay",
        )
        assertTrue(
            javascript.contains(
                "code === 'CONVERSATION_NAVIGATION_NOT_LAWFUL_NOW'",
            ) &&
                javascript.contains(
                    "const navigationObservation =",
                ) &&
                javascript.contains(
                    "await observeConversationNavigation(false)",
                ) &&
                javascript.contains(
                    "navigationObservation.state === 'UNAVAILABLE'",
                ) &&
                javascript.contains(
                    "navigationObservation.changedDimensions.includes('selection')",
                ),
            "Navigation ambiguity must consume the Relay's selected-coordinate dimension instead of treating every Navigation projection change as selection movement",
        )
        assertFalse(
            javascript.contains(
                "let selectedConversationChanged = false;",
            ) ||
                javascript.contains(
                    "await loadConversationNavigation(false).catch(() => {})",
                ),
            "old local currentness folklore must not remain beside the Convergence Relay",
        )
        assertTrue(
            javascript.contains(
                "reconciliationAttempt === 0",
            ) &&
                javascript.contains(
                    "return applyConversationNavigationControl(",
                ) &&
                javascript.contains(
                    "body,",
                ) &&
                javascript.contains(
                    "1",
                ),
            "Navigation reconciliation must re-drive the exact same control at most once",
        )
        assertTrue(
            javascript.contains(
                "reconciliationPriorStatus ?? companionStatusSnapshot()",
            ) &&
                javascript.contains(
                    "priorCompanionStatus",
                ) &&
                javascript.contains(
                    "reconciliationProjectionUnavailable = false",
                ),
            "the bounded retry must carry presentation currentness without making presentation the Product owner",
        )
        assertTrue(
            javascript.contains(
                "await Promise.allSettled([",
            ) &&
                javascript.contains(
                    "const projectionFailure =",
                ) &&
                javascript.contains(
                    "if (projectionFailure) throw projectionFailure.reason",
                ),
            "selected Conversation projections must settle and render before downstream refresh failure is surfaced",
        )
        assertTrue(
            javascript.indexOf(
                "navigationCompleted = true;",
            ) <
                javascript.indexOf(
                    "await refreshSelectedConversation();",
                ) &&
                javascript.contains(
                    "let projectionRefreshFailed = false;",
                ) &&
                javascript.contains(
                    "!projectionRefreshFailed",
                ),
            "a successful Product Navigation effect must become complete before projection refresh and must not replay because that refresh failed",
        )
        val navigationEventApplication =
            javascript
                .substringAfter(
                    "const applyConversationNavigationEventProjection = (projection) => {",
                )
                .substringBefore(
                    "const observeConversationNavigation = async",
                )
        assertTrue(
            navigationEventApplication.contains(
                "applyConversationNavigationProjection(",
            ) &&
                navigationEventApplication.contains(
                    "observation.changedDimensions.includes('selection') &&",
                ) &&
                navigationEventApplication.contains(
                    "void refreshSelectedConversation().catch(() => {});",
                ),
            "owner-event transcript refresh must consume the Relay's selected-coordinate dimension instead of relying on timer rediscovery",
        )
        assertTrue(
            javascript.contains(
                "const titleDimensionRef =",
            ) &&
                javascript.contains(
                    "const expectedTitle =",
                ) &&
                javascript.contains(
                    "navigationObservation.observedDimensions?.[titleDimensionRef] ===",
                ) &&
                javascript.contains(
                    "expectedTitle",
                ) &&
                javascript.contains(
                    "const code = String(error?.vexResponse?.code ?? '');",
                ),
            "ambiguous Title transport must reconcile from the exact Product-observed title dimension rather than a request-success flag",
        )
        assertTrue(
            javascript.contains(
                "const reachDimensionRef =",
            ) &&
                javascript.contains(
                    "const expectedReach = String(Boolean(allowed));",
                ) &&
                javascript.contains(
                    "navigationObservation.observedDimensions?.[reachDimensionRef] ===",
                ) &&
                javascript.contains(
                    "expectedReach",
                ),
            "ambiguous Historical Reach transport must reconcile from the exact Product-observed reach dimension rather than a request-success flag",
        )
    }


}

// [VXG RealForever]
