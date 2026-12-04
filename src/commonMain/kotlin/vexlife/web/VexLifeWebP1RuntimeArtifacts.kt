package vexlife.web

import vexlife.artifact.VexLifeLocalArtifact
import vexlife.attachment.VexLifeAttachmentDraftFamily
import vexlife.browser.VexLifeProdBrowserContract
import vexlife.companion.DirectPersonalCompanionExperienceEdge
import vexlife.companion.DirectPersonalCompanionExperienceRef
import vexlife.context.VexLifeContextProfile
import vexlife.continuity.VexLifePrivateModeFamily
import vexlife.diagnostics.VexLifeDiagnosticsFamily
import vexlife.localasr.VexLifeLocalAsrModelsFamily
import vexlife.model.VexLifeModelsFamily
import vexlife.partner.VexLifePartnerProviderCatalog
import vexlife.release.VexLifeReleaseInboxFamily
import vexlife.sources.VexLifeLocalSourcesFamily
import vexlife.workspace.VexLifeWorkspaceEffectsFamily
import vexlife.workspace.VexLifeWorkspaceChecksFamily
import vexlife.workspace.VexLifeWorkspaceRunsFamily
import vexlife.person.VexLifePersonSettings
import vexlife.conversation.VexLifeConversationHistoricalReachFamily
import vexlife.conversation.VexLifeConversationNavigationFamily
import vexlife.conversation.VexLifeConversationRetirementFamily
import vexlife.conversation.VexLifeConversationTitleFamily
import vexlife.conversation.VexLifeConversationTurnFamily
import vexlife.service.VexLifeProdServiceContract
import vexlife.voiceinput.VexLifeVoiceInputFamily
import vexlife.workspace.VexLifeSourceTemplate
import vexlife.workspace.VexLifeWorkspaceApp

/**
 * Current VexLife-Prod sequencing beneath the canonical A003 presentation contract.
 *
 * Presentation contract:
 * - ordinary Enter sends;
 * - Shift+Enter inserts a newline;
 * - the human turn appears immediately as in-flight presentation state;
 * - durable Conversation remains authoritative and replaces the in-flight projection on commit;
 * - browser Context inclusion is explicit;
 * - current Send idempotency / Memory / working-continuity / runtime owners remain untouched.
 */
@DirectPersonalCompanionExperienceRef(
    DirectPersonalCompanionExperienceEdge.OPEN_RESTORES_SELECTED_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.READY_OPEN_ARCHIVES,
    DirectPersonalCompanionExperienceEdge.STOPPED_OPEN_ARCHIVES,
    DirectPersonalCompanionExperienceEdge.ARCHIVES_RETURN_READY,
    DirectPersonalCompanionExperienceEdge.ARCHIVES_RETURN_STOPPED,
    DirectPersonalCompanionExperienceEdge.ARCHIVES_SELECT_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.READY_SELECT_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.STOPPED_SELECT_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.READY_START_FRESH_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.STOPPED_START_FRESH_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.READY_SEND_NEW_MESSAGE,
    DirectPersonalCompanionExperienceEdge.STOPPED_SEND_NEW_MESSAGE,
    DirectPersonalCompanionExperienceEdge.ACTIVE_STOP_REQUESTED,
    DirectPersonalCompanionExperienceEdge.ACTIVE_COMPLETES,
    DirectPersonalCompanionExperienceEdge.ACTIVE_STOP_ARRIVES_AFTER_COMPLETION,
    DirectPersonalCompanionExperienceEdge.CANCELLATION_WINS,
    DirectPersonalCompanionExperienceEdge.COMPLETION_WINS_AFTER_STOP,
    DirectPersonalCompanionExperienceEdge.DRAINING_SETTLES,
    DirectPersonalCompanionExperienceEdge.DRAINING_STALLS,
    DirectPersonalCompanionExperienceEdge.RECONCILE_EXACT_TURN,
    DirectPersonalCompanionExperienceEdge.READY_RETIRE_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.STOPPED_RETIRE_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.ARCHIVES_RETIRE_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.RETIREMENT_CONVERGES,
)
object VexLifeWebP1RuntimeArtifacts {
    fun generate(
        presentationSourceSha: String? = null,
    ): VexWebArtifacts.Bundle {
        val semantic =
            VexWebArtifacts.generate(
                VexLifeWebP1.Surface,
            )

        return semantic.copy(
            html =
                VexLifeWebP1ExperienceMarkup.render(),
            css =
                VexLifeWebP1ExperienceStyle.render(),
            javascript =
                runtimeJavascript(
                    presentationSourceSha,
                ).trimIndent() +
                    "\n",
        )
    }

    private fun runtimeJavascript(
        presentationSourceSha: String?,
    ): String {
        val browserCompanionSeam =
            VexLifeWebP1.BodyFrame.seams
                .filterIsInstance<VexWeb.Seam.Vertical>()
                .single {
                    it.ref ==
                        VexLifeWebP1.Refs.BrowserCompanionSeam
                }
        val allocation =
            browserCompanionSeam.allocation as
                VexWeb.Parameter.Allocation.Ratio
        val authoredBrowserShare =
            allocation.beforeParts.toDouble() /
                allocation.totalParts.toDouble()
        fun jsList(
            values: List<String>,
        ): String =
            values.joinToString(
                separator = ",",
                prefix = "[",
                postfix = "]",
            ) {
                jsString(
                    it,
                )
            }

        val humanPageSchemes =
            jsList(
                VexLifeProdBrowserContract.HumanPageSchemes,
            )
        val rejectedHumanPageHosts =
            jsList(
                VexLifeProdBrowserContract.RejectedHumanPageHosts,
            )
        val admittedHosts =
            jsList(
                VexLifeProdBrowserContract.AdmittedHosts,
            )
        val workspaceApps = jsList(VexLifeWorkspaceApp.entries.map { it.key })
        val sourceTemplateScopes = jsList(VexLifeSourceTemplate.Members.map { it.scope })
        val sourceTemplateHome = jsString(VexLifeSourceTemplate.Members.first().home)
        val partnerProviders =
            VexLifePartnerProviderCatalog
                .definitions()
                .joinToString(
                    separator = ",",
                    prefix = "[",
                    postfix = "]",
                ) {
                    provider ->
                    val label =
                        when (
                            provider.providerRef
                        ) {
                            VexLifePartnerProviderCatalog.OpenAiRef ->
                                "OpenAI"

                            VexLifePartnerProviderCatalog.AnthropicRef ->
                                "Anthropic"

                            VexLifePartnerProviderCatalog.KimiInternationalRef ->
                                "Kimi Open Platform"

                            else ->
                                error(
                                    "Partner provider display label is not source-owned",
                                )
                        }
                    "Object.freeze({providerRef:" +
                        jsString(
                            provider.providerRef,
                        ) +
                        ",label:" +
                        jsString(
                            label,
                        ) +
                        ",workspaceOptional:" +
                        (
                            provider.accountScopeSelection ==
                                VexLifePartnerProviderCatalog.AccountScopeSelection.WORKSPACE_ID_IF_CREDENTIAL_NOT_SCOPED
                        ) +
                        "})"
                }

        fun jsNullable(value: String?): String = value?.let(::jsString) ?: "null"

        fun voiceDisplay(state: VexLifeVoiceInputFamily.State): String {
            val display = VexLifeVoiceInputFamily.displayStateFor(state)
            return buildString {
                append("Object.freeze({statusKey:")
                append(jsString(display.status.key))
                append(",primaryControlRef:")
                append(jsNullable(display.primaryControlRef))
                append(",primaryLabelKey:")
                append(jsNullable(display.primaryLabel?.key))
                append(",active:")
                append(display.active)
                append(",attention:")
                append(jsString(display.attention.name))
                append("})")
            }
        }

        val voiceStateDisplays =
            listOf(
                VexLifeVoiceInputFamily.StateReady to
                    voiceDisplay(VexLifeVoiceInputFamily.Ready),
                VexLifeVoiceInputFamily.StateRequestingMicrophone to
                    voiceDisplay(VexLifeVoiceInputFamily.RequestingMicrophone),
                VexLifeVoiceInputFamily.StateListening to
                    voiceDisplay(VexLifeVoiceInputFamily.Listening),
                VexLifeVoiceInputFamily.StateStopping to
                    voiceDisplay(VexLifeVoiceInputFamily.Stopping),
            ).joinToString(separator = ",", prefix = "{", postfix = "}") { (stateRef, display) ->
                jsString(stateRef) + ":" + display
            }
        val voiceHoldDisplays =
            VexLifeVoiceInputFamily.HoldReason.entries.joinToString(
                separator = ",",
                prefix = "{",
                postfix = "}",
            ) {
                jsString(it.reasonRef) + ":" +
                    voiceDisplay(VexLifeVoiceInputFamily.Held(it))
            }
        val voiceFailureDisplays =
            VexLifeVoiceInputFamily.FailureReason.entries.joinToString(
                separator = ",",
                prefix = "{",
                postfix = "}",
            ) {
                jsString(it.reasonRef) + ":" +
                    voiceDisplay(VexLifeVoiceInputFamily.Failed(it))
            }

        fun voiceSemanticState(
            state: VexLifeVoiceInputFamily.State?,
        ): String {
            if (state == null) return "null"
            val holdReason =
                (state as? VexLifeVoiceInputFamily.Held)
                    ?.reason
                    ?.reasonRef
            val failureReason =
                (state as? VexLifeVoiceInputFamily.Failed)
                    ?.reason
                    ?.reasonRef
            return buildString {
                append("Object.freeze({stateRef:")
                append(jsString(state.stateRef))
                append(",holdReasonRef:")
                append(jsNullable(holdReason))
                append(",failureReasonRef:")
                append(jsNullable(failureReason))
                append("})")
            }
        }

        fun voiceAct(
            state: VexLifeVoiceInputFamily.State,
            control: VexLifeVoiceInputFamily.Control,
        ): String {
            val act =
                VexLifeVoiceInputFamily.resolve(
                    currentState = state,
                    control = control,
                )
                    ?: return "null"
            return buildString {
                append("Object.freeze({admittedState:")
                append(voiceSemanticState(act.admittedState))
                append(",effectRef:")
                append(jsNullable(act.effect?.effectRef))
                append("})")
            }
        }

        val voiceExampleStates =
            listOf(
                VexLifeVoiceInputFamily.Ready,
                VexLifeVoiceInputFamily.RequestingMicrophone,
                VexLifeVoiceInputFamily.Listening,
                VexLifeVoiceInputFamily.Stopping,
                VexLifeVoiceInputFamily.Held(
                    VexLifeVoiceInputFamily.HoldReason.LocalRecognitionUnavailable
                ),
                VexLifeVoiceInputFamily.Failed(
                    VexLifeVoiceInputFamily.FailureReason.Unknown,
                ),
            )
        val voiceActByState =
            voiceExampleStates.joinToString(
                separator = ",",
                prefix = "{",
                postfix = "}",
            ) { state ->
                jsString(state.stateRef) +
                    ":Object.freeze({" +
                    jsString(VexLifeVoiceInputFamily.ControlStart) +
                    ":" +
                    voiceAct(state, VexLifeVoiceInputFamily.Start) +
                    "," +
                    jsString(VexLifeVoiceInputFamily.ControlStop) +
                    ":" +
                    voiceAct(state, VexLifeVoiceInputFamily.Stop) +
                    "})"
            }

        val voiceCapabilityStateByFacts =
            buildList {
                for (localRecognition in listOf(false, true)) {
                    for (microphoneApi in listOf(false, true)) {
                        for (audioFeedback in listOf(false, true)) {
                            val key =
                                listOf(
                                    localRecognition,
                                    microphoneApi,
                                    audioFeedback,
                                )
                                    .joinToString(":") {
                                        if (it) "1" else "0"
                                    }
                            add(
                                jsString(key) +
                                    ":" +
                                    voiceSemanticState(
                                        VexLifeVoiceInputFamily.observeCapability(
                                            localRecognitionAvailable = localRecognition,
                                            microphoneApiAvailable = microphoneApi,
                                            audioFeedbackAvailable = audioFeedback,
                                        )
                                    )
                            )
                        }
                    }
                }
            }
                .joinToString(
                    separator = ",",
                    prefix = "{",
                    postfix = "}",
                )

        val voiceFailureStateByReason =
            VexLifeVoiceInputFamily.FailureReason.entries.joinToString(
                separator = ",",
                prefix = "{",
                postfix = "}",
            ) { reason ->
                jsString(reason.reasonRef) +
                    ":" +
                    voiceSemanticState(
                        VexLifeVoiceInputFamily.observeFailure(
                            reason,
                        )
                    )
            }

        val voiceRecognitionStartedState =
            voiceSemanticState(
                VexLifeVoiceInputFamily.observeRecognitionStarted()
            )
        val projectionConvergenceRuntime =
            VexWebProjectionConvergenceRelay
                .runtimeJavascript()
                .prependIndent(
                    "              ",
                )

        return """
            // Generated VexLife-Prod A003-faithful presentation over current New-Beginnings owners.
            (() => {
              const root = document.getElementById('workspace');
              if (!root) return;

${projectionConvergenceRuntime}

              const service = Object.freeze({
                presentationSourceSha: ${jsNullable(presentationSourceSha)},
                presentationSourceHeader: ${jsString(VexLifeProdServiceContract.PresentationSourceHeader)},
                stalePresentationCode: ${jsString(VexLifeProdServiceContract.StalePresentationCode)},
                sourceCurrentnessPath: ${jsString(VexLifeProdServiceContract.SourceCurrentnessPath)},
                currentStatePath: ${jsString(VexLifeProdServiceContract.CurrentStatePath)},
                conversationPath: ${jsString(VexLifeProdServiceContract.ConversationPath)},
                conversationEventsPath: ${jsString(VexLifeProdServiceContract.ConversationEventsPath)},
                conversationWindowPath: ${jsString(VexLifeProdServiceContract.ConversationWindowPath)},
                conversationWindowTurnLimitHeader: ${jsString(VexLifeProdServiceContract.ConversationWindowTurnLimitHeader)},
                conversationWindowBeforeHeadSha256Header: ${jsString(VexLifeProdServiceContract.ConversationWindowBeforeHeadSha256Header)},
                conversationWindowBeforeTurnRefHeader: ${jsString(VexLifeProdServiceContract.ConversationWindowBeforeTurnRefHeader)},
                conversationWindowBeforeResponseSequenceHeader: ${jsString(VexLifeProdServiceContract.ConversationWindowBeforeResponseSequenceHeader)},
                conversationNavigationPath: ${jsString(VexLifeProdServiceContract.ConversationNavigationPath)},
                conversationNavigationEventsPath: ${jsString(VexLifeProdServiceContract.ConversationNavigationEventsPath)},
                conversationNavigationControlPath: ${jsString(VexLifeProdServiceContract.ConversationNavigationControlPath)},
                conversationTitleControlPath: ${jsString(VexLifeProdServiceContract.ConversationTitleControlPath)},
                conversationRetirementControlPath: ${jsString(VexLifeProdServiceContract.ConversationRetirementControlPath)},
                conversationHistoricalReachControlPath: ${jsString(VexLifeProdServiceContract.ConversationHistoricalReachControlPath)},
                conversationResourceMetadataPath: ${jsString(VexLifeProdServiceContract.ConversationResourceMetadataPath)},
                conversationResourceContentPath: ${jsString(VexLifeProdServiceContract.ConversationResourceContentPath)},
                conversationResourceEventRefHeader: ${jsString(VexLifeProdServiceContract.ConversationResourceEventRefHeader)},
                conversationResourceEventHashHeader: ${jsString(VexLifeProdServiceContract.ConversationResourceEventHashHeader)},
                conversationResourceSequenceHeader: ${jsString(VexLifeProdServiceContract.ConversationResourceSequenceHeader)},
                conversationResourceRefHeader: ${jsString(VexLifeProdServiceContract.ConversationResourceRefHeader)},
                conversationTurnPath: ${jsString(VexLifeProdServiceContract.ConversationTurnPath)},
                conversationTurnEventsPath: ${jsString(VexLifeProdServiceContract.ConversationTurnEventsPath)},
                attachmentDraftPath: ${jsString(VexLifeProdServiceContract.AttachmentDraftPath)},
                attachmentDraftEventsPath: ${jsString(VexLifeProdServiceContract.AttachmentDraftEventsPath)},
                attachmentStagePath: ${jsString(VexLifeProdServiceContract.AttachmentStagePath)},
                attachmentControlPath: ${jsString(VexLifeProdServiceContract.AttachmentControlPath)},
                localSourcesPath: ${jsString(VexLifeProdServiceContract.LocalSourcesPath)},
                localSourcesControlPath: ${jsString(VexLifeProdServiceContract.LocalSourcesControlPath)},
                workspaceEffectsPath: ${jsString(VexLifeProdServiceContract.WorkspaceEffectsPath)},
                workspaceEffectsControlPath: ${jsString(VexLifeProdServiceContract.WorkspaceEffectsControlPath)},
                workspaceChecksPath: ${jsString(VexLifeProdServiceContract.WorkspaceChecksPath)},
                workspaceChecksControlPath: ${jsString(VexLifeProdServiceContract.WorkspaceChecksControlPath)},
                workspaceRunsPath: ${jsString(VexLifeProdServiceContract.WorkspaceRunsPath)},
                workspaceRunsControlPath: ${jsString(VexLifeProdServiceContract.WorkspaceRunsControlPath)},
                attachmentDraftRefHeader: ${jsString(VexLifeProdServiceContract.AttachmentDraftRefHeader)},
                attachmentNameHeader: ${jsString(VexLifeProdServiceContract.AttachmentNameHeader)},
                contextPath: ${jsString(VexLifeProdServiceContract.ContextPath)},
                contextHeldUnsupportedState: ${jsString(VexLifeProdServiceContract.ContextStateHeldUnsupportedDurablePromptReceipt)},
                contextProfilesPath: ${jsString(VexLifeProdServiceContract.ContextProfilesPath)},
                contextProfilesControlPath: ${jsString(VexLifeProdServiceContract.ContextProfilesControlPath)},
                contextProfileHomeRevealPath: ${jsString(VexLifeProdServiceContract.ContextProfileHomeRevealPath)},
                contextProfileExportPath: ${jsString(VexLifeProdServiceContract.ContextProfileExportPath)},
                vexLabsPath: ${jsString(VexLifeProdServiceContract.VexLabsPath)},
                vexLabsControlPath: ${jsString(VexLifeProdServiceContract.VexLabsControlPath)},
                vexLabsSendPath: ${jsString(VexLifeProdServiceContract.VexLabsSendPath)},
                foundationalFieldPath: ${jsString(VexLifeProdServiceContract.FoundationalFieldPath)},
                memoryPath: ${jsString(VexLifeProdServiceContract.MemoryPath)},
                releaseAlertsPath: ${jsString(VexLifeProdServiceContract.ReleaseAlertsPath)},
                releaseAlertsControlPath: ${jsString(VexLifeProdServiceContract.ReleaseAlertsControlPath)},
                releaseAlertsStringsPath: ${jsString(VexLifeProdServiceContract.ReleaseAlertsStringsPath)},
                settingsPath: ${jsString(VexLifeProdServiceContract.SettingsPath)},
                localAsrPath: ${jsString(VexLifeProdServiceContract.LocalAsrPath)},
                localAsrEventsPath: ${jsString(VexLifeProdServiceContract.LocalAsrEventsPath)},
                localAsrSpokenLanguagePath: ${jsString(VexLifeProdServiceContract.LocalAsrSpokenLanguagePath)},
                localAsrComposerOutputPath: ${jsString(VexLifeProdServiceContract.LocalAsrComposerOutputPath)},
                localAsrModelControlPath: ${jsString(VexLifeProdServiceContract.LocalAsrModelControlPath)},
                localAsrPreparePath: ${jsString(VexLifeProdServiceContract.LocalAsrPreparePath)},
                localAsrTranscribePath: ${jsString(VexLifeProdServiceContract.LocalAsrTranscribePath)},
                privatePath: ${jsString(VexLifeProdServiceContract.PrivatePath)},
                privateEventsPath: ${jsString(VexLifeProdServiceContract.PrivateEventsPath)},
                privateControlPath: ${jsString(VexLifeProdServiceContract.PrivateControlPath)},
                privateSendPath: ${jsString(VexLifeProdServiceContract.PrivateSendPath)},
                privateNoteProposePath: ${jsString(VexLifeProdServiceContract.PrivateNoteProposePath)},
                privateNoteKeepPath: ${jsString(VexLifeProdServiceContract.PrivateNoteKeepPath)},
                privateNoteDeclinePath: ${jsString(VexLifeProdServiceContract.PrivateNoteDeclinePath)},
                visionPath: ${jsString(VexLifeProdServiceContract.VisionPath)},
                visionControlPath: ${jsString(VexLifeProdServiceContract.VisionControlPath)},
                diagnosticsPath: ${jsString(VexLifeProdServiceContract.DiagnosticsPath)},
                diagnosticsControlPath: ${jsString(VexLifeProdServiceContract.DiagnosticsControlPath)},
                diagnosticsExportPath: ${jsString(VexLifeProdServiceContract.DiagnosticsExportPath)},
                modelsPath: ${jsString(VexLifeProdServiceContract.ModelsPath)},
                modelsEventsPath: ${jsString(VexLifeProdServiceContract.ModelsEventsPath)},
                modelsSourcesPath: ${jsString(VexLifeProdServiceContract.ModelsSourcesPath)},
                modelsSourcesControlPath: ${jsString(VexLifeProdServiceContract.ModelsSourcesControlPath)},
                partnerConnectionsPath: ${jsString(VexLifeProdServiceContract.PartnerConnectionsPath)},
                partnerConnectionsControlPath: ${jsString(VexLifeProdServiceContract.PartnerConnectionsControlPath)},
                partnerConnectionControlHeader: ${jsString(VexLifeProdServiceContract.PartnerConnectionControlHeader)},
                partnerConnectionProviderRefHeader: ${jsString(VexLifeProdServiceContract.PartnerConnectionProviderRefHeader)},
                partnerConnectionWorkspaceIdHeader: ${jsString(VexLifeProdServiceContract.PartnerConnectionWorkspaceIdHeader)},
                partnerConnectionControlConnect: ${jsString(VexLifeProdServiceContract.PartnerConnectionControl.Connect.wire)},
                partnerConnectionControlReplace: ${jsString(VexLifeProdServiceContract.PartnerConnectionControl.Replace.wire)},
                partnerConnectionHeldFunding: ${jsString(VexLifeProdServiceContract.PartnerConnectionAvailabilityHeldFunding)},
                modelsControlPath: ${jsString(VexLifeProdServiceContract.ModelsControlPath)},
                modelsImportCheckPath: ${jsString(VexLifeProdServiceContract.ModelsImportCheckPath)},
                modelsImportAddPath: ${jsString(VexLifeProdServiceContract.ModelsImportAddPath)},
                chronologyPath: ${jsString(VexLifeProdServiceContract.ChronologyPath)},
                workspaceStringsPath: ${jsString(VexLifeProdServiceContract.WorkspaceStringsPath)},
                sendPath: ${jsString(VexLifeProdServiceContract.ConversationSendPath)},
                cancelPath: ${jsString(VexLifeProdServiceContract.ConversationCancelPath)}
              });
              const partnerProviders = Object.freeze($partnerProviders);
              const apps = Object.freeze({
                keys: $workspaceApps,
                sourceTemplate: ${jsString(VexLifeWorkspaceApp.SourceTemplate.key)},
                archives: ${jsString(VexLifeWorkspaceApp.Archives.key)},
                vexContext: ${jsString(VexLifeWorkspaceApp.VexContext.key)},
                browser: ${jsString(VexLifeWorkspaceApp.Browser.key)},
                sourceTemplateScopes: $sourceTemplateScopes,
                sourceTemplateHome: $sourceTemplateHome,
                storageKey: 'vexlife-prod.presentation.app'
              });
              const browser = Object.freeze({
                initialPageUrl: ${jsString(VexLifeProdBrowserContract.InitialPageUrl)},
                humanPageSchemes: $humanPageSchemes,
                rejectedHumanPageHosts: $rejectedHumanPageHosts,
                rejectedHumanPageHostSuffix: ${jsString(VexLifeProdBrowserContract.RejectedHumanPageHostSuffix)},
                admittedHosts: $admittedHosts,
                frameHostSuffix: ${jsString(VexLifeProdBrowserContract.FrameHostSuffix)},
                frameHostPort: ${VexLifeProdBrowserContract.FrameHostPort},
                contextCharacterLimit: ${VexLifeProdBrowserContract.ContextCharacterLimit},
                maxTitleCharacters: ${VexLifeProdBrowserContract.MaxTitleCharacters},
                captureRendered: ${jsString(VexLifeProdBrowserContract.CaptureRendered)},
                messageType: 'vexlife.browser-context/v1',
                authoredBrowserShare: $authoredBrowserShare
              });
              // Kotlin ConversationTurn Family vocabulary crossing into presentation. The current
              // State/DisplayState itself is observed from the service, not invented in JavaScript.
              const conversationTurn = Object.freeze({
                control: Object.freeze({
                  send: ${jsString(VexLifeConversationTurnFamily.ControlSend)},
                  stop: ${jsString(VexLifeConversationTurnFamily.ControlStop)}
                }),
                outcome: Object.freeze({
                  realized: ${jsString(VexLifeProdServiceContract.ConversationControlOutcome.REALIZED.name)}
                })
              });
              // Kotlin Attachment Draft Family vocabulary. State/DisplayState arrive from the
              // service; the browser only realizes the native file picker/upload and invokes
              // exact Controls projected by that Family.
              const attachmentDraft = Object.freeze({
                state: Object.freeze({
                  empty: ${jsString(VexLifeAttachmentDraftFamily.StateEmpty)},
                  draft: ${jsString(VexLifeAttachmentDraftFamily.StateDraft)}
                }),
                status: Object.freeze({
                  staging: ${jsString(VexLifeAttachmentDraftFamily.ItemStatus.STAGING.name)},
                  ready: ${jsString(VexLifeAttachmentDraftFamily.ItemStatus.READY.name)},
                  held: ${jsString(VexLifeAttachmentDraftFamily.ItemStatus.HELD.name)}
                }),
                control: Object.freeze({
                  add: ${jsString(VexLifeAttachmentDraftFamily.ControlAddFiles)},
                  cancelStage: ${jsString(VexLifeAttachmentDraftFamily.ControlCancelStage)},
                  remove: ${jsString(VexLifeAttachmentDraftFamily.ControlRemove)}
                }),
                stageOutcome: Object.freeze({
                  ready: ${jsString(VexLifeProdServiceContract.AttachmentStageOutcome.READY.name)},
                  held: ${jsString(VexLifeProdServiceContract.AttachmentStageOutcome.HELD.name)},
                  cancelled: ${jsString(VexLifeProdServiceContract.AttachmentStageOutcome.CANCELLED.name)}
                }),
                controlOutcome: Object.freeze({
                  realized: ${jsString(VexLifeProdServiceContract.AttachmentControlOutcome.REALIZED.name)}
                })
              });
              // Kotlin Local Sources Family vocabulary. The browser projects State/DisplayState
              // and invokes exact Controls; host folder selection and grant admission stay in the service.
              const localSources = Object.freeze({
                control: Object.freeze({
                  add: ${jsString(VexLifeLocalSourcesFamily.ControlAddFolder)},
                  remove: ${jsString(VexLifeLocalSourcesFamily.ControlRemove)}
                }),
                outcome: Object.freeze({
                  realized: ${jsString(VexLifeProdServiceContract.LocalSourcesControlOutcome.REALIZED.name)},
                  cancelled: ${jsString(VexLifeProdServiceContract.LocalSourcesControlOutcome.CANCELLED.name)},
                  unavailable: ${jsString(VexLifeProdServiceContract.LocalSourcesControlOutcome.UNAVAILABLE.name)},
                  refused: ${jsString(VexLifeProdServiceContract.LocalSourcesControlOutcome.REFUSED.name)},
                  notLawfulNow: ${jsString(VexLifeProdServiceContract.LocalSourcesControlOutcome.NOT_LAWFUL_NOW.name)}
                })
              });
              // Stronger human authority remains separate from the Local Source read grant.
              const workspaceEffects = Object.freeze({
                control: Object.freeze({
                  allow: ${jsString(VexLifeWorkspaceEffectsFamily.ControlAllow)},
                  revoke: ${jsString(VexLifeWorkspaceEffectsFamily.ControlRevoke)}
                }),
                outcome: Object.freeze({
                  realized: ${jsString(VexLifeProdServiceContract.WorkspaceEffectsControlOutcome.REALIZED.name)},
                  refused: ${jsString(VexLifeProdServiceContract.WorkspaceEffectsControlOutcome.REFUSED.name)},
                  notLawfulNow: ${jsString(VexLifeProdServiceContract.WorkspaceEffectsControlOutcome.NOT_LAWFUL_NOW.name)}
                }),
                allowRef: ${jsString(VexLifeWebP1.LocalSourceAllowChanges.identity.ref)},
                revokeRef: ${jsString(VexLifeWebP1.LocalSourceStopChanges.identity.ref)}
              });
              const workspaceChecks = Object.freeze({
                control: Object.freeze({
                  allow: ${jsString(VexLifeWorkspaceChecksFamily.ControlAllow)},
                  revoke: ${jsString(VexLifeWorkspaceChecksFamily.ControlRevoke)}
                }),
                outcome: Object.freeze({
                  realized: ${jsString(VexLifeProdServiceContract.WorkspaceChecksControlOutcome.REALIZED.name)},
                  refused: ${jsString(VexLifeProdServiceContract.WorkspaceChecksControlOutcome.REFUSED.name)},
                  notLawfulNow: ${jsString(VexLifeProdServiceContract.WorkspaceChecksControlOutcome.NOT_LAWFUL_NOW.name)}
                }),
                allowRef: ${jsString(VexLifeWebP1.LocalSourceAllowChecks.identity.ref)},
                revokeRef: ${jsString(VexLifeWebP1.LocalSourceStopChecks.identity.ref)}
              });
              const workspaceRuns = Object.freeze({
                control: Object.freeze({
                  allow: ${jsString(VexLifeWorkspaceRunsFamily.ControlAllow)},
                  revoke: ${jsString(VexLifeWorkspaceRunsFamily.ControlRevoke)}
                }),
                outcome: Object.freeze({
                  realized: ${jsString(VexLifeProdServiceContract.WorkspaceRunsControlOutcome.REALIZED.name)},
                  refused: ${jsString(VexLifeProdServiceContract.WorkspaceRunsControlOutcome.REFUSED.name)},
                  notLawfulNow: ${jsString(VexLifeProdServiceContract.WorkspaceRunsControlOutcome.NOT_LAWFUL_NOW.name)}
                }),
                allowRef: ${jsString(VexLifeWebP1.LocalSourceAllowTests.identity.ref)},
                revokeRef: ${jsString(VexLifeWebP1.LocalSourceStopTests.identity.ref)}
              });
              // Serialization boundary for the Kotlin VoiceInput Family. Browser code realizes
              // Effects but does not invent Product State, Control, reason refs or display keys.
              const voiceInput = Object.freeze({
                state: Object.freeze({
                  ready: ${jsString(VexLifeVoiceInputFamily.StateReady)},
                  requestingMicrophone: ${jsString(VexLifeVoiceInputFamily.StateRequestingMicrophone)},
                  listening: ${jsString(VexLifeVoiceInputFamily.StateListening)},
                  stopping: ${jsString(VexLifeVoiceInputFamily.StateStopping)},
                  held: ${jsString(VexLifeVoiceInputFamily.StateHeld)},
                  failed: ${jsString(VexLifeVoiceInputFamily.StateFailed)}
                }),
                control: Object.freeze({
                  start: ${jsString(VexLifeVoiceInputFamily.ControlStart)},
                  stop: ${jsString(VexLifeVoiceInputFamily.ControlStop)}
                }),
                effect: Object.freeze({
                  beginLocalDictation: ${jsString(VexLifeVoiceInputFamily.EffectBeginLocalDictation)},
                  endLocalDictation: ${jsString(VexLifeVoiceInputFamily.EffectEndLocalDictation)}
                }),
                holdReason: Object.freeze({
                  localRecognitionUnavailable: ${jsString(VexLifeVoiceInputFamily.HoldReason.LocalRecognitionUnavailable.reasonRef)},
                  microphoneApiUnavailable: ${jsString(VexLifeVoiceInputFamily.HoldReason.MicrophoneApiUnavailable.reasonRef)},
                  audioFeedbackUnavailable: ${jsString(VexLifeVoiceInputFamily.HoldReason.AudioFeedbackUnavailable.reasonRef)}
                }),
                failureReason: Object.freeze({
                  microphonePermissionRequired: ${jsString(VexLifeVoiceInputFamily.FailureReason.MicrophonePermissionRequired.reasonRef)},
                  microphoneUnavailable: ${jsString(VexLifeVoiceInputFamily.FailureReason.MicrophoneUnavailable.reasonRef)},
                  recognitionStopped: ${jsString(VexLifeVoiceInputFamily.FailureReason.RecognitionStopped.reasonRef)},
                  unknown: ${jsString(VexLifeVoiceInputFamily.FailureReason.Unknown.reasonRef)}
                }),
                attentionOverlay: ${jsString(VexLifeVoiceInputFamily.Attention.Overlay.name)},
                displayByState: Object.freeze($voiceStateDisplays),
                holdDisplayByReason: Object.freeze($voiceHoldDisplays),
                failureDisplayByReason: Object.freeze($voiceFailureDisplays),
                actByState: Object.freeze($voiceActByState),
                capabilityStateByFacts: Object.freeze($voiceCapabilityStateByFacts),
                failureStateByReason: Object.freeze($voiceFailureStateByReason),
                recognitionStartedState: $voiceRecognitionStartedState
              });

              const byId = (id) => document.getElementById(id);
              // Elements that carry a typed identity are found by it, not by a DOM id string: the
              // Blueprint ref is the element at every layer (docs/CULTURE.md).
              const byRef = (ref) => document.querySelector('[data-vex-ref="' + ref + '"]');
              const ui = Object.freeze({
                frame: byId('frame'),
                seam: byId('seam'),
                collapseBefore: byId('collapse-before'),
                collapseAfter: byId('collapse-after'),
                query: byRef(${jsString(VexLifeWebP1.BrowserQuery.identity.ref)}),
                addressForm: byId('address-form'),
                addressError: byId('address-error'),
                reload: byId('reload'),
                appSelector: byRef(${jsString(VexLifeWebP1.AppSelector.identity.ref)}),
                addressForm: byId('address-form'),
                viewport: root.querySelector('.viewport'),
                archives: byRef(${jsString(VexLifeWebP1.Archives.identity.ref)}),
                archivesSummary: byId('archives-summary'),
                archivesThreads: byRef(${jsString(VexLifeWebP1.ArchivesThreads.identity.ref)}),
                archivesTimeline: byRef(${jsString(VexLifeWebP1.ArchivesTimeline.identity.ref)}),
                vexContext: byRef(${jsString(VexLifeWebP1.VexContext.identity.ref)}),
                contextProfileBadge: byId('context-profile-badge'),
                contextProfileSummary: byId('context-profile-summary'),
                contextProfileChoice: byId('context-profile-choice'),
                contextProfileName: byId('context-profile-name'),
                contextProfileFoundationMode: byId('context-profile-foundation-mode'),
                contextProfileFoundationField: byId('context-profile-foundation-field'),
                contextProfileFoundationText: byId('context-profile-foundation-text'),
                contextProcessRetentionSelect: byId('context-process-retention'),
                contextProfileSave: byId('context-profile-save'),
                contextProfileSaveAs: byId('context-profile-save-as'),
                contextProfileRestore: byRef(${jsString(VexLifeWebP1.VexContextProfileRestore.identity.ref)}),
                contextProfileExport: byRef(${jsString(VexLifeWebP1.VexContextProfilePortability.identity.ref)}),
                contextProfileImport: byId('context-profile-import'),
                contextProfileHome: byRef(${jsString(VexLifeWebP1.VexContextProfileHome.identity.ref)}),
                contextProfileNote: byId('context-profile-note'),
                contextChangesList: byId('context-changes-list'),
                vexLabsStatus: byId('vex-labs-status'),
                vexLabsTest: byId('vex-labs-test'),
                vexLabsSaveSupported: byId('vex-labs-save-supported'),
                vexLabsRestore: byId('vex-labs-restore'),
                vexLabsReload: byId('vex-labs-reload'),
                vexLabsClear: byId('vex-labs-clear'),
                vexLabsInputBudget: byId('vex-labs-input-budget'),
                vexLabsMemoryMode: byId('vex-labs-memory-mode'),
                vexLabsMemoryBudget: byId('vex-labs-memory-budget'),
                vexLabsNote: byId('vex-labs-note'),
                vexLabsFields: byId('vex-labs-fields'),
                vexLabsRequest: byId('vex-labs-request'),
                vexLabsRequestSha: byId('vex-labs-request-sha'),
                vexLabsRequestBody: byId('vex-labs-request-body'),
                vexContextTurnSummary: byId('vex-context-turn-summary'),
                vexContextBudget: byId('vex-context-budget'),
                contextFoundationStatus: byId('context-foundation-status'),
                contextFoundationBody: byId('context-foundation-body'),
                contextMemoryStatus: byId('context-memory-status'),
                contextMemoryBody: byId('context-memory-body'),
                contextContinuityStatus: byId('context-continuity-status'),
                contextContinuityBody: byId('context-continuity-body'),
                contextConversationStatus: byId('context-conversation-status'),
                contextConversationBody: byId('context-conversation-body'),
                contextBrowserStatus: byId('context-browser-status'),
                contextBrowserBody: byId('context-browser-body'),
                contextRequestStatus: byId('context-request-status'),
                contextRequestBody: byId('context-request-body'),
                contextComponentList: byId('context-component-list'),
                contextProcessStatus: byId('context-process-status'),
                contextProcessBody: byId('context-process-body'),
                contextOutputBody: byId('context-output-body'),
                contextAfterBody: byId('context-after-body'),
                quickActions: byRef(${jsString(VexLifeWebP1.QuickActions.identity.ref)}),
                releaseAlertsPanel: byRef(${jsString(VexLifeWebP1.ReleaseAlertsPanel.identity.ref)}),
                releaseAlertsTitle: byId('release-alerts-title'),
                releaseAlertsEmpty: byId('release-alerts-empty'),
                releaseAlertsList: byRef(${jsString(VexLifeWebP1.ReleaseAlertsList.identity.ref)}),
                languagePanel: byRef(${jsString(VexLifeWebP1.LanguagePanel.identity.ref)}),
                // The typed choice is the labelled field; the control the runtime fills is its select.
                replyLanguage: byRef(${jsString(VexLifeWebP1.ReplyLanguageChoice.identity.ref)})?.querySelector('select'),
                screenLanguage: byRef(${jsString(VexLifeWebP1.ScreenLanguageChoice.identity.ref)})?.querySelector('select'),
                speech: byId('speech'),
                speechSwitch: byId('speech-switch'),
                speechStatus: byId('speech-status'),
                speechVoice: byId('speech-voice'),
                speechThoughts: byId('speech-thoughts'),
                speechRate: byId('speech-rate'),
                speechRateValue: byId('speech-rate-value'),
                speechPlay: byId('speech-play'),
                speechStop: byId('speech-stop'),
                speechPrevious: byId('speech-previous'),
                speechNext: byId('speech-next'),
                speechChoose: byId('speech-choose'),
                pageFrame: byId('page-frame'),
                contextFrame: byId('context-frame'),
                viewportEmpty: byId('viewport-empty'),
                frameStatus: byRef(${jsString(VexLifeWebP1.BrowserFrameStatus.identity.ref)}),
                companionTitle: byId('companion-title'),
                companionMode: byId('companion-mode'),
                conversationNavigation: byId('conversation-navigation'),
                conversationChoice: byRef(${jsString(VexLifeWebP1.ConversationSelection.identity.ref)}),
                conversationNew: byRef(${jsString(VexLifeWebP1.ConversationStartNew.identity.ref)}),
                companionStatus: byRef(${jsString(VexLifeWebP1.CompanionStatus.identity.ref)}),
                companionStatusText: byId('companion-status-text'),
                companionStatusModel: byId('companion-status-model'),
                visionControl: byRef(${jsString(VexLifeWebP1.Vision.identity.ref)}),
                visionControlStatus: byId('vision-control-status'),
                viewSwitch: byRef(${jsString(VexLifeWebP1.CompanionViewSwitch.identity.ref)}),
                conversation: byRef(${jsString(VexLifeWebP1.Conversation.identity.ref)}),
                settings: byRef(${jsString(VexLifeWebP1.Settings.identity.ref)}),
                timeline: byRef(${jsString(VexLifeWebP1.ConversationTimeline.identity.ref)}),
                conversationDayJump: byId('conversation-day-jump'),
                jumpLatest: byRef(${jsString(VexLifeWebP1.ConversationJumpLatest.identity.ref)}),
                responseProgress: byRef(${jsString(VexLifeWebP1.ResponseProgress.identity.ref)}),
                responseProgressTitle: byId('response-progress-title'),
                responseProgressDetail: byId('response-progress-detail'),
                contextShare: byRef(${jsString(VexLifeWebP1.ContextShare.identity.ref)}),
                contextShareLabel: byId('context-share-label'),
                ticket: byRef(${jsString(VexLifeWebP1.ContextReceipt.identity.ref)}),
                ticketTitle: byId('ticket-title'),
                ticketLine: byId('ticket-line'),
                ticketUrl: byId('ticket-url'),
                ticketHash: byId('ticket-hash'),
                ticketView: byId('ticket-view'),
                composerHold: byId('composer-hold'),
                composeForm: byId('compose-form'),
                draft: byId('draft'),
                voiceInput: byRef(${jsString(VexLifeWebP1.VoiceInput.identity.ref)}),
                voiceInputOverlay: byId('voice-input-overlay'),
                voiceInputStatus: byId('voice-input-status'),
                voiceWaveform: byId('voice-waveform'),
                attach: byRef(${jsString(VexLifeWebP1.Attach.identity.ref)}),
                attachInput: byId('attach-input'),
                composerAttachments: byRef(${jsString(VexLifeWebP1.ComposerAttachments.identity.ref)}),
                send: byRef(${jsString(VexLifeWebP1.Send.identity.ref)}),
                stop: byRef(${jsString(VexLifeWebP1.Stop.identity.ref)}),
                contextWindow: byRef(${jsString(VexLifeWebP1.ContextWindow.identity.ref)}),
                contextCore: byId('context-core'),
                contextUsed: byId('context-used'),
                contextRemaining: byId('context-remaining'),
                contextText: byId('context-text'),
                contextNote: byId('context-note'),
                memory: byRef(${jsString(VexLifeWebP1.MemoryResource.identity.ref)}),
                memoryUsed: byId('memory-used'),
                memoryRemaining: byId('memory-remaining'),
                memoryText: byId('memory-text'),
                memoryNote: byId('memory-note'),
                vexMemoryLabel: byId('vex-memory-label'),
                modelsState: byRef(${jsString(VexLifeWebP1.ModelsState.identity.ref)}),
                modelsCurrentState: byId('models-current-state'),
                modelChoice: byId('model-choice'),
                modelChoiceFacts: byId('model-choice-facts'),
                modelChoiceNotes: byId('model-choice-notes'),
                modelsList: byRef(${jsString(VexLifeWebP1.ModelsList.identity.ref)}),
                modelImportUrl: byId('model-import-url'),
                modelImportCheck: byId('model-import-check'),
                modelImportAdd: byId('model-import-add'),
                modelImportResult: byId('model-import-result'),
                modelImportFacts: byId('model-import-facts'),
                partnerApiCard: byId('partner-api-card'),
                partnerApiState: byId('partner-api-state'),
                partnerApiProvider: byId('partner-api-provider'),
                partnerApiCredential: byId('partner-api-credential'),
                partnerApiWorkspaceField: byId('partner-api-workspace-field'),
                partnerApiWorkspace: byId('partner-api-workspace'),
                partnerApiConnect: byId('partner-api-connect'),
                partnerApiStatus: byId('partner-api-status'),
                partnerApiNote: byId('partner-api-note'),
                modelConfiguration: byRef(${jsString(VexLifeWebP1.ModelConfiguration.identity.ref)}),
                modelConfigurationRecommendation: byId('model-configuration-recommendation'),
                modelPromptCacheEntries: byId('model-prompt-cache-entries'),
                modelUseRecommended: byRef(${jsString(VexLifeWebP1.ModelUseRecommended.identity.ref)}),
                modelStart: byRef(${jsString(VexLifeWebP1.ModelStart.identity.ref)}),
                modelsNote: byId('models-note'),
                localSourcesList: byRef(${jsString(VexLifeWebP1.LocalSourcesList.identity.ref)}),
                localSourcesAdd: byRef(${jsString(VexLifeWebP1.LocalSourcesAdd.identity.ref)}),
                localSourcesStatus: byId('local-sources-status'),
                localAsrSelection: byRef(${jsString(VexLifeWebP1.LocalAsrSelection.identity.ref)}),
                localAsrModelsList: byRef(${jsString(VexLifeWebP1.LocalAsrModelsList.identity.ref)}),
                localAsrSpokenLanguage: byRef(${jsString(VexLifeWebP1.LocalAsrSpokenLanguage.identity.ref)}),
                localAsrComposerOutput: byRef(${jsString(VexLifeWebP1.LocalAsrComposerOutput.identity.ref)}),
                localAsrStatus: byRef(${jsString(VexLifeWebP1.LocalAsrStatus.identity.ref)}),
                localAsrNote: byId('local-asr-note'),
                localAsrStorageNote: byRef(${jsString(VexLifeWebP1.LocalAsrStorageNote.identity.ref)}),
                diagnosticsStatus: byId('diagnostics-status'),
                diagnosticsCapture: byId('diagnostics-capture'),
                diagnosticsRecords: byId('diagnostics-records'),
                diagnosticsEnhanced: byRef(${jsString(VexLifeWebP1.DiagnosticsEnhancedCapture.identity.ref)}),
                diagnosticsClear: byRef(${jsString(VexLifeWebP1.DiagnosticsClearHistory.identity.ref)}),
                diagnosticsExport: byRef(${jsString(VexLifeWebP1.DiagnosticsExport.identity.ref)}),
                vexMemoryDetail: byId('vex-memory-detail'),
                resourceNote: byId('resource-note'),
                homeCurrentState: byId('home-current-state'),
                thoughtVisibility: byRef(${jsString(VexLifeWebP1.ThoughtVisibility.identity.ref)}),
                lowMemoryAlert: byRef(${jsString(VexLifeWebP1.LowMemoryAlert.identity.ref)}),
                alertThreshold: byId('alert-threshold'),
                privateMode: byRef(${jsString(VexLifeWebP1.PrivateMode.identity.ref)}),
                privateModeLabel: byId('private-mode-label'),
                privateBanner: byRef(${jsString(VexLifeWebP1.PrivateBanner.identity.ref)}),
                privateBannerText: byId('private-banner-text'),
                privateNotes: byId('private-notes'),
                privateProposal: byId('private-proposal'),
                privateProposalText: byId('private-proposal-text'),
                privateKeep: byId('private-keep'),
                privateDecline: byId('private-decline'),
                privatePropose: byId('private-propose'),
                inspector: byRef(${jsString(VexLifeWebP1.ContextInspector.identity.ref)}),
                inspectorTitle: byId('inspector-title'),
                inspectorFacts: byId('inspector-facts'),
                inspectorText: byId('inspector-text'),
                inspectorClose: byId('inspector-close'),
                snackbar: byId('snackbar')
              });

              const state = {
                conversation: null,
                // Browser-session read projection over canonical Conversation truth. These values
                // never become Conversation identity/source; they only remember what exact history
                // this browser has loaded so polling can merge new tail source without discarding it.
                conversationWindowOldestReturned: null,
                conversationWindowHasOlder: false,
                conversationWindowLoadingOlder: false,
                // Mounted canonical-history neighborhood. Loaded history remains in
                // state.conversation; these bounds own presentation residency only.
                conversationDomStartSequence: null,
                conversationDomEndSequence: null,
                conversationDomAdjusting: false,
                conversationAverageMessageHeight: null,
                conversationNavigation: null,
                conversationNavigationInFlight: false,
                // Browser-session manifestation of the one Product Control currently in flight.
                // It never becomes Conversation or Historical Reach truth; returned projections do.
                conversationNavigationPendingKind: null,
                conversationNavigationPendingThreadRef: null,
                conversationTitleRequestInFlight: false,
                // Browser-session projection for the exact Product retirement request currently being
                // presented. The retirementRef itself is re-formable from the portable threadRef, so
                // presentation reload does not strand the durable RETIRED_BY_PERSON + prepared Plan.
                conversationRetirementPending: null,
                conversationRetirementRequestInFlight: false,
                // Browser-session menu residency only. Navigation remains Product-owned; this key
                // merely prevents a harmless poll from replacing an open Archives action menu.
                archivesOpenActionKey: null,
                freshConversationAddressKey: null,
                conversationTurn: null,
                attachmentDraft: null,
                // Browser-only upload transport/progress. Semantic draft truth remains service-owned.
                attachmentUploads: new Map(),
                context: null,
                currentness: null,
                currentState: null,
                vision: null,
                visionInFlight: false,
                privateMode: null,
                privateInFlight: false,
                settings: null,
                releaseAlerts: null,
                releaseAlertsOpen: false,
                quickActionsOpen: false,
                languageOpen: false,
                privatePending: null,
                app: (() => {
                  try {
                    const saved = localStorage.getItem(apps.storageKey);
                    if (saved && apps.keys.includes(saved)) return saved;
                  } catch {}
                  return apps.sourceTemplate;
                })(),
                memory: null,
                contextProfiles: null,
                foundationalField: null,
                vexLabs: null,
                vexLabsDraft: null,
                vexLabsLastResult: null,
                vexLabsInFlight: false,
                vexLabsPending: null,
                companionMode: 'CONVERSATION',
                contextProfileDirty: false,
                contextProfileInFlight: false,
                // Browser-session presentation preference only. Never part of a portable Context Profile.
                contextProcessRetention: 'SESSION_ONLY',
                // Browser-session presentation state only. Conversation remains the exact owner;
                // this map only remembers which long projected message cards the person collapsed.
                contextConversationTurnRef: null,
                contextConversationCollapsedByEventRef: new Map(),
                diagnostics: null,
                diagnosticsInFlight: false,
                // Settings → Models keeps Local detail plus one provider-neutral source projection.
                models: null,
                modelSources: null,
                modelsInFlight: false,
                modelImportInFlight: false,
                partnerConnectionAvailability: null,
                partnerConnectionInFlight: false,
                // Local microphone recognition is independent from the serving reasoning model.
                localAsr: null,
                localAsrInFlight: false,
                localSources: null,
                localSourcesInFlight: false,
                workspaceEffects: null,
                workspaceEffectsInFlight: false,
                workspaceChecks: null,
                workspaceChecksInFlight: false,
                workspaceRuns: null,
                workspaceRunsInFlight: false,
                workspaceStrings: null,
                browserContext: null,
                includePage: false,
                humanPageUrl: null,
                humanFrameLoadExpected: false,
                contextTargetPageUrl: null,
                contextLoading: false,
                view: 'conversation',
                allocation: null,
                collapsed: 'none',
                pending: null,
                sendInFlight: false,
                // Presentation transport is not ConversationTurn truth.
                // Conversation Send presentation relationship:
                // - ConversationTurn owns whether Send/Stop is semantically lawful.
                // - pending + sendInFlight keep one exact browser Send in custody until canonical
                //   Conversation/Context refresh has completed and that pending identity is retired.
                // - the Send SSE carries ephemeral progress plus an optional exact terminal result.
                // - if the exact terminal result arrives first, presentation settles normally.
                // - if ConversationTurn reports terminal READY for this exact Send first while its
                //   terminal presentation is still unresolved, presentation immediately abandons only
                //   that stale stream and reconciles the same idempotency key.
                // - initial/stale READY for another attempt is not evidence that this Send completed.
                // Elapsed time never becomes relationship State.
                sendTransportAbortController: null,
                sendTransportAdmitted: false,
                sendTerminalObserved: false,
                sendCancelInFlight: false,
                sendCancelRequested: false,
                streamPhase: null,
                streamedContent: '',
                streamedReasoning: '',
                thoughtsVisible: true,
                humanReasoningByResponse: new Map(),
                // Exact provider requests returned only by the live Send. Never persisted or re-formed.
                providerRequestsByResponse: new Map(),
                // Human-readable browser-session projection of facts already emitted by the Send
                // stream. This is deliberately not a turn/stage owner: it may open/freeze visual
                // containers, but it never feeds DirectCompanionTurn, capability execution, or the
                // raw streamedReasoning/streamedContent buffers consumed by Speech/Kokoro.
                liveProcessEntries: [],
                processEntriesByResponse: new Map(),
                // Session-only presentation of terminal failed Sends. Conversation/recovery remains
                // the semantic owner; this only preserves what the human already saw in this browser
                // so terminal failure does not erase the process before the next lawful Control.
                // Browser-session presentation keyed by exact Conversation address. A stopped or
                // terminally failed attempt belongs only to the Conversation in which it occurred.
                // Canonical Conversation remains the durable owner; this map is never persisted.
                failedAttemptsByConversation: new Map(),
                liveProcessExpanded: true,
                liveProcessManuallyToggled: false,
                // What Vex reached during the live turn (bridge uses: handle/action/target/state), and
                // per completed response for this browser session. Reach, never the content.
                liveReaches: [],
                reachesByResponse: new Map(),
                expandedThoughts: new Set(),
                timelineFollowTail: true,
                timelineScrollTop: 0,
                // Native Selection becomes non-collapsed only after a pointer drag begins. Pin the
                // mounted timeline from pointer-down so a selectionchange collapse/recycle cannot
                // replace the exact text node the human started from before the new range exists.
                timelineSelectionPointerId: null,
                reasoningViewports: new Map(),
                theme: null
              };

              const vexLabsProfileBudgetFieldRef = 'field.vexlife-prod.context-profile.input-token-budget';
              const vexLabsMemoryBudgetFieldRef = 'field.vexlife-prod.continuity.maximum-memory-tokens';
              const isVexLabs = () => state.companionMode === 'LAB';
              const ensureVexLabsDraft = () => {
                if (state.vexLabsDraft) return state.vexLabsDraft;
                const defaults = state.vexLabs?.defaults;
                state.vexLabsDraft = {
                  inputTokenBudget: Number(defaults?.inputTokenBudget ?? 192000),
                  maximumMemoryTokens: Number(defaults?.maximumMemoryTokens ?? 100000),
                  memoryMode: String(defaults?.memoryMode ?? 'CURRENT')
                };
                return state.vexLabsDraft;
              };

              const vexLabsDraftMatchesLastTest = () => {
                const draft = ensureVexLabsDraft();
                const tested = state.vexLabsLastResult;
                return Boolean(
                  tested?.state === 'LAB_TURN_COMPLETED' &&
                  Number(tested.promptInputTokenBudget) === Number(draft.inputTokenBudget) &&
                  Number(tested.maximumMemoryTokens) === Number(draft.maximumMemoryTokens) &&
                  String(tested.memoryMode) === String(draft.memoryMode)
                );
              };

              const vexLabsAdmissionText = (admission) => {
                if (!admission) return '';
                const requested = Number(admission.requestedInputTokenBudget ?? 0).toLocaleString();
                const minimum = Number(admission.minimumInputTokenBudget ?? 0).toLocaleString();
                const key =
                  admission.reason === 'IMMEDIATE_PRIOR_REQUIRED'
                    ? 'workspace.description.vex-labs-admission-immediate-prior'
                    : 'workspace.description.vex-labs-admission-current-state';
                return workspaceText(key)
                  .replace('{requested}', requested)
                  .replace('{minimum}', minimum);
              };

              // VoiceInput execution lives at the browser boundary. Semantic meaning comes from
              // VexLifeVoiceInputFamily above; browser API strings are converted here and do not leak
              // into Product State or human-facing copy.
              const dictation = {
                stateRef: null,
                holdReasonRef: null,
                failureReasonRef: null,
                language: null,
                desiredActive: false,
                session: 0,
                stream: null,
                audioContext: null,
                audioSource: null,
                analyser: null,
                processor: null,
                silentGain: null,
                animationFrame: null,
                progressiveTimer: null,
                progressivePromise: null,
                progressiveInFlight: false,
                progressiveCooldownUntil: 0,
                progressiveLastAt: 0,
                progressiveLastSampleCount: 0,
                lastSpeechAt: 0,
                speechActive: false,
                speechSinceLastCommit: false,
                noiseFloor: 0.004,
                lastHypothesis: '',
                stableHypothesisPasses: 0,
                sampleRate: 0,
                pcmChunks: [],
                sampleCount: 0,
                draftPrefix: '',
                finalTranscript: '',
                interimTranscript: ''
              };

              const voiceInputLanguage = () => {
                const code = state.localAsr?.resolvedSpokenLanguageCode ?? null;
                return code ? { code } : null;
              };

              // While one Begin/End realization is active, capability refreshes may observe new
              // provider facts but may not overwrite the Family's in-flight session State.
              const voiceInputSessionOwnsState = () =>
                dictation.stateRef === voiceInput.state.requestingMicrophone ||
                dictation.stateRef === voiceInput.state.listening ||
                dictation.stateRef === voiceInput.state.stopping;

              // Browser keeps only a local mirror of Family-owned semantic output. It may not
              // manufacture State/reason refs from provider facts.
              const applyVoiceInputSemanticState = (semanticState) => {
                if (!semanticState) return;
                dictation.stateRef = semanticState.stateRef;
                dictation.holdReasonRef = semanticState.holdReasonRef ?? null;
                dictation.failureReasonRef = semanticState.failureReasonRef ?? null;
              };

              const voiceInputCapabilityKey = (
                localRecognitionAvailable,
                microphoneApiAvailable,
                audioFeedbackAvailable
              ) =>
                [localRecognitionAvailable, microphoneApiAvailable, audioFeedbackAvailable]
                  .map((value) => value ? '1' : '0')
                  .join(':');

              const selectedLocalAsrOption = (projection = state.localAsr) => {
                if (!projection) return null;
                return (projection.options ?? []).find((option) =>
                  option.providerRef === projection.selectedProviderRef &&
                  option.modelRef === projection.selectedModelRef
                ) ?? null;
              };

              const localAsrAvailableForLanguage = (language) => {
                const option = selectedLocalAsrOption();
                const supportedCodes = option?.languageCodes ?? [];
                return Boolean(
                  language &&
                  option &&
                  option.currentState === 'READY' &&
                  (
                    supportedCodes.includes(language.code) ||
                    (language.code === 'auto' && supportedCodes.length > 1)
                  )
                );
              };

              const observeVoiceInputCapability = (force = false) => {
                if (!force && voiceInputSessionOwnsState()) return;
                const language = voiceInputLanguage();
                const semanticState =
                  voiceInput.capabilityStateByFacts[
                    voiceInputCapabilityKey(
                      localAsrAvailableForLanguage(language),
                      Boolean(navigator.mediaDevices?.getUserMedia),
                      Boolean(window.AudioContext || window.webkitAudioContext)
                    )
                  ];
                if (!semanticState) return;
                applyVoiceInputSemanticState(semanticState);
              };

              const voiceInputActFor = (controlRef) =>
                voiceInput.actByState[dictation.stateRef]?.[controlRef] ?? null;

              const voiceInputDisplay = () => {
                if (dictation.stateRef === voiceInput.state.held) {
                  return voiceInput.holdDisplayByReason[dictation.holdReasonRef] ?? null;
                }
                if (dictation.stateRef === voiceInput.state.failed) {
                  return voiceInput.failureDisplayByReason[dictation.failureReasonRef] ??
                    voiceInput.failureDisplayByReason[voiceInput.failureReason.unknown];
                }
                return voiceInput.displayByState[dictation.stateRef] ?? null;
              };

              const renderVoiceInput = () => {
                if (!ui.voiceInput) return;
                const display = voiceInputDisplay();
                if (!display) return;
                ui.voiceInput.disabled =
                  isVexLabs() || !display.primaryControlRef || state.sendInFlight || state.privateInFlight;
                ui.voiceInput.dataset.state = dictation.stateRef ?? '';
                ui.voiceInput.dataset.holdReason = dictation.holdReasonRef ?? '';
                ui.voiceInput.dataset.failureReason = dictation.failureReasonRef ?? '';
                ui.voiceInput.setAttribute('aria-pressed', String(Boolean(display.active)));
                const overlay = display.attention === voiceInput.attentionOverlay;
                ui.voiceInput.setAttribute('aria-expanded', String(overlay));
                const humanLabel = display.primaryLabelKey
                  ? workspaceText(display.primaryLabelKey)
                  : workspaceText(display.statusKey);
                ui.voiceInput.setAttribute('aria-label', humanLabel);
                ui.voiceInput.title = humanLabel;
                if (ui.voiceInputOverlay) ui.voiceInputOverlay.hidden = !overlay;
                if (ui.voiceInputStatus) ui.voiceInputStatus.textContent = workspaceText(display.statusKey);
              };

              const stopVoiceCapture = async () => {
                if (dictation.progressiveTimer !== null) {
                  window.clearInterval(dictation.progressiveTimer);
                  dictation.progressiveTimer = null;
                }
                if (dictation.animationFrame !== null) {
                  cancelAnimationFrame(dictation.animationFrame);
                  dictation.animationFrame = null;
                }
                if (dictation.processor) {
                  dictation.processor.onaudioprocess = null;
                  try { dictation.processor.disconnect(); } catch {}
                  dictation.processor = null;
                }
                if (dictation.silentGain) {
                  try { dictation.silentGain.disconnect(); } catch {}
                  dictation.silentGain = null;
                }
                if (dictation.audioSource) {
                  try { dictation.audioSource.disconnect(); } catch {}
                  dictation.audioSource = null;
                }
                if (dictation.stream) {
                  for (const track of dictation.stream.getTracks()) track.stop();
                  dictation.stream = null;
                }
                const context = dictation.audioContext;
                dictation.audioContext = null;
                dictation.analyser = null;
                if (context && context.state !== 'closed') {
                  await context.close().catch(() => {});
                }
                if (ui.voiceWaveform) {
                  const context2d = ui.voiceWaveform.getContext('2d');
                  context2d?.clearRect(0, 0, ui.voiceWaveform.width, ui.voiceWaveform.height);
                }
              };

              const drawVoiceWaveform = () => {
                const analyser = dictation.analyser;
                const canvas = ui.voiceWaveform;
                if (!dictation.desiredActive || !analyser || !canvas) return;
                const context2d = canvas.getContext('2d');
                if (!context2d) return;
                const values = new Uint8Array(analyser.frequencyBinCount);
                analyser.getByteFrequencyData(values);
                context2d.clearRect(0, 0, canvas.width, canvas.height);
                context2d.fillStyle = getComputedStyle(ui.voiceInput).color;
                const bars = 14;
                const gap = 3;
                const width = (canvas.width - gap * (bars - 1)) / bars;
                for (let index = 0; index < bars; index += 1) {
                  const bucket = Math.floor((index / bars) * values.length);
                  const normalized = values[bucket] / 255;
                  const height = Math.max(3, normalized * (canvas.height - 8));
                  const x = index * (width + gap);
                  const y = (canvas.height - height) / 2;
                  context2d.fillRect(x, y, width, height);
                }
                dictation.animationFrame = requestAnimationFrame(drawVoiceWaveform);
              };

              const startVoiceCapture = async (stream) => {
                const AudioContextClass = window.AudioContext || window.webkitAudioContext;
                const context = new AudioContextClass();
                await context.resume();
                const source = context.createMediaStreamSource(stream);
                const analyser = context.createAnalyser();
                analyser.fftSize = 128;
                analyser.smoothingTimeConstant = 0.78;
                source.connect(analyser);

                // ScriptProcessor is deliberately used only for the first lived local-ASR circuit:
                // it exposes raw PCM without another browser recognition provider. Once the circuit
                // is proven, AudioWorklet can replace this concrete capture mechanism without
                // changing VoiceInput or local-ASR ownership.
                const processor = context.createScriptProcessor(4096, 1, 1);
                const silentGain = context.createGain();
                silentGain.gain.value = 0;
                source.connect(processor);
                processor.connect(silentGain);
                silentGain.connect(context.destination);

                dictation.sampleRate = context.sampleRate;
                dictation.pcmChunks = [];
                dictation.sampleCount = 0;
                processor.onaudioprocess = (event) => {
                  if (!dictation.desiredActive) return;
                  const input = event.inputBuffer.getChannelData(0);
                  const copy = new Float32Array(input.length);
                  copy.set(input);
                  dictation.pcmChunks.push(copy);
                  dictation.sampleCount += copy.length;

                  let power = 0;
                  for (let index = 0; index < input.length; index += 1) {
                    power += input[index] * input[index];
                  }
                  const rms = Math.sqrt(power / Math.max(1, input.length));
                  const threshold = Math.max(0.008, dictation.noiseFloor * 3.0);
                  const now = performance.now();
                  if (rms >= threshold) {
                    dictation.speechActive = true;
                    dictation.speechSinceLastCommit = true;
                    dictation.lastSpeechAt = now;
                  } else {
                    if (rms < threshold * 0.7) {
                      dictation.noiseFloor =
                        Math.max(0.001, Math.min(0.03, dictation.noiseFloor * 0.97 + rms * 0.03));
                    }
                    if (
                      dictation.speechActive &&
                      dictation.lastSpeechAt > 0 &&
                      now - dictation.lastSpeechAt >= 220
                    ) {
                      dictation.speechActive = false;
                    }
                  }
                };

                dictation.progressiveTimer = window.setInterval(() => {
                  void maybeProgressiveTranscription();
                }, 250);

                dictation.audioContext = context;
                dictation.audioSource = source;
                dictation.analyser = analyser;
                dictation.processor = processor;
                dictation.silentGain = silentGain;
                drawVoiceWaveform();
              };

              const appendTranscriptSegment = (existing, next) => {
                const segment = String(next ?? '').trim();
                if (!segment) return existing;
                return existing ? existing + ' ' + segment : segment;
              };

              const projectDictationIntoDraft = () => {
                const spoken = [dictation.finalTranscript, dictation.interimTranscript]
                  .map((value) => String(value ?? '').trim())
                  .filter(Boolean)
                  .join(' ');
                const prefix = dictation.draftPrefix;
                ui.draft.value =
                  prefix +
                  (prefix && spoken && !/\s$/u.test(prefix) ? ' ' : '') +
                  spoken;
                sizeDraft();
              };

              const encodeCapturedPcmWav = () => {
                const sampleRate = Number(dictation.sampleRate);
                const sampleCount = Number(dictation.sampleCount);
                if (!Number.isFinite(sampleRate) || sampleRate <= 0 || sampleCount <= 0) return null;

                const bytes = new ArrayBuffer(44 + sampleCount * 2);
                const view = new DataView(bytes);
                const writeText = (offset, text) => {
                  for (let index = 0; index < text.length; index += 1) {
                    view.setUint8(offset + index, text.charCodeAt(index));
                  }
                };

                writeText(0, 'RIFF');
                view.setUint32(4, 36 + sampleCount * 2, true);
                writeText(8, 'WAVE');
                writeText(12, 'fmt ');
                view.setUint32(16, 16, true);
                view.setUint16(20, 1, true);
                view.setUint16(22, 1, true);
                view.setUint32(24, sampleRate, true);
                view.setUint32(28, sampleRate * 2, true);
                view.setUint16(32, 2, true);
                view.setUint16(34, 16, true);
                writeText(36, 'data');
                view.setUint32(40, sampleCount * 2, true);

                let sampleIndex = 0;
                for (const chunk of dictation.pcmChunks) {
                  for (let index = 0; index < chunk.length; index += 1) {
                    const sample = Math.max(-1, Math.min(1, chunk[index]));
                    view.setInt16(
                      44 + sampleIndex * 2,
                      sample < 0 ? sample * 0x8000 : sample * 0x7fff,
                      true
                    );
                    sampleIndex += 1;
                  }
                }
                return new Uint8Array(bytes);
              };

              const clearCapturedPcm = (preserveSampleRate = false) => {
                dictation.pcmChunks = [];
                dictation.sampleCount = 0;
                if (!preserveSampleRate) dictation.sampleRate = 0;
                dictation.progressiveLastSampleCount = 0;
              };

              const voiceInputFailureReason = (error, stage) => {
                const code = String(error ?? '');
                if (
                  stage === 'microphone' &&
                  (
                    code === 'not-allowed' ||
                    code === 'service-not-allowed' ||
                    code === 'NotAllowedError' ||
                    code === 'Permission denied'
                  )
                ) {
                  return voiceInput.failureReason.microphonePermissionRequired;
                }
                if (
                  stage === 'microphone' &&
                  (code === 'audio-capture' || code === 'NotFoundError')
                ) {
                  return voiceInput.failureReason.microphoneUnavailable;
                }
                if (
                  stage === 'local-asr' ||
                  stage === 'local-asr-prepare' ||
                  code === 'AbortError' ||
                  code === 'InvalidStateError'
                ) {
                  return voiceInput.failureReason.recognitionStopped;
                }
                return voiceInput.failureReason.unknown;
              };

              const settleVoiceInputFailure = async (semanticState) => {
                dictation.desiredActive = false;
                applyVoiceInputSemanticState(semanticState);
                await stopVoiceCapture();
                clearCapturedPcm();
                dictation.language = null;
                renderVoiceInput();
              };

              const failVoiceInput = async (failureReasonRef, options = {}) => {
                const semanticState =
                  voiceInput.failureStateByReason[failureReasonRef] ??
                  voiceInput.failureStateByReason[voiceInput.failureReason.unknown];
                if (!semanticState) return;
                reportFact('VOICE_INPUT_FAILURE_OBSERVED', {
                  stage: String(options.stage ?? 'unknown'),
                  code: String(options.code ?? 'unknown'),
                  failureReasonRef,
                  stateRef: dictation.stateRef ?? ''
                });
                await settleVoiceInputFailure(semanticState);
              };

              const prepareLocalAsr = async () => {
                const response = await effectFetch(service.localAsrPreparePath, {
                  method: 'POST',
                  headers: { accept: 'application/json' }
                });
                if (!response.ok) {
                  await readJson(response);
                }
              };

              const transcribeCapturedAudio = async (
                language,
                dictationPass = ${jsString(VexLifeProdServiceContract.LocalAsrDictationPass.Final.wire)}
              ) => {
                const wav = encodeCapturedPcmWav();
                if (!wav) return null;
                const response = await effectFetch(service.localAsrTranscribePath, {
                  method: 'POST',
                  headers: {
                    accept: 'application/json',
                    'content-type': 'audio/wav',
                    'x-vexlife-language': language.code,
                    ${jsString(VexLifeProdServiceContract.LocalAsrDictationPassHeader)}: dictationPass
                  },
                  body: wav
                });
                const result = await readJson(response);
                const projection = state.localAsr;
                if (
                  !projection ||
                  result.providerRef !== projection.selectedProviderRef ||
                  result.modelRef !== projection.selectedModelRef
                ) {
                  throw new Error(workspaceText('workspace.status.local-asr-provider-mismatch'));
                }
                return String(result.transcript ?? '').trim();
              };

              const normalizedHypothesis = (value) =>
                String(value ?? '')
                  .trim()
                  .replace(/\s+/gu, ' ');

              const endsAtStrongSentenceBoundary = (value) =>
                /[.!?。！？؟।॥][\s"'”’）)\]]*$/u.test(String(value ?? '').trim());

              const endsWithEnglishFiller = (value, language) =>
                language?.code === 'en' &&
                /(?:^|[\s,])(?:um+|uh+|erm+|hmm+)[.!?…]*$/iu.test(String(value ?? '').trim());

              const maybeProgressiveTranscription = () => {
                if (
                  !dictation.desiredActive ||
                  dictation.progressiveInFlight ||
                  !dictation.speechSinceLastCommit ||
                  !dictation.language ||
                  dictation.sampleRate <= 0 ||
                  performance.now() < dictation.progressiveCooldownUntil
                ) {
                  return;
                }

                const now = performance.now();
                const minimumSamples = dictation.sampleRate * 0.8;
                const newSamples =
                  dictation.sampleCount - dictation.progressiveLastSampleCount;
                if (dictation.sampleCount < minimumSamples || newSamples < dictation.sampleRate * 0.35) {
                  return;
                }

                const silenceMs =
                  dictation.lastSpeechAt > 0
                    ? Math.max(0, now - dictation.lastSpeechAt)
                    : 0;
                const periodicWhileSpeaking =
                  dictation.speechActive &&
                  now - dictation.progressiveLastAt >= 1400;
                const refineThinkingPause =
                  !dictation.speechActive &&
                  silenceMs >= 550 &&
                  now - dictation.progressiveLastAt >= 500;

                if (!periodicWhileSpeaking && !refineThinkingPause) return;

                const requestSession = dictation.session;
                const requestedSamples = dictation.sampleCount;
                dictation.progressiveLastAt = now;
                dictation.progressiveLastSampleCount = requestedSamples;
                dictation.progressiveInFlight = true;

                const run = (async () => {
                  try {
                    const transcript =
                      await transcribeCapturedAudio(
                        dictation.language,
                        ${jsString(VexLifeProdServiceContract.LocalAsrDictationPass.Partial.wire)}
                      );
                    if (
                      !transcript ||
                      requestSession !== dictation.session ||
                      !dictation.desiredActive
                    ) {
                      return;
                    }

                    const normalized = normalizedHypothesis(transcript);
                    if (normalized === normalizedHypothesis(dictation.lastHypothesis)) {
                      dictation.stableHypothesisPasses += 1;
                    } else {
                      dictation.lastHypothesis = transcript;
                      dictation.stableHypothesisPasses = 1;
                    }

                    dictation.interimTranscript = transcript;
                    projectDictationIntoDraft();

                    const completedAt = performance.now();
                    const silenceAfterResult =
                      dictation.lastSpeechAt > 0
                        ? Math.max(0, completedAt - dictation.lastSpeechAt)
                        : 0;
                    const noNewAudio = dictation.sampleCount === requestedSamples;
                    const stable = dictation.stableHypothesisPasses >= 2;
                    const sentenceBoundary = endsAtStrongSentenceBoundary(transcript);
                    const fillerTail = endsWithEnglishFiller(transcript, dictation.language);

                    const sentenceSettled =
                      noNewAudio &&
                      !dictation.speechActive &&
                      silenceAfterResult >= 900 &&
                      sentenceBoundary &&
                      stable &&
                      !fillerTail;
                    const longPauseSettled =
                      noNewAudio &&
                      !dictation.speechActive &&
                      silenceAfterResult >= 2600 &&
                      stable &&
                      !fillerTail;

                    if (sentenceSettled || longPauseSettled) {
                      dictation.finalTranscript =
                        appendTranscriptSegment(dictation.finalTranscript, transcript);
                      dictation.interimTranscript = '';
                      dictation.lastHypothesis = '';
                      dictation.stableHypothesisPasses = 0;
                      dictation.speechSinceLastCommit = false;
                      clearCapturedPcm(true);
                      projectDictationIntoDraft();
                    }
                  } catch {
                    // Progressive recognition is an enhancement. A partial-pass failure must never
                    // kill the microphone session or the proven final Stop -> transcript fallback.
                    dictation.progressiveCooldownUntil = performance.now() + 3000;
                  } finally {
                    if (requestSession === dictation.session) {
                      dictation.progressiveInFlight = false;
                    }
                  }
                })();

                dictation.progressivePromise = run;
              };

              const realizeEndLocalDictation = async (abort = false) => {
                const language = dictation.language ?? voiceInputLanguage();
                dictation.desiredActive = false;
                dictation.session += 1;
                const progressive = dictation.progressivePromise;
                await stopVoiceCapture();
                if (progressive) await progressive.catch(() => {});

                if (abort) {
                  clearCapturedPcm();
                  dictation.language = null;
                  observeVoiceInputCapability(true);
                  renderVoiceInput();
                  return;
                }

                try {
                  const transcript =
                    dictation.speechSinceLastCommit
                      ? await transcribeCapturedAudio(language)
                      : null;
                  if (transcript) {
                    dictation.finalTranscript =
                      appendTranscriptSegment(dictation.finalTranscript, transcript);
                    dictation.interimTranscript = '';
                    projectDictationIntoDraft();
                  }
                  clearCapturedPcm();
                  dictation.language = null;
                  await loadLocalAsr().catch(() => {});
                  observeVoiceInputCapability(true);
                  renderVoiceInput();
                } catch (error) {
                  const code =
                    error instanceof Error
                      ? error.message
                      : String(error);
                  await failVoiceInput(
                    voiceInputFailureReason(code, 'local-asr'),
                    { stage: 'local-asr', code }
                  );
                }
              };

              const realizeBeginLocalDictation = async (language) => {
                if (
                  !language ||
                  !localAsrAvailableForLanguage(language) ||
                  !navigator.mediaDevices?.getUserMedia ||
                  !(window.AudioContext || window.webkitAudioContext)
                ) {
                  dictation.desiredActive = false;
                  observeVoiceInputCapability(true);
                  renderVoiceInput();
                  return;
                }

                const session = dictation.session + 1;
                dictation.session = session;
                dictation.desiredActive = true;
                dictation.language = language;
                dictation.draftPrefix = ui.draft.value;
                dictation.finalTranscript = '';
                dictation.interimTranscript = '';
                dictation.progressivePromise = null;
                dictation.progressiveInFlight = false;
                dictation.progressiveCooldownUntil = 0;
                dictation.progressiveLastAt = 0;
                dictation.progressiveLastSampleCount = 0;
                dictation.lastSpeechAt = 0;
                dictation.speechActive = false;
                dictation.speechSinceLastCommit = false;
                dictation.noiseFloor = 0.004;
                dictation.lastHypothesis = '';
                dictation.stableHypothesisPasses = 0;
                clearCapturedPcm();

                reportFact('VOICE_INPUT_MICROPHONE_REQUESTED', {
                  language: language.code
                });

                const providerReady = prepareLocalAsr();

                let stream;
                try {
                  stream = await navigator.mediaDevices.getUserMedia({
                    audio: {
                      echoCancellation: true,
                      noiseSuppression: true,
                      autoGainControl: true
                    },
                    video: false
                  });
                } catch (error) {
                  void providerReady.catch(() => {});
                  if (session !== dictation.session) return;
                  const code =
                    error instanceof DOMException
                      ? error.name
                      : error instanceof Error
                        ? error.message
                        : error;
                  await failVoiceInput(
                    voiceInputFailureReason(code, 'microphone'),
                    { stage: 'microphone', code }
                  );
                  return;
                }

                if (!dictation.desiredActive || session !== dictation.session) {
                  for (const track of stream.getTracks()) track.stop();
                  return;
                }

                reportFact('VOICE_INPUT_MICROPHONE_GRANTED', {
                  language: language.code
                });
                dictation.stream = stream;

                try {
                  await providerReady;
                } catch (error) {
                  if (session !== dictation.session) return;
                  const code =
                    error instanceof Error
                      ? error.message
                      : String(error);
                  await failVoiceInput(
                    voiceInputFailureReason(code, 'local-asr-prepare'),
                    { stage: 'local-asr-prepare', code }
                  );
                  return;
                }

                if (!dictation.desiredActive || session !== dictation.session) return;

                try {
                  await startVoiceCapture(stream);
                } catch (error) {
                  const code =
                    error instanceof DOMException
                      ? error.name
                      : error instanceof Error
                        ? error.message
                        : error;
                  await failVoiceInput(
                    voiceInput.failureReason.unknown,
                    { stage: 'audio-capture', code }
                  );
                  return;
                }

                if (!dictation.desiredActive || session !== dictation.session) return;

                reportFact('VOICE_INPUT_AUDIO_CAPTURE_STARTED', {
                  language: language.code,
                  sampleRate: String(dictation.sampleRate),
                  providerRef: String(state.localAsr?.selectedProviderRef ?? ''),
                  modelRef: String(state.localAsr?.selectedModelRef ?? '')
                });
                applyVoiceInputSemanticState(voiceInput.recognitionStartedState);
                renderVoiceInput();
              };

              const applyVoiceInputControl = async (options = {}) => {
                if (state.sendInFlight || state.privateInFlight) return;

                if (
                  !dictation.desiredActive &&
                  (dictation.stateRef === null ||
                    dictation.stateRef === voiceInput.state.ready ||
                    dictation.stateRef === voiceInput.state.held)
                ) {
                  observeVoiceInputCapability();
                }

                const display = voiceInputDisplay();
                const controlRef = options.controlRef ?? display?.primaryControlRef ?? null;
                if (!controlRef) {
                  renderVoiceInput();
                  return;
                }

                const act = voiceInputActFor(controlRef);
                if (!act) {
                  renderVoiceInput();
                  return;
                }

                reportFact('VOICE_INPUT_CONTROL_EMITTED', {
                  controlRef,
                  currentStateRef: dictation.stateRef ?? '',
                  admittedStateRef: act.admittedState?.stateRef ?? '',
                  effectRef: act.effectRef ?? ''
                });
                if (act.admittedState) {
                  applyVoiceInputSemanticState(act.admittedState);
                }
                renderVoiceInput();

                if (act.effectRef === voiceInput.effect.beginLocalDictation) {
                  const language = voiceInputLanguage();
                  if (!language) {
                    observeVoiceInputCapability();
                    renderVoiceInput();
                    return;
                  }
                  await realizeBeginLocalDictation(language);
                } else if (act.effectRef === voiceInput.effect.endLocalDictation) {
                  await realizeEndLocalDictation(Boolean(options.abort));
                }
              };

              const quickActionSvg = (paths) =>
                '<svg viewBox="0 0 24 24" aria-hidden="true">' + paths + '</svg>';

              const configureSourceQuickAction = (id, action, labelKey, icon) => {
                const button = byId(id);
                const item = button?.closest('li');
                if (!button || !item) return null;
                item.hidden = false;
                item.className = 'quick-action-item';
                button.hidden = false;
                button.type = 'button';
                button.className = 'quick-action';
                button.dataset.action = action;
                button.dataset.bound = 'true';
                const label = workspaceText(labelKey);
                button.setAttribute('aria-label', label);
                button.title = label;
                button.innerHTML = quickActionSvg(icon);
                return { item, button };
              };

              const configureSourceGlyphQuickAction = (id, action, labelKey, glyph) => {
                const button = byId(id);
                const item = button?.closest('li');
                if (!button || !item) return null;
                item.hidden = false;
                item.className = 'quick-action-item';
                button.hidden = false;
                button.type = 'button';
                button.className = 'quick-action quick-action-glyph';
                button.dataset.action = action;
                button.dataset.bound = 'true';
                const label = workspaceText(labelKey);
                button.setAttribute('aria-label', label);
                button.title = label;
                button.textContent = glyph;
                return { item, button };
              };

              const configureSourceSupportQuickAction = () => {
                const link = byId('support-quick-action');
                const item = link?.closest('li');
                if (!link || !item) return null;
                item.hidden = false;
                item.className = 'quick-action-item';
                link.className = 'quick-action quick-action-glyph';
                link.dataset.action = 'support';
                link.dataset.bound = 'true';
                link.href = ${jsString(VexLifeWebP1.Refs.SupportHref)};
                link.target = '_blank';
                link.rel = 'noopener noreferrer';
                link.setAttribute('aria-label', workspaceText('workspace.button.quick-support'));
                link.title = workspaceText('workspace.description.quick-support');
                link.textContent = '🫴';
                return { item, link };
              };

              const configureSourceQuickActionsTrigger = () => {
                const button = byId('quick-actions-trigger');
                const item = button?.closest('li');
                if (!button || !item) return null;
                item.hidden = false;
                item.className = 'quick-action-trigger-item';
                button.hidden = false;
                button.type = 'button';
                button.className = 'quick-action quick-action-trigger quick-action-glyph';
                button.dataset.bound = 'true';
                button.setAttribute('aria-label', workspaceText('workspace.button.quick-actions-open'));
                button.setAttribute('aria-expanded', 'false');
                button.textContent = '🌀';
                return { item, button };
              };

              const initializeQuickActions = () => {
                if (!ui.quickActions || ui.quickActions.dataset.initialized === 'true') return;
                ui.quickActions.dataset.initialized = 'true';

                const sourceItems = [...ui.quickActions.children];
                const speechAction = configureSourceQuickAction(
                  'speech-source',
                  'speech',
                  'workspace.button.quick-speech',
                  '<path d="M4 9.5h3.2L11.5 6v12l-4.3-3.5H4z"/><path d="M15 9.2a4 4 0 0 1 0 5.6M17.6 6.8a7.3 7.3 0 0 1 0 10.4"/>'
                );
                const languageAction = configureSourceQuickAction(
                  'language-source',
                  'language',
                  'workspace.button.quick-language',
                  '<path d="M5 20.5V4M5 4.5h12.5l-2 3.5 2 3.5H5"/>'
                );
                const visionAction = configureSourceQuickAction(
                  'vision-quick-access-source',
                  'vision',
                  'workspace.button.vision-quick-access',
                  '<path d="M3 12s3.6-5.2 9-5.2 9 5.2 9 5.2-3.6 5.2-9 5.2S3 12 3 12Z"/><circle cx="12" cy="12" r="2.8"/>'
                );
                const releaseAlertsAction = configureSourceQuickAction(
                  'release-alerts-source',
                  'release-alerts',
                  ${jsString(VexLifeReleaseInboxFamily.KeyQuickAction)},
                  '<path d="M7 10a5 5 0 0 1 10 0v3l2 3H5l2-3z"/><path d="M10 19h4"/>'
                );
                const themeAction = configureSourceGlyphQuickAction(
                  'theme-quick-action',
                  'theme',
                  'workspace.description.quick-theme-toggle',
                  currentTheme() === 'dark' ? '🌙' : '☀️'
                );
                const supportAction = configureSourceSupportQuickAction();
                const triggerAction = configureSourceQuickActionsTrigger();
                const trigger = triggerAction?.button;

                const visibleSourceItems = new Set(
                  [
                    speechAction?.item,
                    languageAction?.item,
                    visionAction?.item,
                    themeAction?.item,
                    releaseAlertsAction?.item,
                    supportAction?.item,
                    triggerAction?.item
                  ].filter(Boolean)
                );
                const preservedSourceItems = sourceItems.filter((item) => !visibleSourceItems.has(item));
                ui.quickActions.replaceChildren(
                  ...preservedSourceItems,
                  ...(speechAction ? [speechAction.item] : []),
                  ...(languageAction ? [languageAction.item] : []),
                  ...(visionAction ? [visionAction.item] : []),
                  ...(themeAction ? [themeAction.item] : []),
                  ...(releaseAlertsAction ? [releaseAlertsAction.item] : []),
                  ...(supportAction ? [supportAction.item] : []),
                  ...(triggerAction ? [triggerAction.item] : [])
                );
                ui.quickActions.dataset.open = 'false';

                trigger?.addEventListener('click', (event) => {
                  event.stopPropagation();
                  state.quickActionsOpen = !state.quickActionsOpen;
                  if (!state.quickActionsOpen) {
                    state.languageOpen = false;
                    state.releaseAlertsOpen = false;
                    speech.open = false;
                    speech.choosing = false;
                    renderReleaseAlerts();
                  }
                  renderQuickActions();
                });

                themeAction?.button.addEventListener('click', (event) => {
                  event.stopPropagation();
                  toggleTheme();
                  renderQuickActions();
                });

                speechAction?.button.addEventListener('click', (event) => {
                  event.stopPropagation();
                  state.languageOpen = false;
                  state.releaseAlertsOpen = false;
                  speech.open = !speech.open;
                  if (!speech.open) speech.choosing = false;
                  renderReleaseAlerts();
                  renderSpeechVoices();
                  renderQuickActions();
                });

                languageAction?.button.addEventListener('click', (event) => {
                  event.stopPropagation();
                  state.languageOpen = !state.languageOpen;
                  if (state.languageOpen) {
                    speech.open = false;
                    speech.choosing = false;
                    state.releaseAlertsOpen = false;
                  }
                  renderReleaseAlerts();
                  renderQuickActions();
                });

                visionAction?.button.addEventListener('click', (event) => {
                  event.stopPropagation();
                  ui.visionControl?.click();
                });

                releaseAlertsAction?.button.addEventListener('click', (event) => {
                  event.stopPropagation();
                  state.releaseAlertsOpen = !state.releaseAlertsOpen;
                  if (state.releaseAlertsOpen) {
                    state.languageOpen = false;
                    speech.open = false;
                    speech.choosing = false;
                  }
                  renderReleaseAlerts();
                  renderQuickActions();
                });

                document.addEventListener('click', (event) => {
                  if (!state.quickActionsOpen) return;
                  // Authored LocalInteractions may activate an existing Product Control with a
                  // synthetic click. Only a real human click outside the Spiral dismisses it.
                  if (!event.isTrusted) return;
                  if (
                    ui.quickActions.contains(event.target) ||
                    ui.speech?.contains(event.target) ||
                    ui.languagePanel?.contains(event.target) ||
                    ui.releaseAlertsPanel?.contains(event.target)
                  ) return;
                  state.quickActionsOpen = false;
                  state.languageOpen = false;
                  state.releaseAlertsOpen = false;
                  speech.open = false;
                  speech.choosing = false;
                  renderReleaseAlerts();
                  renderQuickActions();
                });
              };

              const readJson = async (response) => {
                const value = await response.json();
                if (!response.ok) {
                  const error = new Error(String(value?.message ?? ('HTTP ' + response.status)));
                  error.vexStatus = response.status;
                  error.vexResponse = value;
                  throw error;
                }
                return value;
              };

              const productFetch = async (path, init = {}) => {
                const headers = new Headers(init.headers || {});
                if (service.presentationSourceSha) {
                  headers.set(service.presentationSourceHeader, service.presentationSourceSha);
                }
                const response = await fetch(path, { ...init, headers });
                if (response.status === 409) {
                  let value = null;
                  try { value = await response.clone().json(); } catch {}
                  if (value?.code === service.stalePresentationCode) {
                    notify(String(value?.message ?? workspaceText('workspace.status.product-updated')) + ' ' + workspaceText('workspace.status.product-reloading'));
                    window.setTimeout(() => window.location.reload(), 2500);
                  }
                }
                return response;
              };

              const effectFetch = productFetch;

              const downloadProductArtifact = async (path, fallbackName) => {
                const response = await productFetch(path, {
                  headers: { accept: 'application/octet-stream, application/json' },
                  cache: 'no-store'
                });
                if (!response.ok) {
                  return readJson(response);
                }

                const disposition = String(response.headers.get('content-disposition') ?? '');
                const filenameMatch =
                  /filename="([^"]+)"/iu.exec(disposition) ??
                  /filename=([^;]+)/iu.exec(disposition);
                const filename =
                  String(filenameMatch?.[1] ?? fallbackName)
                    .trim()
                    .replace(/^"|"$/gu, '');
                const blob = await response.blob();
                const url = URL.createObjectURL(blob);
                const link = document.createElement('a');
                link.href = url;
                link.download = filename || fallbackName;
                link.hidden = true;
                document.body.append(link);
                try {
                  link.click();
                } finally {
                  link.remove();
                  window.setTimeout(() => URL.revokeObjectURL(url), 0);
                }
              };

              const readEventStream = async (response, onEvent) => {
                if (!response.ok) return readJson(response);
                if (!response.body) throw new Error(workspaceText('workspace.status.conversation-stream-body-unavailable'));
                const reader = response.body.getReader();
                const decoder = new TextDecoder();
                let buffer = '';

                const consume = (raw) => {
                  const data = raw
                    .split(/\r?\n/gu)
                    .filter((line) => line.startsWith('data:'))
                    .map((line) => line.slice(5).trimStart())
                    .join('\n');
                  if (!data) return false;
                  if (data === '[DONE]') return true;
                  let event;
                  try { event = JSON.parse(data); }
                  catch { throw new Error(workspaceText('workspace.status.conversation-stream-invalid-json')); }
                  return onEvent(event) === true;
                };

                try {
                  for (;;) {
                    const next = await reader.read();
                    if (next.done) break;
                    buffer += decoder.decode(next.value, { stream: true });
                    for (;;) {
                      const match = buffer.match(/\r?\n\r?\n/u);
                      if (!match || match.index === undefined) break;
                      const raw = buffer.slice(0, match.index);
                      buffer = buffer.slice(match.index + match[0].length);
                      if (consume(raw)) {
                        try { await reader.cancel(); } catch {}
                        return;
                      }
                    }
                  }
                  buffer += decoder.decode();
                  if (buffer.trim() && consume(buffer)) {
                    try { await reader.cancel(); } catch {}
                  }
                } catch (error) {
                  try { await reader.cancel(error); } catch {}
                  throw error;
                }
              };

              const notify = (message) => {
                if (!ui.snackbar) return;
                ui.snackbar.textContent = message;
                ui.snackbar.hidden = false;
                clearTimeout(notify.timer);
                notify.timer = setTimeout(() => { ui.snackbar.hidden = true; }, 4800);
              };

              const THOUGHT_VISIBILITY_KEY = 'vexlife-prod.presentation.thoughts-visible';

              const loadThoughtVisibility = () => {
                try {
                  const stored = localStorage.getItem(THOUGHT_VISIBILITY_KEY);
                  if (stored === 'false') state.thoughtsVisible = false;
                  else if (stored === 'true') state.thoughtsVisible = true;
                } catch {}
              };

              const saveThoughtVisibility = () => {
                try {
                  localStorage.setItem(THOUGHT_VISIBILITY_KEY, String(state.thoughtsVisible));
                } catch {}
              };

              const currentTheme = () =>
                document.documentElement.dataset.theme ||
                (matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');

              const applyTheme = () => {
                try {
                  state.theme = localStorage.getItem('vexlife-prod.presentation.theme');
                } catch {
                  state.theme = null;
                }
                if (state.theme === 'light' || state.theme === 'dark') {
                  document.documentElement.dataset.theme = state.theme;
                } else {
                  delete document.documentElement.dataset.theme;
                }
              };

              const toggleTheme = () => {
                state.theme = currentTheme() === 'dark' ? 'light' : 'dark';
                document.documentElement.dataset.theme = state.theme;
                try {
                  localStorage.setItem('vexlife-prod.presentation.theme', state.theme);
                } catch {}
              };

              // Speech: the Vextreme Spiral FAB's Read Aloud, ported and extended. When Speech is on, Vex
              // is read aloud as it streams, and its thoughts too if the person chooses. It reads the
              // Conversation/raw stream projections, never the DOM. The visual process projection is
              // a sibling observer of that same stream: freezing/reordering visual containers must
              // never become Speech input, drop speech deltas, or feed execution back upstream.
              // Kokoro voices run on this machine after a one-time model download; system voices are
              // limited to those that run on this machine. Either way the words are never sent to a
              // speech service.
              const SPEECH_SETTINGS = 'vexlife-prod.presentation.speech/v1';
              const KOKORO_MODULE_URL = 'https://cdn.jsdelivr.net/npm/kokoro-js@1.2.1/+esm';
              const KOKORO_MODEL_ID = 'onnx-community/Kokoro-82M-v1.0-ONNX';
              const KOKORO_VOICES = [
                { id: 'af_heart', name: 'Heart' },
                { id: 'af_bella', name: 'Bella' },
                { id: 'af_nicole', name: 'Nicole' },
                { id: 'bf_emma', name: 'Emma (UK)' },
                { id: 'am_michael', name: 'Michael' },
                { id: 'am_fenrir', name: 'Fenrir' },
                { id: 'am_puck', name: 'Puck' },
                { id: 'bm_george', name: 'George (UK)' }
              ];
              const speech = {
                systemSupported: 'speechSynthesis' in window && 'SpeechSynthesisUtterance' in window,
                open: false,
                choosing: false,
                queue: [],
                current: null,
                paused: false,
                generation: 0,
                stream: { reply: 0, thought: 0 },
                kokoro: { worker: null, state: 'idle', jobs: new Map(), nextId: 1, cache: new Map(), context: null, source: null },
                settings: { enabled: false, voice: 'kokoro:af_heart', readThoughts: false, rate: 1 }
              };

              const loadSpeechSettings = () => {
                try {
                  const saved = JSON.parse(localStorage.getItem(SPEECH_SETTINGS) || '{}');
                  speech.settings.enabled = saved.enabled === true;
                  speech.settings.readThoughts = saved.readThoughts === true;
                  if (typeof saved.voice === 'string' && saved.voice) speech.settings.voice = saved.voice;
                  const rate = Number(saved.rate);
                  if (Number.isFinite(rate)) speech.settings.rate = Math.min(1.6, Math.max(0.7, rate));
                } catch {}
              };

              const saveSpeechSettings = () => {
                try {
                  localStorage.setItem(SPEECH_SETTINGS, JSON.stringify(speech.settings));
                } catch {}
              };

              const speechLanguage = () =>
                String(state.settings?.replyLanguage ?? document.documentElement.lang ?? 'en');

              const speechVoicePrefixes = () => {
                const language = speechLanguage();
                if (language === 'zh-Hans') return ['zh-cn', 'zh-sg', 'zh-hans', 'zh'];
                if (language === 'zh-Hant') return ['zh-tw', 'zh-hk', 'zh-mo', 'zh-hant', 'zh'];
                const normalized = language.toLowerCase();
                return [normalized, normalized.slice(0, 2)];
              };

              const localVoices = () => {
                if (!speech.systemSupported) return [];
                const prefixes = speechVoicePrefixes();
                const candidates = window.speechSynthesis.getVoices()
                  .filter((voice) => voice.localService)
                  .map((voice) => {
                    const language = String(voice.lang || '').toLowerCase();
                    const preference = prefixes.findIndex((prefix) => language.startsWith(prefix));
                    return { voice, preference };
                  })
                  .filter((entry) => entry.preference >= 0);
                const bestPreference = Math.min(...candidates.map((entry) => entry.preference));
                return Number.isFinite(bestPreference)
                  ? candidates
                      .filter((entry) => entry.preference === bestPreference)
                      .map((entry) => entry.voice)
                  : [];
              };

              // Kokoro voices are English; other languages use this machine's own voices.
              const voiceChoices = () => {
                const natural = speechLanguage() === 'en'
                  ? KOKORO_VOICES.map((voice) => ({ value: 'kokoro:' + voice.id, label: voice.name, group: 'natural' }))
                  : [];
                const system = localVoices().map((voice) => ({ value: 'system:' + voice.voiceURI, label: voice.name, group: 'system' }));
                return natural.concat(system);
              };

              const chosenVoice = () => {
                const choices = voiceChoices();
                return choices.find((choice) => choice.value === speech.settings.voice) ?? choices[0] ?? null;
              };

              const speechText = (text) => String(text ?? '')
                .replace(/[*_#>~|]+/gu, ' ')
                .replace(/\[([^\]]+)\]\([^)]*\)/gu, (match, label) => label)
                .replace(/\s+/gu, ' ')
                .trim();

              const speechChunks = (text) => {
                const sentences = String(text).match(/[^.!?]+[.!?]*\s*/gu) || [];
                const chunks = [];
                let current = '';
                for (const sentence of sentences) {
                  if (current && (current + sentence).length > 300) {
                    chunks.push(current.trim());
                    current = '';
                  }
                  current += sentence;
                }
                if (current.trim()) chunks.push(current.trim());
                return chunks;
              };

              // Runs inside a module Worker so the page stays responsive while Kokoro loads and speaks.
              function kokoroWorkerMain(moduleUrl, modelId) {
                let engine = null;
                let preparing = null;
                let generation = 0;
                let active = false;
                const queue = [];
                const options = async () => {
                  try {
                    if (self.navigator && self.navigator.gpu) {
                      const adapter = await self.navigator.gpu.requestAdapter();
                      if (adapter) return { device: 'webgpu', dtype: 'fp32' };
                    }
                  } catch (error) {}
                  return { device: 'wasm', dtype: 'q8' };
                };
                const ready = () => {
                  if (engine) return Promise.resolve(engine);
                  if (preparing) return preparing;
                  self.postMessage({ type: 'preparing' });
                  preparing = import(moduleUrl).then(async (module) => {
                    const chosen = await options();
                    try {
                      engine = await module.KokoroTTS.from_pretrained(modelId, chosen);
                    } catch (error) {
                      if (chosen.device !== 'webgpu') throw error;
                      engine = await module.KokoroTTS.from_pretrained(modelId, { device: 'wasm', dtype: 'q8' });
                    }
                    self.postMessage({ type: 'ready' });
                    return engine;
                  }).catch((error) => {
                    preparing = null;
                    throw error;
                  });
                  return preparing;
                };
                const drain = async () => {
                  if (active) return;
                  active = true;
                  try {
                    while (queue.length) {
                      const job = queue.shift();
                      if (job.generation !== generation) continue;
                      try {
                        const tts = await ready();
                        if (job.generation !== generation) continue;
                        const raw = await tts.generate(job.text, { voice: job.voice, speed: 1 });
                        const samples = raw && raw.audio;
                        if (!samples || !samples.length) throw new Error('KOKORO_AUDIO_EMPTY');
                        self.postMessage({ type: 'audio', id: job.id, sampleRate: raw.sampling_rate, samples: samples.buffer }, [samples.buffer]);
                      } catch (error) {
                        self.postMessage({ type: 'error', id: job.id, message: String((error && error.message) || error) });
                      }
                    }
                  } finally {
                    active = false;
                  }
                };
                self.onmessage = (event) => {
                  const value = event.data || {};
                  if (value.type === 'cancel') {
                    generation = value.generation;
                    queue.length = 0;
                    return;
                  }
                  if (value.type === 'prepare') {
                    ready().catch((error) => self.postMessage({ type: 'error', id: null, message: String((error && error.message) || error) }));
                    return;
                  }
                  if (value.type === 'generate') {
                    generation = value.generation;
                    queue.push(value);
                    void drain();
                  }
                };
              }

              const kokoroWorker = () => {
                const kokoro = speech.kokoro;
                if (kokoro.worker) return kokoro.worker;
                const source = '(' + kokoroWorkerMain.toString() + ')(' + JSON.stringify(KOKORO_MODULE_URL) + ', ' + JSON.stringify(KOKORO_MODEL_ID) + ');';
                const url = URL.createObjectURL(new Blob([source], { type: 'text/javascript' }));
                kokoro.worker = new Worker(url, { type: 'module' });
                kokoro.state = 'loading';
                kokoro.worker.onmessage = (event) => {
                  const value = event.data || {};
                  if (value.type === 'preparing' || value.type === 'ready') {
                    kokoro.state = value.type === 'ready' ? 'ready' : 'loading';
                    renderSpeech();
                    return;
                  }
                  const job = kokoro.jobs.get(value.id);
                  if (value.type === 'audio' && job) {
                    kokoro.jobs.delete(value.id);
                    job.resolve({ samples: new Float32Array(value.samples), sampleRate: value.sampleRate });
                  } else if (value.type === 'error') {
                    if (job) {
                      kokoro.jobs.delete(value.id);
                      job.reject(new Error(value.message));
                    }
                    if (kokoro.state !== 'ready') kokoro.state = 'failed';
                    renderSpeech();
                  }
                };
                kokoro.worker.onerror = () => {
                  kokoro.state = 'failed';
                  for (const job of kokoro.jobs.values()) job.reject(new Error('The natural voice stopped.'));
                  kokoro.jobs.clear();
                  renderSpeech();
                };
                return kokoro.worker;
              };

              const kokoroAudio = (text, voiceId) => {
                const kokoro = speech.kokoro;
                const key = voiceId + '|' + text;
                if (kokoro.cache.has(key)) return kokoro.cache.get(key);
                const id = kokoro.nextId++;
                const promise = new Promise((resolve, reject) => kokoro.jobs.set(id, { resolve, reject }));
                kokoroWorker().postMessage({ type: 'generate', id, text, voice: voiceId, generation: speech.generation });
                kokoro.cache.set(key, promise);
                if (kokoro.cache.size > 24) kokoro.cache.delete(kokoro.cache.keys().next().value);
                promise.catch(() => kokoro.cache.delete(key));
                return promise;
              };

              const audioContext = () => {
                const kokoro = speech.kokoro;
                if (!kokoro.context) {
                  const Context = window.AudioContext || window.webkitAudioContext;
                  if (!Context) return null;
                  kokoro.context = new Context();
                }
                if (kokoro.context.state === 'suspended' && !speech.paused) kokoro.context.resume().catch(() => {});
                return kokoro.context;
              };

              const speakItem = (item, generation) => new Promise((resolve, reject) => {
                const voice = chosenVoice();
                if (!voice) {
                  reject(new Error('No voice on this Mac can read aloud.'));
                  return;
                }
                if (voice.value.startsWith('kokoro:')) {
                  const voiceId = voice.value.slice('kokoro:'.length);
                  const next = speech.queue[1];
                  kokoroAudio(item.text, voiceId).then(({ samples, sampleRate }) => {
                    if (generation !== speech.generation) {
                      resolve();
                      return;
                    }
                    const context = audioContext();
                    if (!context) {
                      reject(new Error('This browser cannot play the natural voice.'));
                      return;
                    }
                    const buffer = context.createBuffer(1, samples.length, sampleRate);
                    buffer.copyToChannel(samples, 0);
                    const source = context.createBufferSource();
                    source.buffer = buffer;
                    source.playbackRate.value = speech.settings.rate;
                    source.connect(context.destination);
                    speech.kokoro.source = source;
                    source.onended = () => {
                      if (speech.kokoro.source === source) speech.kokoro.source = null;
                      resolve();
                    };
                    source.start();
                    if (next) kokoroAudio(next.text, voiceId).catch(() => {});
                  }, reject);
                  return;
                }
                const system = localVoices().find((candidate) => candidate.voiceURI === voice.value.slice('system:'.length));
                const utterance = new SpeechSynthesisUtterance(item.text);
                if (system) {
                  utterance.voice = system;
                  utterance.lang = system.lang;
                }
                utterance.rate = speech.settings.rate;
                utterance.onend = () => resolve();
                utterance.onerror = (event) => (event.error === 'interrupted' || event.error === 'canceled'
                  ? resolve()
                  : reject(new Error(String(event.error))));
                window.speechSynthesis.speak(utterance);
              });

              const pumpSpeech = () => {
                if (speech.current || speech.paused || !speech.queue.length) {
                  renderSpeech();
                  return;
                }
                const generation = speech.generation;
                speech.current = speech.queue[0];
                renderSpeech();
                speakItem(speech.current, generation).then(() => {
                  if (generation !== speech.generation) return;
                  speech.queue.shift();
                  speech.current = null;
                  pumpSpeech();
                }, () => {
                  if (generation !== speech.generation) return;
                  speech.current = null;
                  const fallback = localVoices()[0];
                  if (chosenVoice()?.group === 'natural' && fallback) {
                    speech.settings.voice = 'system:' + fallback.voiceURI;
                    saveSpeechSettings();
                    renderSpeechVoices();
                    notify(workspaceText('workspace.status.speech-natural-fallback'));
                    pumpSpeech();
                    return;
                  }
                  stopSpeech();
                  notify(workspaceText('workspace.status.speech-stopped-unavailable'));
                });
              };

              const enqueueSpeech = (text, eventRef) => {
                for (const chunk of speechChunks(speechText(text))) speech.queue.push({ text: chunk, eventRef });
                pumpSpeech();
              };

              const stopSpeech = () => {
                speech.generation += 1;
                speech.queue = [];
                speech.current = null;
                speech.paused = false;
                speech.choosing = false;
                if (speech.systemSupported) window.speechSynthesis.cancel();
                const kokoro = speech.kokoro;
                if (kokoro.source) {
                  try {
                    kokoro.source.onended = null;
                    kokoro.source.stop();
                  } catch {}
                  kokoro.source = null;
                }
                if (kokoro.context?.state === 'suspended') kokoro.context.resume().catch(() => {});
                if (kokoro.worker) kokoro.worker.postMessage({ type: 'cancel', generation: speech.generation });
                for (const job of kokoro.jobs.values()) job.reject(new Error('cancelled'));
                kokoro.jobs.clear();
                kokoro.cache.clear();
                renderSpeech();
              };

              const pauseOrResumeSpeech = () => {
                if (!speech.current && !speech.queue.length) {
                  startReading(null);
                  return;
                }
                speech.paused = !speech.paused;
                if (speech.systemSupported) {
                  if (speech.paused) window.speechSynthesis.pause();
                  else window.speechSynthesis.resume();
                }
                const context = speech.kokoro.context;
                if (context) {
                  if (speech.paused) context.suspend().catch(() => {});
                  else context.resume().catch(() => {});
                }
                if (!speech.paused) pumpSpeech();
                renderSpeech();
              };

              // Live speech follows the stream sentence by sentence; the tail is spoken on completion.
              const speakFresh = (text, offset, final) => {
                const pending = String(text ?? '').slice(offset);
                if (!pending.trim()) return offset + pending.length;
                const match = final ? null : pending.match(/^[\s\S]*[.!?:;](?=\s)|^[\s\S]*\n/u);
                const end = final ? pending.length : (match ? match[0].length : 0);
                if (end <= 0) return offset;
                enqueueSpeech(pending.slice(0, end), 'live');
                return offset + end;
              };

              const followStreamSpeech = (final) => {
                if (!speech.settings.enabled) return;
                if (speech.settings.readThoughts) {
                  speech.stream.thought = speakFresh(state.streamedReasoning, speech.stream.thought, final || Boolean(state.streamedContent));
                }
                speech.stream.reply = speakFresh(state.streamedContent, speech.stream.reply, final);
              };

              const readablePlan = () => (isPrivate()
                ? (state.privateMode?.exchanges ?? []).flatMap((exchange, index) => [
                    { role: 'human', content: exchange.human, eventRef: 'private.' + (index * 2 + 1) },
                    { role: 'vex', content: exchange.vex, eventRef: 'private.' + (index * 2 + 2) }
                  ])
                : (state.conversation?.messages ?? []))
                .filter((message) => String(message.content ?? '').trim())
                .map((message) => ({ eventRef: String(message.eventRef ?? ''), vex: message.role !== 'human', text: message.content }));

              const startReading = (eventRef) => {
                const plan = readablePlan();
                stopSpeech();
                if (!plan.length) {
                  notify(workspaceText('workspace.status.speech-nothing-to-read'));
                  return;
                }
                let index = eventRef ? plan.findIndex((message) => message.eventRef === eventRef) : -1;
                if (index < 0) {
                  const vex = plan.map((message, at) => (message.vex ? at : -1)).filter((at) => at >= 0);
                  index = vex.length ? vex[vex.length - 1] : plan.length - 1;
                }
                audioContext();
                for (const message of plan.slice(index)) enqueueSpeech(message.text, message.eventRef);
              };

              const stepReading = (direction) => {
                const plan = readablePlan();
                const at = plan.findIndex((message) => message.eventRef === speech.current?.eventRef);
                const target = plan[at + direction];
                if (at < 0 || !target) return;
                startReading(target.eventRef);
              };

              const markReading = () => {
                if (!ui.timeline) return;
                const current = speech.current?.eventRef;
                for (const item of ui.timeline.querySelectorAll('.message')) {
                  item.classList.toggle('reading', Boolean(current) && current !== 'live' && item.dataset.eventRef === current);
                }
                ui.timeline.dataset.choosing = String(speech.choosing);
              };

              const renderSpeechVoices = () => {
                if (!ui.speechVoice) return;
                const choices = voiceChoices();
                const groups = [
                  ['natural', workspaceText('workspace.label.speech-natural-voices')],
                  ['system', workspaceText('workspace.label.speech-system-voices')]
                ].map(([group, label]) => {
                  const members = choices.filter((choice) => choice.group === group);
                  if (!members.length) return null;
                  const node = document.createElement('optgroup');
                  node.label = label;
                  for (const choice of members) {
                    const option = document.createElement('option');
                    option.value = choice.value;
                    option.textContent = choice.label;
                    node.append(option);
                  }
                  return node;
                }).filter(Boolean);
                ui.speechVoice.replaceChildren(...groups);
                const chosen = chosenVoice();
                if (chosen) ui.speechVoice.value = chosen.value;
                ui.speechVoice.disabled = !choices.length;
              };

              const renderSpeech = () => {
                if (!ui.speech) return;
                ui.speech.hidden = !speech.open;
                ui.speech.dataset.open = String(speech.open);
                const playing = Boolean(speech.current) && !speech.paused;
                const busy = Boolean(speech.current) || speech.queue.length > 0;
                ui.speech.dataset.mode = playing ? 'playing' : busy ? 'paused' : 'idle';
                const action = ui.quickActions?.querySelector('.quick-action[data-action="speech"]');
                if (action) {
                  action.setAttribute('aria-expanded', String(speech.open));
                  action.setAttribute('aria-pressed', String(speech.settings.enabled));
                  action.dataset.active = String(speech.settings.enabled);
                }
                ui.speechSwitch.setAttribute('aria-checked', String(speech.settings.enabled));
                ui.speechThoughts.checked = speech.settings.readThoughts;
                ui.speechRate.value = String(speech.settings.rate);
                ui.speechRateValue.textContent = speech.settings.rate.toFixed(1) + '×';
                const playPauseLabel =
                  workspaceText(playing ? 'workspace.button.speech-pause' : 'workspace.button.speech-play');
                ui.speechPlay.setAttribute('aria-label', playPauseLabel);
                ui.speechPlay.title = playPauseLabel;
                ui.speechChoose.setAttribute('aria-pressed', String(speech.choosing));
                const usable = voiceChoices().length > 0;
                ui.speechSwitch.disabled = !usable;
                ui.speechPlay.disabled = !usable;
                ui.speechChoose.disabled = !usable;
                ui.speechStop.disabled = !busy;
                ui.speechPrevious.disabled = !busy || !speech.current || speech.current.eventRef === 'live';
                ui.speechNext.disabled = ui.speechPrevious.disabled;
                const natural = chosenVoice()?.group === 'natural';
                const kokoroState = speech.kokoro.state;
                ui.speechStatus.textContent = !usable
                  ? workspaceText('workspace.status.speech-no-voice')
                  : speech.choosing
                    ? workspaceText('workspace.status.speech-choose-start')
                    : natural && kokoroState === 'loading'
                      ? workspaceText('workspace.status.speech-natural-loading')
                      : natural && kokoroState === 'failed'
                        ? workspaceText('workspace.status.speech-natural-failed')
                        : busy
                          ? workspaceText(playing ? 'workspace.status.speech-reading' : 'workspace.status.speech-paused')
                          : speech.settings.enabled
                            ? workspaceText(speech.settings.readThoughts
                                ? 'workspace.status.speech-thoughts-and-replies'
                                : 'workspace.status.speech-replies')
                            : workspaceText('workspace.status.speech-off');
                markReading();
              };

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
                const follow = ${jsString(VexLifePersonSettings.FollowReplyLanguage)};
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

              const releaseAlertControl = async (entry, controlRef) => {
                try {
                  const response = await effectFetch(service.releaseAlertsControlPath, {
                    method: 'POST',
                    headers: { 'content-type': 'application/json', accept: 'application/json' },
                    body: JSON.stringify({
                      controlRef,
                      release: entry.release
                    })
                  });
                  const result = await readJson(response);
                  state.releaseAlerts = result.releaseAlerts;
                  if (result.pageToOpenOrNull) {
                    state.releaseAlertsOpen = false;
                    renderReleaseAlerts();
                    renderQuickActions();
                    navigate(result.pageToOpenOrNull);
                    return;
                  }
                  renderReleaseAlerts();
                  renderQuickActions();
                } catch (error) {
                  notify(error instanceof Error ? error.message : workspaceText('release-alerts.status.action-failed'));
                }
              };

              const renderReleaseAlerts = () => {
                if (!ui.releaseAlertsPanel) return;
                const display = state.releaseAlerts?.display;
                ui.releaseAlertsPanel.hidden = !state.releaseAlertsOpen;
                ui.releaseAlertsPanel.dataset.open = String(state.releaseAlertsOpen);
                if (!display) {
                  ui.releaseAlertsTitle.textContent = workspaceText(${jsString(VexLifeReleaseInboxFamily.KeyHeading)});
                  ui.releaseAlertsEmpty.textContent = workspaceText(${jsString(VexLifeReleaseInboxFamily.KeyUnavailable)});
                  ui.releaseAlertsEmpty.hidden = false;
                  ui.releaseAlertsList.replaceChildren();
                  return;
                }
                ui.releaseAlertsTitle.textContent = resolveText(display.heading);
                ui.releaseAlertsEmpty.textContent = resolveText(display.empty);
                const items = (display.items ?? []).map((entry) => {
                  const item = document.createElement('li');
                  item.className = 'release-alerts-item';
                  item.dataset.unread = String(entry.unread === true);

                  const header = document.createElement('div');
                  header.className = 'release-alerts-item-head';

                  const release = document.createElement('strong');
                  release.className = 'release-alerts-version';
                  release.textContent = String(entry.releaseIdentifier ?? '');

                  const status = document.createElement('span');
                  status.className = 'release-alerts-status';
                  status.textContent = resolveText(entry.status);

                  const date = document.createElement('time');
                  date.className = 'release-alerts-date';
                  const instant = Number(entry.publishedAtEpochMillis);
                  if (Number.isFinite(instant) && instant >= 0) {
                    date.dateTime = new Date(instant).toISOString();
                    date.textContent = new Date(instant).toLocaleDateString(
                      document.documentElement.lang || undefined
                    );
                  }

                  header.append(release, status, date);

                  const controls = document.createElement('div');
                  controls.className = 'release-alerts-controls';

                  const view = document.createElement('button');
                  view.type = 'button';
                  view.className = 'release-alerts-view';
                  view.textContent = resolveText(entry.viewLabel);
                  view.addEventListener('click', () => {
                    void releaseAlertControl(entry, entry.viewControlRef);
                  });

                  const dismiss = document.createElement('button');
                  dismiss.type = 'button';
                  dismiss.className = 'release-alerts-dismiss';
                  dismiss.textContent = resolveText(entry.dismissLabel);
                  dismiss.addEventListener('click', () => {
                    void releaseAlertControl(entry, entry.dismissControlRef);
                  });

                  controls.append(view, dismiss);
                  item.append(header, controls);
                  return item;
                });
                ui.releaseAlertsEmpty.hidden = items.length > 0;
                ui.releaseAlertsList.replaceChildren(...items);
              };

              const loadReleaseAlerts = async () => {
                const response = await productFetch(service.releaseAlertsPath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                state.releaseAlerts = await readJson(response);
                renderReleaseAlerts();
                renderQuickActions();
                return state.releaseAlerts;
              };

              const renderQuickActions = () => {
                if (!ui.quickActions) return;

                const unreadReleaseAlerts =
                  Number(state.releaseAlerts?.display?.unreadCount ?? 0) > 0;

                const trigger = byId('quick-actions-trigger');
                if (trigger) {
                  trigger.setAttribute('aria-expanded', String(state.quickActionsOpen));
                  trigger.setAttribute(
                    'aria-label',
                    workspaceText(state.quickActionsOpen
                      ? 'workspace.button.quick-actions-close'
                      : 'workspace.button.quick-actions-open')
                  );
                  trigger.dataset.attention =
                    String(unreadReleaseAlerts && !state.quickActionsOpen);
                }
                ui.quickActions.dataset.open = String(state.quickActionsOpen);

                const theme = byId('theme-quick-action');
                if (theme) {
                  theme.textContent = currentTheme() === 'dark' ? '🌙' : '☀️';
                  theme.title = workspaceText('workspace.button.quick-theme-toggle');
                  theme.setAttribute('aria-label', workspaceText('workspace.description.quick-theme-toggle'));
                }

                const speechButton = byId('speech-source');
                if (speechButton) {
                  const label = workspaceText('workspace.button.quick-speech');
                  speechButton.dataset.bound = 'true';
                  speechButton.setAttribute('aria-label', label);
                  speechButton.title = label;
                  speechButton.setAttribute('aria-expanded', String(speech.open));
                  speechButton.setAttribute('aria-pressed', String(speech.settings.enabled));
                  speechButton.dataset.active = String(speech.settings.enabled);
                }

                const languageButton = byId('language-source');
                if (languageButton) {
                  const label = workspaceText('workspace.button.quick-language');
                  languageButton.dataset.bound = 'true';
                  languageButton.setAttribute('aria-label', label);
                  languageButton.title = label;
                  languageButton.setAttribute('aria-expanded', String(state.languageOpen));
                }

                const visionButton = byId('vision-quick-access-source');
                if (visionButton) {
                  const display = state.vision?.display;
                  const bound = Boolean(display?.primaryControlRef);
                  const label =
                    display ? resolveText(display.label) : workspaceText('workspace.button.vision-quick-access');
                  const primaryLabel =
                    display?.primaryLabel ? resolveText(display.primaryLabel) : '';
                  const working = workspaceText('workspace.status.vision-working');
                  visionButton.dataset.bound = String(bound);
                  visionButton.dataset.indicator = String(display?.indicatorRef ?? 'None');
                  visionButton.disabled = !bound || state.visionInFlight;
                  visionButton.setAttribute('aria-label', state.visionInFlight ? working : label);
                  visionButton.title = state.visionInFlight
                    ? working
                    : label + (primaryLabel ? ' — ' + primaryLabel : '');
                }

                const releaseAlertsButton = byId('release-alerts-source');
                if (releaseAlertsButton) {
                  const label = workspaceText(${jsString(VexLifeReleaseInboxFamily.KeyQuickAction)});
                  releaseAlertsButton.dataset.bound = 'true';
                  releaseAlertsButton.dataset.attention =
                    String(unreadReleaseAlerts && state.quickActionsOpen);
                  releaseAlertsButton.setAttribute(
                    'aria-expanded',
                    String(state.releaseAlertsOpen)
                  );
                  releaseAlertsButton.setAttribute('aria-label', label);
                  releaseAlertsButton.title = label;
                }

                const support = byId('support-quick-action');
                if (support) {
                  support.setAttribute('aria-label', workspaceText('workspace.button.quick-support'));
                  support.title = workspaceText('workspace.description.quick-support');
                }

                renderSpeech();
                renderLanguage();
              };

              // Vision copy, state and the one lawful Control come from the Product (VexLifeVisionFamily);
              // this renderer only shows them and sends the Control back for fresh resolution.
              const renderMemory = () => {
                const display = state.memory?.display;
                ui.vexMemoryLabel.textContent =
                  display ? resolveText(display.label) : workspaceText('workspace.status.memory-checking');
                ui.vexMemoryDetail.textContent =
                  display ? resolveText(display.detail) : workspaceText('workspace.description.memory-checking');
                root.dataset.vexMemoryState = String(state.memory?.state ?? '');
              };

              const renderVision = () => {
                if (!ui.visionControl) return;
                const display = state.vision?.display;
                const checking = workspaceText('workspace.status.vision-checking');
                const working = workspaceText('workspace.status.vision-working');
                const stateLabel = display ? resolveText(display.stateLabel) : checking;
                const summary = display
                  ? resolveText(display.label)
                  : workspaceText('workspace.status.vision-summary')
                      .replace('{vision}', workspaceText('workspace.label.vision'))
                      .replace('{state}', checking);
                const stateNode = ui.visionControl.querySelector('.vision-state');
                if (stateNode) stateNode.textContent = state.visionInFlight ? working : stateLabel;
                ui.visionControl.dataset.indicator = String(display?.indicatorRef ?? 'None');
                ui.visionControl.disabled = !display?.primaryControlRef || state.visionInFlight;
                ui.visionControl.setAttribute('aria-disabled', String(ui.visionControl.disabled));
                ui.visionControl.title = state.visionInFlight
                  ? workspaceText('workspace.status.vision-summary')
                      .replace('{vision}', workspaceText('workspace.label.vision'))
                      .replace('{state}', working)
                  : summary;
                if (ui.visionControlStatus) {
                  ui.visionControlStatus.textContent =
                    display ? resolveText(display.detail) : workspaceText('workspace.description.vision-checking');
                }
                renderQuickActions();
              };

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

              const SCROLL_END_EPSILON = 2;
              // Provisional request bound for L4 browser integration. Pressure proof owns the
              // release value; this constant is deliberately not a semantic/source boundary.
              const CONVERSATION_WINDOW_DEVELOPMENT_TURNS = 32;
              const CONVERSATION_DOM_DEVELOPMENT_MESSAGES =
                CONVERSATION_WINDOW_DEVELOPMENT_TURNS * 4;
              const CONVERSATION_DOM_SHIFT_MESSAGES =
                CONVERSATION_WINDOW_DEVELOPMENT_TURNS * 2;
              const CONVERSATION_DOM_FALLBACK_MESSAGE_HEIGHT = 96;

              const isElementAtBottom = (element) =>
                element.scrollHeight - element.scrollTop - element.clientHeight <= SCROLL_END_EPSILON;

              const reasoningViewport = (key, initialFollowTail = false) => {
                let viewport = state.reasoningViewports.get(key);
                if (!viewport) {
                  viewport = { followTail: initialFollowTail, scrollTop: 0 };
                  state.reasoningViewports.set(key, viewport);
                }
                return viewport;
              };

              const bindReasoningViewport = (element, key, initialFollowTail = false) => {
                element.dataset.scrollKey = key;
                reasoningViewport(key, initialFollowTail);
                element.addEventListener('scroll', () => {
                  const viewport = reasoningViewport(key, initialFollowTail);
                  viewport.scrollTop = element.scrollTop;
                  viewport.followTail = isElementAtBottom(element);
                });
              };

              const applyReasoningViewport = (
                element,
                key,
                initialFollowTail = false,
                restoreReadingPosition = true
              ) => {
                const viewport = reasoningViewport(key, initialFollowTail);
                if (viewport.followTail) {
                  element.scrollTop = element.scrollHeight;
                } else if (restoreReadingPosition) {
                  const maxScrollTop = Math.max(0, element.scrollHeight - element.clientHeight);
                  element.scrollTop = Math.min(viewport.scrollTop, maxScrollTop);
                }
                viewport.scrollTop = element.scrollTop;
              };

              const restoreReasoningViewports = () => {
                ui.timeline.querySelectorAll('.reasoning[data-scroll-key]').forEach((element) => {
                  const key = String(element.dataset.scrollKey ?? '');
                  const liveTail = element.dataset.liveTail === 'true';
                  applyReasoningViewport(element, key, liveTail);
                });
              };

              const resetLiveProcessViewports = () => {
                for (const key of state.reasoningViewports.keys()) {
                  if (key === 'live' || key.startsWith('live.process.')) {
                    state.reasoningViewports.delete(key);
                  }
                }
              };

              const applyTimelineViewport = (restoreReadingPosition = true) => {
                if (state.timelineFollowTail) {
                  ui.timeline.scrollTop = ui.timeline.scrollHeight;
                } else if (restoreReadingPosition) {
                  const maxScrollTop = Math.max(0, ui.timeline.scrollHeight - ui.timeline.clientHeight);
                  ui.timeline.scrollTop = Math.min(state.timelineScrollTop, maxScrollTop);
                }
                state.timelineScrollTop = ui.timeline.scrollTop;
                ui.jumpLatest.hidden = state.timelineFollowTail;
              };

              const nextSequence = () => {
                const messages = state.conversation?.messages ?? [];
                return messages.reduce((max, message) => Math.max(max, Number(message.sequence) || 0), -1) + 1;
              };

              const thoughtMark = () => {
                const mark = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
                mark.setAttribute('class', 'thought-mark');
                mark.setAttribute('viewBox', '0 0 16 16');
                mark.innerHTML = '<path d="M8 1.8 14.2 8 8 14.2 1.8 8z"/><path d="M8 5 11 8 8 11 5 8z"/>';
                return mark;
              };

              // Reach in the person's words: the bridge names handle/action/target, the words are keyed.
              const reachText = (use) => {
                const target = String(use?.target ?? '')
                  .replace(/^home:/u, '')
                  .replace(/^search: /u, '')
                  .replace(/^memory: /u, '');
                const key =
                  use?.handle === 'web' && use?.action === 'search'
                    ? 'workspace.status.reach-web-search'
                    : use?.handle === 'web'
                      ? 'workspace.status.reach-web-fetch'
                      : use?.handle === 'github'
                        ? 'workspace.status.reach-github'
                        : use?.handle === 'home'
                          ? 'workspace.status.reach-home'
                          : use?.handle === 'memory'
                            ? 'workspace.status.reach-memory'
                            : 'workspace.status.reach-atlas';
                const words = workspaceText(key).replace('{target}', target);
                if (!use?.state || use.state === 'RETURNED') return words;
                const settled = String(use.state).toLowerCase().replace(/_/gu, ' ');
                return words + ' ' + workspaceText('workspace.label.reach-state').replace('{state}', settled);
              };

              const reachList = (uses) => {
                const list = document.createElement('ul');
                list.className = 'reaches live-reaches';
                for (const use of uses) {
                  const line = document.createElement('li');
                  line.textContent = reachText(use);
                  list.append(line);
                }
                return list;
              };

              const cloneReach = (use) => ({
                handle: String(use?.handle ?? ''),
                action: String(use?.action ?? ''),
                target: use?.target == null ? null : String(use.target),
                state: use?.state == null ? null : String(use.state)
              });

              const freezeActiveProcessThought = () => {
                const entry = state.liveProcessEntries[state.liveProcessEntries.length - 1];
                if (entry?.kind === 'thought' && entry.active) entry.active = false;
              };

              const appendProcessReasoning = (delta) => {
                let entry = state.liveProcessEntries[state.liveProcessEntries.length - 1];
                if (entry?.kind !== 'thought' || !entry.active) {
                  entry = { kind: 'thought', text: '', active: true };
                  state.liveProcessEntries.push(entry);
                }
                entry.text += String(delta ?? '');
              };

              const projectProcessReach = (use) => {
                freezeActiveProcessThought();
                const next = cloneReach(use);
                if (next.state) {
                  for (let index = state.liveProcessEntries.length - 1; index >= 0; index -= 1) {
                    const entry = state.liveProcessEntries[index];
                    if (
                      entry?.kind === 'reach' &&
                      !entry.use.state &&
                      entry.use.handle === next.handle &&
                      entry.use.action === next.action &&
                      entry.use.target === next.target
                    ) {
                      entry.use = next;
                      return;
                    }
                  }
                }
                state.liveProcessEntries.push({ kind: 'reach', use: next });
              };

              const freezeLiveProcess = () => {
                freezeActiveProcessThought();
              };

              const snapshotLiveProcess = () =>
                state.liveProcessEntries.map((entry) =>
                  entry.kind === 'thought'
                    ? { kind: 'thought', text: entry.text, active: false }
                    : { kind: 'reach', use: cloneReach(entry.use) });

              const clearLiveProcessState = () => {
                state.streamPhase = null;
                state.streamedContent = '';
                state.streamedReasoning = '';
                state.liveReaches = [];
                state.liveProcessEntries = [];
                state.liveProcessExpanded = true;
                state.liveProcessManuallyToggled = false;
                resetLiveProcessViewports();
              };

              const failureRouteLabel = (route) =>
                route === 'RESUME_LAST_VALID_HEAD_THEN_FORM_NEW_SEND_ATTEMPT'
                  ? workspaceText('workspace.description.conversation-retry-last-completed')
                  : route === 'FORM_NEW_SEND_ATTEMPT_AND_RETRY'
                    ? workspaceText('workspace.description.conversation-retry-new-send')
                    : route
                      ? workspaceText('workspace.description.conversation-retry-safe-route')
                      : workspaceText('workspace.description.conversation-failure-stopped');

              const processEntryNode = (entry, viewportKey, live) => {
                if (entry.kind === 'thought') {
                  if (!state.thoughtsVisible || !String(entry.text ?? '').trim()) return null;
                  const box = document.createElement('div');
                  box.className = 'reasoning process-thought' + (live && entry.active ? ' live-reasoning' : '');
                  box.dataset.liveTail = String(Boolean(live && entry.active));
                  bindReasoningViewport(box, viewportKey, live && entry.active);
                  // The reasoning viewport remains the scroll owner. TextPresentation lives inside
                  // that mounted viewport so Markdown readability can evolve without replacing the
                  // scrollbar/pointer surface or changing the raw reasoning owned by the stream.
                  box.append(textPresentationBody(entry.text));
                  return box;
                }

                const use = entry.use;
                const line = document.createElement('div');
                line.className = 'process-action';
                line.dataset.state = use?.state ? String(use.state) : 'ACTIVE';
                const mark = document.createElement('span');
                mark.className = 'process-action-mark';
                mark.setAttribute('aria-hidden', 'true');
                mark.textContent = !use?.state ? '↳' : use.state === 'RETURNED' ? '✓' : '!';
                const text = document.createElement('span');
                text.className = 'process-action-text';
                text.textContent = reachText(use);
                line.append(mark, text);
                return line;
              };

              const processHistoryNode = (entries, keyPrefix, live) => {
                const history = document.createElement('div');
                history.className = 'process-history';
                entries.forEach((entry, index) => {
                  const node = processEntryNode(entry, keyPrefix + '.' + String(index), live);
                  if (node) history.append(node);
                });
                return history.childElementCount ? history : null;
              };

              const syncLiveProcessEntry = (node, entry, viewportKey) => {
                if (entry.kind === 'thought') {
                  const active = Boolean(entry.active);
                  node.classList.toggle('live-reasoning', active);
                  node.dataset.liveTail = String(active);
                  let body = node.querySelector('.text-presentation');
                  if (!body) {
                    body = textPresentationBody(entry.text);
                    node.append(body);
                  }
                  // Regression boundary: T004 established that human scrolling owns follow state.
                  // Keep this exact reasoning viewport mounted. Only its inner TextPresentation
                  // changes. If the human is following the tail, restore the tail after geometry
                  // changes; if the human scrolled away, leave scrollTop untouched.
                  if (active) {
                    scheduleLiveTextPresentation(
                      body,
                      entry.text,
                      () => {
                        applyReasoningViewport(node, viewportKey, true, false);
                        applyTimelineViewport(false);
                      }
                    );
                  } else {
                    presentText(body, entry.text);
                  }
                  return;
                }

                const use = entry.use;
                node.dataset.state = use?.state ? String(use.state) : 'ACTIVE';
                const mark = node.querySelector('.process-action-mark');
                if (mark) mark.textContent = !use?.state ? '↳' : use.state === 'RETURNED' ? '✓' : '!';
                const text = node.querySelector('.process-action-text');
                if (text) text.textContent = reachText(use);
              };

              const syncLiveProcessHistory = (history) => {
                const visible = new Set();
                state.liveProcessEntries.forEach((entry, index) => {
                  if (entry.kind === 'thought' && (!state.thoughtsVisible || !String(entry.text ?? '').trim())) {
                    return;
                  }
                  const key = String(index);
                  const viewportKey = 'live.process.' + key;
                  let node = history.querySelector('[data-process-entry="' + key + '"]');
                  if (!node) {
                    node = processEntryNode(entry, viewportKey, true);
                    if (!node) return;
                    node.dataset.processEntry = key;
                    history.append(node);
                  }
                  syncLiveProcessEntry(node, entry, viewportKey);
                  visible.add(key);
                });

                // Removal is only for a human visibility-control change. Normal streaming is
                // append/update-only, so older process containers retain stable DOM identity.
                history.querySelectorAll('[data-process-entry]').forEach((node) => {
                  if (!visible.has(String(node.dataset.processEntry ?? ''))) node.remove();
                });
              };

              const createLiveProcessPanel = () => {
                const panel = document.createElement('div');
                panel.className = 'live-process-panel';

                const toggle = document.createElement('button');
                toggle.type = 'button';
                toggle.className = 'thought-toggle live-process-toggle';
                toggle.dataset.liveProcess = 'true';
                toggle.hidden = true;
                toggle.append(thoughtMark(), document.createElement('span'));

                const history = document.createElement('div');
                history.className = 'process-history live-process-history';

                panel.append(toggle, history);
                return panel;
              };

              const syncLiveProcessPanel = (thought) => {
                let panel = thought.querySelector('.live-process-panel');
                if (!panel) {
                  panel = createLiveProcessPanel();
                  thought.append(panel);
                }

                const hasEntries = state.liveProcessEntries.length > 0;
                panel.hidden = !hasEntries;
                if (!hasEntries) return;

                const collapseWithAnswer = Boolean(state.streamedContent);
                const expanded = collapseWithAnswer ? state.liveProcessExpanded : true;
                const toggle = panel.querySelector('.live-process-toggle');
                if (toggle) {
                  toggle.hidden = !collapseWithAnswer;
                  toggle.setAttribute('aria-expanded', String(expanded));
                  const label = toggle.querySelector('span');
                  if (label) label.textContent = workspaceText(expanded ? 'workspace.button.process-hide' : 'workspace.button.process-view');
                }

                const history = panel.querySelector('.live-process-history');
                if (!history) return;

                // Collapse is visual only. Keep the process DOM mounted so opening it again does
                // not recreate scrollable children or cut sibling observers such as Speech/Kokoro.
                history.hidden = !expanded;
                if (expanded) syncLiveProcessHistory(history);
              };

              const reachedLine = (message) => {
                if (message.role !== 'vex') return null;
                const key = String(message.messageRef ?? '');
                if (state.processEntriesByResponse.has(key)) return null;
                const uses = state.reachesByResponse.get(key);
                if (!uses || !uses.length) return null;
                const line = document.createElement('p');
                line.className = 'receipt-line reached-line';
                line.textContent = workspaceText('workspace.label.reached') + ': ' + uses.map(reachText).join(' · ');
                return line;
              };

              const completedThoughtNode = (message) => {
                if (message.role !== 'vex') return null;
                // Durable Conversation responses use messageRef. Private responses intentionally do
                // not become Conversation messages, so their existing eventRef is enough as a
                // presentation-local key for the same ephemeral thought UI.
                const key = String(message.messageRef ?? message.eventRef ?? '');
                const entries = state.processEntriesByResponse.get(key) ?? [];
                const reasoning = state.thoughtsVisible ? state.humanReasoningByResponse.get(key) : null;
                const hasVisibleProcess =
                  entries.some((entry) => entry.kind === 'reach' || (state.thoughtsVisible && String(entry.text ?? '').trim()));
                if (!hasVisibleProcess && !reasoning) return null;

                const holder = document.createElement('div');
                holder.className = 'thought';
                const expanded = state.expandedThoughts.has(key);
                const toggle = document.createElement('button');
                toggle.type = 'button';
                toggle.className = 'thought-toggle';
                toggle.dataset.thoughtKey = key;
                toggle.setAttribute('aria-expanded', String(expanded));
                const label = document.createElement('span');
                label.textContent = workspaceText(expanded ? 'workspace.button.process-hide' : 'workspace.button.process-view');
                toggle.append(thoughtMark(), label);
                holder.append(toggle);

                if (expanded) {
                  const process = entries.length
                    ? processHistoryNode(entries, 'response.' + key + '.process', false)
                    : null;
                  if (process) {
                    holder.append(process);
                  } else if (reasoning) {
                    // Non-streaming/idempotent recovery may have only response-local reasoning.
                    // Keep that truthful fallback without inventing missing process boundaries.
                    const box = document.createElement('div');
                    box.className = 'reasoning';
                    bindReasoningViewport(box, 'response.' + key, false);
                    box.append(textPresentationBody(reasoning));
                    holder.append(box);
                  }
                }
                return holder;
              };

              // Current TextPresentation interpretation grammar: Markdown.
              // Pattern recognition produces detached DOM nodes using createElement/textContent only;
              // it never creates HTML markup strings. The same grammar can serve reply and reasoning
              // text because custody stays upstream and each host surface keeps its own scroll owner.
              const markdownElement = (tag, className, children) => {
                const node = document.createElement(tag);
                if (className) node.className = className;
                for (const child of children || []) node.append(child);
                return node;
              };

              const markdownSafeHref = (url) => /^(https?:\/\/|mailto:)/i.test(url) ? url : null;

              const markdownWordChar = (character) => Boolean(character) && /[\p{L}\p{N}]/u.test(character);

              const markdownInlinePatterns = [
                { kind: 'code', re: /``([^\n]+?)``/ },
                { kind: 'code', re: /`([^`\n]+)`/ },
                { kind: 'link', re: /\[([^\]\n]+)\]\(([^()\s]+(?:\([^()\s]*\))?[^()\s]*)\)/ },
                { kind: 'url', re: /https?:\/\/[^\s<>()\[\]{}"']+/ },
                { kind: 'strong', re: /\*\*(?=\S)([^\n]*?\S)\*\*/ },
                { kind: 'strong', re: /__(?=\S)([^\n]*?\S)__/, word: true },
                { kind: 'del', re: /~~(?=\S)([^\n]*?\S)~~/ },
                { kind: 'em', re: /\*(?=[^\s*])([^*\n]*?[^\s*])\*/ },
                { kind: 'em', re: /_(?=[^\s_])([^_\n]*?[^\s_])_/, word: true }
              ];

              const markdownInlineNodes = (text, depth) => {
                const nodes = [];
                let rest = String(text);
                let guard = 0;
                while (rest && guard < 10000) {
                  guard += 1;
                  let best = null;
                  for (const rule of markdownInlinePatterns) {
                    const match = rule.re.exec(rest);
                    if (!match) continue;
                    if (rule.word) {
                      // snake_case and __init__ stay text: an underscore delimiter needs a boundary.
                      const before = rest.charAt(match.index - 1);
                      const after = rest.charAt(match.index + match[0].length);
                      if (markdownWordChar(before) || markdownWordChar(after)) continue;
                    }
                    if (!best || match.index < best.match.index) best = { rule, match };
                  }
                  if (!best || (depth || 0) > 8) {
                    nodes.push(document.createTextNode(rest));
                    break;
                  }
                  const { rule, match } = best;
                  if (match.index > 0) nodes.push(document.createTextNode(rest.slice(0, match.index)));
                  if (rule.kind === 'code') {
                    const code = document.createElement('code');
                    code.textContent = match[1];
                    nodes.push(code);
                  } else if (rule.kind === 'link') {
                    const href = markdownSafeHref(match[2]);
                    if (href) {
                      const link = markdownElement('a', null, markdownInlineNodes(match[1], (depth || 0) + 1));
                      link.href = href;
                      link.target = '_blank';
                      link.rel = 'noopener noreferrer';
                      nodes.push(link);
                    } else {
                      nodes.push(document.createTextNode(match[0]));
                    }
                  } else if (rule.kind === 'url') {
                    let url = match[0];
                    while (/[.,;:!?)]/.test(url.charAt(url.length - 1))) url = url.slice(0, -1);
                    const link = document.createElement('a');
                    link.href = url;
                    link.target = '_blank';
                    link.rel = 'noopener noreferrer';
                    link.textContent = url;
                    nodes.push(link);
                    rest = rest.slice(match.index + url.length);
                    continue;
                  } else {
                    nodes.push(markdownElement(rule.kind, null, markdownInlineNodes(match[1], (depth || 0) + 1)));
                  }
                  rest = rest.slice(match.index + match[0].length);
                }
                return nodes;
              };

              const markdownSplitRow = (line) => {
                let text = line.trim();
                if (text.startsWith('|')) text = text.slice(1);
                if (text.endsWith('|') && !text.endsWith('\\|')) text = text.slice(0, -1);
                const cells = [];
                let current = '';
                for (let index = 0; index < text.length; index += 1) {
                  const character = text.charAt(index);
                  if (character === '\\' && text.charAt(index + 1) === '|') {
                    current += '|';
                    index += 1;
                  } else if (character === '|') {
                    cells.push(current.trim());
                    current = '';
                  } else {
                    current += character;
                  }
                }
                cells.push(current.trim());
                return cells;
              };

              const markdownFullMatch = (re, line) => {
                const match = line.match(re);
                return match && match[0].length === line.length ? match : null;
              };

              const markdownTableSeparator = (line) =>
                Boolean(line) && line.includes('-') && Boolean(markdownFullMatch(/\s*\|?(?:\s*:?-+:?\s*\|)*\s*:?-+:?\s*\|?\s*/, line));

              const markdownFence = /^\s{0,3}(`{3,}|~{3,})\s*([\w+#.-]*)/;
              const markdownHeading = /^\s{0,3}(#{1,6})\s+(.*)/;
              const markdownRule = /\s{0,3}([-*_])(?:\s*\1){2,}\s*/;
              const markdownItem = /^(\s*)([-*+]|\d{1,9}[.)])\s+(.*)/;
              const markdownQuote = /^\s{0,3}>\s?(.*)/;

              const markdownStartsBlock = (line, next) =>
                markdownFence.test(line) || markdownHeading.test(line) || Boolean(markdownFullMatch(markdownRule, line)) ||
                markdownQuote.test(line) || markdownItem.test(line) ||
                (line.includes('|') && markdownTableSeparator(next));

              const markdownBlockNodes = (source, depth) => {
                const lines = String(source).replace(/\r\n?/g, '\n').split('\n');
                const out = [];
                let index = 0;
                const blank = (line) => !line || !line.trim();
                if (depth > 6) return [markdownElement('p', null, [document.createTextNode(String(source))])];
                while (index < lines.length) {
                  const line = lines[index];
                  if (blank(line)) {
                    index += 1;
                    continue;
                  }
                  let match = line.match(markdownFence);
                  if (match) {
                    const marker = match[1];
                    const body = [];
                    index += 1;
                    while (index < lines.length && !lines[index].trim().startsWith(marker)) {
                      body.push(lines[index]);
                      index += 1;
                    }
                    index += 1;
                    const code = document.createElement('code');
                    if (match[2]) code.dataset.language = match[2];
                    code.textContent = body.join('\n');
                    out.push(markdownElement('pre', null, [code]));
                    continue;
                  }
                  match = line.match(markdownHeading);
                  if (match) {
                    const level = match[1].length;
                    const heading = markdownElement('p', 'prose-heading md-h' + level, markdownInlineNodes(match[2].replace(/\s+#+\s*(?![\s\S])/, ''), 0));
                    heading.setAttribute('role', 'heading');
                    heading.setAttribute('aria-level', String(Math.min(6, level + 2)));
                    out.push(heading);
                    index += 1;
                    continue;
                  }
                  if (markdownFullMatch(markdownRule, line)) {
                    out.push(document.createElement('hr'));
                    index += 1;
                    continue;
                  }
                  if (line.includes('|') && markdownTableSeparator(lines[index + 1])) {
                    const header = markdownSplitRow(line);
                    const aligns = markdownSplitRow(lines[index + 1]).map((cell) =>
                      cell.startsWith(':') && cell.endsWith(':') ? 'center' : cell.endsWith(':') ? 'right' : cell.startsWith(':') ? 'left' : ''
                    );
                    index += 2;
                    const rows = [];
                    while (index < lines.length && !blank(lines[index]) && lines[index].includes('|')) {
                      rows.push(markdownSplitRow(lines[index]));
                      index += 1;
                    }
                    const cell = (tag, text, column) => {
                      const node = markdownElement(tag, null, markdownInlineNodes(text, 0));
                      if (aligns[column]) node.style.textAlign = aligns[column];
                      return node;
                    };
                    const head = markdownElement('thead', null, [markdownElement('tr', null, header.map((text, column) => cell('th', text, column)))]);
                    const body = markdownElement('tbody', null, rows.map((row) =>
                      markdownElement('tr', null, header.map((_, column) => cell('td', row[column] ?? '', column)))
                    ));
                    out.push(markdownElement('table', 'md-table', [head, body]));
                    continue;
                  }
                  match = line.match(markdownQuote);
                  if (match) {
                    const quoted = [];
                    while (index < lines.length && (match = lines[index].match(markdownQuote))) {
                      quoted.push(match[1]);
                      index += 1;
                    }
                    out.push(markdownElement('blockquote', null, markdownBlockNodes(quoted.join('\n'), depth + 1)));
                    continue;
                  }
                  match = line.match(markdownItem);
                  if (match) {
                    const indent = match[1].length;
                    const ordered = /\d/.test(match[2]);
                    const list = document.createElement(ordered ? 'ol' : 'ul');
                    if (ordered) {
                      const start = parseInt(match[2], 10);
                      if (start !== 1) list.start = start;
                    }
                    const items = [];
                    while (index < lines.length) {
                      const current = lines[index];
                      const item = current.match(markdownItem);
                      if (item && item[1].length === indent && /\d/.test(item[2]) === ordered) {
                        items.push([item[3]]);
                        index += 1;
                      } else if (!blank(current) && items.length && current.match(/^\s*/)[0].length > indent) {
                        items[items.length - 1].push(current.slice(Math.min(current.match(/^\s*/)[0].length, indent + 2)));
                        index += 1;
                      } else if (blank(current) && items.length && index + 1 < lines.length) {
                        const following = lines[index + 1];
                        const nextItem = following.match(markdownItem);
                        const continues =
                          (nextItem && nextItem[1].length === indent && /\d/.test(nextItem[2]) === ordered) ||
                          (!blank(following) && following.match(/^\s*/)[0].length > indent);
                        if (!continues) break;
                        items[items.length - 1].push('');
                        index += 1;
                      } else {
                        break;
                      }
                    }
                    for (const itemLines of items) {
                      const content = markdownBlockNodes(itemLines.join('\n'), depth + 1);
                      const li = document.createElement('li');
                      // A one-paragraph item is written inline, as people expect from a short list.
                      if (content.length && content[0].tagName === 'P' && !content[0].classList.contains('prose-heading')) {
                        li.append(...content[0].childNodes);
                        li.append(...content.slice(1));
                      } else {
                        li.append(...content);
                      }
                      list.append(li);
                    }
                    out.push(list);
                    continue;
                  }
                  const paragraph = [];
                  while (index < lines.length && !blank(lines[index]) &&
                    (!paragraph.length || !markdownStartsBlock(lines[index], lines[index + 1]))) {
                    paragraph.push(lines[index]);
                    index += 1;
                  }
                  const node = document.createElement('p');
                  paragraph.forEach((text, position) => {
                    if (position > 0) node.append(document.createElement('br'));
                    node.append(...markdownInlineNodes(text.trim(), 0));
                  });
                  out.push(node);
                }
                return out;
              };

              // VexArchitecture TextPresentation boundary:
              // - exact text remains owned by the relationship that produced it: canonical/live
              //   response text stays with Conversation/Send, ephemeral reasoning stays session-only;
              // - TextPresentation only asks how that exact text should become human-readable;
              // - one interpretation grammar recognizes presentation patterns in the source text;
              // - current Web realization uses Markdown patterns to form visible text structure;
              // - applying that presentation keeps compatible mounted nodes and changes only the
              //   smallest incompatible visible subtree;
              // - each host surface keeps its own interaction owner: timeline scroll for replies,
              //   reasoningViewport for thinking/process text.
              //
              // TextPresentation names the reusable relationship, not a new truth owner.
              // Markdown is one interpretation grammar; DOM is one platform manifestation.
              // RESPONSE TEXT != REASONING TEXT, even when both use the same TextPresentation.
              //
              // EVOLUTION / REUSE NOTE FOR FUTURE IMPLEMENTERS:
              // Do not duplicate this Web DOM machinery into Android, iOS, another template system,
              // or a non-Markdown presentation just because those realizations do not exist yet.
              // Start from TextPresentation: exact owner-provided text -> recognized presentation
              // meaning -> platform-specific manifestation. Reuse that relationship and keep each
              // platform's concrete realization local. If two or more real consumers need the same
              // presentation structure, that repeated pressure may earn a shared typed
              // TextPresentation structure above the platform renderers. Until then, do not invent
              // a portable AST or make this Web implementation the cross-platform authority.
              //
              // This is not Relay/convergence: no second independently-owned truth is composed here.
              // DOM identity and presentedTextByBody are presentation-local realization/currentness only.
              const sameTextPresentationKind = (current, projected) =>
                current.nodeType === projected.nodeType &&
                (current.nodeType !== 1 || current.tagName === projected.tagName);

              const applyTextPresentationAttributes = (current, projected) => {
                const next = new Map(
                  Array.from(projected.attributes).map((attribute) => [attribute.name, attribute.value])
                );
                for (const attribute of Array.from(current.attributes)) {
                  if (!next.has(attribute.name)) current.removeAttribute(attribute.name);
                }
                for (const [name, value] of next) {
                  if (current.getAttribute(name) !== value) current.setAttribute(name, value);
                }
              };

              const applyTextPresentationNode = (parent, current, projected) => {
                if (!sameTextPresentationKind(current, projected)) {
                  parent.insertBefore(projected, current);
                  current.remove();
                  return projected;
                }
                if (current.nodeType === 3) {
                  if (current.nodeValue !== projected.nodeValue) current.nodeValue = projected.nodeValue;
                  return current;
                }
                applyTextPresentationAttributes(current, projected);
                applyTextPresentationChildren(current, Array.from(projected.childNodes));
                return current;
              };

              const applyTextPresentationChildren = (parent, projectedChildren) => {
                let index = 0;
                for (const projected of projectedChildren) {
                  const current = parent.childNodes[index] || null;
                  if (current) applyTextPresentationNode(parent, current, projected);
                  else parent.append(projected);
                  index += 1;
                }
                while (parent.childNodes.length > projectedChildren.length) {
                  parent.childNodes[parent.childNodes.length - 1].remove();
                }
              };

              const presentedTextByBody = new WeakMap();

              const presentText = (container, source) => {
                const text = String(source ?? '');
                if (presentedTextByBody.get(container) === text) return;
                try {
                  // Reconsider presentation from the exact current source while mutating only the
                  // nested DOM subtrees whose projected structure or content actually changed.
                  applyTextPresentationChildren(container, markdownBlockNodes(text, 0));
                  container.removeAttribute('data-markdown-fallback');
                } catch {
                  // Presentation failure must never erase answer text that already exists.
                  container.replaceChildren(document.createTextNode(text));
                  container.setAttribute('data-markdown-fallback', 'true');
                }
                presentedTextByBody.set(container, text);
              };

              const textPresentationBody = (source) => {
                const body = document.createElement('div');
                body.className = 'text-presentation';
                presentText(body, source);
                return body;
              };

              // Live TextPresentation is frame-batched across all mounted surfaces. The queue is
              // presentation-local only: it does not own source currentness or scroll intent.
              // Each queued surface supplies its own afterPresent continuation so the rightful
              // interaction owner can respond to changed geometry without being collapsed together.
              let liveTextPresentationFrame = 0;
              const liveTextPresentationQueue = new Map();
              const scheduleLiveTextPresentation = (body, source, afterPresent = null) => {
                liveTextPresentationQueue.set(body, { source: String(source ?? ''), afterPresent });
                if (liveTextPresentationFrame) return;
                liveTextPresentationFrame = requestAnimationFrame(() => {
                  liveTextPresentationFrame = 0;
                  const pending = Array.from(liveTextPresentationQueue.entries());
                  liveTextPresentationQueue.clear();
                  for (const [target, presentation] of pending) {
                    if (!target?.isConnected) continue;
                    presentText(target, presentation.source);
                    if (typeof presentation.afterPresent === 'function') presentation.afterPresent();
                  }
                });
              };
              const sentResourceHeaders = (message, resource) => {
                const headers = new Headers();
                headers.set(service.conversationResourceEventRefHeader, String(message.eventRef ?? ''));
                headers.set(service.conversationResourceEventHashHeader, String(message.eventSha256 ?? ''));
                headers.set(service.conversationResourceSequenceHeader, String(Number(message.sequence) || 0));
                headers.set(service.conversationResourceRefHeader, String(resource.resourceRef ?? ''));
                return headers;
              };

              const sentResourceDetail = (metadata) => {
                if (metadata?.status) return resolveText(metadata.status);
                if (metadata?.representation === 'STATIC_IMAGE') {
                  const width = Number(metadata?.widthPixels ?? 0);
                  const height = Number(metadata?.heightPixels ?? 0);
                  return width > 0 && height > 0
                    ? width.toLocaleString(document.documentElement.lang || undefined) +
                        ' × ' +
                        height.toLocaleString(document.documentElement.lang || undefined)
                    : '';
                }
                return '';
              };

              const sentResourceNode = (message, resource) => {
                const card = document.createElement('div');
                card.className = 'sent-resource';
                card.dataset.state = 'bound';

                const summary = document.createElement('button');
                summary.type = 'button';
                summary.className = 'sent-resource-summary';
                summary.title = String(resource.displayName ?? '');

                const name = document.createElement('span');
                name.className = 'sent-resource-name';
                name.textContent = String(resource.displayName ?? '');

                const detail = document.createElement('span');
                detail.className = 'sent-resource-detail';
                detail.hidden = true;

                summary.append(name, detail);

                const preview = document.createElement('div');
                preview.className = 'sent-resource-preview';
                preview.hidden = true;

                let loaded = false;
                summary.addEventListener('click', async () => {
                  if (loaded) {
                    preview.hidden = !preview.hidden;
                    summary.setAttribute('aria-expanded', String(!preview.hidden));
                    return;
                  }

                  card.dataset.state = 'loading';
                  summary.setAttribute('aria-busy', 'true');
                  detail.textContent = '';
                  detail.hidden = true;
                  summary.disabled = true;
                  try {
                    const headers = sentResourceHeaders(message, resource);
                    const metadataResponse = await productFetch(
                      service.conversationResourceMetadataPath,
                      { method: 'GET', headers }
                    );
                    const metadata = await readJson(metadataResponse);
                    detail.textContent = sentResourceDetail(metadata);
                    detail.hidden = !detail.textContent;

                    if (!metadata?.contentAvailable) {
                      card.dataset.state =
                        metadata?.originalCustody === 'INVALID' || metadata?.projectionCustody === 'INVALID'
                          ? 'invalid'
                          : 'missing';
                      return;
                    }

                    const contentResponse = await productFetch(
                      service.conversationResourceContentPath,
                      { method: 'GET', headers }
                    );
                    if (!contentResponse.ok) await readJson(contentResponse);

                    if (metadata.representation === 'STATIC_IMAGE') {
                      const blob = await contentResponse.blob();
                      const image = document.createElement('img');
                      image.className = 'sent-resource-thumbnail';
                      image.loading = 'lazy';
                      image.alt = String(resource.displayName ?? '');
                      const url = URL.createObjectURL(blob);
                      image.addEventListener('load', () => URL.revokeObjectURL(url), { once: true });
                      image.addEventListener('error', () => URL.revokeObjectURL(url), { once: true });
                      image.src = url;
                      preview.replaceChildren(image);
                    } else if (metadata.representation === 'PARSED_TEXT') {
                      const text = await contentResponse.text();
                      const pre = document.createElement('pre');
                      pre.className = 'sent-resource-text-preview';
                      const maximumPreviewCharacters = 6000;
                      pre.textContent =
                        text.length > maximumPreviewCharacters
                          ? text.slice(0, maximumPreviewCharacters) + '\n…'
                          : text;
                      preview.replaceChildren(pre);
                    }

                    loaded = preview.childNodes.length > 0;
                    preview.hidden = !loaded;
                    summary.setAttribute('aria-expanded', String(loaded));
                    card.dataset.state = loaded ? 'reviewed' : 'bound';
                  } catch (error) {
                    card.dataset.state = 'error';
                    detail.textContent = workspaceText(${jsString(VexLifeProdServiceContract.ConversationResourceReviewFailedTextKey)});
                    detail.hidden = false;
                    notify(detail.textContent);
                  } finally {
                    summary.removeAttribute('aria-busy');
                    summary.disabled = false;
                  }
                });

                card.append(summary, preview);
                return card;
              };

              const sentResourcesNode = (message) => {
                const resources =
                  Array.isArray(message?.resources)
                    ? message.resources.filter((resource) => resource && resource.resourceRef && resource.displayName)
                    : [];
                if (!resources.length) return null;

                const tray = document.createElement('div');
                tray.className = 'sent-resources';
                tray.append(...resources.map((resource) => sentResourceNode(message, resource)));
                return tray;
              };

              const messageNode = (message) => {
                const item = document.createElement('li');
                const human = message.role === 'human';
                item.className = 'message ' + (human ? 'message-you' : 'message-vex');
                item.dataset.eventRef = String(message.eventRef ?? '');
                item.dataset.sequence = String(Number(message.sequence) || 0);
                const formedAt = String(message.formedAt ?? '');
                if (!Number.isNaN(Date.parse(formedAt))) {
                  item.dataset.formedAt = formedAt;
                  item.dataset.day = archiveDayKey(new Date(formedAt));
                }

                const index = document.createElement('p');
                index.className = 'message-index';
                index.textContent = '[' + String(Number(message.sequence) || 0).padStart(2, '0') + ']';

                const bubble = document.createElement('div');
                bubble.className = 'bubble';
                if (human) {
                  // What the person wrote is shown exactly as written. Sent resources are a separate
                  // projection of the durable RequestBinding and never rewrite this paragraph.
                  const paragraph = document.createElement('p');
                  paragraph.textContent = String(message.content ?? '');
                  bubble.append(paragraph);
                  const resources = sentResourcesNode(message);
                  if (resources) bubble.append(resources);
                } else {
                  bubble.append(textPresentationBody(message.content));
                }

                const speaker = document.createElement('p');
                speaker.className = 'speaker';
                speaker.textContent = workspaceText(
                  human ? 'workspace.label.conversation-role-you' : 'workspace.label.conversation-role-vex'
                );

                const thought = completedThoughtNode(message);
                if (thought) item.append(index, thought, bubble, speaker);
                else item.append(index, bubble, speaker);
                const reached = reachedLine(message);
                if (reached) item.append(reached);
                return item;
              };

              const waitingNode = (sequence) => {
                const item = document.createElement('li');
                item.className = 'message message-vex waiting';
                item.dataset.hasContent = String(Boolean(state.streamedContent));

                const index = document.createElement('p');
                index.className = 'message-index';
                index.textContent = '[' + String(sequence).padStart(2, '0') + ']';

                const thought = document.createElement('div');
                thought.className = 'thought thinking-now';
                const who = document.createElement('span');
                who.className = 'speaker-inline';
                who.textContent = workspaceText('workspace.label.conversation-role-vex');
                const mark = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
                mark.setAttribute('class', 'thought-mark');
                mark.setAttribute('viewBox', '0 0 16 16');
                mark.innerHTML = '<path d="M8 1.8 14.2 8 8 14.2 1.8 8z"/><path d="M8 5 11 8 8 11 5 8z"/>';
                const label = document.createElement('span');
                label.className = 'thinking-label';
                label.textContent =
                  workspaceText(
                    state.streamPhase === 'CheckingRuntime'
                      ? 'workspace.status.conversation-checking-vex'
                      : state.streamPhase === 'Reconnecting'
                        ? 'workspace.status.conversation-reconnecting-vex'
                        : state.streamPhase === 'Generating' || state.streamPhase === 'Reasoning'
                          ? 'workspace.status.conversation-thinking'
                          : state.streamPhase === 'Responding'
                            ? 'workspace.status.conversation-responding'
                            : 'workspace.status.conversation-preparing'
                  );
                thought.append(who, mark, label);
                // Live process DOM is mounted once for this waiting message. Streaming updates
                // mutate/append inside it; they do not replace the panel or existing containers.
                thought.append(createLiveProcessPanel());
                syncLiveProcessPanel(thought);

                const bubble = document.createElement('div');
                bubble.className = 'bubble';
                if (state.streamedContent) bubble.append(textPresentationBody(state.streamedContent));
                const speaker = document.createElement('p');
                speaker.className = 'speaker';
                speaker.textContent = workspaceText('workspace.label.conversation-role-vex');

                item.append(index, thought, bubble, speaker);
                return item;
              };

              const failedAttemptNode = (attempt, sequence) => {
                const item = document.createElement('li');
                item.className = 'message message-vex failed-attempt';
                item.dataset.failedAttemptKey = String(attempt.idempotencyKey ?? '');

                const index = document.createElement('p');
                index.className = 'message-index';
                index.textContent = '[' + String(sequence).padStart(2, '0') + ']';

                const thought = document.createElement('div');
                thought.className = 'thought';
                const who = document.createElement('span');
                who.className = 'speaker-inline';
                who.textContent = workspaceText('workspace.label.conversation-role-vex');
                const mark = thoughtMark();
                const label = document.createElement('span');
                label.className = 'thinking-label';
                label.textContent = workspaceText('workspace.status.conversation-stopped-before-finishing');
                thought.append(who, mark, label);

                const history =
                  processHistoryNode(
                    attempt.processEntries ?? [],
                    'failed.' + String(attempt.idempotencyKey ?? ''),
                    false
                  );
                if (history) thought.append(history);

                const bubble = document.createElement('div');
                bubble.className = 'bubble';
                const detail = document.createElement('p');
                detail.textContent =
                  attempt.cancelledByPerson
                    ? workspaceText('workspace.status.conversation-stopped')
                    : workspaceText('workspace.description.conversation-failure')
                        .replace('{code}', String(attempt.failureCode ?? 'TURN_FAILED'))
                        .replace('{route}', failureRouteLabel(attempt.exactNextSafeRoute));
                bubble.append(detail);

                const retry = document.createElement('button');
                retry.type = 'button';
                retry.className = 'thought-toggle failed-attempt-retry';
                retry.dataset.failedAttemptKey = String(attempt.idempotencyKey ?? '');
                retry.textContent = workspaceText('workspace.button.conversation-retry');
                retry.disabled = state.sendInFlight;
                bubble.append(retry);

                const speaker = document.createElement('p');
                speaker.className = 'speaker';
                speaker.textContent = workspaceText('workspace.label.conversation-role-vex');

                item.append(index, thought, bubble, speaker);
                return item;
              };

              const ephemeralConversationSurface = ({
                kind,
                exchanges,
                pending,
                emptyHeading,
                emptyNote
              }) => {
                const prefix = kind + '.';
                const messages = (exchanges ?? []).flatMap((exchange, index) => {
                  const humanKey = prefix + String(index * 2 + 1);
                  const vexKey = prefix + String(index * 2 + 2);
                  const reasoning = String(exchange.sealedHumanReasoning ?? '').trim();
                  if (reasoning) state.humanReasoningByResponse.set(vexKey, reasoning);
                  else {
                    state.humanReasoningByResponse.delete(vexKey);
                    state.expandedThoughts.delete(vexKey);
                    state.reasoningViewports.delete('response.' + vexKey);
                  }
                  return [
                    { role: 'human', content: exchange.human, sequence: index * 2 + 1, eventRef: humanKey },
                    { role: 'vex', content: exchange.vex, sequence: index * 2 + 2, eventRef: vexKey }
                  ];
                });
                return {
                  kind,
                  reasoningPrefix: prefix,
                  messages,
                  pending: pending
                    ? {
                        content: pending,
                        sequence: messages.length + 1,
                        eventRef: prefix + 'pending'
                      }
                    : null,
                  failedAttempts: [],
                  emptyHeading,
                  emptyNote
                };
              };

              const currentFailedAttempts = () =>
                state.failedAttemptsByConversation.get(
                  selectedConversationAddressKey()
                ) ?? [];

              const activeConversationSurface = () => {
                if (isVexLabs()) {
                  return ephemeralConversationSurface({
                    kind: 'vex-labs',
                    exchanges: state.vexLabs?.exchanges ?? [],
                    pending: state.vexLabsPending,
                    emptyHeading: workspaceText('workspace.heading.conversation-empty-labs'),
                    emptyNote: workspaceText('workspace.description.conversation-empty-labs')
                  });
                }
                if (isPrivate()) {
                  return ephemeralConversationSurface({
                    kind: 'private',
                    exchanges: state.privateMode?.exchanges ?? [],
                    pending: state.privatePending,
                    emptyHeading: workspaceText('workspace.heading.conversation-empty-private'),
                    emptyNote: workspaceText('workspace.description.conversation-empty-private')
                  });
                }
                const canonicalMessages = state.conversation?.messages ?? [];
                const freshSelected =
                  canonicalMessages.length === 0 &&
                  Boolean(state.freshConversationAddressKey) &&
                  state.freshConversationAddressKey === selectedConversationAddressKey();
                return {
                  kind: 'canonical',
                  reasoningPrefix: null,
                  messages: canonicalMessages,
                  pending: state.pending
                    ? {
                        content: state.pending.content,
                        sequence: nextSequence(),
                        eventRef: 'presentation.pending.' + state.pending.idempotencyKey
                      }
                    : null,
                  failedAttempts: currentFailedAttempts(),
                  emptyHeading: workspaceText(
                    freshSelected
                      ? 'workspace.heading.conversation-fresh'
                      : 'workspace.heading.conversation-empty'
                  ),
                  emptyNote: workspaceText(
                    freshSelected
                      ? 'workspace.description.conversation-fresh'
                      : 'workspace.description.conversation-empty'
                  )
                };
              };

              const pruneInactiveEphemeralReasoning = (activePrefix) => {
                for (const key of Array.from(state.humanReasoningByResponse.keys())) {
                  const ephemeral = key.startsWith('private.') || key.startsWith('vex-labs.');
                  if (!ephemeral || (activePrefix && key.startsWith(activePrefix))) continue;
                  state.humanReasoningByResponse.delete(key);
                  state.expandedThoughts.delete(key);
                  state.reasoningViewports.delete('response.' + key);
                }
              };

              const loadedCanonicalMessages = () =>
                state.conversation?.messages ?? [];

              const conversationIndexForSequence = (messages, sequence) => {
                if (!messages.length || !Number.isSafeInteger(Number(sequence))) return -1;
                const firstSequence = Number(messages[0].sequence);
                const index = Number(sequence) - firstSequence;
                if (
                  !Number.isSafeInteger(index) ||
                  index < 0 ||
                  index >= messages.length ||
                  Number(messages[index]?.sequence) !== Number(sequence)
                ) {
                  return -1;
                }
                return index;
              };

              const ensureConversationDomRange = (messages) => {
                if (!messages.length) {
                  state.conversationDomStartSequence = null;
                  state.conversationDomEndSequence = null;
                  return;
                }
                const firstSequence = Number(messages[0].sequence);
                const lastSequence = Number(messages[messages.length - 1].sequence);
                const startStillLoaded =
                  conversationIndexForSequence(messages, state.conversationDomStartSequence) >= 0;
                const endStillLoaded =
                  conversationIndexForSequence(messages, state.conversationDomEndSequence) >= 0;
                if (
                  state.conversationDomStartSequence == null ||
                  state.conversationDomEndSequence == null ||
                  !startStillLoaded ||
                  !endStillLoaded
                ) {
                  state.conversationDomStartSequence = firstSequence;
                  state.conversationDomEndSequence = lastSequence;
                }
              };

              const conversationDomIndexes = (messages) => {
                ensureConversationDomRange(messages);
                if (!messages.length) return { start: 0, end: -1 };
                let start =
                  conversationIndexForSequence(messages, state.conversationDomStartSequence);
                let end =
                  conversationIndexForSequence(messages, state.conversationDomEndSequence);
                if (start < 0) start = 0;
                if (end < start) end = messages.length - 1;
                return { start, end };
              };

              const conversationAverageMessageHeight = () =>
                Number.isFinite(state.conversationAverageMessageHeight) &&
                state.conversationAverageMessageHeight > 0
                  ? state.conversationAverageMessageHeight
                  : CONVERSATION_DOM_FALLBACK_MESSAGE_HEIGHT;

              const conversationSpacerNode = (direction, messageCount) => {
                if (messageCount <= 0) return null;
                const spacer = document.createElement('li');
                spacer.className = 'timeline-spacer';
                spacer.dataset.direction = direction;
                spacer.setAttribute('aria-hidden', 'true');
                spacer.style.height =
                  Math.max(1, Math.round(messageCount * conversationAverageMessageHeight())) + 'px';
                return spacer;
              };

              const canonicalConversationNodes = (messages) => {
                const ordered = [...messages]
                  .sort((left, right) => Number(left.sequence) - Number(right.sequence));
                const { start, end } = conversationDomIndexes(ordered);
                const mounted = end >= start ? ordered.slice(start, end + 1) : [];
                const nodes = [];
                const topSpacer = conversationSpacerNode('older-loaded', start);
                if (topSpacer) nodes.push(topSpacer);
                nodes.push(...mounted.map(messageNode));
                const bottomSpacer = conversationSpacerNode(
                  'newer-loaded',
                  Math.max(0, ordered.length - end - 1)
                );
                if (bottomSpacer) nodes.push(bottomSpacer);
                return nodes;
              };

              const measureConversationDomHeights = () => {
                if (!ui.timeline) return;
                const heights =
                  Array.from(ui.timeline.querySelectorAll('.message[data-event-ref]'))
                    .map((item) => item.getBoundingClientRect().height)
                    .filter((height) => Number.isFinite(height) && height > 0);
                if (!heights.length) return;
                const observed =
                  heights.reduce((sum, height) => sum + height, 0) /
                  heights.length;
                state.conversationAverageMessageHeight =
                  Number.isFinite(state.conversationAverageMessageHeight) &&
                  state.conversationAverageMessageHeight > 0
                    ? (state.conversationAverageMessageHeight * 0.75) + (observed * 0.25)
                    : observed;
              };

              const conversationHasUnmountedNewer = () => {
                if (
                  state.sendInFlight ||
                  state.pending ||
                  currentFailedAttempts().length > 0
                ) {
                  return false;
                }
                const messages = loadedCanonicalMessages();
                if (!messages.length || state.conversationDomEndSequence == null) return false;
                return Number(state.conversationDomEndSequence) <
                  Number(messages[messages.length - 1].sequence);
              };

              const renderTimeline = ({ restoreViewport = true } = {}) => {
                if (!ui.timeline) return;
                const surface = activeConversationSurface();
                const readAnchor =
                  restoreViewport &&
                  surface.kind === 'canonical' &&
                  !state.timelineFollowTail
                    ? captureTimelineAnchor()
                    : null;
                ui.timeline.dataset.private = String(surface.kind === 'private');
                ui.timeline.dataset.vexLabs = String(surface.kind === 'vex-labs');
                pruneInactiveEphemeralReasoning(surface.reasoningPrefix);

                const nodes =
                  surface.kind === 'canonical'
                    ? canonicalConversationNodes(surface.messages)
                    : surface.messages.map(messageNode);
                let sequence =
                  surface.kind === 'canonical'
                    ? nextSequence()
                    : surface.messages.length + 1;

                for (const attempt of surface.failedAttempts) {
                  nodes.push(messageNode({
                    role: 'human',
                    content: attempt.content,
                    sequence,
                    eventRef: 'presentation.failed.' + attempt.idempotencyKey
                  }));
                  sequence += 1;
                  nodes.push(failedAttemptNode(attempt, sequence));
                  sequence += 1;
                }

                if (surface.pending) {
                  const pendingSequence =
                    surface.kind === 'canonical'
                      ? sequence
                      : surface.pending.sequence;
                  nodes.push(messageNode({
                    role: 'human',
                    content: surface.pending.content,
                    sequence: pendingSequence,
                    eventRef: surface.pending.eventRef
                  }));
                  nodes.push(waitingNode(pendingSequence + 1));
                }

                if (!nodes.length) {
                  const empty = document.createElement('li');
                  empty.className = 'timeline-empty';
                  const heading = document.createElement('p');
                  heading.className = 'timeline-empty-heading';
                  heading.textContent = surface.emptyHeading;
                  const note = document.createElement('p');
                  note.textContent = surface.emptyNote;
                  empty.append(heading, note);
                  nodes.push(empty);
                }

                ui.timeline.replaceChildren(...nodes);
                restoreReasoningViewports();
                measureConversationDomHeights();
                if (restoreViewport) {
                  if (readAnchor?.eventRef) restoreTimelineAnchor(readAnchor);
                  else applyTimelineViewport();
                }
                markReading();
                updateConversationDayJump();
              };

              const updateLiveTurn = () => {
                const item = ui.timeline.querySelector('.message.waiting');
                if (!item) {
                  renderTimeline();
                  return;
                }

                item.dataset.hasContent = String(Boolean(state.streamedContent));
                const label = item.querySelector('.thinking-label');
                if (label) {
                  label.textContent =
                    workspaceText(
                      state.streamPhase === 'CheckingRuntime'
                        ? 'workspace.status.conversation-checking-vex'
                        : state.streamPhase === 'Reconnecting'
                          ? 'workspace.status.conversation-reconnecting-vex'
                          : state.streamPhase === 'Generating' || state.streamPhase === 'Reasoning'
                            ? 'workspace.status.conversation-thinking'
                            : state.streamPhase === 'Responding'
                              ? 'workspace.status.conversation-responding'
                              : 'workspace.status.conversation-preparing'
                    );
                }

                const thought = item.querySelector('.thinking-now');
                // Preserve live DOM identity while Vex streams. This is a continuation of the
                // T004 scroll-ownership fix: state restoration cannot compensate for destroying
                // the element a human is actively scrolling/dragging.
                if (thought) syncLiveProcessPanel(thought);

                const bubble = item.querySelector('.bubble');
                let body = bubble?.querySelector('.text-presentation');
                if (state.streamedContent) {
                  if (!body && bubble) {
                    body = textPresentationBody('');
                    bubble.append(body);
                  }
                  if (body) scheduleLiveTextPresentation(body, state.streamedContent, () => applyTimelineViewport(false));
                } else if (body) {
                  body.remove();
                }

                applyTimelineViewport(false);
              };

              const renderTicket = () => {
                const context = state.browserContext;
                const visible = state.includePage && context;
                ui.ticket.hidden = !visible;
                if (!visible) return;
                ui.ticket.dataset.state = 'Ready';
                ui.ticketTitle.textContent = context.title || workspaceText('workspace.label.context-receipt-included-page');
                ui.ticketLine.textContent = workspaceText('workspace.description.context-receipt-next-turn');
                ui.ticketUrl.textContent = context.pageUrl;
                ui.ticketHash.textContent = '';
                ui.ticketView.dataset.contextReady = 'true';
              };

              // Private mode: semantics and copy come from the service (VexLifePrivateModeFamily). The
              // private transcript exists only in the running service; this renderer only shows it.
              const isPrivate = () => state.privateMode?.state === ${jsString(VexLifePrivateModeFamily.StatePrivate)};

              const renderPrivate = () => {
                const display = state.privateMode?.display;
                const privateNow = isPrivate();
                renderCompanionHead();
                ui.privateMode.setAttribute('aria-pressed', String(privateNow));
                ui.privateMode.dataset.private = String(privateNow);
                const privateLabel =
                  display ? resolveText(display.label) : workspaceText('workspace.status.private-kept');
                ui.privateModeLabel.textContent = privateLabel;
                const detail = display ? resolveText(display.detail) : workspaceText('workspace.description.private-kept');
                const primaryLabel = display ? resolveText(display.primaryLabel) : workspaceText('workspace.button.private-begin');
                ui.privateMode.title = detail + ' (' + primaryLabel + ')';
                ui.privateMode.setAttribute(
                  'aria-label',
                  workspaceText('workspace.label.conversation-persistence') + ': ' + privateLabel + '. ' + primaryLabel + '.'
                );
                ui.privateMode.disabled = !display || state.privateInFlight;
                root.dataset.vexPrivate = String(privateNow);
                ui.privateBanner.hidden = !privateNow;
                if (!privateNow) return;
                ui.privateBannerText.textContent =
                  display?.banner ? resolveText(display.banner) : workspaceText('workspace.description.private-banner');
                const notes = (state.privateMode?.keptNotes ?? []).map((note) => {
                  const item = document.createElement('li');
                  item.textContent = workspaceText('workspace.label.private-note-kept').replace('{note}', String(note));
                  return item;
                });
                ui.privateNotes.replaceChildren(...notes);
                const proposal = state.privateMode?.proposedNoteOrNull;
                ui.privateProposal.hidden = !proposal;
                ui.privateProposalText.textContent = proposal
                  ? workspaceText('workspace.label.private-note-proposal').replace('{note}', String(proposal))
                  : '';
                ui.privatePropose.hidden = Boolean(proposal);
                ui.privatePropose.disabled = state.privateInFlight || !(state.privateMode?.exchanges ?? []).length;
                ui.privateKeep.disabled = state.privateInFlight;
                ui.privateDecline.disabled = state.privateInFlight;
              };

              // Presentation-local ordering only. Private meaning remains in its Family/runtime.
              let privateStreamSequence = 0;

              const applyPrivateProjection = (projection) => {
                const wasPrivate = isPrivate();
                const previousPrivateExchangeCount =
                  Number(state.privateMode?.exchanges?.length ?? 0);
                state.privateMode = projection;
                const privateNow = isPrivate();
                const privateExchangeCount =
                  Number(state.privateMode?.exchanges?.length ?? 0);
                renderPrivate();
                if (
                  wasPrivate !== privateNow ||
                  previousPrivateExchangeCount !== privateExchangeCount
                ) {
                  renderTimeline();
                }
                if (wasPrivate !== privateNow) renderComposer();
                if (state.app === apps.archives) renderArchives();
                return projection;
              };

              const applyPrivateSnapshot = (projection, observedSequence) => {
                if (privateStreamSequence !== observedSequence) return projection;
                return applyPrivateProjection(projection);
              };

              const loadPrivate = async () => {
                const observedSequence = privateStreamSequence;
                const response = await productFetch(service.privatePath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                return applyPrivateSnapshot(
                  await readJson(response),
                  observedSequence
                );
              };

              const observePrivate = async () => {
                for (;;) {
                  try {
                    const response = await productFetch(service.privateEventsPath, {
                      headers: { accept: 'text/event-stream' },
                      cache: 'no-store'
                    });
                    if (!response.ok) {
                      await readJson(response);
                      throw new Error(workspaceText('workspace.status.private-change-failed'));
                    }
                    await readEventStream(response, (projection) => {
                      privateStreamSequence += 1;
                      applyPrivateProjection(projection);
                      return false;
                    });
                  } catch {
                    // Private owner State is retained by the service-local realization. Reconnect
                    // only this presentation subscriber instead of sampling Private on a timer.
                  }
                  await new Promise((resolve) => window.setTimeout(resolve, 250));
                }
              };

              const privatePost = async (path, body) => {
                state.privateInFlight = true;
                renderPrivate();
                const observedSequence = privateStreamSequence;
                try {
                  const response = await effectFetch(path, {
                    method: 'POST',
                    headers: { 'content-type': 'application/json', accept: 'application/json' },
                    body: JSON.stringify(body ?? {})
                  });
                  const value = await readJson(response);
                  applyPrivateSnapshot(value?.private ?? value, observedSequence);
                } finally {
                  state.privateInFlight = false;
                }
                renderPrivate();
                renderTimeline();
                renderComposer();
                if (state.app === apps.archives) renderArchives();
              };

              const togglePrivate = async () => {
                const controlRef = state.privateMode?.display?.primaryControlRef;
                if (!controlRef || state.privateInFlight || state.sendInFlight) return;
                try {
                  await privatePost(service.privateControlPath, {
                    controlRef,
                    requestRef: 'request.vexlife-prod.private.' + crypto.randomUUID().toLowerCase()
                  });
                  notify(workspaceText(isPrivate()
                    ? 'workspace.status.private-enabled-notice'
                    : 'workspace.status.private-disabled-notice'));
                } catch (error) {
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.private-change-failed'));
                  await loadPrivate().catch(() => {});
                }
              };

              const sendPrivate = async () => {
                const content = ui.draft.value.trim();
                if (!content || state.privateInFlight) return;
                state.privatePending = content;
                ui.draft.value = '';
                sizeDraft();
                renderTimeline();
                try {
                  if (speech.settings.enabled) audioContext();
                  await privatePost(service.privateSendPath, { content });
                  const exchanges = state.privateMode?.exchanges ?? [];
                  if (speech.settings.enabled && exchanges.length) {
                    enqueueSpeech(exchanges[exchanges.length - 1].vex, 'private.' + exchanges.length * 2);
                  }
                } catch (error) {
                  if (!ui.draft.value) ui.draft.value = content;
                  sizeDraft();
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.private-send-failed'));
                } finally {
                  state.privatePending = null;
                  renderTimeline();
                  renderComposer();
                }
              };

              // The left pane shows one app at a time. Choosing an app is presentation state only.
              const inSourceTemplate = (pageUrl) =>
                Boolean(pageUrl) && apps.sourceTemplateScopes.some((scope) => String(pageUrl).startsWith(scope));

              const renderApp = () => {
                const app = state.app;
                ui.appSelector.value = app;
                ui.archives.hidden = app !== apps.archives;
                ui.vexContext.hidden = app !== apps.vexContext;
                ui.viewport.hidden = app === apps.archives || app === apps.vexContext;
                ui.addressForm.dataset.app = app;
                ui.query.disabled = app === apps.archives || app === apps.vexContext;
                if (app === apps.archives || app === apps.vexContext) ui.frameStatus.hidden = true;
                root.dataset.vexApp = app;
                if (app === apps.archives) renderArchives();
                if (app === apps.vexContext) renderVexContext();
              };

              const conversationAddressKey = (threadRef, channelRef) =>
                String(threadRef ?? '') + '|' + String(channelRef ?? '');

              const selectedConversationAddressKey = () =>
                conversationAddressKey(
                  state.conversationNavigation?.selectedThreadRef,
                  state.conversationNavigation?.selectedChannelRef
                );

              const conversationMinuteKey = (entry) => {
                const formedAt = String(entry?.formedAt ?? '');
                const millis = Date.parse(formedAt);
                return !formedAt || Number.isNaN(millis)
                  ? ''
                  : String(Math.floor(millis / 60_000));
              };

              const conversationPresentationOrder = (entries) =>
                [...(entries ?? [])].sort((left, right) => {
                  const leftTime = Date.parse(String(left?.formedAt ?? ''));
                  const rightTime = Date.parse(String(right?.formedAt ?? ''));
                  const leftValid = !Number.isNaN(leftTime);
                  const rightValid = !Number.isNaN(rightTime);
                  if (leftValid && rightValid && leftTime !== rightTime) return rightTime - leftTime;
                  if (leftValid !== rightValid) return leftValid ? -1 : 1;
                  return conversationAddressKey(left?.threadRef, left?.channelRef)
                    .localeCompare(conversationAddressKey(right?.threadRef, right?.channelRef));
                });

              const conversationMinuteCollisionCounts = (entries) => {
                const counts = new Map();
                for (const entry of entries ?? []) {
                  if (String(entry?.title ?? '').trim()) continue;
                  const minuteKey = conversationMinuteKey(entry);
                  if (!minuteKey) continue;
                  counts.set(minuteKey, Number(counts.get(minuteKey) ?? 0) + 1);
                }
                return counts;
              };

              const conversationTimeLabel = (entry, minuteCollisions = null) => {
                const formedAt = String(entry?.formedAt ?? '');
                const millis = Date.parse(formedAt);
                if (!formedAt || Number.isNaN(millis)) {
                  return workspaceText('workspace.label.companion-mode-conversation');
                }
                const options = {
                  month: 'short',
                  day: 'numeric',
                  hour: 'numeric',
                  minute: '2-digit'
                };
                const minuteKey = conversationMinuteKey(entry);
                if (
                  minuteKey &&
                  Number(minuteCollisions?.get(minuteKey) ?? 0) > 1
                ) {
                  options.second = '2-digit';
                }
                return new Date(millis).toLocaleString(
                  document.documentElement.lang || undefined,
                  options
                );
              };

              const conversationOptionLabel = (entry, minuteCollisions = null) => {
                const title = String(entry?.title ?? '').trim();
                return title || conversationTimeLabel(entry, minuteCollisions);
              };

              const conversationNavigationRenderIdentity = (navigation) =>
                [
                  String(navigation?.state ?? ''),
                  String(navigation?.selectedThreadRef ?? ''),
                  String(navigation?.selectedChannelRef ?? ''),
                  ...(navigation?.conversations ?? []).flatMap((entry) => [
                    String(entry?.threadRef ?? ''),
                    String(entry?.channelRef ?? ''),
                    String(entry?.formedAt ?? ''),
                    String(entry?.title ?? ''),
                    String(entry?.historicalReachAllowed !== false)
                  ])
                ].join('|');

              const conversationTitleDimensionRef = (threadRef, channelRef) =>
                'title:' + conversationAddressKey(threadRef, channelRef);

              const conversationHistoricalReachDimensionRef = (threadRef) =>
                'historical-reach:' + String(threadRef ?? '');

              const conversationNavigationDimensions = (navigation) => {
                const dimensions = {
                  selection:
                    navigation
                      ? conversationAddressKey(
                          navigation.selectedThreadRef,
                          navigation.selectedChannelRef
                        )
                      : null
                };
                for (const entry of navigation?.conversations ?? []) {
                  dimensions[
                    conversationTitleDimensionRef(
                      entry?.threadRef,
                      entry?.channelRef
                    )
                  ] = String(entry?.title ?? '');
                  dimensions[
                    conversationHistoricalReachDimensionRef(
                      entry?.threadRef
                    )
                  ] = String(entry?.historicalReachAllowed !== false);
                }
                return dimensions;
              };

              const conversationNavigationConvergenceRelay =
                createProjectionConvergenceRelay(
                  'relay.vexlife.web.conversation-navigation-projection',
                  () =>
                    state.conversationNavigation
                      ? conversationNavigationRenderIdentity(state.conversationNavigation)
                      : null,
                  () => conversationNavigationDimensions(state.conversationNavigation)
                );

              const archiveDayKey = (date) =>
                date.getFullYear() + '-' + String(date.getMonth() + 1).padStart(2, '0') + '-' + String(date.getDate()).padStart(2, '0');

              const conversationDayLabel = (formedAt) => {
                const date = new Date(String(formedAt ?? ''));
                if (Number.isNaN(date.getTime())) return '';
                return date.toLocaleDateString(
                  document.documentElement.lang || undefined,
                  { weekday: 'short', year: 'numeric', month: 'short', day: 'numeric' }
                );
              };

              const updateConversationDayJump = () => {
                if (
                  !ui.conversationDayJump ||
                  !ui.timeline ||
                  isPrivate() ||
                  isVexLabs()
                ) {
                  if (ui.conversationDayJump) ui.conversationDayJump.hidden = true;
                  return;
                }
                const timelineRect = ui.timeline.getBoundingClientRect();
                const visible = Array.from(
                  ui.timeline.querySelectorAll('.message[data-day][data-formed-at]')
                ).find((item) => item.getBoundingClientRect().bottom >= timelineRect.top);
                const day = String(visible?.dataset.day ?? '');
                const formedAt = String(visible?.dataset.formedAt ?? '');
                if (!day || !formedAt) {
                  ui.conversationDayJump.hidden = true;
                  ui.conversationDayJump.textContent = '';
                  ui.conversationDayJump.dataset.day = '';
                  return;
                }
                const label = conversationDayLabel(formedAt);
                ui.conversationDayJump.hidden = !label;
                ui.conversationDayJump.textContent = label;
                ui.conversationDayJump.dataset.day = day;
                ui.conversationDayJump.title = label;
                ui.conversationDayJump.setAttribute('aria-label', label);
              };

              const jumpConversationToDayStart = async (dayKey) => {
                if (
                  !dayKey ||
                  !ui.timeline ||
                  !ui.conversationDayJump ||
                  isPrivate() ||
                  isVexLabs()
                ) return;

                ui.conversationDayJump.setAttribute('aria-busy', 'true');
                ui.conversationDayJump.disabled = true;
                try {
                  let sourceLoads = 0;
                  while (
                    state.conversationWindowHasOlder &&
                    sourceLoads < 512
                  ) {
                    const loaded = loadedCanonicalMessages();
                    const oldest = loaded[0] ?? null;
                    if (
                      !oldest ||
                      Number.isNaN(Date.parse(oldest.formedAt)) ||
                      archiveDayKey(new Date(oldest.formedAt)) !== dayKey
                    ) {
                      break;
                    }
                    const before = String(state.conversationWindowOldestReturned ?? '');
                    await loadOlderConversation();
                    sourceLoads += 1;
                    if (String(state.conversationWindowOldestReturned ?? '') === before) break;
                  }

                  const messages = loadedCanonicalMessages();
                  const targetIndex = messages.findIndex((message) =>
                    !Number.isNaN(Date.parse(message.formedAt)) &&
                    archiveDayKey(new Date(message.formedAt)) === dayKey
                  );
                  if (targetIndex < 0) return;

                  const targetSequence = Number(messages[targetIndex].sequence);
                  const start = Math.max(0, targetIndex - 4);
                  const end = Math.min(
                    messages.length - 1,
                    start + CONVERSATION_DOM_DEVELOPMENT_MESSAGES - 1
                  );
                  state.timelineFollowTail = false;
                  state.conversationDomAdjusting = true;
                  try {
                    setConversationDomRangeByIndexes(messages, start, end);
                    renderTimeline({ restoreViewport: false });
                  } finally {
                    state.conversationDomAdjusting = false;
                  }

                  const target = Array.from(
                    ui.timeline.querySelectorAll('.message[data-sequence]')
                  ).find((item) => Number(item.dataset.sequence) === targetSequence);
                  if (target) {
                    const timelineRect = ui.timeline.getBoundingClientRect();
                    const delta = target.getBoundingClientRect().top - timelineRect.top;
                    ui.timeline.scrollTop += delta;
                    state.timelineScrollTop = ui.timeline.scrollTop;
                    ui.jumpLatest.hidden = false;
                    updateConversationDayJump();
                  }
                } finally {
                  ui.conversationDayJump.removeAttribute('aria-busy');
                  ui.conversationDayJump.disabled = false;
                }
              };

              const renderArchives = () => {
                if (!ui.archivesThreads) return;

                if (ui.archivesThreads) {
                  const navigation = state.conversationNavigation;
                  const conversations =
                    conversationPresentationOrder(navigation?.conversations ?? []);
                  const minuteCollisions =
                    conversationMinuteCollisionCounts(conversations);
                  const selectedKey = conversationAddressKey(
                    navigation?.selectedThreadRef,
                    navigation?.selectedChannelRef
                  );
                  const pendingRetirement =
                    state.conversationRetirementPending &&
                    conversations.some((entry) =>
                      conversationAddressKey(entry?.threadRef, entry?.channelRef) ===
                        conversationAddressKey(
                          state.conversationRetirementPending.threadRef,
                          state.conversationRetirementPending.channelRef
                        )
                    )
                      ? state.conversationRetirementPending
                      : null;
                  const disabled =
                    state.conversationNavigationInFlight ||
                    state.conversationTitleRequestInFlight ||
                    state.sendInFlight ||
                    state.conversationTurn?.display?.active ||
                    state.privateInFlight ||
                    Boolean(state.vexLabsInFlight) ||
                    Boolean(pendingRetirement);
                  if (
                    state.archivesOpenActionKey &&
                    !conversations.some((entry) =>
                      conversationAddressKey(entry?.threadRef, entry?.channelRef) ===
                        state.archivesOpenActionKey
                    )
                  ) {
                    state.archivesOpenActionKey = null;
                  }
                  const threadItems = conversations.map((entry) => {
                    const item = document.createElement('li');
                    item.className = 'archives-thread';
                    const entryKey =
                      conversationAddressKey(entry.threadRef, entry.channelRef);
                    const current =
                      conversationAddressKey(entry.threadRef, entry.channelRef) === selectedKey;
                    const title = String(entry?.title ?? '').trim();
                    const timeLabel =
                      conversationTimeLabel(entry, minuteCollisions);
                    const deleting =
                      Boolean(pendingRetirement) &&
                      conversationAddressKey(entry.threadRef, entry.channelRef) ===
                        conversationAddressKey(
                          pendingRetirement.threadRef,
                          pendingRetirement.channelRef
                        );
                    item.dataset.current = String(current);

                    const main = document.createElement('div');
                    main.className = 'archives-thread-main';

                    const select = document.createElement('button');
                    select.type = 'button';
                    select.className = 'archives-thread-select';
                    select.dataset.threadRef = String(entry.threadRef ?? '');
                    select.dataset.channelRef = String(entry.channelRef ?? '');
                    select.setAttribute('aria-current', String(current));
                    select.disabled = disabled || current;
                    select.title = String(entry.threadRef ?? '');

                    const label = document.createElement('span');
                    label.className = 'archives-thread-label';
                    label.textContent =
                      conversationOptionLabel(entry, minuteCollisions);
                    const meta = document.createElement('span');
                    meta.className = 'archives-thread-meta';
                    meta.textContent = current
                      ? (title && timeLabel
                          ? workspaceText('workspace.label.conversation-current-time')
                              .replace('{time}', timeLabel)
                          : workspaceText('workspace.label.conversation-current'))
                      : (title ? timeLabel : '');
                    select.append(label, meta);
                    select.addEventListener('click', () => {
                      if (select.disabled) return;
                      void applyConversationNavigationControl({
                        controlRef: ${jsString(VexLifeConversationNavigationFamily.ControlSelect)},
                        threadRef: select.dataset.threadRef,
                        channelRef: select.dataset.channelRef
                      });
                    });

                    const actions = document.createElement('details');
                    actions.className = 'archives-thread-actions';
                    actions.dataset.conversationKey = entryKey;
                    actions.open = state.archivesOpenActionKey === entryKey;
                    actions.addEventListener('toggle', () => {
                      if (actions.open) {
                        state.archivesOpenActionKey = entryKey;
                        for (const other of ui.archivesThreads.querySelectorAll(
                          '.archives-thread-actions[open]'
                        )) {
                          if (other !== actions) other.open = false;
                        }
                      } else if (state.archivesOpenActionKey === entryKey) {
                        state.archivesOpenActionKey = null;
                      }
                    });
                    const summary = document.createElement('summary');
                    summary.className = 'archives-thread-actions-trigger';
                    summary.textContent = '⋯';
                    summary.setAttribute(
                      'aria-label',
                      workspaceText('workspace.button.conversation-options')
                    );
                    summary.title = workspaceText('workspace.button.conversation-options');
                    summary.setAttribute('aria-disabled', String(disabled));
                    summary.addEventListener('click', (event) => {
                      if (disabled) event.preventDefault();
                    });
                    const menu = document.createElement('div');
                    menu.className = 'archives-thread-actions-menu';

                    const rename = document.createElement('button');
                    rename.type = 'button';
                    rename.className = 'archives-thread-action';
                    rename.dataset.vexKey = 'workspace.button.conversation-rename';
                    rename.textContent = workspaceText('workspace.button.conversation-rename');
                    rename.disabled = disabled;
                    rename.addEventListener('click', () => {
                      if (rename.disabled) return;
                      const proposed = window.prompt(
                        workspaceText('workspace.description.conversation-title-prompt'),
                        title
                      );
                      if (proposed === null) return;
                      const nextTitle = String(proposed).trim();
                      if (!nextTitle) return;
                      actions.open = false;
                      void applyConversationTitleControl(
                        entry,
                        ${jsString(VexLifeConversationTitleFamily.ControlRename)},
                        nextTitle
                      );
                    });
                    menu.append(rename);

                    if (title) {
                      const clearTitle = document.createElement('button');
                      clearTitle.type = 'button';
                      clearTitle.className = 'archives-thread-action';
                      clearTitle.dataset.vexKey = 'workspace.button.conversation-title-clear';
                      clearTitle.textContent = workspaceText('workspace.button.conversation-title-clear');
                      clearTitle.disabled = disabled;
                      clearTitle.addEventListener('click', () => {
                        if (clearTitle.disabled) return;
                        actions.open = false;
                        void applyConversationTitleControl(
                          entry,
                          ${jsString(VexLifeConversationTitleFamily.ControlClear)},
                          null
                        );
                      });
                      menu.append(clearTitle);
                    }

                    const reachAllowed = entry.historicalReachAllowed !== false;
                    const reachPending =
                      state.conversationNavigationPendingKind === 'reach' &&
                      state.conversationNavigationPendingThreadRef === String(entry.threadRef ?? '');
                    const reach = document.createElement('button');
                    reach.type = 'button';
                    reach.className = 'archives-thread-reach';
                    reach.setAttribute('role', 'switch');
                    reach.setAttribute('aria-checked', String(reachAllowed));
                    reach.setAttribute('aria-busy', String(reachPending));
                    reach.disabled = disabled;
                    reach.dataset.vexKey = reachAllowed
                      ? 'workspace.button.conversation-reach-disable'
                      : 'workspace.button.conversation-reach-enable';
                    const reachLabel = document.createElement('span');
                    reachLabel.className = 'archives-thread-reach-label';
                    reachLabel.textContent = workspaceText('workspace.label.conversation-reach');
                    const reachState = document.createElement('span');
                    reachState.className = 'archives-thread-reach-state';
                    reachState.textContent = reachPending
                      ? workspaceText('workspace.status.conversation-access-updating')
                      : workspaceText(reachAllowed
                          ? 'workspace.status.conversation-reach-on'
                          : 'workspace.status.conversation-reach-off');
                    const reachNote = document.createElement('span');
                    reachNote.className = 'archives-thread-reach-note';
                    reachNote.textContent = workspaceText(reachAllowed
                      ? 'workspace.description.conversation-reach-on'
                      : 'workspace.description.conversation-reach-off');
                    const reachAction = workspaceText(reachAllowed
                      ? 'workspace.button.conversation-reach-disable'
                      : 'workspace.button.conversation-reach-enable');
                    reach.setAttribute(
                      'aria-label',
                      workspaceText('workspace.label.conversation-reach') + ': ' +
                        workspaceText(reachAllowed
                          ? 'workspace.status.conversation-reach-on'
                          : 'workspace.status.conversation-reach-off') +
                        '. ' + reachAction
                    );
                    reach.title = reachAction;
                    reach.replaceChildren(reachLabel, reachState, reachNote);
                    reach.addEventListener('click', () => {
                      if (reach.disabled) return;
                      actions.open = false;
                      void applyConversationHistoricalReachControl(
                        String(entry.threadRef ?? ''),
                        !reachAllowed
                      );
                    });
                    menu.append(reach);

                    const remove = document.createElement('button');
                    remove.type = 'button';
                    remove.className = 'archives-thread-action archives-thread-delete';
                    remove.dataset.vexRef =
                      ${jsString(VexLifeWebP1.ArchivesDeleteConversation.identity.ref)};
                    remove.dataset.vexKey = 'workspace.button.conversation-delete';
                    remove.setAttribute('aria-busy', String(deleting));
                    remove.textContent = workspaceText(
                      deleting
                        ? 'workspace.status.conversation-deleting'
                        : 'workspace.button.conversation-delete'
                    );
                    remove.disabled =
                      state.conversationRetirementRequestInFlight ||
                      state.conversationNavigationInFlight ||
                      state.conversationTitleRequestInFlight ||
                      state.sendInFlight ||
                      state.conversationTurn?.display?.active ||
                      state.privateInFlight ||
                      Boolean(state.vexLabsInFlight) ||
                      Boolean(pendingRetirement && !deleting);
                    remove.addEventListener('click', () => {
                      if (remove.disabled) return;
                      const retirementRef =
                        deleting
                          ? pendingRetirement.retirementRef
                          : 'retirement.presentation.' + String(entry.threadRef ?? '');
                      if (
                        !deleting &&
                        !window.confirm(
                          workspaceText('workspace.description.conversation-delete-confirm') +
                            (current
                              ? '\n\n' +
                                workspaceText('workspace.button.conversation-new') +
                                ': ' +
                                workspaceText('workspace.description.conversation-fresh')
                              : '')
                        )
                      ) {
                        return;
                      }
                      actions.open = false;
                      remove.disabled = true;
                      void deleteConversationFromArchives(
                        entry,
                        current,
                        retirementRef
                      );
                    });
                    menu.append(remove);

                    actions.append(summary, menu);
                    main.append(select, actions);
                    item.append(main);
                    return item;
                  });
                  ui.archivesThreads.replaceChildren(...threadItems);
                }

                ui.archivesSummary.textContent =
                  state.conversationNavigation
                    ? workspaceText('workspace.description.archives-empty')
                    : workspaceText('workspace.status.archives-checking');
                if (ui.archivesTimeline) {
                  ui.archivesTimeline.hidden = true;
                  ui.archivesTimeline.replaceChildren();
                }
              };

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

              const profileDefinitionFromForm = () => {
                const mode = String(ui.contextProfileFoundationMode.value || 'PRODUCT_DEFAULT');
                const foundationText =
                  mode === ${jsString(VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)}
                    ? String(ui.contextProfileFoundationText.value ?? '').trim()
                    : '';
                return {
                  schemaVersion: 'vexlife-prod.context-profile/v1',
                  name: String(ui.contextProfileName.value ?? '').trim() || workspaceText('workspace.label.context-profile-new-name-default'),
                  description: '',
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
                ui.contextProfileSave.disabled = active.productDefault || state.contextProfileInFlight;
                ui.contextProfileSaveAs.disabled = state.contextProfileInFlight;
                ui.contextProfileRestore.disabled = state.contextProfileInFlight;
                ui.contextProfileHome.disabled = state.contextProfileInFlight;
                ui.contextProfileFoundationField.hidden =
                  ui.contextProfileFoundationMode.value !== ${jsString(VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)};
                ui.contextProcessRetentionSelect.value = state.contextProcessRetention;
                if (!state.contextProfileDirty) {
                  ui.contextProfileName.value = active.definition.name;
                  ui.contextProfileFoundationMode.value = active.definition.foundationMode;
                  ui.contextProfileFoundationText.value = active.definition.foundationText || '';
                  ui.contextProfileFoundationField.hidden =
                    active.definition.foundationMode !== ${jsString(VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)};
                  ui.contextProfileNote.textContent =
                    active.productDefault
                      ? workspaceText('workspace.description.context-profile-default-note')
                      : workspaceText('workspace.description.context-profile-saved-note');
                }
                const card = ui.contextProfileName.closest('.context-profile-card');
                if (card) card.dataset.dirty = String(state.contextProfileDirty);
              };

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

                // Foundation: Product source remains present; a profile may add a personal extension.
                ui.contextFoundationBody.replaceChildren();
                const productField = prompt.foundationalField;
                const profileMode = prompt.contextProfileFoundationMode ?? 'PRODUCT_DEFAULT';
                ui.contextFoundationStatus.textContent =
                  productField?.state === 'CARRIED' || productField?.state === 'CARRIED_PARTIAL'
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
                    profileMode === ${jsString(VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)}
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

              const loadContextProfiles = async () => {
                const response = await productFetch(service.contextProfilesPath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                state.contextProfiles = await readJson(response);
                state.contextProfileDirty = false;
                renderVexContext();
                return state.contextProfiles;
              };

              const loadFoundationalField = async () => {
                const response = await productFetch(service.foundationalFieldPath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                state.foundationalField = await readJson(response);
                renderVexContext();
                return state.foundationalField;
              };

              const contextProfileControl = async (controlRef, body = {}) => {
                if (state.contextProfileInFlight) return null;
                state.contextProfileInFlight = true;
                renderContextProfile();
                try {
                  const response = await effectFetch(service.contextProfilesControlPath, {
                    method: 'POST',
                    headers: { 'content-type': 'application/json', accept: 'application/json' },
                    body: JSON.stringify({ controlRef, ...body })
                  });
                  const result = await readJson(response);
                  state.contextProfiles = result.profiles;
                  state.contextProfileDirty = false;
                  renderVexContext();
                  return result;
                } finally {
                  state.contextProfileInFlight = false;
                  renderContextProfile();
                }
              };

              const loadVexLabs = async (resetDraft = false) => {
                const response = await productFetch(service.vexLabsPath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                state.vexLabs = await readJson(response);
                if (resetDraft || !state.vexLabsDraft) {
                  const defaults = state.vexLabs.defaults;
                  state.vexLabsDraft = {
                    inputTokenBudget: Number(defaults.inputTokenBudget),
                    maximumMemoryTokens: Number(defaults.maximumMemoryTokens),
                    memoryMode: String(state.vexLabs.memoryMode ?? defaults.memoryMode)
                  };
                }
                renderVexLabs();
                if (isVexLabs()) renderTimeline();
                return state.vexLabs;
              };

              const vexLabsControl = async (controlRef, resetDraft = false) => {
                if (state.vexLabsInFlight) return null;
                state.vexLabsInFlight = true;
                renderVexLabs();
                try {
                  const response = await effectFetch(service.vexLabsControlPath, {
                    method: 'POST',
                    headers: { 'content-type': 'application/json', accept: 'application/json' },
                    body: JSON.stringify({ controlRef })
                  });
                  const result = await readJson(response);
                  state.vexLabs = result.projection;
                  state.vexLabsLastResult = null;
                  if (resetDraft) {
                    const defaults = state.vexLabs.defaults;
                    state.vexLabsDraft = {
                      inputTokenBudget: Number(defaults.inputTokenBudget),
                      maximumMemoryTokens: Number(defaults.maximumMemoryTokens),
                      memoryMode: String(defaults.memoryMode)
                    };
                  }
                  return result;
                } finally {
                  state.vexLabsInFlight = false;
                  renderVexLabs();
                  renderTimeline();
                  renderComposer();
                }
              };

              const saveVexLabsSupportedSettings = async () => {
                const draft = ensureVexLabsDraft();
                if (!vexLabsDraftMatchesLastTest()) {
                  notify(workspaceText('workspace.status.vex-labs-test-before-save'));
                  return;
                }
                const active = currentContextProfile();
                if (!active) {
                  notify(workspaceText('workspace.status.vex-labs-profile-not-loaded'));
                  return;
                }
                const definition = {
                  ...active.definition,
                  schemaVersion: 'vexlife-prod.context-profile/v2',
                  inputTokenBudget: Number(draft.inputTokenBudget)
                };
                const saveAs = Boolean(active.productDefault);
                if (saveAs) {
                  const name = window.prompt(
                    workspaceText('workspace.description.vex-labs-save-name-prompt'),
                    workspaceText('workspace.label.vex-labs-save-name-default')
                      .replace(
                        '{budget}',
                        Number(draft.inputTokenBudget)
                          .toLocaleString(document.documentElement.lang || undefined)
                      )
                  );
                  if (!name) return;
                  definition.name = name.trim();
                }
                try {
                  const result = await contextProfileControl(
                    saveAs ? 'SAVE_AS' : 'SAVE',
                    saveAs
                      ? { definition }
                      : { profileRef: active.profileRef, definition }
                  );
                  if (!result) return;
                  await loadVexLabs(true);
                  notify(
                    workspaceText('workspace.status.vex-labs-saved-supported')
                      .replace('{name}', String(result.profiles.active.definition.name ?? ''))
                  );
                } catch (error) {
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.vex-labs-save-failed'));
                }
              };

              const sendVexLabs = async () => {
                if (state.vexLabsInFlight) return;
                const content = ui.draft.value.trim();
                if (!content) return;
                const draft = ensureVexLabsDraft();
                state.vexLabsInFlight = true;
                state.vexLabsPending = content;
                ui.draft.value = '';
                renderTimeline();
                renderComposer();
                renderVexLabs();
                try {
                  const response = await effectFetch(service.vexLabsSendPath, {
                    method: 'POST',
                    headers: { 'content-type': 'application/json', accept: 'application/json' },
                    body: JSON.stringify({
                      content,
                      inputTokenBudget: Number(draft.inputTokenBudget),
                      maximumMemoryTokens: Number(draft.maximumMemoryTokens),
                      memoryMode: String(draft.memoryMode)
                    })
                  });
                  const result = await readJson(response);
                  state.vexLabs = result.projection;
                  if (result.realConversationMutationPerformed || result.realMemoryMutationPerformed) {
                    throw new Error(workspaceText('workspace.status.vex-labs-real-state-mutation'));
                  }
                  if (result.state === 'HELD_CONTEXT_BUDGET') {
                    state.vexLabsLastResult = null;
                    ui.draft.value = content;
                    sizeDraft();
                    const detail = vexLabsAdmissionText(result.admission);
                    notify(detail || workspaceText('workspace.status.vex-labs-context-budget-held'));
                  } else {
                    state.vexLabsLastResult = result;
                  }
                } catch (error) {
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.vex-labs-turn-failed'));
                } finally {
                  state.vexLabsPending = null;
                  state.vexLabsInFlight = false;
                  renderVexLabs();
                  renderTimeline();
                  renderComposer();
                  ui.draft.focus();
                }
              };

              const saveContextProfile = async (saveAs) => {
                const definition = profileDefinitionFromForm();
                if (
                  definition.foundationMode === ${jsString(VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)} &&
                  !definition.foundationText
                ) {
                  notify(workspaceText('workspace.status.context-profile-foundation-required'));
                  return;
                }
                if (saveAs) {
                  const name = window.prompt(
                    workspaceText('workspace.description.context-profile-name-prompt'),
                    definition.name === 'VexLife Default'
                      ? workspaceText('workspace.label.context-profile-new-name-default')
                      : definition.name
                  );
                  if (!name) return;
                  definition.name = name.trim();
                }
                try {
                  const active = currentContextProfile();
                  const result = await contextProfileControl(
                    saveAs ? 'SAVE_AS' : 'SAVE',
                    saveAs
                      ? { definition }
                      : { profileRef: active?.productDefault ? null : active?.profileRef, definition }
                  );
                  if (!result) return;
                  const profile = result.profiles.active;
                  notify(
                    workspaceText('workspace.status.context-profile-saved')
                      .replace('{name}', String(profile.definition.name ?? '')) +
                    (definition.foundationMode === ${jsString(VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)}
                      ? ' ' + workspaceText('workspace.description.context-profile-saved-extension')
                      : '')
                  );
                } catch (error) {
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.context-profile-save-failed'));
                }
              };

              const importContextProfile = async (file) => {
                if (!file) return;
                try {
                  const portable = JSON.parse(await file.text());
                  const name = String(portable.name ?? workspaceText('workspace.label.context-profile-imported-fallback'));
                  const mode = String(portable.foundationMode ?? '');
                  const modeLabel =
                    mode === ${jsString(VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)}
                      ? workspaceText('workspace.label.context-profile-foundation-extended')
                      : mode === ${jsString(VexLifeContextProfile.FoundationMode.PRODUCT_DEFAULT.name)}
                        ? workspaceText('workspace.label.context-profile-foundation-product')
                        : mode;
                  if (!window.confirm(
                    workspaceText('workspace.description.context-profile-import-confirm')
                      .replace('{name}', name)
                      .replace('{mode}', modeLabel)
                  )) return;
                  const result = await contextProfileControl('IMPORT', { portable });
                  if (result) {
                    notify(
                      workspaceText('workspace.status.context-profile-imported')
                        .replace('{name}', String(result.profiles.active.definition.name ?? ''))
                    );
                  }
                } catch (error) {
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.context-profile-import-invalid'));
                } finally {
                  ui.contextProfileImport.value = '';
                }
              };

              const chooseApp = (app) => {
                if (!apps.keys.includes(app)) return;
                state.app = app;
                try {
                  localStorage.setItem(apps.storageKey, app);
                } catch {}
                if (app === apps.archives || app === apps.vexContext) {
                  state.includePage = false;
                } else if (app === apps.sourceTemplate && !inSourceTemplate(state.humanPageUrl)) {
                  navigate(apps.sourceTemplateHome);
                }
                renderApp();
                renderComposer();
              };

              const activeConversationController = () => {
                if (isVexLabs()) {
                  return {
                    kind: 'vex-labs',
                    inFlight: state.vexLabsInFlight,
                    submit: sendVexLabs,
                    pageContextAllowed: false,
                    voiceAllowed: false,
                    holdText: workspaceText(state.vexLabsInFlight
                      ? 'workspace.description.vex-labs-controller-running'
                      : 'workspace.description.vex-labs-controller-scratch')
                  };
                }
                if (isPrivate()) {
                  return {
                    kind: 'private',
                    inFlight: state.privateInFlight,
                    submit: sendPrivate,
                    pageContextAllowed: false,
                    voiceAllowed: true,
                    holdText: workspaceText(state.privateInFlight
                      ? 'workspace.description.private-replying'
                      : 'workspace.description.private-composer-hold')
                  };
                }
                return {
                  kind: 'canonical',
                  inFlight: state.sendInFlight,
                  submit: send,
                  pageContextAllowed: true,
                  voiceAllowed: true,
                  holdText: null
                };
              };

              const submitActiveConversation = () => {
                const controller = activeConversationController();
                void controller.submit();
              };

              const attachmentDisplayByRef = () =>
                new Map(
                  (state.attachmentDraft?.display?.items ?? []).map((item) => [
                    String(item.draftRef ?? ''),
                    item
                  ])
                );

              const renderAttachments = ({ canonicalNow, sendLawful, turnActive, turnCancelling }) => {
                if (!ui.attach || !ui.composerAttachments) return;
                const projection = state.attachmentDraft;
                const display = projection?.display ?? null;
                const displayByRef = attachmentDisplayByRef();
                const items = Array.isArray(projection?.items) ? projection.items : [];
                const editable =
                  canonicalNow &&
                  sendLawful &&
                  !turnActive &&
                  !turnCancelling &&
                  !state.sendInFlight &&
                  !state.pending;
                const addLabel =
                  display?.addLabel
                    ? resolveText(display.addLabel)
                    : workspaceText('workspace.button.attach');
                ui.attach.hidden = !canonicalNow;
                ui.attach.disabled =
                  !editable ||
                  display?.addControlRef !== attachmentDraft.control.add;
                ui.attach.setAttribute('aria-label', addLabel);
                ui.attach.title = addLabel;

                ui.composerAttachments.replaceChildren();
                for (const item of items) {
                  const itemDisplay = displayByRef.get(String(item.draftRef ?? '')) ?? null;
                  const row = document.createElement('li');
                  row.className = 'composer-attachment';
                  row.dataset.status = String(item.status ?? '');

                  const main = document.createElement('span');
                  main.className = 'composer-attachment-main';
                  const name = document.createElement('span');
                  name.className = 'composer-attachment-name';
                  name.textContent = String(item.displayName ?? 'File');
                  name.title = name.textContent;
                  const status = document.createElement('span');
                  status.className = 'composer-attachment-status';

                  const upload = state.attachmentUploads.get(String(item.draftRef ?? ''));
                  if (item.status === attachmentDraft.status.staging && upload) {
                    const loaded = Number(upload.loaded ?? 0);
                    const total = Number(upload.total ?? 0);
                    status.textContent =
                      total > 0
                        ? workspaceText('workspace.status.attachment-staging') + ' ' +
                          Math.min(100, Math.round((loaded / total) * 100)) + '%'
                        : workspaceText('workspace.status.attachment-staging');
                  } else {
                    status.textContent = itemDisplay?.status
                      ? resolveText(itemDisplay.status)
                      : String(item.status ?? '');
                  }
                  main.append(name, status);
                  row.append(main);

                  const controlRef = itemDisplay?.controlRef ?? null;
                  if (controlRef && canonicalNow) {
                    const button = document.createElement('button');
                    button.type = 'button';
                    button.dataset.controlRef = String(controlRef);
                    button.dataset.draftRef = String(item.draftRef ?? '');
                    const label = itemDisplay?.controlLabel
                      ? resolveText(itemDisplay.controlLabel)
                      : controlRef === attachmentDraft.control.cancelStage
                        ? workspaceText('workspace.button.attachment-cancel')
                        : workspaceText('workspace.button.attachment-remove');
                    button.textContent =
                      controlRef === attachmentDraft.control.cancelStage ? 'Cancel' : '×';
                    button.setAttribute('aria-label', label + ' ' + name.textContent);
                    button.title = label;
                    button.disabled =
                      state.sendInFlight ||
                      Boolean(state.pending) ||
                      (controlRef === attachmentDraft.control.remove && !editable);
                    row.append(button);
                  }
                  ui.composerAttachments.append(row);
                }

                const localOnly = [...state.attachmentUploads.values()]
                  .filter((upload) => !items.some((item) => item.draftRef === upload.draftRef));
                for (const upload of localOnly) {
                  const row = document.createElement('li');
                  row.className = 'composer-attachment';
                  row.dataset.status = attachmentDraft.status.staging;
                  const main = document.createElement('span');
                  main.className = 'composer-attachment-main';
                  const name = document.createElement('span');
                  name.className = 'composer-attachment-name';
                  name.textContent = upload.name;
                  const status = document.createElement('span');
                  status.className = 'composer-attachment-status';
                  status.textContent = workspaceText('workspace.status.attachment-staging');
                  main.append(name, status);
                  row.append(main);
                  ui.composerAttachments.append(row);
                }

                ui.composerAttachments.hidden =
                  !canonicalNow ||
                  (items.length === 0 && localOnly.length === 0);
              };

              const renderComposer = () => {
                const contextEligible = Boolean(state.contextTargetPageUrl);
                const contextReady = Boolean(state.browserContext);
                const archivesOpen = state.app === apps.archives;
                const controller = activeConversationController();
                const privateNow = controller.kind === 'private';
                const labsNow = controller.kind === 'vex-labs';
                const modelSwitching = Boolean(state.models?.switching);
                const modelSwitchHeld =
                  Boolean(state.models?.switchPending) &&
                  state.models?.lastOutcome?.controlRef === ${jsString(VexLifeModelsFamily.ControlUse)} &&
                  state.models?.lastOutcome?.state === 'FAILED';
                // Stop belongs to the canonical ConversationTurn Family only; private and Vex Labs
                // composers keep their own in-flight bookkeeping and never project canonical Stop.
                const canonicalNow = controller.kind === 'canonical';
                const turnDisplay = canonicalNow ? (state.conversationTurn?.display ?? null) : null;
                const turnControlRef = turnDisplay?.primaryControlRef ?? null;
                const turnActive = Boolean(turnDisplay?.active);
                const turnCancelling = Boolean(turnDisplay?.cancelling);
                const sendLawful = turnControlRef === conversationTurn.control.send;
                const stopLawful = turnControlRef === conversationTurn.control.stop;
                const firstLocalStartPending =
                  canonicalNow &&
                  Boolean(state.conversationTurn?.initialPromptPreparationPendingForNextTurn) &&
                  !turnActive &&
                  !turnCancelling;
                const firstLocalStartTurn =
                  canonicalNow &&
                  Boolean(state.conversationTurn?.initialPromptPreparationForActiveTurn) &&
                  (turnActive || turnCancelling);
                const firstLocalStartVisible = firstLocalStartPending || firstLocalStartTurn;
                const followUpReadiness =
                  canonicalNow ? (state.conversationTurn?.followUpReadiness ?? null) : null;
                const followUpState = String(followUpReadiness?.state ?? '');
                const followUpVisible =
                  canonicalNow &&
                  !firstLocalStartVisible &&
                  Boolean(followUpState) &&
                  followUpState !== 'UNAVAILABLE';
                ui.responseProgress.hidden = !(firstLocalStartVisible || followUpVisible);
                if (firstLocalStartVisible) {
                  ui.responseProgress.dataset.state = 'FirstLocalStart';
                  ui.responseProgress.removeAttribute('data-follow-up-state');
                  ui.responseProgressTitle.textContent = workspaceText('workspace.heading.first-local-start');
                  ui.responseProgressDetail.textContent = workspaceText(
                    firstLocalStartTurn
                      ? 'workspace.description.first-local-start-sent'
                      : 'workspace.description.first-local-start-ready-to-send'
                  );
                } else if (followUpVisible) {
                  const detailKey =
                    followUpState === 'LOWER_MEMORY_REALIZATION'
                      ? 'workspace.label.model-cache-level-1'
                      : followUpState === 'NOT_YET_PREPARED'
                        ? 'workspace.description.follow-up-readiness-will-prepare'
                        : followUpState === 'PREPARING'
                          ? 'workspace.description.follow-up-readiness-preparing'
                          : followUpState === 'SUCCESSOR_RESET'
                            ? 'workspace.description.follow-up-readiness-successor-reset'
                            : followUpState === 'FASTER_FOLLOWUPS_ENABLED'
                              ? 'workspace.label.model-cache-level-2'
                              : null;
                  ui.responseProgress.dataset.state = 'FollowUpReadiness';
                  ui.responseProgress.dataset.followUpState = followUpState;
                  ui.responseProgressTitle.textContent =
                    workspaceText('workspace.label.model-prompt-cache-entries');
                  ui.responseProgressDetail.textContent =
                    detailKey ? workspaceText(detailKey) : '';
                } else {
                  ui.responseProgress.removeAttribute('data-state');
                  ui.responseProgress.removeAttribute('data-follow-up-state');
                  ui.responseProgressTitle.textContent = '';
                  ui.responseProgressDetail.textContent = '';
                }
                const canInclude = !archivesOpen && controller.pageContextAllowed && (contextEligible || contextReady);
                ui.contextShare.disabled = !canInclude || state.contextLoading;
                ui.contextShare.dataset.state = state.contextLoading
                  ? 'Loading'
                  : contextReady
                    ? 'Ready'
                    : contextEligible
                      ? 'Available'
                      : 'Unavailable';
                ui.contextShare.setAttribute('aria-pressed', String(state.includePage && contextReady));
                ui.contextShareLabel.textContent = state.contextLoading
                  ? workspaceText('workspace.status.context-share-reading')
                  : state.includePage && contextReady
                    ? workspaceText('workspace.status.context-share-included')
                    : workspaceText('workspace.button.context-share');
                ui.composerHold.textContent = turnActive
                  ? resolveText(turnDisplay.status)
                  : modelSwitching
                  ? resolveText(state.models.switching.message)
                  : modelSwitchHeld
                    ? resolveText(state.models.lastOutcome.message)
                    : controller.holdText
                      ? controller.holdText
                    : state.contextLoading
                    ? workspaceText('workspace.description.composer-reading-context')
                  : archivesOpen
                    ? workspaceText('workspace.description.composer-archives-hidden')
                  : !canInclude
                    ? workspaceText('workspace.description.composer-context-unavailable')
                    : contextEligible && !contextReady
                      ? workspaceText('workspace.description.composer-context-on-demand')
                      : state.pending && !state.sendInFlight
                        ? workspaceText('workspace.description.composer-send-unresolved')
                        : currentFailedAttempts().length
                          ? workspaceText('workspace.description.composer-send-failed-preserved')
                          : '';
                // Family projection owns which Control is lawful. sendInFlight is only transport
                // bookkeeping while the service is being re-observed.
                ui.send.hidden = canonicalNow && (state.sendInFlight || (turnDisplay !== null && !sendLawful));
                ui.stop.hidden = !(turnActive || turnCancelling);
                const sendLabel = sendLawful && turnDisplay?.primaryLabel
                  ? resolveText(turnDisplay.primaryLabel)
                  : workspaceText('workspace.button.conversation-send');
                ui.send.textContent = sendLabel;
                ui.send.setAttribute('aria-label', sendLabel);
                ui.send.title = sendLabel;
                const stopLabel = stopLawful && turnDisplay?.primaryLabel
                  ? resolveText(turnDisplay.primaryLabel)
                  : workspaceText('workspace.button.conversation-stop');
                ui.stop.textContent = stopLabel;
                ui.stop.setAttribute('aria-label', stopLabel);
                ui.stop.title = stopLabel;
                ui.stop.disabled = !stopLawful || state.sendCancelInFlight;
                const attachmentResourcesReady =
                  state.attachmentDraft?.display?.requestResourcesReady !== false &&
                  state.attachmentUploads.size === 0;
                ui.send.disabled = modelSwitching || modelSwitchHeld ||
                  controller.inFlight ||
                  (canonicalNow
                    ? (turnDisplay !== null && !sendLawful) ||
                      !attachmentResourcesReady ||
                      (!state.pending && !ui.draft.value.trim())
                    : !ui.draft.value.trim());
                renderTicket();
                renderAttachments({ canonicalNow, sendLawful, turnActive, turnCancelling });
                ui.contextShare.hidden = !controller.pageContextAllowed;
                ui.voiceInput.hidden = !controller.voiceAllowed;
                renderVoiceInput();
              };

              const setMeter = (meter, parts, text, label, known = true) => {
                if (!meter) return;
                meter.dataset.known = String(known);
                meter.setAttribute('aria-label', label);
                parts.forEach(([node, share]) => { if (node) node.style.width = Math.max(0, Math.min(1, share)) * 100 + '%'; });
                const textNode = meter.querySelector('.meter-text');
                if (textNode) textNode.textContent = text;
              };

              const formatBytes = (value) => {
                if (value === null || value === undefined || value === '') return workspaceText('workspace.label.resources-unknown-value');
                const bytes = Number(value);
                if (!Number.isFinite(bytes) || bytes < 0) return workspaceText('workspace.label.resources-unknown-value');
                const units = ['B', 'KB', 'MB', 'GB', 'TB'];
                let scaled = bytes;
                let unit = 0;
                while (scaled >= 1024 && unit < units.length - 1) {
                  scaled /= 1024;
                  unit += 1;
                }
                const digits = unit >= 3 ? 1 : (unit === 0 ? 0 : 1);
                return scaled.toFixed(digits) + ' ' + units[unit];
              };

              const renderLocalSources = () => {
                if (!ui.localSourcesList || !ui.localSourcesAdd) return;
                const projection = state.localSources;
                const display = projection?.display ?? null;
                ui.localSourcesList.replaceChildren();

                for (const grant of display?.grants ?? []) {
                  const item = document.createElement('li');
                  item.className = 'local-source';

                  const main = document.createElement('span');
                  main.className = 'local-source-main';

                  const name = document.createElement('span');
                  name.className = 'local-source-name';
                  name.textContent = String(grant.name ?? 'Folder');

                  const path = document.createElement('span');
                  path.className = 'local-source-path';
                  path.textContent = String(grant.path ?? '');
                  path.title = path.textContent;

                  main.append(name, path);

                  const currentWorkspaceGrant =
                    (state.workspaceEffects?.grants ?? [])
                      .find((candidate) => candidate.sourceRef === grant.sourceRef) ?? null;

                  const authority = document.createElement('span');
                  authority.className = 'local-source-authority';
                  authority.textContent = currentWorkspaceGrant
                    ? workspaceText('workspace.status.workspace-effects-writable')
                    : workspaceText('workspace.status.workspace-effects-read-only');

                  const authorityControl = document.createElement('button');
                  authorityControl.type = 'button';
                  authorityControl.className = 'outline-button';
                  authorityControl.dataset.sourceRef = String(grant.sourceRef ?? '');
                  authorityControl.dataset.controlRef = currentWorkspaceGrant
                    ? workspaceEffects.control.revoke
                    : workspaceEffects.control.allow;
                  authorityControl.setAttribute(
                    'data-vex-ref',
                    currentWorkspaceGrant ? workspaceEffects.revokeRef : workspaceEffects.allowRef
                  );
                  authorityControl.textContent = currentWorkspaceGrant
                    ? workspaceText('workspace.button.workspace-effects-revoke')
                    : workspaceText('workspace.button.workspace-effects-allow');
                  authorityControl.disabled =
                    state.localSourcesInFlight ||
                    state.workspaceEffectsInFlight ||
                    state.workspaceChecksInFlight ||
                    state.workspaceRunsInFlight ||
                    !grant.sourceRef;

                  const currentCheckGrant =
                    (state.workspaceChecks?.grants ?? [])
                      .find((candidate) => candidate.sourceRef === grant.sourceRef) ?? null;

                  const checkAuthority = document.createElement('span');
                  checkAuthority.className = 'local-source-authority';
                  checkAuthority.textContent = currentCheckGrant
                    ? workspaceText('workspace.status.workspace-checks-allowed')
                    : workspaceText('workspace.status.workspace-checks-not-allowed');

                  const checkControl = document.createElement('button');
                  checkControl.type = 'button';
                  checkControl.className = 'outline-button';
                  checkControl.dataset.sourceRef = String(grant.sourceRef ?? '');
                  checkControl.dataset.controlRef = currentCheckGrant
                    ? workspaceChecks.control.revoke
                    : workspaceChecks.control.allow;
                  checkControl.setAttribute(
                    'data-vex-ref',
                    currentCheckGrant ? workspaceChecks.revokeRef : workspaceChecks.allowRef
                  );
                  checkControl.textContent = currentCheckGrant
                    ? workspaceText('workspace.button.workspace-checks-revoke')
                    : workspaceText('workspace.button.workspace-checks-allow');
                  checkControl.disabled =
                    state.localSourcesInFlight ||
                    state.workspaceChecksInFlight ||
                    state.workspaceRunsInFlight ||
                    !grant.sourceRef;

                  const currentRunGrant =
                    (state.workspaceRuns?.grants ?? [])
                      .find((candidate) => candidate.sourceRef === grant.sourceRef) ?? null;

                  const runAuthority = document.createElement('span');
                  runAuthority.className = 'local-source-authority';
                  runAuthority.textContent = currentRunGrant
                    ? workspaceText('workspace.status.workspace-runs-allowed')
                    : workspaceText('workspace.status.workspace-runs-not-allowed');

                  const runControl = document.createElement('button');
                  runControl.type = 'button';
                  runControl.className = 'outline-button';
                  runControl.dataset.sourceRef = String(grant.sourceRef ?? '');
                  runControl.dataset.controlRef = currentRunGrant
                    ? workspaceRuns.control.revoke
                    : workspaceRuns.control.allow;
                  runControl.setAttribute(
                    'data-vex-ref',
                    currentRunGrant ? workspaceRuns.revokeRef : workspaceRuns.allowRef
                  );
                  runControl.textContent = currentRunGrant
                    ? workspaceText('workspace.button.workspace-runs-revoke')
                    : workspaceText('workspace.button.workspace-runs-allow');
                  runControl.disabled =
                    state.localSourcesInFlight ||
                    state.workspaceRunsInFlight ||
                    !grant.sourceRef;

                  const remove = document.createElement('button');
                  remove.type = 'button';
                  remove.className = 'outline-button';
                  remove.dataset.controlRef = String(grant.removeControlRef ?? '');
                  remove.dataset.sourceRef = String(grant.sourceRef ?? '');
                  remove.textContent = grant.removeLabel
                    ? resolveText(grant.removeLabel)
                    : workspaceText('workspace.button.local-sources-remove');
                  remove.disabled =
                    state.localSourcesInFlight ||
                    grant.removeControlRef !== localSources.control.remove;

                  item.append(
                    main,
                    authority,
                    authorityControl,
                    checkAuthority,
                    checkControl,
                    runAuthority,
                    runControl,
                    remove
                  );
                  ui.localSourcesList.append(item);
                }

                const addLabel =
                  display?.addLabel
                    ? resolveText(display.addLabel)
                    : workspaceText('workspace.button.local-sources-add');
                ui.localSourcesAdd.textContent = addLabel;
                ui.localSourcesAdd.setAttribute('aria-label', addLabel);
                ui.localSourcesAdd.title = addLabel;
                ui.localSourcesAdd.disabled =
                  state.localSourcesInFlight ||
                  state.workspaceChecksInFlight ||
                    state.workspaceRunsInFlight ||
                  display?.addControlRef !== localSources.control.add;

                if (display?.limitStatus && !state.localSourcesInFlight) {
                  ui.localSourcesStatus.textContent = resolveText(display.limitStatus);
                } else if (!state.localSourcesInFlight && ui.localSourcesStatus.dataset.transient !== 'true') {
                  ui.localSourcesStatus.textContent = '';
                }
              };

              const loadLocalSources = async (renderNow = true) => {
                const response = await productFetch(service.localSourcesPath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                state.localSources = await readJson(response);
                if (renderNow) renderLocalSources();
                return state.localSources;
              };

              const loadWorkspaceEffects = async (renderNow = true) => {
                const response = await productFetch(service.workspaceEffectsPath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                state.workspaceEffects = await readJson(response);
                if (renderNow) renderLocalSources();
                return state.workspaceEffects;
              };

              const applyWorkspaceEffectsControl = async (controlRef, sourceRef) => {
                if (!controlRef || !sourceRef || state.workspaceEffectsInFlight) return;
                state.workspaceEffectsInFlight = true;
                renderLocalSources();
                try {
                  const response = await effectFetch(service.workspaceEffectsControlPath, {
                    method: 'POST',
                    headers: { accept: 'application/json', 'content-type': 'application/json' },
                    body: JSON.stringify({ controlRef, sourceRef })
                  });
                  const result = await readJson(response);
                  state.workspaceEffects = result.effects ?? state.workspaceEffects;
                  const key = typeof result.reasonKey === 'string' ? result.reasonKey : null;
                  const fallback =
                    controlRef === workspaceEffects.control.allow
                      ? workspaceText('workspace.status.workspace-effects-granted')
                      : workspaceText('workspace.status.workspace-effects-revoked');
                  ui.localSourcesStatus.dataset.transient = 'true';
                  ui.localSourcesStatus.textContent = key ? workspaceText(key) : fallback;
                } catch (error) {
                  ui.localSourcesStatus.dataset.transient = 'true';
                  ui.localSourcesStatus.textContent =
                    error instanceof Error
                      ? error.message
                      : workspaceText('workspace.status.workspace-effects-source-not-current');
                } finally {
                  state.workspaceEffectsInFlight = false;
                  renderLocalSources();
                }
              };


              const loadWorkspaceChecks = async (renderNow = true) => {
                const response = await productFetch(service.workspaceChecksPath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                state.workspaceChecks = await readJson(response);
                if (renderNow) renderLocalSources();
                return state.workspaceChecks;
              };

              const applyWorkspaceChecksControl = async (controlRef, sourceRef) => {
                if (!controlRef || !sourceRef || state.workspaceChecksInFlight) return;
                state.workspaceChecksInFlight = true;
                renderLocalSources();
                try {
                  const response = await effectFetch(service.workspaceChecksControlPath, {
                    method: 'POST',
                    headers: { accept: 'application/json', 'content-type': 'application/json' },
                    body: JSON.stringify({ controlRef, sourceRef })
                  });
                  const result = await readJson(response);
                  state.workspaceChecks = result.checks ?? state.workspaceChecks;
                  const key = typeof result.reasonKey === 'string' ? result.reasonKey : null;
                  const fallback =
                    controlRef === workspaceChecks.control.allow
                      ? workspaceText('workspace.status.workspace-checks-granted')
                      : workspaceText('workspace.status.workspace-checks-revoked');
                  ui.localSourcesStatus.dataset.transient = 'true';
                  ui.localSourcesStatus.textContent = key ? workspaceText(key) : fallback;
                } catch (error) {
                  ui.localSourcesStatus.dataset.transient = 'true';
                  ui.localSourcesStatus.textContent =
                    error instanceof Error
                      ? error.message
                      : workspaceText('workspace.status.workspace-checks-source-not-current');
                } finally {
                  state.workspaceChecksInFlight = false;
                  renderLocalSources();
                }
              };

              const loadWorkspaceRuns = async (renderNow = true) => {
                const response = await productFetch(service.workspaceRunsPath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                state.workspaceRuns = await readJson(response);
                if (renderNow) renderLocalSources();
                return state.workspaceRuns;
              };

              const applyWorkspaceRunsControl = async (controlRef, sourceRef) => {
                if (!controlRef || !sourceRef || state.workspaceRunsInFlight) return;
                state.workspaceRunsInFlight = true;
                renderLocalSources();
                try {
                  const response = await effectFetch(service.workspaceRunsControlPath, {
                    method: 'POST',
                    headers: { accept: 'application/json', 'content-type': 'application/json' },
                    body: JSON.stringify({ controlRef, sourceRef })
                  });
                  const result = await readJson(response);
                  state.workspaceRuns = result.runs ?? state.workspaceRuns;
                  const key = typeof result.reasonKey === 'string' ? result.reasonKey : null;
                  const fallback =
                    controlRef === workspaceRuns.control.allow
                      ? workspaceText('workspace.status.workspace-runs-granted')
                      : workspaceText('workspace.status.workspace-runs-revoked');
                  ui.localSourcesStatus.dataset.transient = 'true';
                  ui.localSourcesStatus.textContent = key ? workspaceText(key) : fallback;
                } catch (error) {
                  ui.localSourcesStatus.dataset.transient = 'true';
                  ui.localSourcesStatus.textContent =
                    error instanceof Error
                      ? error.message
                      : workspaceText('workspace.status.workspace-runs-source-not-current');
                } finally {
                  state.workspaceRunsInFlight = false;
                  renderLocalSources();
                }
              };

              const applyLocalSourcesControl = async (controlRef, sourceRef = null) => {
                if (!controlRef || state.localSourcesInFlight) return;
                state.localSourcesInFlight = true;
                ui.localSourcesStatus.dataset.transient = 'false';
                ui.localSourcesStatus.textContent =
                  controlRef === localSources.control.add
                    ? workspaceText('workspace.status.local-sources-choosing-folder')
                    : '';
                renderLocalSources();

                try {
                  const response = await effectFetch(service.localSourcesControlPath, {
                    method: 'POST',
                    headers: { accept: 'application/json', 'content-type': 'application/json' },
                    body: JSON.stringify({ controlRef, sourceRef })
                  });
                  const result = await readJson(response);
                  state.localSources = result.sources ?? state.localSources;
                  const key = typeof result.reasonKey === 'string' ? result.reasonKey : null;
                  const fallback =
                    result.outcome === localSources.outcome.realized
                      ? controlRef === localSources.control.add
                        ? workspaceText('workspace.status.local-sources-added')
                        : workspaceText('workspace.status.local-sources-removed')
                      : result.outcome === localSources.outcome.cancelled
                        ? workspaceText('workspace.status.local-sources-cancelled')
                        : result.outcome === localSources.outcome.unavailable
                          ? workspaceText('workspace.status.local-sources-picker-unavailable')
                          : workspaceText('workspace.status.local-sources-refused-not-granted');
                  ui.localSourcesStatus.dataset.transient = 'true';
                  ui.localSourcesStatus.textContent =
                    key
                      ? workspaceText(key)
                      : String(result.message ?? fallback);
                } catch (error) {
                  ui.localSourcesStatus.dataset.transient = 'true';
                  ui.localSourcesStatus.textContent =
                    error instanceof Error
                      ? error.message
                      : workspaceText('workspace.status.local-sources-picker-unavailable');
                } finally {
                  state.localSourcesInFlight = false;
                  await loadWorkspaceEffects(false).catch(() => {});
                  await loadWorkspaceChecks(false).catch(() => {});
                  await loadWorkspaceRuns(false).catch(() => {});
                  renderLocalSources();
                }
              };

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

              const renderConversationNavigation = () => {
                if (!ui.conversationNavigation || !ui.conversationChoice || !ui.conversationNew) return;
                const projection = state.conversationNavigation;
                const labs = isVexLabs();
                const privateNow = isPrivate();
                const settings = state.view === 'settings';
                const activeTurn = Boolean(state.conversationTurn?.display?.active || state.sendInFlight);
                const visible = Boolean(projection) && !settings && !labs && !privateNow;
                ui.conversationNavigation.hidden = !visible;
                if (!visible) return;

                const selectedKey = selectedConversationAddressKey();
                const conversations =
                  conversationPresentationOrder(projection.conversations ?? []);
                const minuteCollisions =
                  conversationMinuteCollisionCounts(conversations);
                const options = conversations.map((entry) => {
                  const option = document.createElement('option');
                  option.value = conversationAddressKey(entry.threadRef, entry.channelRef);
                  option.dataset.threadRef = String(entry.threadRef ?? '');
                  option.dataset.channelRef = String(entry.channelRef ?? '');
                  option.textContent =
                    conversationOptionLabel(entry, minuteCollisions);
                  return option;
                });
                if (selectedKey && !options.some((option) => option.value === selectedKey)) {
                  const held = document.createElement('option');
                  held.value = selectedKey;
                  held.dataset.threadRef = String(projection.selectedThreadRef ?? '');
                  held.dataset.channelRef = String(projection.selectedChannelRef ?? '');
                  held.textContent = workspaceText('workspace.label.conversation-current');
                  held.title = String(projection.selectedThreadRef ?? '');
                  held.disabled = true;
                  options.unshift(held);
                }
                ui.conversationChoice.replaceChildren(...options);
                if (selectedKey) ui.conversationChoice.value = selectedKey;

                const disabled =
                  state.conversationNavigationInFlight ||
                  activeTurn ||
                  state.privateInFlight ||
                  Boolean(state.vexLabsInFlight);
                ui.conversationChoice.disabled = disabled || options.length === 0;
                ui.conversationNew.disabled = disabled;
                ui.conversationChoice.setAttribute(
                  'aria-busy',
                  String(state.conversationNavigationInFlight)
                );
                ui.conversationNew.setAttribute(
                  'aria-busy',
                  String(state.conversationNavigationInFlight)
                );
              };

              const renderCompanionHead = () => {
                const settings = state.view === 'settings';
                const labs = isVexLabs();
                const privateNow = isPrivate();
                const engagementMode = labs ? 'LAB' : privateNow ? 'PRIVATE' : 'CONVERSATION';
                ui.companionTitle.textContent = workspaceText(
                  settings
                    ? 'workspace.heading.companion-settings'
                    : labs
                      ? 'workspace.heading.companion-labs'
                      : 'workspace.heading.companion-conversation'
                );
                ui.companionMode.hidden = settings;
                ui.companionMode.disabled = settings || state.privateInFlight || state.sendInFlight;
                ui.companionMode.value = engagementMode;
                ui.companionMode.title = labs
                  ? workspaceText('workspace.heading.companion-labs')
                  : state.privateMode?.display?.detail
                    ? resolveText(state.privateMode.display.detail)
                    : '';
                ui.companionStatus.hidden = settings;
                ui.viewSwitch.textContent = workspaceText(
                  settings
                    ? 'workspace.button.companion-return'
                    : 'workspace.button.companion-settings'
                );
                ui.viewSwitch.setAttribute('aria-expanded', String(settings));
                ui.conversation.hidden = settings;
                ui.settings.hidden = !settings;
                renderConversationNavigation();
                const region = ui.companionTitle.closest('.region-companion');
                if (region) region.dataset.companionMode = engagementMode;
              };

              const render = () => {
                renderCompanionHead();
                renderReleaseAlerts();
                renderVision();
                renderTimeline();
                renderComposer();
                renderVoiceInput();
                renderSettings();
                renderLocalAsr();
                renderMemory();
              };

              const loadSourceCurrentness = async () => {
                const response = await productFetch(service.sourceCurrentnessPath, { headers: { accept: 'application/json' }, cache: 'no-store' });
                state.currentness = await readJson(response);
                root.dataset.vexServiceSourceSha = String(state.currentness.sourceSha ?? '');
                root.dataset.vexServicePid = String(state.currentness.processPid ?? '');
                setCompanionStatus('Ready', workspaceText('workspace.status.companion-ready'), ui.companionStatusModel.textContent);
              };

              const loadCurrentState = async () => {
                const response = await productFetch(service.currentStatePath, { headers: { accept: 'application/json' }, cache: 'no-store' });
                state.currentState = await readJson(response);
                root.dataset.vexCurrentStateObservedAt = String(state.currentState?.observedAt ?? '');
                renderSettings();
                return state.currentState;
              };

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

              // The presentation reports only what it observed itself (what it showed, what it could
              // prove about the visible page). It never reports a Conversation or runtime outcome:
              // those facts belong to their owners. A failed report changes nothing.
              const reportFact = (fact, refs = {}) => {
                try {
                  void effectFetch(service.chronologyPath, {
                    method: 'POST',
                    headers: { 'content-type': 'application/json' },
                    body: JSON.stringify({ fact, refs })
                  }).catch(() => {});
                } catch {}
              };

              const pageRefs = (pageUrl) => {
                try {
                  const page = new URL(pageUrl);
                  return { host: page.hostname, path: page.pathname };
                } catch {
                  return {};
                }
              };

              const renderDiagnostics = () => {
                if (!ui.diagnosticsStatus) return;
                const projection = state.diagnostics;
                if (!projection) {
                  ui.diagnosticsStatus.textContent = workspaceText('workspace.status.diagnostics-unavailable');
                  ui.diagnosticsCapture.textContent = '';
                  ui.diagnosticsRecords.textContent = '';
                  ui.diagnosticsEnhanced.disabled = true;
                  ui.diagnosticsClear.disabled = true;
                  return;
                }
                const display = projection.display;
                ui.diagnosticsStatus.textContent = resolveText(display.status);
                ui.diagnosticsCapture.textContent = resolveText(display.capture);
                ui.diagnosticsRecords.textContent = projection.chronologyRecords > 0 && projection.oldestAt
                  ? workspaceText('workspace.label.diagnostics-records')
                      .replace('{count}', String(projection.chronologyRecords))
                      .replace('{since}', new Date(projection.oldestAt).toLocaleString(document.documentElement.lang || undefined))
                  : workspaceText('workspace.label.diagnostics-no-records');
                // Buttons carry the Family's Control refs; their words come from the Control's key.
                const enhanced = display.controls.find((control) => control.controlRef === ${jsString(VexLifeDiagnosticsFamily.ControlStartEnhanced)} || control.controlRef === ${jsString(VexLifeDiagnosticsFamily.ControlStopEnhanced)});
                const clear = display.controls.find((control) => control.controlRef === ${jsString(VexLifeDiagnosticsFamily.ControlClearHistory)});
                ui.diagnosticsEnhanced.hidden = !enhanced;
                if (enhanced) {
                  ui.diagnosticsEnhanced.dataset.controlRef = enhanced.controlRef;
                  ui.diagnosticsEnhanced.textContent = resolveText(enhanced.label);
                }
                ui.diagnosticsEnhanced.disabled = !enhanced || state.diagnosticsInFlight;
                ui.diagnosticsClear.hidden = !clear;
                if (clear) ui.diagnosticsClear.textContent = resolveText(clear.label);
                ui.diagnosticsClear.disabled = !clear || state.diagnosticsInFlight;
              };

              const loadDiagnostics = async () => {
                const response = await productFetch(service.diagnosticsPath, { headers: { accept: 'application/json' }, cache: 'no-store' });
                state.diagnostics = await readJson(response);
                renderDiagnostics();
                return state.diagnostics;
              };

              const diagnosticsControl = async (controlRef) => {
                if (state.diagnosticsInFlight) return;
                state.diagnosticsInFlight = true;
                renderDiagnostics();
                try {
                  const response = await effectFetch(service.diagnosticsControlPath, {
                    method: 'POST',
                    headers: { 'content-type': 'application/json', accept: 'application/json' },
                    body: JSON.stringify({ controlRef })
                  });
                  state.diagnostics = await readJson(response);
                } catch (error) {
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.diagnostics-unavailable'));
                } finally {
                  state.diagnosticsInFlight = false;
                  renderDiagnostics();
                }
              };

              const gibText = (bytes) => (Number(bytes) / 1073741824).toFixed(1);

              const sourceRows = () =>
                state.modelSources?.models?.rows || [];

              const sourceRowLabel = (row) => {
                if (!row) return '';
                const local =
                  (state.models?.models || []).find((model) => model.handle === row.handle);
                return local?.label ?? String(row.modelRef ?? row.handle ?? '');
              };

              const servingSourceRow = () => {
                const serving = state.modelSources?.inference?.serving ?? null;
                return serving
                  ? sourceRows().find((row) => row.handle === serving.handle) ?? null
                  : null;
              };

              const selectedSourceRow = () =>
                sourceRows().find((row) => row.targeted) ?? null;

              const servingModelLabel = () =>
                sourceRowLabel(servingSourceRow()) ||
                (state.models?.models || []).find((model) => model.serving)?.label ||
                '';

              const selectedModel = () => {
                const selected = selectedSourceRow();
                if (!selected || selected.sourceKind !== 'LOCAL') return null;
                return (state.models?.models || []).find((model) => model.handle === selected.handle) ?? null;
              };

              const modelHasControl = (model, controlRef) =>
                (model?.display?.controls || []).some((control) => control.controlRef === controlRef);

              const modelResourceFacts = (model) =>
                model.recommendedMemoryBytes == null
                  ? workspaceText('workspace.label.model-facts-memory-unestablished').replace('{size}', gibText(model.totalBytes))
                  : workspaceText('workspace.label.model-facts')
                      .replace('{size}', gibText(model.totalBytes))
                      .replace('{memory}', gibText(model.recommendedMemoryBytes))
                      .replace('{fit}', workspaceText(model.fitsThisMac === true ? 'workspace.label.model-fits' : model.fitsThisMac === false ? 'workspace.label.model-tight' : 'workspace.label.model-memory-unestablished'));

              const modelCapabilityFacts = (model) =>
                (model?.capabilities?.displayFacts || []).map((fact) =>
                  [resolveText(fact.label), resolveText(fact.status)]
                    .filter(Boolean)
                    .join(': ')
                );

              const partnerProviderConfigured = (providerRef) =>
                (state.modelSources?.models?.rows || []).some(
                  (row) =>
                    row.sourceKind === 'PARTNER' &&
                    row.providerRef === providerRef &&
                    row.partnerConnectionStanding &&
                    row.partnerConnectionStanding !== 'NEEDS_CREDENTIAL'
                );

              const renderPartnerApiConnection = () => {
                if (!ui.partnerApiProvider || !ui.partnerApiConnect) return;
                const availability = state.partnerConnectionAvailability;
                const currentProvider =
                  partnerProviders.find((provider) => provider.providerRef === ui.partnerApiProvider.value) ??
                  partnerProviders[0] ??
                  null;
                const selectedProviderRef = currentProvider?.providerRef ?? '';
                const options = partnerProviders.map((provider) => {
                  const option = document.createElement('option');
                  option.value = provider.providerRef;
                  option.textContent = provider.label;
                  option.selected = provider.providerRef === selectedProviderRef;
                  return option;
                });
                ui.partnerApiProvider.replaceChildren(...options);

                const enabled =
                  availability?.connectEnabled === true &&
                  !state.partnerConnectionInFlight;
                const selected =
                  partnerProviders.find((provider) => provider.providerRef === ui.partnerApiProvider.value) ??
                  partnerProviders[0] ??
                  null;

                ui.partnerApiProvider.disabled = !enabled;
                if (ui.partnerApiCredential) {
                  ui.partnerApiCredential.disabled = !enabled;
                }
                if (ui.partnerApiWorkspaceField) {
                  ui.partnerApiWorkspaceField.hidden = selected?.workspaceOptional !== true;
                }
                if (ui.partnerApiWorkspace) {
                  ui.partnerApiWorkspace.disabled = !enabled || selected?.workspaceOptional !== true;
                }

                const hasCredential =
                  Boolean(String(ui.partnerApiCredential?.value ?? ''));
                ui.partnerApiConnect.disabled = !enabled || !hasCredential;
                ui.partnerApiConnect.onclick = () => {
                  if (!ui.partnerApiConnect.disabled) void connectPartnerApi();
                };
                ui.partnerApiProvider.onchange = () => renderPartnerApiConnection();
                if (ui.partnerApiCredential) {
                  ui.partnerApiCredential.oninput = () => renderPartnerApiConnection();
                }

                if (availability?.state === service.partnerConnectionHeldFunding) {
                  if (ui.partnerApiCard) ui.partnerApiCard.dataset.state = 'held';
                  if (ui.partnerApiState) {
                    ui.partnerApiState.dataset.state = 'held';
                    ui.partnerApiState.textContent = workspaceText('workspace.status.partner-api-held-funding');
                  }
                  if (ui.partnerApiStatus) {
                    ui.partnerApiStatus.textContent = workspaceText('workspace.status.partner-api-held-funding');
                  }
                  if (ui.partnerApiNote) {
                    ui.partnerApiNote.textContent = workspaceText('workspace.description.partner-api-held-funding');
                  }
                } else if (availability?.connectEnabled === true) {
                  if (ui.partnerApiCard) ui.partnerApiCard.dataset.state = 'ready';
                  if (ui.partnerApiState) {
                    ui.partnerApiState.dataset.state = 'ready';
                    ui.partnerApiState.textContent = workspaceText('workspace.status.partner-api-ready');
                  }
                  if (ui.partnerApiStatus) {
                    const row =
                      (state.modelSources?.models?.rows || []).find(
                        (candidate) =>
                          candidate.sourceKind === 'PARTNER' &&
                          candidate.providerRef === selected?.providerRef
                      ) ?? null;
                    ui.partnerApiStatus.textContent =
                      row?.partnerConnectionStanding
                        ? workspaceText('workspace.status.partner-api-ready') + ' · ' + row.partnerConnectionStanding
                        : workspaceText('workspace.status.partner-api-ready');
                  }
                  if (ui.partnerApiNote) ui.partnerApiNote.textContent = '';
                } else {
                  if (ui.partnerApiCard) ui.partnerApiCard.dataset.state = 'unavailable';
                  if (ui.partnerApiState) {
                    ui.partnerApiState.dataset.state = 'unavailable';
                    ui.partnerApiState.textContent = workspaceText('workspace.status.partner-api-unavailable');
                  }
                  if (ui.partnerApiStatus) {
                    ui.partnerApiStatus.textContent = workspaceText('workspace.status.partner-api-unavailable');
                  }
                  if (ui.partnerApiNote) ui.partnerApiNote.textContent = '';
                }
              };

              const loadPartnerConnectionAvailability = async () => {
                const response = await productFetch(
                  service.partnerConnectionsPath,
                  { headers: { accept: 'application/json' }, cache: 'no-store' }
                );
                state.partnerConnectionAvailability = await readJson(response);
                renderPartnerApiConnection();
                return state.partnerConnectionAvailability;
              };

              const connectPartnerApi = async () => {
                if (state.partnerConnectionInFlight) return;
                if (state.partnerConnectionAvailability?.connectEnabled !== true) return;
                const provider =
                  partnerProviders.find(
                    (candidate) => candidate.providerRef === ui.partnerApiProvider?.value
                  ) ?? null;
                if (!provider || !ui.partnerApiCredential) return;

                let secretText = String(ui.partnerApiCredential.value ?? '');
                if (!secretText) return;
                const secretBytes = new TextEncoder().encode(secretText);
                secretText = '';
                ui.partnerApiCredential.value = '';

                const headers = new Headers({
                  'content-type': 'application/octet-stream',
                  accept: 'application/json'
                });
                headers.set(service.partnerConnectionControlHeader, partnerProviderConfigured(provider.providerRef)
                  ? service.partnerConnectionControlReplace
                  : service.partnerConnectionControlConnect);
                headers.set(service.partnerConnectionProviderRefHeader, provider.providerRef);
                const workspaceId = String(ui.partnerApiWorkspace?.value ?? '').trim();
                if (provider.workspaceOptional && workspaceId) {
                  headers.set(service.partnerConnectionWorkspaceIdHeader, workspaceId);
                }

                state.partnerConnectionInFlight = true;
                renderPartnerApiConnection();
                try {
                  const response = await effectFetch(
                    service.partnerConnectionsControlPath,
                    { method: 'POST', headers, body: secretBytes }
                  );
                  await readJson(response);
                  notify(workspaceText('workspace.status.partner-api-connected'));
                  await Promise.all([
                    loadPartnerConnectionAvailability(),
                    loadModels()
                  ]);
                } catch (error) {
                  notify(workspaceText('workspace.status.partner-api-unavailable'));
                  if (ui.partnerApiStatus) {
                    ui.partnerApiStatus.textContent =
                      error instanceof Error
                        ? error.message
                        : workspaceText('workspace.status.partner-api-unavailable');
                  }
                } finally {
                  secretBytes.fill(0);
                  state.partnerConnectionInFlight = false;
                  renderPartnerApiConnection();
                }
              };

              // Settings -> Models. Selection, launch configuration and activation remain separate
              // Controls. The renderer never turns a selection/config edit into a runtime effect.
              const renderModels = () => {
                if (!ui.modelsList) return;
                ui.modelsList.textContent = '';
                const projection = state.models;
                if (!projection) return;

                const models = projection.models || [];
                const sourceProjection = state.modelSources?.models ?? null;
                const rows = sourceProjection?.rows ?? [];
                const selectedSource = selectedSourceRow();
                const servingSource = servingSourceRow();
                const selected = selectedModel();
                const serving =
                  servingSource?.sourceKind === 'LOCAL'
                    ? models.find((model) => model.handle === servingSource.handle) ?? null
                    : null;
                const modelImport = projection.modelImport ?? null;

                if (ui.modelImportCheck) ui.modelImportCheck.disabled = state.modelImportInFlight;
                if (ui.modelImportUrl) ui.modelImportUrl.disabled = state.modelImportInFlight;
                if (ui.modelImportResult) {
                  ui.modelImportResult.textContent = modelImport?.message ? resolveText(modelImport.message) : '';
                }
                if (ui.modelImportFacts) {
                  ui.modelImportFacts.textContent =
                    modelImport && modelImport.state !== 'HELD' && modelImport.totalBytes != null
                      ? workspaceText('workspace.label.model-import-facts')
                          .replace('{size}', gibText(modelImport.totalBytes))
                          .replace('{license}', modelImport.providerLicense ?? '')
                          .replace('{revision}', String(modelImport.providerRevision ?? '').slice(0, 12))
                      : '';
                }
                if (ui.modelImportAdd) {
                  ui.modelImportAdd.hidden = modelImport?.state !== 'READY';
                  ui.modelImportAdd.disabled = state.modelImportInFlight || modelImport?.state !== 'READY';
                  ui.modelImportAdd.dataset.importRef = modelImport?.importRef ?? '';
                }

                if (ui.modelsCurrentState) {
                  const stateParts = [
                    workspaceText('workspace.label.model-state-serving').replace(
                      '{model}',
                      servingSource ? sourceRowLabel(servingSource) : workspaceText('workspace.label.model-none')
                    )
                  ];
                  if (
                    selectedSource &&
                    (!servingSource || selectedSource.handle !== servingSource.handle)
                  ) {
                    stateParts.push(
                      workspaceText('workspace.label.model-state-selected')
                        .replace('{model}', sourceRowLabel(selectedSource))
                    );
                  }
                  if (projection.switching) {
                    stateParts.push(resolveText(projection.switching.message));
                  } else if (selected?.runtimeConfigurationPending) {
                    stateParts.push(workspaceText('workspace.status.model-runtime-configuration-pending'));
                  }
                  ui.modelsCurrentState.textContent = stateParts.join(' · ');
                }

                if (ui.modelChoice) {
                  const options = rows.map((row) => {
                    const option = document.createElement('option');
                    option.value = row.handle;
                    const local =
                      row.sourceKind === 'LOCAL'
                        ? models.find((model) => model.handle === row.handle) ?? null
                        : null;
                    const standing =
                      local
                        ? resolveText(local.display.status)
                        : [row.providerRef, row.partnerConnectionStanding, row.partnerSupportStanding]
                            .filter(Boolean)
                            .join(' · ');
                    option.textContent =
                      [sourceRowLabel(row), standing]
                        .filter(Boolean)
                        .join(' · ');
                    option.selected = Boolean(row.targeted);
                    return option;
                  });
                  ui.modelChoice.replaceChildren(...options);
                  ui.modelChoice.disabled =
                    state.modelsInFlight ||
                    Boolean(projection.switching) ||
                    rows.length === 0;
                  ui.modelChoice.onchange = () => {
                    const handle = ui.modelChoice.value;
                    const row = rows.find((candidate) => candidate.handle === handle);
                    if (row && !row.targeted) {
                      void modelControl(${jsString(VexLifeModelsFamily.ControlSelect)}, handle);
                    }
                  };
                }

                if (selected) {
                  const status = selected.downloadedBytes != null
                    ? workspaceText('workspace.status.model-downloading')
                        .replace('{done}', gibText(selected.downloadedBytes))
                        .replace('{total}', gibText(selected.totalBytes))
                    : resolveText(selected.display.status);

                  if (ui.modelChoiceFacts) {
                    ui.modelChoiceFacts.textContent = status + ' · ' + modelResourceFacts(selected);
                  }

                  if (ui.modelChoiceNotes) {
                    ui.modelChoiceNotes.textContent = [
                      ...(selected.display.notes || []).map(resolveText),
                      ...modelCapabilityFacts(selected),
                      selected.imported ? workspaceText('workspace.label.model-imported') : '',
                      selected.standing === 'CANDIDATE' && !selected.imported ? workspaceText('workspace.label.model-candidate') : ''
                    ].filter(Boolean).join(' · ');
                  }
                } else if (selectedSource?.sourceKind === 'PARTNER') {
                  if (ui.modelChoiceFacts) {
                    ui.modelChoiceFacts.textContent = [
                      selectedSource.providerRef,
                      selectedSource.modelRef,
                      selectedSource.partnerConnectionStanding,
                      selectedSource.partnerSupportStanding
                    ].filter(Boolean).join(' · ');
                  }
                  if (ui.modelChoiceNotes) {
                    ui.modelChoiceNotes.textContent =
                      selectedSource.liveValidationDisclosureRequired
                        ? String(selectedSource.partnerSupportStanding ?? '')
                        : '';
                  }
                } else {
                  if (ui.modelChoiceFacts) ui.modelChoiceFacts.textContent = '';
                  if (ui.modelChoiceNotes) ui.modelChoiceNotes.textContent = '';
                }

                const storageModels =
                  models.filter((model) => model.presentBytes > 0 || model.imported);
                for (const model of storageModels) {
                  const row = document.createElement('div');
                  row.className = 'model-storage-row';

                  const copy = document.createElement('div');
                  copy.className = 'model-storage-copy';

                  const label = document.createElement('span');
                  label.className = 'model-storage-label';
                  label.textContent = model.label;

                  const detail = document.createElement('span');
                  detail.className = 'model-storage-detail';
                  detail.textContent = [
                    resolveText(model.display.status),
                    modelResourceFacts(model),
                    ...(model.display.notes || []).map(resolveText),
                    model.imported ? workspaceText('workspace.label.model-imported') : ''
                  ].filter(Boolean).join(' · ');

                  copy.append(label, detail);

                  const actions = document.createElement('div');
                  actions.className = 'model-storage-controls';

                  for (const control of model.display.controls || []) {
                    if (![
                      ${jsString(VexLifeModelsFamily.ControlDownload)},
                      ${jsString(VexLifeModelsFamily.ControlRedownload)},
                      ${jsString(VexLifeModelsFamily.ControlRemove)},
                      ${jsString(VexLifeModelsFamily.ControlForgetImportedModel)}
                    ].includes(control.controlRef)) continue;
                    const button = document.createElement('button');
                    button.type = 'button';
                    const forgetting =
                      control.controlRef === ${jsString(VexLifeModelsFamily.ControlForgetImportedModel)};
                    button.className = forgetting ? 'model-forget-button' : 'outline-button';
                    if (forgetting) {
                      button.textContent = '×';
                      button.title = resolveText(control.label);
                      button.setAttribute('aria-label', resolveText(control.label));
                    } else {
                      button.textContent = resolveText(control.label);
                    }
                    button.disabled = state.modelsInFlight || Boolean(projection.switching);
                    button.addEventListener('click', () => {
                      void modelControl(control.controlRef, model.handle);
                    });
                    actions.append(button);
                  }

                  row.append(copy, actions);
                  ui.modelsList.append(row);
                }

                if (ui.modelConfiguration) ui.modelConfiguration.hidden = !selectedSource;
                if (selected) {
                  const display = selected.display;
                  if (ui.modelConfigurationRecommendation) {
                    ui.modelConfigurationRecommendation.textContent = [
                      resolveText(display.runtimeConfigurationSummary),
                      resolveText(display.runtimeConfigurationRecommendation)
                    ].filter(Boolean).join(' ');
                  }
                  if (ui.modelPromptCacheEntries) {
                    const choices = display.runtimeConfigurationChoices || [];
                    const options = choices.map((choice) => {
                      const option = document.createElement('option');
                      option.value = String(choice.promptCacheEntries);
                      option.textContent =
                        [resolveText(choice.label), resolveText(choice.standing)]
                          .filter(Boolean)
                          .join(' · ');
                      option.selected = Boolean(choice.selected);
                      option.disabled = !choice.selected && !choice.controlRef;
                      return option;
                    });
                    ui.modelPromptCacheEntries.replaceChildren(...options);
                    ui.modelPromptCacheEntries.disabled =
                      state.modelsInFlight ||
                      !choices.some((choice) => Boolean(choice.controlRef));
                    ui.modelPromptCacheEntries.onchange = () => {
                      const value = Number(ui.modelPromptCacheEntries.value);
                      const choice =
                        choices.find((candidate) => candidate.promptCacheEntries === value);
                      if (!choice?.controlRef) return;
                      void modelControl(
                        choice.controlRef,
                        selected.handle,
                        choice.promptCacheEntries
                      );
                    };
                  }
                  if (ui.modelUseRecommended) {
                    const useRecommendedControl =
                      (display.controls || []).find(
                        (control) =>
                          control.controlRef ===
                          ${jsString(VexLifeModelsFamily.ControlUseRecommendedRuntimeConfiguration)}
                      ) ?? null;
                    ui.modelUseRecommended.hidden = !useRecommendedControl;
                    ui.modelUseRecommended.disabled =
                      state.modelsInFlight || !useRecommendedControl;
                    ui.modelUseRecommended.onclick = () => {
                      if (!useRecommendedControl) return;
                      void modelControl(
                        useRecommendedControl.controlRef,
                        selected.handle
                      );
                    };
                  }
                  if (ui.modelStart) {
                    const startControl =
                      (display.controls || []).find(
                        (control) =>
                          control.controlRef === ${jsString(VexLifeModelsFamily.ControlUse)}
                      ) ?? null;
                    ui.modelStart.disabled = state.modelsInFlight || !startControl;
                    ui.modelStart.onclick = () => {
                      if (!startControl) return;
                      void modelControl(startControl.controlRef, selected.handle);
                    };
                    ui.modelStart.textContent =
                      startControl
                        ? resolveText(startControl.label)
                        : workspaceText('workspace.button.model-start');
                  }
                } else if (selectedSource?.sourceKind === 'PARTNER') {
                  if (ui.modelConfigurationRecommendation) {
                    ui.modelConfigurationRecommendation.textContent = [
                      selectedSource.providerRef,
                      selectedSource.partnerConnectionStanding,
                      selectedSource.partnerSupportStanding
                    ].filter(Boolean).join(' · ');
                  }
                  if (ui.modelPromptCacheEntries) {
                    ui.modelPromptCacheEntries.replaceChildren();
                    ui.modelPromptCacheEntries.disabled = true;
                    ui.modelPromptCacheEntries.onchange = null;
                  }
                  if (ui.modelUseRecommended) {
                    ui.modelUseRecommended.hidden = true;
                    ui.modelUseRecommended.disabled = true;
                    ui.modelUseRecommended.onclick = null;
                  }
                  if (ui.modelStart) {
                    const mayUse =
                      selectedSource.targeted &&
                      !selectedSource.serving &&
                      !projection.switching;
                    ui.modelStart.hidden = false;
                    ui.modelStart.disabled = state.modelsInFlight || !mayUse;
                    ui.modelStart.onclick = () => {
                      if (!mayUse) return;
                      void modelControl(
                        ${jsString(VexLifeModelsFamily.ControlUse)},
                        selectedSource.handle
                      );
                    };
                    ui.modelStart.textContent = workspaceText('workspace.button.model-start');
                  }
                }

                const lines = [];
                if (projection.switching) {
                  lines.push(resolveText(projection.switching.message));
                } else if (projection.lastOutcome) {
                  lines.push(resolveText(projection.lastOutcome.message));
                }
                if (projection.switchPending && !projection.switching) {
                  lines.push(workspaceText('workspace.status.models-switch-pending'));
                }
                if (projection.freeStorageBytes != null) {
                  lines.push(workspaceText('workspace.label.model-free-space').replace('{free}', gibText(projection.freeStorageBytes)));
                }
                if (ui.modelsNote) ui.modelsNote.textContent = lines.join(' ');
                renderPartnerApiConnection();
                if (projection.switching) {
                  setCompanionStatus(
                    'Checking',
                    resolveText(projection.switching.message),
                    servingModelLabel() || ui.companionStatusModel.textContent
                  );
                } else if (ui.companionStatus?.dataset.state !== 'Unavailable') {
                  setCompanionStatus(
                    'Ready',
                    workspaceText('workspace.status.companion-ready'),
                    servingModelLabel() || ui.companionStatusModel.textContent
                  );
                }
                renderComposer();
              };

              // Presentation-local ordering only. A stream observation that arrives after a
              // snapshot starts must win over that older response; these counters are not State.
              let modelsStreamSequence = 0;
              let modelSourcesRequestSequence = 0;

              const applyModelsProjection = (projection) => {
                const wasSwitching = Boolean(state.models?.switching);
                state.models = projection;
                const switchingNow = Boolean(state.models?.switching);
                renderModels();
                if (wasSwitching && !switchingNow) {
                  void loadConversationTurn().catch(() => {});
                  void loadModelSources().catch(() => {});
                }
                return projection;
              };

              const applyModelsSnapshot = (projection, observedSequence) => {
                if (modelsStreamSequence !== observedSequence) return projection;
                return applyModelsProjection(projection);
              };

              const applyModelSourcesSnapshot = (projection, requestSequence) => {
                if (modelSourcesRequestSequence !== requestSequence) return projection;
                state.modelSources = projection;
                renderModels();
                return projection;
              };

              const loadModelSources = async () => {
                const requestSequence = ++modelSourcesRequestSequence;
                const response = await productFetch(service.modelsSourcesPath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                return applyModelSourcesSnapshot(
                  await readJson(response),
                  requestSequence
                );
              };

              const loadModels = async () => {
                const observedSequence = modelsStreamSequence;
                const sourceRequestSequence = ++modelSourcesRequestSequence;
                const [localResponse, sourceResponse] = await Promise.all([
                  productFetch(service.modelsPath, {
                    headers: { accept: 'application/json' },
                    cache: 'no-store'
                  }),
                  productFetch(service.modelsSourcesPath, {
                    headers: { accept: 'application/json' },
                    cache: 'no-store'
                  })
                ]);
                const projection = await readJson(localResponse);
                applyModelSourcesSnapshot(
                  await readJson(sourceResponse),
                  sourceRequestSequence
                );
                return applyModelsSnapshot(projection, observedSequence);
              };

              const observeModels = async () => {
                for (;;) {
                  try {
                    const response = await productFetch(service.modelsEventsPath, {
                      headers: { accept: 'text/event-stream' },
                      cache: 'no-store'
                    });
                    if (!response.ok) {
                      await readJson(response);
                      throw new Error(workspaceText('workspace.status.models-unavailable'));
                    }
                    await readEventStream(response, (projection) => {
                      modelsStreamSequence += 1;
                      applyModelsProjection(projection);
                      return false;
                    });
                  } catch {
                    // Owner-known Models changes are retained by service-lifetime observation.
                    // Reconnect the presentation subscriber; do not sample Models on a timer.
                  }
                  await new Promise((resolve) => window.setTimeout(resolve, 250));
                }
              };

              const checkModelImport = async () => {
                if (state.modelImportInFlight) return;
                const sourceUrl = String(ui.modelImportUrl?.value ?? '').trim();
                if (!sourceUrl) return;
                state.modelImportInFlight = true;
                renderModels();
                try {
                  const observedSequence = modelsStreamSequence;
                  const response = await effectFetch(service.modelsImportCheckPath, { method: 'POST', headers: { 'content-type': 'application/json', accept: 'application/json' }, body: JSON.stringify({ sourceUrl }) });
                  applyModelsSnapshot(await readJson(response), observedSequence);
                } catch { notify(workspaceText('workspace.status.model-import-unavailable')); }
                finally { state.modelImportInFlight = false; renderModels(); }
              };

              const addModelImport = async () => {
                if (state.modelImportInFlight) return;
                const importRef = String(ui.modelImportAdd?.dataset.importRef ?? '');
                if (!importRef) return;
                state.modelImportInFlight = true;
                renderModels();
                try {
                  const observedSequence = modelsStreamSequence;
                  const response = await effectFetch(service.modelsImportAddPath, { method: 'POST', headers: { 'content-type': 'application/json', accept: 'application/json' }, body: JSON.stringify({ importRef }) });
                  applyModelsSnapshot(await readJson(response), observedSequence);
                  await loadModels();
                } catch { notify(workspaceText('workspace.status.model-import-unavailable')); }
                finally { state.modelImportInFlight = false; renderModels(); }
              };

              const modelControl = async (controlRef, handle, promptCacheEntries = null) => {
                if (state.modelsInFlight) return;
                if (controlRef === ${jsString(VexLifeModelsFamily.ControlRemove)} && !window.confirm(workspaceText('workspace.button.model-remove') + '?')) return;
                if (controlRef === ${jsString(VexLifeModelsFamily.ControlForgetImportedModel)} && !window.confirm(workspaceText('workspace.button.model-forget') + '?')) return;
                state.modelsInFlight = true;
                renderModels();
                try {
                  const body = { controlRef, handle };
                  if (promptCacheEntries !== null) body.promptCacheEntries = promptCacheEntries;
                  const sourceAware =
                    controlRef === ${jsString(VexLifeModelsFamily.ControlUse)} ||
                    controlRef === ${jsString(VexLifeModelsFamily.ControlSelect)};
                  const observedSequence = modelsStreamSequence;
                  const sourceRequestSequence =
                    sourceAware ? ++modelSourcesRequestSequence : null;
                  const response = await effectFetch(
                    sourceAware
                      ? service.modelsSourcesControlPath
                      : service.modelsControlPath,
                    {
                      method: 'POST',
                      headers: { 'content-type': 'application/json', accept: 'application/json' },
                      body: JSON.stringify(body)
                    }
                  );
                  if (sourceAware) {
                    applyModelSourcesSnapshot(
                      await readJson(response),
                      sourceRequestSequence
                    );
                    await loadModels();
                  } else {
                    applyModelsSnapshot(await readJson(response), observedSequence);
                  }
                  if (
                    controlRef === ${jsString(VexLifeModelsFamily.ControlUse)} ||
                    controlRef === ${jsString(VexLifeModelsFamily.ControlSelect)} ||
                    controlRef === ${jsString(VexLifeModelsFamily.ControlUseRecommendedRuntimeConfiguration)} ||
                    controlRef === ${jsString(VexLifeModelsFamily.ControlSetPromptCacheEntries)} ||
                    controlRef === ${jsString(VexLifeModelsFamily.ControlForgetImportedModel)}
                  ) {
                    const message = state.models?.switching?.message ?? state.models?.lastOutcome?.message;
                    if (message) notify(resolveText(message));
                  }
                } catch (error) {
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.models-unavailable'));
                } finally {
                  state.modelsInFlight = false;
                  renderModels();
                }
              };

              const localAsrSelectionValue = (option) =>
                JSON.stringify([option.providerRef, option.modelRef]);

              const localAsrSpokenLanguageValue = (choice) =>
                JSON.stringify([choice.mode, choice.languageCode ?? null]);

              const localAsrSpokenLanguageLabel = (choice) => {
                if (choice.labelKey) {
                  return workspaceText(choice.labelKey)
                    .replace('{language}', String(choice.languageLabel ?? ''));
                }
                return String(choice.languageLabel ?? choice.languageCode ?? '');
              };

              const localAsrArtifactStatusText = (option) => {
                if (option.downloadedBytes != null) {
                  return workspaceText('workspace.status.model-downloading')
                    .replace('{done}', gibText(option.downloadedBytes))
                    .replace('{total}', gibText(option.modelBytes));
                }
                switch (option.artifactState) {
                  case ${jsString(VexLifeLocalAsrModelsFamily.ArtifactPresent)}:
                    return workspaceText('workspace.status.model-on-this-mac');
                  case ${jsString(VexLifeLocalAsrModelsFamily.ArtifactPartial)}:
                    return workspaceText('workspace.status.model-partly-downloaded');
                  case ${jsString(VexLifeLocalAsrModelsFamily.ArtifactDamaged)}:
                    return workspaceText('workspace.status.model-damaged');
                  default:
                    return workspaceText('workspace.status.model-not-downloaded');
                }
              };

              const renderLocalAsr = () => {
                if (!ui.localAsrSelection) return;
                const projection = state.localAsr;
                ui.localAsrSelection.replaceChildren();
                ui.localAsrModelsList?.replaceChildren();
                ui.localAsrSpokenLanguage?.replaceChildren();
                ui.localAsrComposerOutput?.replaceChildren();
                if (!projection) {
                  ui.localAsrSelection.disabled = true;
                  if (ui.localAsrSpokenLanguage) {
                    ui.localAsrSpokenLanguage.disabled = true;
                  }
                  if (ui.localAsrComposerOutput) {
                    ui.localAsrComposerOutput.disabled = true;
                  }
                  if (ui.localAsrStatus) {
                    ui.localAsrStatus.textContent = workspaceText('workspace.status.local-asr-unavailable');
                  }
                  observeVoiceInputCapability();
                  renderVoiceInput();
                  return;
                }

                for (const option of projection.options ?? []) {
                  const node = document.createElement('option');
                  node.value = localAsrSelectionValue(option);
                  node.textContent =
                    option.providerLabel + ' · ' + option.modelLabel + ' · ' +
                    localAsrArtifactStatusText(option);
                  node.selected =
                    option.providerRef === projection.selectedProviderRef &&
                    option.modelRef === projection.selectedModelRef;
                  node.disabled =
                    !node.selected &&
                    !(option.controls ?? []).some(
                      (control) =>
                        control.controlRef ===
                        ${jsString(VexLifeLocalAsrModelsFamily.ControlUse)}
                    );
                  ui.localAsrSelection.append(node);

                  if (ui.localAsrModelsList) {
                    const row = document.createElement('div');
                    row.className = 'model-row';
                    row.dataset.chosen = String(Boolean(option.selected));

                    const name = document.createElement('div');
                    name.className = 'model-name';
                    name.textContent = option.providerLabel + ' · ' + option.modelLabel;

                    const facts = document.createElement('div');
                    facts.className = 'model-facts';
                    facts.textContent =
                      localAsrArtifactStatusText(option) +
                      ' · ' +
                      formatBytes(option.modelBytes);

                    const notes = document.createElement('div');
                    notes.className = 'model-notes';
                    notes.textContent =
                      option.selected
                        ? workspaceText('workspace.label.model-chosen')
                        : '';

                    const controls = document.createElement('div');
                    controls.className = 'model-controls';
                    for (const control of option.controls ?? []) {
                      const button = document.createElement('button');
                      button.type = 'button';
                      button.className = 'outline-button';
                      button.textContent = workspaceText(control.labelKey);
                      button.disabled = state.localAsrInFlight || voiceInputSessionOwnsState();
                      button.addEventListener('click', () => {
                        void localAsrModelControl(control.controlRef, option.modelRef);
                      });
                      controls.append(button);
                    }

                    row.append(name, facts, notes, controls);
                    ui.localAsrModelsList.append(row);
                  }
                }

                if (ui.localAsrStorageNote) {
                  ui.localAsrStorageNote.textContent =
                    projection.freeStorageBytes == null
                      ? ''
                      : workspaceText('workspace.label.local-asr-free-space')
                          .replace('{free}', gibText(projection.freeStorageBytes));
                }

                if (ui.localAsrSpokenLanguage) {
                  for (const choice of projection.spokenLanguageChoices ?? []) {
                    const node = document.createElement('option');
                    node.value = localAsrSpokenLanguageValue(choice);
                    node.textContent = localAsrSpokenLanguageLabel(choice);
                    node.selected = Boolean(choice.selected);
                    node.disabled = !choice.supportedBySelectedModel && !choice.selected;
                    ui.localAsrSpokenLanguage.append(node);
                  }
                }

                if (ui.localAsrComposerOutput) {
                  for (const choice of projection.composerOutputChoices ?? []) {
                    const node = document.createElement('option');
                    node.value = String(choice.mode);
                    node.textContent = workspaceText(choice.labelKey);
                    node.selected = Boolean(choice.selected);
                    node.disabled = !choice.supportedBySelectedModel && !choice.selected;
                    ui.localAsrComposerOutput.append(node);
                  }
                }

                const selected = selectedLocalAsrOption();
                ui.localAsrSelection.disabled =
                  state.localAsrInFlight ||
                  voiceInputSessionOwnsState() ||
                  !(projection.options ?? []).length;
                if (ui.localAsrSpokenLanguage) {
                  ui.localAsrSpokenLanguage.disabled =
                    state.localAsrInFlight ||
                    voiceInputSessionOwnsState() ||
                    !(projection.spokenLanguageChoices ?? []).length;
                }
                if (ui.localAsrComposerOutput) {
                  ui.localAsrComposerOutput.disabled =
                    state.localAsrInFlight ||
                    voiceInputSessionOwnsState() ||
                    !(projection.composerOutputChoices ?? []).length;
                }

                if (ui.localAsrStatus) {
                  if (!selected) {
                    ui.localAsrStatus.textContent = workspaceText('workspace.status.local-asr-unavailable');
                  } else if (selected.currentState === 'READY') {
                    ui.localAsrStatus.textContent =
                      workspaceText('workspace.status.local-asr-ready')
                        .replace('{provider}', selected.providerLabel)
                        .replace('{model}', selected.modelLabel)
                        .replace('{size}', formatBytes(selected.modelBytes));
                  } else {
                    const statusKey =
                      selected.currentDetailRef === 'PROVIDER_SOURCE_NOT_CURRENT'
                        ? 'workspace.status.local-asr-provider-not-current'
                        : selected.currentDetailRef === 'PROVIDER_EXECUTABLE_UNAVAILABLE'
                          ? 'workspace.status.local-asr-runtime-unavailable'
                          : selected.currentDetailRef === 'MODEL_UNAVAILABLE'
                            ? 'workspace.status.local-asr-model-unavailable'
                            : selected.currentDetailRef === 'MODEL_DIGEST_NOT_CURRENT'
                              ? 'workspace.status.local-asr-model-not-current'
                              : 'workspace.status.local-asr-unavailable';
                    ui.localAsrStatus.textContent = workspaceText(statusKey);
                  }
                }

                observeVoiceInputCapability();
                renderVoiceInput();
              };

              // Presentation-local ordering only; Local ASR meaning remains in its owners.
              let localAsrStreamSequence = 0;

              const applyLocalAsrProjection = (projection) => {
                state.localAsr = projection;
                renderLocalAsr();
                return projection;
              };

              const applyLocalAsrSnapshot = (projection, observedSequence) => {
                if (localAsrStreamSequence !== observedSequence) return projection;
                return applyLocalAsrProjection(projection);
              };

              const loadLocalAsr = async () => {
                const observedSequence = localAsrStreamSequence;
                const response = await productFetch(service.localAsrPath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                return applyLocalAsrSnapshot(
                  await readJson(response),
                  observedSequence
                );
              };

              const observeLocalAsr = async () => {
                for (;;) {
                  try {
                    const response = await productFetch(service.localAsrEventsPath, {
                      headers: { accept: 'text/event-stream' },
                      cache: 'no-store'
                    });
                    if (!response.ok) {
                      await readJson(response);
                      throw new Error(workspaceText('workspace.status.local-asr-unavailable'));
                    }
                    await readEventStream(response, (projection) => {
                      localAsrStreamSequence += 1;
                      applyLocalAsrProjection(projection);
                      return false;
                    });
                  } catch {
                    // Local ASR owners retain current state. Reconnect this presentation
                    // subscription rather than rediscovering download progress every second.
                  }
                  await new Promise((resolve) => window.setTimeout(resolve, 1000));
                }
              };

              const selectLocalAsr = async (providerRef, modelRef) => {
                if (state.localAsrInFlight) return;
                if (voiceInputSessionOwnsState()) {
                  if (dictation.desiredActive) {
                    await applyVoiceInputControl({
                      controlRef: voiceInput.control.stop,
                      abort: true
                    });
                  }
                  if (voiceInputSessionOwnsState()) return;
                }
                state.localAsrInFlight = true;
                renderLocalAsr();
                try {
                  const observedSequence = localAsrStreamSequence;
                  const response = await effectFetch(service.localAsrPath, {
                    method: 'POST',
                    headers: {
                      'content-type': 'application/json',
                      accept: 'application/json'
                    },
                    body: JSON.stringify({ providerRef, modelRef })
                  });
                  const projection = await readJson(response);
                  applyLocalAsrSnapshot(projection, observedSequence);
                  const selected = selectedLocalAsrOption(projection);
                  notify(
                    selected
                      ? workspaceText('workspace.status.local-asr-selected')
                          .replace('{provider}', selected.providerLabel)
                          .replace('{model}', selected.modelLabel)
                      : workspaceText('workspace.status.local-asr-unavailable')
                  );
                } catch (error) {
                  notify(
                    error instanceof Error
                      ? error.message
                      : workspaceText('workspace.status.local-asr-unavailable')
                  );
                } finally {
                  state.localAsrInFlight = false;
                  renderLocalAsr();
                }
              };

              const localAsrModelControl = async (controlRef, modelRef) => {
                if (state.localAsrInFlight) return;
                if (
                  controlRef ===
                    ${jsString(VexLifeLocalAsrModelsFamily.ControlRemove)} &&
                  !window.confirm(workspaceText('workspace.button.model-remove') + '?')
                ) {
                  return;
                }
                if (voiceInputSessionOwnsState()) {
                  if (dictation.desiredActive) {
                    await applyVoiceInputControl({
                      controlRef: voiceInput.control.stop,
                      abort: true
                    });
                  }
                  if (voiceInputSessionOwnsState()) return;
                }
                state.localAsrInFlight = true;
                renderLocalAsr();
                try {
                  const observedSequence = localAsrStreamSequence;
                  const response = await effectFetch(service.localAsrModelControlPath, {
                    method: 'POST',
                    headers: {
                      'content-type': 'application/json',
                      accept: 'application/json'
                    },
                    body: JSON.stringify({
                      controlRef: String(controlRef),
                      modelRef: String(modelRef)
                    })
                  });
                  applyLocalAsrSnapshot(await readJson(response), observedSequence);
                  observeVoiceInputCapability();
                } catch (error) {
                  notify(
                    error instanceof Error
                      ? error.message
                      : workspaceText('workspace.status.model-control-not-lawful')
                  );
                } finally {
                  state.localAsrInFlight = false;
                  renderLocalAsr();
                }
              };

              const selectLocalAsrSpokenLanguage = async (mode, languageCode) => {
                if (state.localAsrInFlight) return;
                if (voiceInputSessionOwnsState()) {
                  if (dictation.desiredActive) {
                    await applyVoiceInputControl({
                      controlRef: voiceInput.control.stop,
                      abort: true
                    });
                  }
                  if (voiceInputSessionOwnsState()) return;
                }
                state.localAsrInFlight = true;
                renderLocalAsr();
                try {
                  const observedSequence = localAsrStreamSequence;
                  const response = await effectFetch(service.localAsrSpokenLanguagePath, {
                    method: 'POST',
                    headers: {
                      'content-type': 'application/json',
                      accept: 'application/json'
                    },
                    body: JSON.stringify({
                      mode: String(mode),
                      languageCode: languageCode == null ? null : String(languageCode)
                    })
                  });
                  applyLocalAsrSnapshot(await readJson(response), observedSequence);
                  observeVoiceInputCapability();
                } catch (error) {
                  notify(
                    error instanceof Error
                      ? error.message
                      : workspaceText('workspace.status.local-asr-unavailable')
                  );
                } finally {
                  state.localAsrInFlight = false;
                  renderLocalAsr();
                }
              };

              const selectLocalAsrComposerOutput = async (mode) => {
                if (state.localAsrInFlight) return;
                if (voiceInputSessionOwnsState()) {
                  if (dictation.desiredActive) {
                    await applyVoiceInputControl({
                      controlRef: voiceInput.control.stop,
                      abort: true
                    });
                  }
                  if (voiceInputSessionOwnsState()) return;
                }
                state.localAsrInFlight = true;
                renderLocalAsr();
                try {
                  const observedSequence = localAsrStreamSequence;
                  const response = await effectFetch(service.localAsrComposerOutputPath, {
                    method: 'POST',
                    headers: {
                      'content-type': 'application/json',
                      accept: 'application/json'
                    },
                    body: JSON.stringify({ mode: String(mode) })
                  });
                  applyLocalAsrSnapshot(await readJson(response), observedSequence);
                  observeVoiceInputCapability();
                } catch (error) {
                  notify(
                    error instanceof Error
                      ? error.message
                      : workspaceText('workspace.status.local-asr-unavailable')
                  );
                } finally {
                  state.localAsrInFlight = false;
                  renderLocalAsr();
                }
              };

              const loadMemory = async () => {
                const response = await productFetch(service.memoryPath, { headers: { accept: 'application/json' }, cache: 'no-store' });
                state.memory = await readJson(response);
                renderMemory();
                renderVexContext();
                return state.memory;
              };

              const loadVision = async () => {
                const response = await productFetch(service.visionPath, { headers: { accept: 'application/json' }, cache: 'no-store' });
                state.vision = await readJson(response);
                root.dataset.vexVisionState = String(state.vision?.state ?? 'HELD');
                root.dataset.vexVisionRouteReachable = String(state.vision?.routeReachable === true);
                renderVision();
                return state.vision;
              };

              const activateVision = async () => {
                if (state.visionInFlight) return;
                const controlRef = state.vision?.display?.primaryControlRef;
                if (!controlRef) {
                  state.view = 'conversation';
                  renderCompanionHead();
                  const display = state.vision?.display;
                  const summary = display
                    ? resolveText(display.label)
                    : workspaceText('workspace.status.vision-summary')
                        .replace('{vision}', workspaceText('workspace.label.vision'))
                        .replace('{state}', workspaceText('workspace.status.vision-checking'));
                  const detail = display ? resolveText(display.detail) : workspaceText('workspace.description.vision-checking');
                  notify(summary + ' — ' + detail);
                  return;
                }

                const requestRef = 'request.vexlife-prod.vision.presentation.' + crypto.randomUUID().toLowerCase();
                state.view = 'conversation';
                state.visionInFlight = true;
                renderCompanionHead();
                renderVision();

                try {
                  const response = await effectFetch(service.visionControlPath, {
                    method: 'POST',
                    headers: { accept: 'application/json', 'content-type': 'application/json' },
                    body: JSON.stringify({ controlRef, requestRef })
                  });
                  const result = await response.json();
                  if (String(result?.requestRef ?? '') !== requestRef || !result?.vision) {
                    throw new Error(workspaceText('workspace.status.vision-request-mismatch'));
                  }
                  state.vision = result.vision;
                  if (result.outcome === ${jsString(VexLifeProdServiceContract.VisionControlNotLawfulNow)}) {
                    notify(
                      workspaceText('workspace.status.vision-changed-before-action')
                        .replace('{detail}', resolveText(result.vision.display.detail))
                    );
                  } else if (result.outcome === ${jsString(VexLifeProdServiceContract.VisionControlRuntimeRefused)}) {
                    notify(
                      workspaceText('workspace.status.vision-request-not-completed')
                        .replace('{label}', resolveText(result.vision.display.label))
                    );
                  } else {
                    notify(resolveText(result.vision.display.label));
                  }
                } catch (error) {
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.vision-request-failed'));
                } finally {
                  state.visionInFlight = false;
                  await loadVision().catch(() => {
                    renderVision();
                  });
                }
              };

              const conversationRenderIdentity = (conversation) => {
                if (!conversation) return 'NONE';
                const messages = conversation.messages ?? [];
                const first = messages[0] ?? null;
                const last = messages.length > 0 ? messages[messages.length - 1] : null;
                return [
                  String(conversation.currentConversationHeadSha256 ?? 'NONE'),
                  String(conversation.abandonedAttemptCount ?? 0),
                  String(messages.length),
                  String(first?.eventSha256 ?? 'NONE'),
                  String(last?.eventSha256 ?? 'NONE')
                ].join(':');
              };

              const sendPresentationConvergence = Object.freeze({
                observing: 'OBSERVING',
                reconcileExact: 'RECONCILE_EXACT'
              });

              const projectSendPresentationConvergence = (
                projection = state.conversationTurn
              ) => {
                const pendingAttemptRef =
                  String(state.pending?.idempotencyKey ?? '');
                const terminalAttemptRef =
                  String(projection?.terminalAttemptRef ?? '');
                const ownerTerminalForExactSend =
                  Boolean(pendingAttemptRef) &&
                  terminalAttemptRef === pendingAttemptRef &&
                  projection?.display?.primaryControlRef ===
                    conversationTurn.control.send &&
                  projection?.display?.active === false &&
                  projection?.display?.cancelling === false;
                const exactSendUnresolved =
                  state.sendInFlight &&
                  Boolean(state.pending) &&
                  state.sendTransportAdmitted &&
                  !state.sendTerminalObserved;
                return ownerTerminalForExactSend && exactSendUnresolved
                  ? sendPresentationConvergence.reconcileExact
                  : sendPresentationConvergence.observing;
              };

              const applySendPresentationConvergence = (
                projection = state.conversationTurn
              ) => {
                const relationship =
                  projectSendPresentationConvergence(
                    projection
                  );
                if (
                  relationship ===
                    sendPresentationConvergence.reconcileExact
                ) {
                  const transport =
                    state.sendTransportAbortController;
                  if (
                    transport &&
                    !transport.signal.aborted
                  ) {
                    reportFact(
                      'SEND_PRESENTATION_RECONCILIATION_REQUESTED',
                      {
                        reason:
                          'TURN_OWNER_TERMINAL_SEND_TERMINAL_NOT_OBSERVED'
                      }
                    );
                    transport.abort();
                  }
                }
                return relationship;
              };

              const applyConversationTurnProjection = (projection) => {
                state.conversationTurn = projection;
                applySendPresentationConvergence(
                  projection
                );
                renderComposer();
                return projection;
              };

              const loadConversationTurn = async () => {
                const response = await productFetch(service.conversationTurnPath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                return applyConversationTurnProjection(
                  await readJson(response)
                );
              };

              const observeConversationTurn = async () => {
                for (;;) {
                  try {
                    const response =
                      await productFetch(service.conversationTurnEventsPath, {
                        headers: { accept: 'text/event-stream' },
                        cache: 'no-store'
                      });
                    if (!response.ok) {
                      await readJson(response);
                      throw new Error(
                        workspaceText('workspace.status.local-service-not-ready')
                      );
                    }
                    await readEventStream(response, (projection) => {
                      applyConversationTurnProjection(projection);
                      return false;
                    });
                  } catch {
                    // StateFlow retains current owner truth. Reconnect only the presentation
                    // subscriber; the next subscription immediately receives the latest State.
                  }
                  await new Promise((resolve) => window.setTimeout(resolve, 250));
                }
              };

              // Presentation-local ordering only. Attachment Draft meaning remains in its Family/runtime.
              let attachmentDraftStreamSequence = 0;

              const applyAttachmentDraftProjection = (projection, renderNow = true) => {
                state.attachmentDraft = projection;
                if (renderNow) renderComposer();
                return projection;
              };

              const applyAttachmentDraftSnapshot = (
                projection,
                observedSequence,
                renderNow = true
              ) => {
                if (attachmentDraftStreamSequence !== observedSequence) return projection;
                return applyAttachmentDraftProjection(projection, renderNow);
              };

              const loadAttachmentDraft = async (renderNow = true) => {
                const observedSequence = attachmentDraftStreamSequence;
                const response = await productFetch(service.attachmentDraftPath, {
                  headers: { accept: 'application/json' },
                  cache: 'no-store'
                });
                return applyAttachmentDraftSnapshot(
                  await readJson(response),
                  observedSequence,
                  renderNow
                );
              };

              const observeAttachmentDraft = async () => {
                for (;;) {
                  try {
                    const response = await productFetch(service.attachmentDraftEventsPath, {
                      headers: { accept: 'text/event-stream' },
                      cache: 'no-store'
                    });
                    if (!response.ok) {
                      await readJson(response);
                      throw new Error(workspaceText('workspace.status.attachment-refused'));
                    }
                    await readEventStream(response, (projection) => {
                      attachmentDraftStreamSequence += 1;
                      applyAttachmentDraftProjection(projection);
                      return false;
                    });
                  } catch {
                    // Draft State is retained by the Product runtime. Reconnect this presentation
                    // subscriber rather than periodically rediscovering the draft.
                  }
                  await new Promise((resolve) => window.setTimeout(resolve, 250));
                }
              };

              const applyConversationNavigationProjection = (
                sourceRef,
                projection,
                renderNow = true
              ) => {
                state.conversationNavigation = projection;
                const observation =
                  conversationNavigationConvergenceRelay.acceptCurrent(sourceRef);
                const pendingRetirement =
                  state.conversationRetirementPending;
                if (
                  pendingRetirement &&
                  !(projection?.conversations ?? []).some(
                    (entry) =>
                      String(entry?.threadRef ?? '') ===
                        String(pendingRetirement.threadRef ?? '') &&
                      String(entry?.channelRef ?? '') ===
                        String(pendingRetirement.channelRef ?? '')
                  )
                ) {
                  state.conversationRetirementPending = null;
                  notify(workspaceText('workspace.status.conversation-deleted'));
                }
                if (renderNow) {
                  renderCompanionHead();
                  if (
                    state.app === apps.archives &&
                    observation.meaningChanged
                  ) {
                    renderArchives();
                  }
                }
                return observation;
              };

              const observeConversationNavigationEvents = async () => {
                for (;;) {
                  try {
                    const response = await productFetch(
                      service.conversationNavigationEventsPath,
                      {
                        headers: { accept: 'text/event-stream' },
                        cache: 'no-store'
                      }
                    );
                    if (!response.ok) {
                      await readJson(response);
                      throw new Error(workspaceText('workspace.status.local-service-not-ready'));
                    }
                    await readEventStream(response, (projection) => {
                      const observation =
                        applyConversationNavigationProjection(
                          'PRODUCT_EVENT',
                          projection
                        );
                      if (
                        observation.changedDimensions.includes('selection') &&
                        state.conversationNavigation?.state === 'CURRENT' &&
                        !state.pending &&
                        !state.sendInFlight &&
                        !state.conversationTurn?.display?.active
                      ) {
                        void refreshSelectedConversation().catch(() => {});
                      }
                      return false;
                    });
                  } catch {
                    // Navigation owners retain current projection. Reconnect this subscriber;
                    // do not rediscover selection/title/reach on the 2.5-second timer.
                  }
                  await new Promise((resolve) => window.setTimeout(resolve, 250));
                }
              };

              const observeConversationNavigation = async (renderNow = true) => {
                const observation =
                  await conversationNavigationConvergenceRelay.observe(
                    'PRODUCT_GET',
                    async () => {
                      const response = await productFetch(
                        service.conversationNavigationPath,
                        {
                          headers: { accept: 'application/json' },
                          cache: 'no-store'
                        }
                      );
                      state.conversationNavigation = await readJson(response);
                    }
                  );
                if (renderNow) {
                  renderCompanionHead();
                  if (
                    state.app === apps.archives &&
                    observation.meaningChanged
                  ) {
                    renderArchives();
                  }
                }
                return observation;
              };

              const loadConversationNavigation = async (renderNow = true) => {
                const observation =
                  await observeConversationNavigation(renderNow);
                if (observation.state === 'UNAVAILABLE') {
                  throw observation.error;
                }
                return observation;
              };

              const refreshSelectedConversation = async () => {
                resetConversationWindow();
                const projectionResults =
                  await Promise.allSettled([
                    loadConversation(false),
                    loadContext(),
                    loadMemory()
                  ]);
                await loadConversationTurn().catch(() => {});
                state.timelineFollowTail = true;
                renderCompanionHead();
                renderTimeline();
                renderComposer();
                renderVexContext();
                if (state.app === apps.archives) renderArchives();

                const projectionFailure =
                  projectionResults.find((result) => result.status === 'rejected');
                if (projectionFailure) throw projectionFailure.reason;
              };

              const applyConversationNavigationControl = async (body, reconciliationAttempt = 0, reconciliationPriorStatus = null, reconciliationProjectionUnavailable = false) => {
                if (
                  state.conversationNavigationInFlight ||
                  state.sendInFlight ||
                  state.conversationTurn?.display?.active ||
                  state.privateInFlight ||
                  state.vexLabsInFlight ||
                  isPrivate() ||
                  isVexLabs()
                ) {
                  renderCompanionHead();
                  return;
                }

                const startingFresh =
                  body?.controlRef === ${jsString(VexLifeConversationNavigationFamily.ControlStartNewFresh)};
                const priorCompanionStatus =
                  reconciliationPriorStatus ?? companionStatusSnapshot();
                const pendingStatusText =
                  workspaceText(
                    startingFresh
                      ? 'workspace.status.conversation-starting'
                      : 'workspace.status.conversation-switching'
                  );
                state.conversationNavigationInFlight = true;
                state.conversationNavigationPendingKind = startingFresh ? 'start' : 'switch';
                state.conversationNavigationPendingThreadRef =
                  startingFresh ? null : String(body?.threadRef ?? '');
                setCompanionStatus(
                  'Checking',
                  pendingStatusText,
                  servingModelLabel() || ui.companionStatusModel.textContent
                );
                renderCompanionHead();
                if (state.app === apps.archives) renderArchives();
                let navigationCompleted = false;
                let reconciliationNeeded = false;
                let projectionRefreshFailed = false;
                let projectionUnavailable =
                  reconciliationProjectionUnavailable;
                try {
                  const response = await effectFetch(
                    service.conversationNavigationControlPath,
                    {
                      method: 'POST',
                      headers: { accept: 'application/json', 'content-type': 'application/json' },
                      body: JSON.stringify(body)
                    }
                  );
                  const result = await readJson(response);
                  if (result.navigation) {
                    state.conversationNavigation = result.navigation;
                    conversationNavigationConvergenceRelay.acceptCurrent(
                      'NAVIGATION_CONTROL_RESPONSE'
                    );
                  }
                  if (startingFresh) {
                    state.freshConversationAddressKey = selectedConversationAddressKey();
                  }

                  // The Product effect is complete once its authoritative Navigation projection
                  // returns. Downstream Conversation/Context/Memory refresh belongs to presentation
                  // currentness and must never cause the Navigation Control to replay.
                  navigationCompleted = true;
                  try {
                    await refreshSelectedConversation();
                  } catch (projectionError) {
                    projectionRefreshFailed = true;
                    setCompanionStatus(
                      'Unavailable',
                      workspaceText('workspace.status.companion-unavailable'),
                      servingModelLabel() || ui.companionStatusModel.textContent
                    );
                    notify(
                      projectionError instanceof Error
                        ? projectionError.message
                        : workspaceText('workspace.status.local-service-not-ready')
                    );
                  }
                } catch (error) {
                  const code = String(error?.vexResponse?.code ?? '');
                  const outcomeUnresolved =
                    !code ||
                    code === 'CONVERSATION_NAVIGATION_NOT_LAWFUL_NOW';

                  // Product Navigation is authoritative even when this control response is lost.
                  // Re-observe it before deciding what the browser may continue to present.
                  const navigationObservation =
                    await observeConversationNavigation(false);
                  if (navigationObservation.state === 'UNAVAILABLE') {
                    projectionUnavailable = true;
                    setCompanionStatus(
                      'Unavailable',
                      workspaceText('workspace.status.companion-unavailable'),
                      servingModelLabel() || ui.companionStatusModel.textContent
                    );
                    notify(
                      navigationObservation.error instanceof Error
                        ? navigationObservation.error.message
                        : workspaceText('workspace.status.local-service-not-ready')
                    );
                  } else {
                    projectionUnavailable = false;
                  }
                  if (
                    navigationObservation.changedDimensions.includes('selection')
                  ) {
                    try {
                      await refreshSelectedConversation();
                      projectionUnavailable = false;
                    } catch (projectionError) {
                      projectionUnavailable = true;
                      setCompanionStatus(
                        'Unavailable',
                        workspaceText('workspace.status.companion-unavailable'),
                        servingModelLabel() || ui.companionStatusModel.textContent
                      );
                      notify(
                        projectionError instanceof Error
                          ? projectionError.message
                          : workspaceText('workspace.status.local-service-not-ready')
                      );
                    }
                  }

                  if (
                    outcomeUnresolved &&
                    reconciliationAttempt === 0
                  ) {
                    // Both SELECT and START_NEW_FRESH are safe to re-drive with the exact same
                    // control identity: Select is idempotent and Start New is deterministic from
                    // requestRef. Keep this bounded so the browser never becomes a lifecycle owner.
                    reconciliationNeeded = true;
                  } else {
                    renderCompanionHead();
                    notify(
                      error instanceof Error
                        ? error.message
                        : workspaceText('workspace.status.local-service-not-ready')
                    );
                  }
                } finally {
                  state.conversationNavigationInFlight = false;
                  state.conversationNavigationPendingKind = null;
                  state.conversationNavigationPendingThreadRef = null;
                  if (
                    navigationCompleted &&
                    !projectionRefreshFailed &&
                    !state.sendInFlight &&
                    !state.conversationTurn?.display?.active
                  ) {
                    setCompanionStatus(
                      'Ready',
                      workspaceText('workspace.status.conversation-ready'),
                      servingModelLabel() || ui.companionStatusModel.textContent
                    );
                  } else if (
                    !navigationCompleted &&
                    !reconciliationNeeded &&
                    !projectionUnavailable
                  ) {
                    restoreCompanionStatusIfPending(
                      priorCompanionStatus,
                      pendingStatusText
                    );
                  }
                  renderCompanionHead();
                  if (state.app === apps.archives) renderArchives();
                }

                if (reconciliationNeeded) {
                  return applyConversationNavigationControl(
                    body,
                    1,
                    priorCompanionStatus,
                    projectionUnavailable
                  );
                }
                return navigationCompleted;
              };

              const applyConversationTitleControl = async (entry, controlRef, title) => {
                if (
                  state.conversationTitleRequestInFlight ||
                  state.conversationNavigationInFlight ||
                  state.conversationRetirementRequestInFlight ||
                  state.sendInFlight ||
                  state.conversationTurn?.display?.active ||
                  state.privateInFlight ||
                  state.vexLabsInFlight
                ) {
                  if (state.app === apps.archives) renderArchives();
                  return;
                }
                const priorCompanionStatus = companionStatusSnapshot();
                const pendingStatusText =
                  workspaceText('workspace.status.conversation-title-updating');
                const titleDimensionRef =
                  conversationTitleDimensionRef(
                    entry?.threadRef,
                    entry?.channelRef
                  );
                const expectedTitle =
                  controlRef === ${jsString(VexLifeConversationTitleFamily.ControlRename)}
                    ? String(title ?? '').trim()
                    : '';
                state.conversationTitleRequestInFlight = true;
                setCompanionStatus(
                  'Checking',
                  pendingStatusText,
                  servingModelLabel() || ui.companionStatusModel.textContent
                );
                if (state.app === apps.archives) renderArchives();
                let completed = false;
                try {
                  const response = await effectFetch(
                    service.conversationTitleControlPath,
                    {
                      method: 'POST',
                      headers: { accept: 'application/json', 'content-type': 'application/json' },
                      body: JSON.stringify({
                        controlRef,
                        threadRef: String(entry?.threadRef ?? ''),
                        channelRef: String(entry?.channelRef ?? ''),
                        title:
                          controlRef === ${jsString(VexLifeConversationTitleFamily.ControlRename)}
                            ? String(title ?? '')
                            : null
                      })
                    }
                  );
                  const result = await readJson(response);
                  if (result.navigation) {
                    state.conversationNavigation = result.navigation;
                    conversationNavigationConvergenceRelay.acceptCurrent(
                      'TITLE_CONTROL_RESPONSE'
                    );
                  }
                  completed = true;
                  notify(workspaceText('workspace.status.conversation-title-updated'));
                } catch (error) {
                  const code = String(error?.vexResponse?.code ?? '');
                  const navigationObservation =
                    await observeConversationNavigation(false);
                  const converged =
                    !code &&
                    navigationObservation.state === 'CURRENT' &&
                    navigationObservation.observedDimensions?.[titleDimensionRef] ===
                      expectedTitle;
                  if (converged) {
                    completed = true;
                    notify(workspaceText('workspace.status.conversation-title-updated'));
                  } else {
                    notify(workspaceText('workspace.status.conversation-title-failed'));
                  }
                } finally {
                  state.conversationTitleRequestInFlight = false;
                  if (
                    completed &&
                    !state.sendInFlight &&
                    !state.conversationTurn?.display?.active
                  ) {
                    setCompanionStatus(
                      'Ready',
                      workspaceText('workspace.status.conversation-ready'),
                      servingModelLabel() || ui.companionStatusModel.textContent
                    );
                  } else if (!completed) {
                    restoreCompanionStatusIfPending(
                      priorCompanionStatus,
                      pendingStatusText
                    );
                  }
                  renderConversationNavigation();
                  if (state.app === apps.archives) renderArchives();
                }
              };

              const applyConversationRetirementControl = async (address, retirementRef, reconciliationAttempt = 0) => {
                if (
                  state.conversationRetirementRequestInFlight ||
                  state.conversationNavigationInFlight ||
                  state.sendInFlight ||
                  state.conversationTurn?.display?.active ||
                  state.privateInFlight ||
                  state.vexLabsInFlight
                ) {
                  if (state.app === apps.archives) renderArchives();
                  return;
                }

                const pending = Object.freeze({
                  threadRef: String(address?.threadRef ?? ''),
                  channelRef: String(address?.channelRef ?? ''),
                  retirementRef: String(retirementRef ?? '')
                });
                state.conversationRetirementPending = pending;
                state.conversationRetirementRequestInFlight = true;
                const priorCompanionStatus = companionStatusSnapshot();
                const pendingStatusText =
                  workspaceText('workspace.status.conversation-deleting');
                setCompanionStatus(
                  'Checking',
                  pendingStatusText,
                  servingModelLabel() || ui.companionStatusModel.textContent
                );
                renderCompanionHead();
                if (state.app === apps.archives) renderArchives();

                let completed = false;
                let reconciliationNeeded = false;
                try {
                  const response = await effectFetch(
                    service.conversationRetirementControlPath,
                    {
                      method: 'POST',
                      headers: { accept: 'application/json', 'content-type': 'application/json' },
                      body: JSON.stringify({
                        controlRef: ${jsString(VexLifeConversationRetirementFamily.ControlDelete)},
                        threadRef: pending.threadRef,
                        channelRef: pending.channelRef,
                        retirementRef: pending.retirementRef
                      })
                    }
                  );
                  const result = await readJson(response);
                  if (String(result?.retirementRef ?? '') !== pending.retirementRef) {
                    const protocolFailure =
                      new Error(workspaceText('workspace.status.conversation-delete-failed'));
                    protocolFailure.vexRetirementProtocolFailure = true;
                    throw protocolFailure;
                  }
                  if (result.navigation) {
                    state.conversationNavigation = result.navigation;
                    conversationNavigationConvergenceRelay.acceptCurrent(
                      'RETIREMENT_CONTROL_RESPONSE'
                    );
                  }
                  if (
                    result.state ===
                      ${jsString(VexLifeProdServiceContract.ConversationRetirementStateCompleted)}
                  ) {
                    state.conversationRetirementPending = null;
                    completed = true;
                    notify(workspaceText('workspace.status.conversation-deleted'));
                  } else if (
                    result.state ===
                      ${jsString(VexLifeProdServiceContract.ConversationRetirementStateInProgress)}
                  ) {
                    // Product explicitly says the exact retirement is still running. Keep the
                    // browser pending projection and make one bounded same-identity reconciliation
                    // after this request settles; do not turn 202 into a Product failure.
                    reconciliationNeeded = true;
                    notify(workspaceText('workspace.status.conversation-deleting'));
                  } else {
                    const protocolFailure =
                      new Error(workspaceText('workspace.status.conversation-delete-failed'));
                    protocolFailure.vexRetirementProtocolFailure = true;
                    throw protocolFailure;
                  }
                } catch (error) {
                  const code = String(error?.vexResponse?.code ?? '');
                  const protocolFailure =
                    error?.vexRetirementProtocolFailure === true;
                  const outcomeUnresolved =
                    !protocolFailure &&
                    (
                      !code ||
                      code === 'CONVERSATION_RETIREMENT_NOT_LAWFUL_NOW' ||
                      code === 'CONVERSATION_RETIREMENT_CANCELLED'
                    );
                  const terminalProductOutcome =
                    Boolean(code) &&
                    !outcomeUnresolved;
                  if (protocolFailure || terminalProductOutcome) {
                    // An explicit Product failure/hold outranks stale browser pending state.
                    // Only genuine transport/recovery ambiguity keeps this exact retirement alive.
                    state.conversationRetirementPending = null;
                  } else if (outcomeUnresolved) {
                    // A lost response, an execution lease still held by the first request, or a
                    // recovery-safe cancellation does not prove Delete failed. The Product owns a
                    // durable frontier keyed by this same retirementRef, so preserve the pending
                    // projection and re-drive that exact identity once.
                    reconciliationNeeded = true;
                  }
                  notify(
                    outcomeUnresolved
                      ? workspaceText('workspace.status.conversation-deleting')
                      : workspaceText('workspace.status.conversation-delete-failed')
                  );
                  await observeConversationNavigation(false);
                } finally {
                  state.conversationRetirementRequestInFlight = false;
                  if (
                    completed &&
                    !state.sendInFlight &&
                    !state.conversationTurn?.display?.active
                  ) {
                    setCompanionStatus(
                      'Ready',
                      workspaceText('workspace.status.conversation-ready'),
                      servingModelLabel() || ui.companionStatusModel.textContent
                    );
                  } else if (!completed) {
                    restoreCompanionStatusIfPending(
                      priorCompanionStatus,
                      pendingStatusText
                    );
                  }
                  renderConversationNavigation();
                  if (state.app === apps.archives) renderArchives();

                  // One bounded automatic reconciliation is enough to cover an ambiguous transport
                  // leg without creating a browser polling owner. If Product still reports the
                  // operation unresolved, the exact pending retirementRef stays visible and the
                  // person may re-drive that same durable operation later.
                  const currentPending = state.conversationRetirementPending;
                  if (
                    reconciliationNeeded &&
                    reconciliationAttempt === 0 &&
                    currentPending &&
                    currentPending.retirementRef === pending.retirementRef &&
                    currentPending.threadRef === pending.threadRef &&
                    currentPending.channelRef === pending.channelRef
                  ) {
                    window.setTimeout(() => {
                      const current = state.conversationRetirementPending;
                      if (
                        !current ||
                        state.conversationRetirementRequestInFlight ||
                        current.retirementRef !== pending.retirementRef ||
                        current.threadRef !== pending.threadRef ||
                        current.channelRef !== pending.channelRef
                      ) return;
                      void applyConversationRetirementControl(
                        current,
                        current.retirementRef,
                        1
                      );
                    }, 1000);
                  }
                }
              };

              const deleteConversationFromArchives = async (
                entry,
                current,
                retirementRef
              ) => {
                const address = Object.freeze({
                  threadRef: String(entry?.threadRef ?? ''),
                  channelRef: String(entry?.channelRef ?? '')
                });
                const targetKey =
                  conversationAddressKey(
                    address.threadRef,
                    address.channelRef
                  );

                if (current) {
                  const replacementStarted =
                    await applyConversationNavigationControl({
                      controlRef: ${jsString(VexLifeConversationNavigationFamily.ControlStartNewFresh)},
                      requestRef:
                        'conversation-start.delete-replacement.' +
                        crypto.randomUUID().toLowerCase()
                    });
                  if (
                    !replacementStarted ||
                    selectedConversationAddressKey() === targetKey
                  ) {
                    notify(workspaceText('workspace.status.conversation-delete-failed'));
                    if (state.app === apps.archives) renderArchives();
                    return;
                  }
                }

                await applyConversationRetirementControl(
                  address,
                  retirementRef
                );
              };

              const applyConversationHistoricalReachControl = async (threadRef, allowed) => {
                if (
                  state.conversationNavigationInFlight ||
                  state.sendInFlight ||
                  state.conversationTurn?.display?.active ||
                  state.privateInFlight ||
                  state.vexLabsInFlight
                ) {
                  if (state.app === apps.archives) renderArchives();
                  return;
                }
                const priorCompanionStatus = companionStatusSnapshot();
                const pendingStatusText =
                  workspaceText('workspace.status.conversation-access-updating');
                const reachDimensionRef =
                  conversationHistoricalReachDimensionRef(threadRef);
                const expectedReach = String(Boolean(allowed));
                state.conversationNavigationInFlight = true;
                state.conversationNavigationPendingKind = 'reach';
                state.conversationNavigationPendingThreadRef = String(threadRef);
                setCompanionStatus(
                  'Checking',
                  pendingStatusText,
                  servingModelLabel() || ui.companionStatusModel.textContent
                );
                renderConversationNavigation();
                if (state.app === apps.archives) renderArchives();
                let reachCompleted = false;
                try {
                  const response = await effectFetch(
                    service.conversationHistoricalReachControlPath,
                    {
                      method: 'POST',
                      headers: { accept: 'application/json', 'content-type': 'application/json' },
                      body: JSON.stringify({
                        controlRef: allowed
                          ? ${jsString(VexLifeConversationHistoricalReachFamily.ControlAllow)}
                          : ${jsString(VexLifeConversationHistoricalReachFamily.ControlExclude)},
                        threadRef
                      })
                    }
                  );
                  const result = await readJson(response);
                  if (result.navigation) {
                    state.conversationNavigation = result.navigation;
                    conversationNavigationConvergenceRelay.acceptCurrent(
                      'HISTORICAL_REACH_CONTROL_RESPONSE'
                    );
                  }
                  reachCompleted = true;
                } catch (error) {
                  const code = String(error?.vexResponse?.code ?? '');
                  const navigationObservation =
                    await observeConversationNavigation(false);
                  const converged =
                    !code &&
                    navigationObservation.state === 'CURRENT' &&
                    navigationObservation.observedDimensions?.[reachDimensionRef] ===
                      expectedReach;
                  if (converged) {
                    reachCompleted = true;
                  } else {
                    notify(
                      error instanceof Error
                        ? error.message
                        : workspaceText('workspace.status.local-service-not-ready')
                    );
                  }
                } finally {
                  state.conversationNavigationInFlight = false;
                  state.conversationNavigationPendingKind = null;
                  state.conversationNavigationPendingThreadRef = null;
                  if (
                    reachCompleted &&
                    !state.sendInFlight &&
                    !state.conversationTurn?.display?.active
                  ) {
                    setCompanionStatus(
                      'Ready',
                      workspaceText('workspace.status.conversation-ready'),
                      servingModelLabel() || ui.companionStatusModel.textContent
                    );
                  } else if (!reachCompleted) {
                    restoreCompanionStatusIfPending(
                      priorCompanionStatus,
                      pendingStatusText
                    );
                  }
                  renderConversationNavigation();
                  if (state.app === apps.archives) renderArchives();
                }
              };

              const conversationWindowAddressKey = (projection) => {
                if (!projection?.threadRef || !projection?.channelRef) return null;
                return String(projection.threadRef) + '|' + String(projection.channelRef);
              };

              const conversationWindowHeaders = (before = null) => {
                const headers = new Headers({ accept: 'application/json' });
                headers.set(
                  service.conversationWindowTurnLimitHeader,
                  String(CONVERSATION_WINDOW_DEVELOPMENT_TURNS)
                );
                if (before) {
                  headers.set(
                    service.conversationWindowBeforeHeadSha256Header,
                    String(before.conversationHeadSha256 ?? '')
                  );
                  headers.set(
                    service.conversationWindowBeforeTurnRefHeader,
                    String(before.turnRef ?? '')
                  );
                  headers.set(
                    service.conversationWindowBeforeResponseSequenceHeader,
                    String(Number(before.responseSequence))
                  );
                }
                return headers;
              };

              const validateExactConversationRange = (messages) => {
                let prior = null;
                for (const message of messages) {
                  const eventRef = String(message?.eventRef ?? '');
                  const eventSha256 = String(message?.eventSha256 ?? '');
                  const sequence = Number(message?.sequence);
                  if (!eventRef || !eventSha256 || !Number.isSafeInteger(sequence) || sequence < 0) {
                    throw new Error('Conversation window returned an invalid exact event coordinate.');
                  }
                  if (prior && sequence !== Number(prior.sequence) + 1) {
                    throw new Error('Conversation window returned a non-contiguous canonical source range.');
                  }
                  prior = message;
                }
              };

              const mergeExactConversationMessages = (prior, incoming) => {
                validateExactConversationRange(incoming);
                if (!prior.length) return [...incoming];
                if (!incoming.length) return prior;

                const priorStart = Number(prior[0].sequence);
                const priorEnd = Number(prior[prior.length - 1].sequence);
                const older = [];
                const newer = [];

                for (const message of incoming) {
                  const sequence = Number(message.sequence);
                  if (sequence < priorStart) {
                    older.push(message);
                    continue;
                  }
                  if (sequence > priorEnd) {
                    newer.push(message);
                    continue;
                  }
                  const existing = prior[sequence - priorStart];
                  if (
                    !existing ||
                    String(existing.eventRef ?? '') !== String(message.eventRef ?? '') ||
                    String(existing.eventSha256 ?? '') !== String(message.eventSha256 ?? '')
                  ) {
                    throw new Error('Conversation window disagrees with already-loaded canonical source.');
                  }
                }

                if (
                  older.length > 0 &&
                  Number(older[older.length - 1].sequence) !== priorStart - 1
                ) {
                  throw new Error('Conversation window left a gap before already-loaded canonical source.');
                }
                if (
                  newer.length > 0 &&
                  Number(newer[0].sequence) !== priorEnd + 1
                ) {
                  throw new Error('Conversation window left a gap after already-loaded canonical source.');
                }
                if (!older.length && !newer.length) return prior;
                return [...older, ...prior, ...newer];
              };

              const resetConversationWindow = () => {
                state.conversation = null;
                state.conversationWindowOldestReturned = null;
                state.conversationWindowHasOlder = false;
                state.conversationWindowLoadingOlder = false;
                state.conversationDomStartSequence = null;
                state.conversationDomEndSequence = null;
                state.conversationDomAdjusting = false;
                state.conversationAverageMessageHeight = null;
              };

              const applyNewestConversationWindow = (nextConversation) => {
                const prior = state.conversation;
                const sameConversation =
                  conversationWindowAddressKey(prior) !== null &&
                  conversationWindowAddressKey(prior) === conversationWindowAddressKey(nextConversation);
                const priorMessages = sameConversation ? (prior?.messages ?? []) : [];
                state.conversation = {
                  ...nextConversation,
                  messages: mergeExactConversationMessages(priorMessages, nextConversation?.messages ?? [])
                };
                if (!sameConversation) {
                  state.conversationWindowOldestReturned = nextConversation?.oldestReturned ?? null;
                  state.conversationWindowHasOlder = Boolean(nextConversation?.hasOlder);
                  state.conversationDomStartSequence = null;
                  state.conversationDomEndSequence = null;
                } else if (state.timelineFollowTail) {
                  const ordered = loadedCanonicalMessages();
                  if (ordered.length > 0) {
                    const end = ordered.length - 1;
                    const start = Math.max(
                      0,
                      end - CONVERSATION_DOM_DEVELOPMENT_MESSAGES + 1
                    );
                    setConversationDomRangeByIndexes(ordered, start, end);
                  }
                }
              };

              const loadConversation = async (renderNow = true) => {
                const response = await productFetch(service.conversationWindowPath, {
                  headers: conversationWindowHeaders(),
                  cache: 'no-store'
                });
                const priorIdentity = conversationRenderIdentity(state.conversation);
                const nextConversation = await readJson(response);
                applyNewestConversationWindow(nextConversation);
                const nextIdentity = conversationRenderIdentity(state.conversation);
                const messages = state.conversation?.messages ?? [];
                if (
                  messages.length > 0 &&
                  state.freshConversationAddressKey === selectedConversationAddressKey()
                ) {
                  state.freshConversationAddressKey = null;
                }
                const latest = [...messages].reverse().find((message) => message.role === 'vex' && message.model);
                if (
                  !state.conversationTurn?.display?.active &&
                  !state.conversationNavigationInFlight
                ) {
                  setCompanionStatus(
                    'Ready',
                    workspaceText('workspace.status.conversation-ready'),
                    servingModelLabel() || latest?.model || ''
                  );
                }
                if (renderNow && priorIdentity !== nextIdentity) {
                  if (!conversationDomInteractionPinned()) {
                    const anchor = state.timelineFollowTail ? null : captureTimelineAnchor();
                    renderTimeline({ restoreViewport: anchor == null });
                    if (anchor) restoreTimelineAnchor(anchor);
                  }
                  if (state.app === apps.vexContext) renderVexContext();
                }
              };

              const observeConversationChanges = async () => {
                for (;;) {
                  try {
                    const response = await productFetch(service.conversationEventsPath, {
                      headers: { accept: 'text/event-stream' },
                      cache: 'no-store'
                    });
                    if (!response.ok) {
                      await readJson(response);
                      throw new Error(workspaceText('workspace.status.local-service-not-ready'));
                    }
                    await readEventStream(response, (change) => {
                      const selectedThreadRef =
                        String(state.conversationNavigation?.selectedThreadRef ?? '');
                      const selectedChannelRef =
                        String(state.conversationNavigation?.selectedChannelRef ?? '');
                      const changeThreadRef =
                        String(change?.threadRef ?? '');
                      const changeChannelRef =
                        String(change?.channelRef ?? '');
                      const observedHead =
                        change?.currentConversationHeadSha256 ?? null;
                      const presentedHead =
                        state.conversation?.currentConversationHeadSha256 ?? null;
                      const selectedConversationChanged =
                        changeThreadRef === selectedThreadRef &&
                        changeChannelRef === selectedChannelRef &&
                        observedHead !== presentedHead;
                      if (
                        selectedConversationChanged &&
                        !state.pending &&
                        !state.sendInFlight &&
                        !state.conversationTurn?.display?.active
                      ) {
                        void loadConversation().catch(() => {});
                      }
                      return false;
                    });
                  } catch {
                    // Canonical Conversation is durable. Reconnect this wake subscriber instead of
                    // periodically sampling the transcript/window.
                  }
                  await new Promise((resolve) => window.setTimeout(resolve, 250));
                }
              };

              const captureTimelineAnchor = () => {
                if (!ui.timeline) return null;
                const timelineRect = ui.timeline.getBoundingClientRect();
                for (const item of ui.timeline.querySelectorAll('.message[data-event-ref]')) {
                  const rect = item.getBoundingClientRect();
                  if (rect.bottom >= timelineRect.top) {
                    return {
                      eventRef: String(item.dataset.eventRef ?? ''),
                      sequence: Number(item.dataset.sequence),
                      offsetTop: rect.top - timelineRect.top
                    };
                  }
                }
                return null;
              };

              const restoreTimelineAnchor = (anchor) => {
                if (!anchor?.eventRef || !ui.timeline) return;
                const item = Array.from(ui.timeline.querySelectorAll('.message[data-event-ref]'))
                  .find((candidate) => String(candidate.dataset.eventRef ?? '') === anchor.eventRef);
                if (!item) return;
                const timelineRect = ui.timeline.getBoundingClientRect();
                const nextOffsetTop = item.getBoundingClientRect().top - timelineRect.top;
                ui.timeline.scrollTop += nextOffsetTop - anchor.offsetTop;
                state.timelineScrollTop = ui.timeline.scrollTop;
                state.timelineFollowTail = false;
                ui.jumpLatest.hidden = false;
              };

              // A fast human scroll can move the viewport fully inside a virtual spacer, leaving no
              // mounted message intersecting the viewport. Residency still has to move in the human's
              // direction. The mounted edge overlaps the next 64-message shift, so it can preserve
              // the same virtual reading position without becoming a new source/history identity.
              const captureConversationDomShiftAnchor = (direction) => {
                const visible = captureTimelineAnchor();
                if (visible?.eventRef || !ui.timeline) return visible;
                const items =
                  Array.from(ui.timeline.querySelectorAll('.message[data-event-ref]'));
                const item =
                  direction === 'newer-loaded'
                    ? items.at(-1)
                    : items[0];
                if (!item) return null;
                const timelineRect = ui.timeline.getBoundingClientRect();
                const rect = item.getBoundingClientRect();
                return {
                  eventRef: String(item.dataset.eventRef ?? ''),
                  sequence: Number(item.dataset.sequence),
                  offsetTop: rect.top - timelineRect.top
                };
              };

              const conversationViewportHasMountedMessage = () => {
                if (!ui.timeline) return false;
                const timelineRect = ui.timeline.getBoundingClientRect();
                return Array.from(
                  ui.timeline.querySelectorAll('.message[data-event-ref]')
                ).some((item) => {
                  const rect = item.getBoundingClientRect();
                  return rect.bottom >= timelineRect.top && rect.top <= timelineRect.bottom;
                });
              };

              const conversationNativeSelectionActive = () => {
                const selection = window.getSelection?.();
                return Boolean(selection && !selection.isCollapsed && selection.rangeCount > 0);
              };

              const conversationDomInteractionPinned = () => {
                const timelineOwnsFocus =
                  Boolean(ui.timeline && document.activeElement && ui.timeline.contains(document.activeElement));
                return (
                  state.timelineSelectionPointerId !== null ||
                  conversationNativeSelectionActive() ||
                  timelineOwnsFocus ||
                  state.sendInFlight ||
                  Boolean(state.pending)
                );
              };

              const setConversationDomRangeByIndexes = (messages, start, end) => {
                if (!messages.length || end < start) {
                  state.conversationDomStartSequence = null;
                  state.conversationDomEndSequence = null;
                  return;
                }
                state.conversationDomStartSequence = Number(messages[start].sequence);
                state.conversationDomEndSequence = Number(messages[end].sequence);
              };

              const recycleConversationDom = (preferredAnchor = null) => {
                if (
                  state.conversationDomAdjusting ||
                  conversationDomInteractionPinned() ||
                  isPrivate() ||
                  isVexLabs()
                ) return false;

                if (state.timelineFollowTail) {
                  const mounted = mountConversationTail();
                  if (mounted) applyTimelineViewport();
                  return mounted;
                }

                const messages = loadedCanonicalMessages();
                if (messages.length <= CONVERSATION_DOM_DEVELOPMENT_MESSAGES) return false;
                const anchor = preferredAnchor ?? captureTimelineAnchor();
                if (!anchor?.eventRef) return false;
                const anchorIndex =
                  conversationIndexForSequence(messages, anchor.sequence);
                if (
                  anchorIndex < 0 ||
                  String(messages[anchorIndex]?.eventRef ?? '') !== anchor.eventRef
                ) return false;

                const beforeAnchor = Math.floor(CONVERSATION_DOM_DEVELOPMENT_MESSAGES * 0.25);
                let start = Math.max(0, anchorIndex - beforeAnchor);
                let end = Math.min(
                  messages.length - 1,
                  start + CONVERSATION_DOM_DEVELOPMENT_MESSAGES - 1
                );
                start = Math.max(0, end - CONVERSATION_DOM_DEVELOPMENT_MESSAGES + 1);

                state.conversationDomAdjusting = true;
                try {
                  setConversationDomRangeByIndexes(messages, start, end);
                  renderTimeline({ restoreViewport: false });
                  restoreTimelineAnchor(anchor);
                } finally {
                  state.conversationDomAdjusting = false;
                }
                return true;
              };

              const shiftConversationDom = (direction) => {
                if (
                  state.conversationDomAdjusting ||
                  conversationDomInteractionPinned() ||
                  isPrivate() ||
                  isVexLabs()
                ) return false;

                const messages = loadedCanonicalMessages();
                const { start, end } = conversationDomIndexes(messages);
                if (!messages.length) return false;
                const anchor = captureConversationDomShiftAnchor(direction);
                if (!anchor?.eventRef) return false;

                let nextStart = start;
                let nextEnd = end;
                if (direction === 'older-loaded' && start > 0) {
                  nextStart = Math.max(0, start - CONVERSATION_DOM_SHIFT_MESSAGES);
                  nextEnd = Math.min(
                    messages.length - 1,
                    nextStart + CONVERSATION_DOM_DEVELOPMENT_MESSAGES - 1
                  );
                } else if (direction === 'newer-loaded' && end < messages.length - 1) {
                  nextEnd = Math.min(
                    messages.length - 1,
                    end + CONVERSATION_DOM_SHIFT_MESSAGES
                  );
                  nextStart = Math.max(
                    0,
                    nextEnd - CONVERSATION_DOM_DEVELOPMENT_MESSAGES + 1
                  );
                } else {
                  return false;
                }

                state.conversationDomAdjusting = true;
                try {
                  setConversationDomRangeByIndexes(messages, nextStart, nextEnd);
                  renderTimeline({ restoreViewport: false });
                  restoreTimelineAnchor(anchor);
                } finally {
                  state.conversationDomAdjusting = false;
                }

                // If one large trackpad/wheel movement still leaves the viewport wholly inside the
                // remaining virtual spacer, continue one bounded residency shift per animation frame
                // until mounted content intersects the human viewport (or the spacer is exhausted).
                const remainingSpacer =
                  ui.timeline?.querySelector(
                    '.timeline-spacer[data-direction="' + direction + '"]'
                  ) ?? null;
                if (
                  remainingSpacer &&
                  !conversationViewportHasMountedMessage()
                ) {
                  window.requestAnimationFrame(() => {
                    if (
                      !state.conversationDomAdjusting &&
                      !conversationDomInteractionPinned()
                    ) {
                      shiftConversationDom(direction);
                    }
                  });
                }
                return true;
              };

              const expandConversationDomInPlace = (direction) => {
                if (
                  state.conversationDomAdjusting ||
                  !ui.timeline ||
                  isPrivate() ||
                  isVexLabs()
                ) return false;

                const messages = loadedCanonicalMessages();
                const { start, end } = conversationDomIndexes(messages);
                if (!messages.length) return false;
                const anchor = captureTimelineAnchor();
                let added = [];
                let spacer = null;

                if (direction === 'older-loaded' && start > 0) {
                  const nextStart = Math.max(0, start - CONVERSATION_DOM_SHIFT_MESSAGES);
                  added = messages.slice(nextStart, start);
                  spacer =
                    ui.timeline.querySelector('.timeline-spacer[data-direction="older-loaded"]');
                  const nodes = added.map(messageNode);
                  if (spacer) spacer.after(...nodes);
                  else ui.timeline.prepend(...nodes);
                  state.conversationDomStartSequence = Number(messages[nextStart].sequence);
                  if (spacer) {
                    if (nextStart === 0) spacer.remove();
                    else {
                      spacer.style.height =
                        Math.max(
                          1,
                          Math.round(nextStart * conversationAverageMessageHeight())
                        ) + 'px';
                    }
                  }
                } else if (direction === 'newer-loaded' && end < messages.length - 1) {
                  const nextEnd = Math.min(
                    messages.length - 1,
                    end + CONVERSATION_DOM_SHIFT_MESSAGES
                  );
                  added = messages.slice(end + 1, nextEnd + 1);
                  spacer =
                    ui.timeline.querySelector('.timeline-spacer[data-direction="newer-loaded"]');
                  const nodes = added.map(messageNode);
                  if (spacer) spacer.before(...nodes);
                  else ui.timeline.append(...nodes);
                  state.conversationDomEndSequence = Number(messages[nextEnd].sequence);
                  if (spacer) {
                    const remaining = messages.length - nextEnd - 1;
                    if (remaining === 0) spacer.remove();
                    else {
                      spacer.style.height =
                        Math.max(
                          1,
                          Math.round(remaining * conversationAverageMessageHeight())
                        ) + 'px';
                    }
                  }
                } else {
                  return false;
                }

                if (added.length > 0) {
                  restoreReasoningViewports();
                  measureConversationDomHeights();
                  markReading();
                  restoreTimelineAnchor(anchor);
                  return true;
                }
                return false;
              };

              const mountConversationTail = () => {
                if (state.sendInFlight || state.pending || isPrivate() || isVexLabs()) return false;
                const messages = loadedCanonicalMessages();
                if (!messages.length) return false;
                const end = messages.length - 1;
                const start = Math.max(
                  0,
                  end - CONVERSATION_DOM_DEVELOPMENT_MESSAGES + 1
                );
                state.conversationDomAdjusting = true;
                try {
                  setConversationDomRangeByIndexes(messages, start, end);
                  renderTimeline({ restoreViewport: false });
                } finally {
                  state.conversationDomAdjusting = false;
                }
                return true;
              };

              const loadOlderConversation = async () => {
                if (
                  state.conversationWindowLoadingOlder ||
                  !state.conversationWindowHasOlder ||
                  !state.conversationWindowOldestReturned ||
                  isPrivate() ||
                  isVexLabs()
                ) {
                  return;
                }

                const before = state.conversationWindowOldestReturned;
                const selectedAtStart = selectedConversationAddressKey();
                const anchor = captureTimelineAnchor();
                state.conversationWindowLoadingOlder = true;
                try {
                  const response = await productFetch(service.conversationWindowPath, {
                    headers: conversationWindowHeaders(before),
                    cache: 'no-store'
                  });
                  const older = await readJson(response);
                  if (
                    selectedAtStart !== selectedConversationAddressKey() ||
                    conversationWindowAddressKey(older) !== selectedAtStart
                  ) {
                    return;
                  }
                  const priorMessages = state.conversation?.messages ?? [];
                  const priorFirstSequence =
                    priorMessages.length > 0 ? Number(priorMessages[0].sequence) : null;
                  const olderMessages = (older.messages ?? []).filter(
                    (message) =>
                      priorFirstSequence == null ||
                      Number(message.sequence) < priorFirstSequence
                  );
                  state.conversation = {
                    ...state.conversation,
                    currentConversationHeadSha256:
                      older.currentConversationHeadSha256 ?? state.conversation?.currentConversationHeadSha256 ?? null,
                    messages: mergeExactConversationMessages(priorMessages, older.messages ?? [])
                  };
                  state.conversationWindowOldestReturned =
                    older.oldestReturned ?? state.conversationWindowOldestReturned;
                  state.conversationWindowHasOlder = Boolean(older.hasOlder);
                  state.timelineFollowTail = false;

                  // Prepend only the newly returned canonical nodes. Existing DOM—including an
                  // active live response/thought node and any native Selection/focus—keeps identity.
                  if (olderMessages.length > 0 && ui.timeline) {
                    ui.timeline.prepend(...olderMessages.map(messageNode));
                    state.conversationDomStartSequence =
                      Number(olderMessages[0].sequence);
                    restoreReasoningViewports();
                    measureConversationDomHeights();
                    markReading();
                  }
                  restoreTimelineAnchor(anchor);
                  recycleConversationDom(anchor);
                } finally {
                  state.conversationWindowLoadingOlder = false;
                }
              };

              const loadContext = async () => {
                const response = await productFetch(service.contextPath, { headers: { accept: 'application/json' }, cache: 'no-store' });
                state.context = await readJson(response);
                renderSettings();
                renderVexContext();
                if (state.context?.state === service.contextHeldUnsupportedState) {
                  const schema = String(
                    state.context.durablePromptReceiptSchema ??
                      workspaceText('workspace.label.resources-unknown-value')
                  );
                  notify(
                    workspaceText('workspace.status.context-unsupported-detail')
                      .replace('{schema}', schema)
                  );
                }
                return state.context;
              };

              const completeCanonicalSend = async (
                result,
                streamed,
                preservedProcess = null,
                conversationKey = selectedConversationAddressKey()
              ) => {
                if (streamed) followStreamSpeech(true);
                // A terminal result is known, but browser Send custody is not released yet. Keep
                // sendInFlight true until canonical projections are refreshed and the exact pending
                // identity is retired; otherwise the composer can expose a second/retry Send during
                // reconciliation.
                state.sendTransportAbortController = null;
                state.sendTransportAdmitted = false;
                state.sendTerminalObserved = false;
                root.dataset.vexLastContextPath = String(result.contextPath ?? '');
                root.dataset.vexLastPromptReceiptRef = String(result.promptContext?.receiptRef ?? '');
                root.dataset.vexLastBrowserContextRef = String(result.promptContext?.browserContextRef ?? '');
                const responseKey = String(result.responseMessageRef ?? '');
                const preservedProcessWasVisible =
                  Array.isArray(preservedProcess) &&
                  preservedProcess.length > 0 &&
                  state.liveProcessExpanded;
                const completedProcess =
                  Array.isArray(preservedProcess)
                    ? preservedProcess
                    : state.liveProcessEntries.length
                      ? (freezeLiveProcess(), snapshotLiveProcess())
                      : [];
                if (responseKey && completedProcess.length) {
                  state.processEntriesByResponse.set(responseKey, completedProcess);
                  if (
                    preservedProcessWasVisible ||
                    (state.liveProcessManuallyToggled && state.liveProcessExpanded)
                  ) {
                    // Exact reconciliation must not hide process/reasoning the person was already
                    // looking at merely because recovered durable truth cannot contain ephemeral raw
                    // reasoning. Preserve the browser-visible expansion state across the rejoin.
                    state.expandedThoughts.add(responseKey);
                  }
                } else if (responseKey) {
                  state.processEntriesByResponse.delete(responseKey);
                }
                if (responseKey && Array.isArray(result.providerRequests) && result.providerRequests.length > 0) {
                  state.providerRequestsByResponse.set(responseKey, result.providerRequests);
                } else if (responseKey) {
                  state.providerRequestsByResponse.delete(responseKey);
                }
                const reasoning = result.humanReasoning;
                if (
                  reasoning?.state === 'PRESENT_EPHEMERAL' &&
                  typeof reasoning.text === 'string' &&
                  reasoning.text.length > 0
                ) {
                  state.humanReasoningByResponse.set(responseKey, reasoning.text);
                } else if (result.responseMessageRef) {
                  state.humanReasoningByResponse.delete(responseKey);
                  if (!state.processEntriesByResponse.has(responseKey)) state.expandedThoughts.delete(responseKey);
                }
                if (Array.isArray(result.capabilityUses) && result.capabilityUses.length > 0) {
                  state.reachesByResponse.set(String(result.responseMessageRef ?? ''), result.capabilityUses);
                }
                if (
                  responseKey &&
                  state.contextProcessRetention === 'PREVIOUS_TURN'
                ) {
                  for (const key of Array.from(state.humanReasoningByResponse.keys())) {
                    if (!key.startsWith('private.') && key !== responseKey) state.humanReasoningByResponse.delete(key);
                  }
                  for (const key of Array.from(state.providerRequestsByResponse.keys())) {
                    if (key !== responseKey) state.providerRequestsByResponse.delete(key);
                  }
                  for (const key of Array.from(state.processEntriesByResponse.keys())) {
                    if (key !== responseKey) state.processEntriesByResponse.delete(key);
                  }
                  for (const key of Array.from(state.reachesByResponse.keys())) {
                    if (key !== responseKey) state.reachesByResponse.delete(key);
                  }
                }
                state.liveReaches = [];

                // A terminal failed/stopped Send is browser-session presentation only. Once a later
                // canonical Send completes durably, that durable Conversation tail becomes current
                // and the prior session-only failure card must not be appended after it again.
                state.failedAttemptsByConversation.delete(conversationKey);

                // Canonical Conversation/Context own completion. Streaming presentation is only a
                // projection, so refresh from those durable owners before retiring the pending Send.
                try {
                  await Promise.all([
                    loadConversation(false),
                    loadConversationTurn(),
                    loadAttachmentDraft(false),
                    loadContext()
                  ]);
                } catch (projectionError) {
                  notify(
                    workspaceText('workspace.status.context-refresh-failed')
                      .replace(
                        '{detail}',
                        projectionError instanceof Error
                          ? projectionError.message
                          : workspaceText('workspace.status.context-unavailable-build')
                      )
                  );
                }

                state.sendTerminalObserved = false;
                state.pending = null;
                clearLiveProcessState();
                state.sendInFlight = false;
                state.sendCancelInFlight = false;
                state.sendCancelRequested = false;
                recycleConversationDom(captureTimelineAnchor());
                setCompanionStatus(
                  'Ready',
                  workspaceText('workspace.status.companion-ready'),
                  servingModelLabel() || result.model || ''
                );
                render();
              };

              const reconcileSendOutcome = async (pending) => {
                // Re-present the exact same idempotency key through the non-streaming contract.
                // The turn owner either returns an already-completed durable result, reports the
                // already-failed attempt, or performs the originally intended Send if the first
                // transport never reached it. It must never create a second model call for one
                // already-completed/failed attempt.
                const response = await effectFetch(service.sendPath, {
                  method: 'POST',
                  headers: { accept: 'application/json', 'content-type': 'application/json' },
                  body: JSON.stringify(pending)
                });
                return readJson(response);
              };

              const cancelSend = async () => {
                const display = state.conversationTurn?.display ?? null;
                const attemptRef = display?.targetAttemptRef ?? null;
                if (
                  state.sendCancelInFlight ||
                  display?.primaryControlRef !== conversationTurn.control.stop ||
                  !attemptRef
                ) return;

                state.sendCancelInFlight = true;
                setCompanionStatus(
                  'Checking',
                  resolveText(display.status),
                  servingModelLabel() || ''
                );
                renderComposer();
                try {
                  const response = await effectFetch(service.cancelPath, {
                    method: 'POST',
                    headers: { accept: 'application/json', 'content-type': 'application/json' },
                    body: JSON.stringify({ attemptRef })
                  });
                  const result = await readJson(response);
                  state.conversationTurn = result.turn ?? state.conversationTurn;
                  if (result.outcome === conversationTurn.outcome.realized) {
                    state.sendCancelRequested = true;
                  }
                  notify(
                    result.outcome === conversationTurn.outcome.realized
                      ? resolveText(result.turn?.display?.status)
                      : workspaceText('workspace.status.conversation-cancel-not-active')
                  );
                } catch (error) {
                  notify(
                    error instanceof Error
                      ? error.message
                      : workspaceText('workspace.status.conversation-cancel-unavailable')
                  );
                } finally {
                  state.sendCancelInFlight = false;
                  renderComposer();
                }
              };

              const send = async (newAttemptSeed = null) => {
                if (isPrivate()) {
                  await sendPrivate();
                  return;
                }
                if (state.sendInFlight) return;
                if (state.attachmentUploads.size > 0) return;
                if (state.attachmentDraft?.display?.requestResourcesReady === false) return;

                const retryingExactAttempt = state.pending !== null && newAttemptSeed === null;
                const content =
                  newAttemptSeed
                    ? String(newAttemptSeed.content ?? '').trim()
                    : retryingExactAttempt
                      ? state.pending.content
                      : ui.draft.value.trim();
                if (!content) return;

                const sendConversationKey = selectedConversationAddressKey();
                const pending =
                  newAttemptSeed
                    ? Object.freeze({
                        idempotencyKey: 'send.' + crypto.randomUUID().toLowerCase(),
                        content,
                        browserContext: newAttemptSeed.browserContext ?? null
                      })
                    : state.pending ?? Object.freeze({
                        idempotencyKey: 'send.' + crypto.randomUUID().toLowerCase(),
                        content,
                        browserContext: state.includePage ? state.browserContext : null
                      });
                state.pending = pending;
                state.sendInFlight = true;
                const transportAbortController = new AbortController();
                state.sendTransportAbortController = transportAbortController;
                state.sendTransportAdmitted = false;
                state.sendTerminalObserved = false;
                state.sendCancelInFlight = false;
                state.sendCancelRequested = false;
                if (!retryingExactAttempt) {
                  // A genuinely new Send owns a new live process slot. Reconciliation of the same
                  // pending idempotency key must preserve the process already observed for it.
                  state.liveReaches = [];
                  state.liveProcessEntries = [];
                  state.liveProcessExpanded = true;
                  state.liveProcessManuallyToggled = false;
                  resetLiveProcessViewports();
                }
                state.streamPhase = 'CheckingRuntime';
                state.streamedContent = '';
                state.streamedReasoning = '';
                // Speech and the visual process projection intentionally share only these raw
                // stream accumulators/events; neither presentation consumer owns the other.
                speech.stream = { reply: 0, thought: 0 };
                if (speech.settings.enabled) audioContext();
                if (!retryingExactAttempt && newAttemptSeed === null) {
                  ui.draft.value = '';
                  sizeDraft();
                }
                setCompanionStatus(
                  'Checking',
                  retryingExactAttempt
                    ? workspaceText('workspace.status.companion-retrying-exact')
                    : newAttemptSeed
                      ? workspaceText('workspace.status.companion-trying-again')
                      : workspaceText('workspace.status.companion-checking'),
                  ''
                );
                render();

                try {
                  const response = await effectFetch(service.sendPath, {
                    method: 'POST',
                    headers: { accept: 'text/event-stream', 'content-type': 'application/json' },
                    body: JSON.stringify(pending),
                    signal: transportAbortController.signal
                  });
                  const responseContentType =
                    String(response.headers.get('content-type') ?? '')
                      .toLowerCase();
                  state.sendTransportAdmitted =
                    response.ok &&
                    responseContentType.includes('text/event-stream');
                  applySendPresentationConvergence();

                  // ConversationTurn State is observed through the service StateFlow subscription.
                  // This Send stream owns only progress + terminal result presentation.
                  let result = null;
                  await readEventStream(response, (event) => {
                    if (event?.type === 'PHASE') {
                      state.streamPhase = String(event.phase ?? '');
                      if (state.streamPhase === 'CheckingRuntime') {
                        setCompanionStatus('Checking', workspaceText('workspace.status.companion-checking'), '');
                      } else if (state.streamPhase === 'Reconnecting') {
                        setCompanionStatus('Checking', workspaceText('workspace.status.companion-reconnecting'), '');
                      } else if (state.streamPhase === 'Generating') {
                        setCompanionStatus('Checking', workspaceText('workspace.status.companion-thinking'), '');
                      }
                      updateLiveTurn();
                      return;
                    }
                    if (event?.type === 'REASONING_DELTA' && typeof event.delta === 'string') {
                      state.streamPhase = 'Reasoning';
                      state.streamedReasoning += event.delta;
                      appendProcessReasoning(event.delta);
                      setCompanionStatus('Checking', workspaceText('workspace.status.companion-thinking'), '');
                      updateLiveTurn();
                      // Kokoro consumes the raw aggregate above, never the visual containers.
                      followStreamSpeech(false);
                      return;
                    }
                    if (event?.type === 'REACH' && event.reach) {
                      // A request Vex made (state absent) or what came back (state present). The
                      // returned event settles the newest open request of the same handle/action.
                      const use = event.reach;
                      let settled = false;
                      if (use.state) {
                        for (let index = state.liveReaches.length - 1; index >= 0; index -= 1) {
                          const open = state.liveReaches[index];
                          if (!open.state && open.handle === use.handle && open.action === use.action) {
                            state.liveReaches[index] = use;
                            settled = true;
                            break;
                          }
                        }
                      }
                      if (!settled) state.liveReaches.push(use);
                      projectProcessReach(use);
                      setCompanionStatus('Checking', reachText(use), '');
                      updateLiveTurn();
                      return;
                    }
                    if (event?.type === 'CONTENT_DELTA' && typeof event.delta === 'string') {
                      state.streamPhase = 'Responding';
                      state.streamedContent += event.delta;
                      freezeActiveProcessThought();
                      if (!state.liveProcessManuallyToggled) state.liveProcessExpanded = false;
                      setCompanionStatus('Checking', workspaceText('workspace.status.companion-responding'), '');
                      updateLiveTurn();
                      // Final-answer speech remains on the same raw stream as T004.
                      followStreamSpeech(false);
                      return;
                    }
                    if (event?.type === 'FAILED') {
                      state.sendTerminalObserved = true;
                      const failure = event.error ?? {};
                      const error = new Error(String(failure.message ?? workspaceText('workspace.status.conversation-turn-failed')));
                      error.vexStatus = 409;
                      error.vexResponse = failure;
                      throw error;
                    }
                    if (event?.type === 'COMPLETED') {
                      state.sendTerminalObserved = true;
                      result = event.response ?? null;
                      // COMPLETED is the terminal Product projection. Do not keep browser Send
                      // custody waiting for a later [DONE] frame or socket EOF.
                      return true;
                    }
                    return false;
                  });
                  if (!result) throw new Error(workspaceText('workspace.status.conversation-stream-ended'));
                  await completeCanonicalSend(result, true, null, sendConversationKey);
                } catch (error) {
                  // Preserve what the human already saw until the canonical turn owner returns
                  // terminal truth. Presentation transport is not authority to erase process state.
                  freezeLiveProcess();
                  const interruptedProcess = snapshotLiveProcess();

                  let terminalError = error;
                  let status = Number(error?.vexStatus ?? 0);
                  let retryAllowed = error?.vexResponse?.retrySameSendAttemptAllowed;
                  let retireAttempt = status === 400 || retryAllowed === false;

                  if (!retireAttempt) {
                    setCompanionStatus('Checking', workspaceText('workspace.status.companion-reconciling'), '');
                    render();
                    try {
                      const reconciled = await reconcileSendOutcome(pending);
                      await completeCanonicalSend(
                        reconciled,
                        false,
                        interruptedProcess,
                        sendConversationKey
                      );
                      return;
                    } catch (reconciliationError) {
                      terminalError = reconciliationError;
                      status = Number(reconciliationError?.vexStatus ?? 0);
                      retryAllowed = reconciliationError?.vexResponse?.retrySameSendAttemptAllowed;
                      retireAttempt = status === 400 || retryAllowed === false;
                    }
                  }

                  state.sendInFlight = false;
                  state.sendTransportAbortController = null;
                  state.sendTransportAdmitted = false;
                  state.sendTerminalObserved = false;
                  state.sendCancelInFlight = false;
                  await Promise.all([
                    loadConversationTurn().catch(() => {}),
                    loadAttachmentDraft(false).catch(() => {})
                  ]);
                  const cancelledByPerson = state.sendCancelRequested;
                  state.sendCancelRequested = false;
                  if (retireAttempt) {
                    const failure = terminalError?.vexResponse ?? {};
                    const failedAttempts =
                      state.failedAttemptsByConversation.get(sendConversationKey) ?? [];
                    failedAttempts.push({
                      idempotencyKey: pending.idempotencyKey,
                      content: pending.content,
                      browserContext: pending.browserContext ?? null,
                      failureCode: String(failure.code ?? terminalError?.name ?? 'TURN_FAILED'),
                      exactNextSafeRoute: failure.exactNextSafeRoute ?? null,
                      processEntries: interruptedProcess,
                      cancelledByPerson
                    });
                    state.failedAttemptsByConversation.set(
                      sendConversationKey,
                      failedAttempts
                    );
                    if (cancelledByPerson && !ui.draft.value.trim()) {
                      ui.draft.value = pending.content;
                    }
                    state.pending = null;
                    clearLiveProcessState();
                    setCompanionStatus(
                      cancelledByPerson ? 'Ready' : 'Unavailable',
                      cancelledByPerson
                        ? workspaceText('workspace.status.conversation-stopped')
                        : workspaceText('workspace.status.companion-send-failed'),
                      servingModelLabel() || ''
                    );
                  } else {
                    // Outcome is still unresolved: keep the same idempotency key and the process the
                    // human watched. A later exact retry/reconciliation must not look like a new Send.
                    state.pending = pending;
                    state.streamPhase = 'Reconnecting';
                    setCompanionStatus('Unavailable', workspaceText('workspace.status.companion-send-unresolved'), '');
                    reportFact(
                      'SEND_OUTCOME_UNRESOLVED_SHOWN',
                      { reason: terminalError instanceof Error ? terminalError.name : 'unknown' }
                    );
                  }

                  sizeDraft();
                  render();
                  notify(
                    cancelledByPerson
                      ? workspaceText('workspace.description.conversation-stopped')
                      : terminalError instanceof Error
                        ? terminalError.message
                        : workspaceText('workspace.status.companion-send-failed')
                  );
                }
              };

              const sizeDraft = () => {
                ui.draft.style.height = 'auto';
                ui.draft.style.height = Math.min(ui.draft.scrollHeight + 2, 220) + 'px';
                renderComposer();
              };

              // Browser + Companion keep one allocation/collapse relationship across responsive
              // manifestations. Wide screens place the Seam left/right; narrow screens manifest the
              // same relationship top/bottom. Responsive orientation is renderer-owned and does not
              // create a second spatial state machine.
              const NARROW_BROWSER_DEFAULT_SHARE = 0.34;
              const narrowWorkspace = () => window.matchMedia('(max-width: 860px)').matches;
              const currentSplitShare = (narrow = narrowWorkspace()) =>
                state.allocation ??
                (narrow ? NARROW_BROWSER_DEFAULT_SHARE : browser.authoredBrowserShare);

              const applySplit = () => {
                const narrow = narrowWorkspace();
                // Preserve the lived narrow composition until the human explicitly resizes. Once an
                // allocation is chosen, the same value carries across both renderer orientations.
                const share = currentSplitShare(narrow);
                const percent = Math.round(share * 100);
                const browserCollapsed = state.collapsed === 'before';
                const companionCollapsed = state.collapsed === 'after';
                ui.frame.dataset.collapsed = state.collapsed ?? 'none';
                ui.frame.style.setProperty('--before', (share * 100).toFixed(2) + '%');
                ui.seam.setAttribute('aria-orientation', narrow ? 'horizontal' : 'vertical');
                ui.seam.setAttribute('aria-valuenow', String(percent));
                ui.seam.setAttribute(
                  'aria-valuetext',
                  browserCollapsed
                    ? workspaceText('workspace.status.browser-collapsed')
                    : companionCollapsed
                      ? workspaceText('workspace.status.companion-collapsed')
                      : workspaceText(narrow ? 'workspace.status.browser-height' : 'workspace.status.browser-width')
                          .replace('{percent}', String(percent))
                );
                const browserAction = workspaceText(
                  browserCollapsed ? 'workspace.button.browser-show' : 'workspace.button.browser-hide'
                );
                const companionAction = workspaceText(
                  companionCollapsed ? 'workspace.button.companion-show' : 'workspace.button.companion-hide'
                );
                ui.collapseBefore.setAttribute('aria-label', browserAction);
                ui.collapseBefore.title = browserAction;
                ui.collapseAfter.setAttribute('aria-label', companionAction);
                ui.collapseAfter.title = companionAction;
              };

              const setSplitFromPointer = (clientX, clientY) => {
                const rect = ui.frame.getBoundingClientRect();
                const narrow = narrowWorkspace();
                const span = narrow ? rect.height : rect.width;
                if (span <= 0) return;
                const position = narrow ? (clientY - rect.top) : (clientX - rect.left);
                state.allocation = Math.min(0.85, Math.max(0.15, position / span));
                state.collapsed = 'none';
                applySplit();
              };

              const showInspector = (title, facts, text) => {
                ui.inspectorTitle.textContent = title;
                ui.inspectorFacts.replaceChildren(...facts.flatMap(([term, value]) => {
                  const dt = document.createElement('dt');
                  dt.textContent = term;
                  const dd = document.createElement('dd');
                  dd.textContent = value;
                  return [dt, dd];
                }));
                ui.inspectorText.textContent = text;
                ui.inspector.showModal();
              };

              const openCurrentContext = () => {
                if (!state.browserContext) return;
                showInspector(
                  workspaceText('workspace.heading.context-inspector-captured-page'),
                  [
                    [workspaceText('workspace.label.context-inspector-page'), state.browserContext.pageUrl],
                    [workspaceText('workspace.label.context-inspector-title'), state.browserContext.title || workspaceText('workspace.label.context-inspector-none')],
                    [workspaceText('workspace.label.context-inspector-read-from'), workspaceText('workspace.label.context-inspector-context-provider')]
                  ],
                  state.browserContext.text
                );
              };

              loadThoughtVisibility();
              applyTheme();
              initializeQuickActions();
              renderQuickActions();
              applySplit();
              render();

              ui.addressForm.addEventListener('submit', (event) => {
                event.preventDefault();
                try {
                  navigate(ui.query.value);
                  ui.query.blur();
                  ui.addressError.hidden = true;
                } catch (error) {
                  ui.addressError.textContent = error instanceof Error ? error.message : workspaceText('workspace.status.browser-open-failed');
                  ui.addressError.hidden = false;
                }
              });
              ui.query.addEventListener('input', () => { ui.addressError.hidden = true; });
              ui.reload.addEventListener('click', () => {
                try { navigate(ui.query.value); } catch (error) { notify(error.message); }
              });
              ui.appSelector.addEventListener('change', () => chooseApp(ui.appSelector.value));
              ui.replyLanguage.addEventListener('change', () => void chooseLanguage('replyLanguage', ui.replyLanguage.value));
              ui.screenLanguage.addEventListener('change', () => void chooseLanguage('screenLanguage', ui.screenLanguage.value));
              ui.privateMode.addEventListener('click', () => void togglePrivate());
              ui.privatePropose.addEventListener('click', () => {
                void privatePost(service.privateNoteProposePath, {}).catch((error) =>
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.private-note-propose-failed')));
              });
              ui.privateKeep.addEventListener('click', () => {
                const text = state.privateMode?.proposedNoteOrNull;
                if (!text) return;
                void privatePost(service.privateNoteKeepPath, { text }).catch((error) =>
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.private-note-keep-failed')));
              });
              ui.privateDecline.addEventListener('click', () => {
                void privatePost(service.privateNoteDeclinePath, {}).catch(() => {});
              });
              ui.archivesTimeline.addEventListener('click', (event) => {
                const text = event.target.closest('.archives-entry p');
                if (text) text.dataset.open = String(text.dataset.open !== 'true');
              });

              const markContextProfileDirty = () => {
                state.contextProfileDirty = true;
                renderContextProfile();
              };
              ui.contextProfileChoice.addEventListener('change', () => {
                const profileRef = ui.contextProfileChoice.value;
                const active = currentContextProfile();
                if (!profileRef || profileRef === active?.profileRef) return;
                if (state.contextProfileDirty && !window.confirm(workspaceText('workspace.description.context-profile-confirm-switch-discard'))) {
                  ui.contextProfileChoice.value = active?.profileRef ?? '';
                  return;
                }
                void contextProfileControl(
                  profileRef === 'profile.vexlife.context.product-default' ? 'RESTORE_PRODUCT_DEFAULT' : 'USE',
                  profileRef === 'profile.vexlife.context.product-default' ? {} : { profileRef }
                )
                  .then((result) => {
                    if (result) notify(workspaceText('workspace.status.context-profile-selected').replace('{name}', String(result.profiles.active.definition.name ?? '')));
                  })
                  .catch((error) => notify(error instanceof Error ? error.message : workspaceText('workspace.status.context-profile-select-failed')));
              });
              ui.contextProfileName.addEventListener('input', markContextProfileDirty);
              ui.contextProfileFoundationText.addEventListener('input', markContextProfileDirty);
              ui.contextProcessRetentionSelect.addEventListener('change', () => {
                state.contextProcessRetention =
                  ui.contextProcessRetentionSelect.value === 'PREVIOUS_TURN'
                    ? 'PREVIOUS_TURN'
                    : 'SESSION_ONLY';
                renderVexContext();
              });
              ui.contextProfileFoundationMode.addEventListener('change', () => {
                state.contextProfileDirty = true;
                ui.contextProfileFoundationField.hidden =
                  ui.contextProfileFoundationMode.value !== ${jsString(VexLifeContextProfile.FoundationMode.EXTEND_PRODUCT_DEFAULT.name)};
                renderContextProfile();
              });
              ui.contextProfileSave.addEventListener('click', () => void saveContextProfile(false));
              ui.contextProfileSaveAs.addEventListener('click', () => void saveContextProfile(true));
              ui.contextProfileExport?.addEventListener('click', (event) => {
                event.preventDefault();
                void downloadProductArtifact(
                  service.contextProfileExportPath,
                  'vex-context.vexcontext.json'
                ).catch((error) => {
                  notify(
                    error instanceof Error
                      ? error.message
                      : workspaceText('workspace.status.local-service-not-ready')
                  );
                });
              });
              ui.contextProfileRestore.addEventListener('click', () => {
                if (!window.confirm(workspaceText('workspace.description.context-profile-confirm-restore-default'))) return;
                void contextProfileControl('RESTORE_PRODUCT_DEFAULT')
                  .then((result) => {
                    if (result) notify(workspaceText('workspace.status.context-profile-restored-default'));
                  })
                  .catch((error) => notify(error instanceof Error ? error.message : workspaceText('workspace.status.context-profile-restore-failed')));
              });
              ui.contextProfileHome.addEventListener('click', () => {
                void effectFetch(service.contextProfileHomeRevealPath, {
                  method: 'POST',
                  headers: { accept: 'application/json' }
                })
                  .then(readJson)
                  .then((result) => {
                    if (result?.outcome !== 'REALIZED') notify(workspaceText('workspace.status.context-profile-home-reveal-unavailable'));
                  })
                  .catch((error) => notify(error instanceof Error ? error.message : workspaceText('workspace.status.context-profile-home-open-failed')));
              });
              ui.contextProfileImport.addEventListener('change', () => {
                void importContextProfile(ui.contextProfileImport.files?.[0] ?? null);
              });

              ui.vexLabsTest.addEventListener('click', () => {
                state.companionMode = 'LAB';
                ui.companionMode.value = 'LAB';
                render();
                ui.vexLabsNote.textContent = workspaceText('workspace.status.vex-labs-configuration-armed');
                ui.draft.focus();
              });
              ui.vexLabsSaveSupported.addEventListener('click', () => {
                void saveVexLabsSupportedSettings();
              });
              ui.vexLabsRestore.addEventListener('click', () => {
                void vexLabsControl('control.vexlife-prod.vex-labs.restore-defaults', true);
              });
              ui.vexLabsReload.addEventListener('click', () => {
                void vexLabsControl('control.vexlife-prod.vex-labs.reload-current-conversation', false);
              });
              ui.vexLabsClear.addEventListener('click', () => {
                void vexLabsControl('control.vexlife-prod.vex-labs.clear-conversation', false);
              });
              ui.vexLabsInputBudget.addEventListener('input', () => {
                const draft = ensureVexLabsDraft();
                const value = Number(ui.vexLabsInputBudget.value);
                if (Number.isFinite(value) && value > 0) draft.inputTokenBudget = Math.floor(value);
                renderVexLabs();
              });
              ui.vexLabsMemoryBudget.addEventListener('input', () => {
                const draft = ensureVexLabsDraft();
                const value = Number(ui.vexLabsMemoryBudget.value);
                if (Number.isFinite(value) && value >= 0) draft.maximumMemoryTokens = Math.floor(value);
                renderVexLabs();
              });
              ui.vexLabsMemoryMode.addEventListener('change', () => {
                const draft = ensureVexLabsDraft();
                draft.memoryMode = ui.vexLabsMemoryMode.value === 'NONE' ? 'NONE' : 'CURRENT';
                void vexLabsControl(
                  draft.memoryMode === 'NONE'
                    ? 'control.vexlife-prod.vex-labs.memory-none'
                    : 'control.vexlife-prod.vex-labs.memory-current',
                  false
                );
              });
              ui.vexLabsFields.addEventListener('click', (event) => {
                const edit = event.target.closest('.vex-labs-field-edit');
                if (!edit) return;
                const fieldRef = String(edit.dataset.fieldRef ?? '');
                const target =
                  fieldRef === vexLabsProfileBudgetFieldRef
                    ? ui.vexLabsInputBudget
                    : fieldRef === vexLabsMemoryBudgetFieldRef
                      ? ui.vexLabsMemoryBudget
                      : null;
                if (target) {
                  target.focus();
                  target.select();
                }
              });

              // Context is admitted only from the Product-owned context frame, only for the exact page
              // whose identity is currently proven (contextTargetPageUrl). A message for any other
              // page is stale or foreign; arrival alone never makes a page eligible.
              window.addEventListener('message', (event) => {
                if (event.source !== ui.contextFrame.contentWindow) return;
                const next = normalizeContext(event.data);
                if (!next || !state.contextTargetPageUrl || next.pageUrl !== state.contextTargetPageUrl) return;
                reportFact('BROWSER_CONTEXT_READY', { ...pageRefs(next.pageUrl), characters: String(next.text.length) });
                state.browserContext = next;
                state.contextLoading = false;
                state.includePage = true;
                renderFrameStatus(workspaceText('workspace.status.browser-context-ready'), 'ContextReady');
                renderComposer();
              });

              // Why an unexpected visible-frame load clears page identity: the visible page is
              // cross-origin, so this presentation cannot observe its new address. A load it did not
              // start means the person navigated inside the page; keeping the old address (and any
              // context captured for it) would let Vex be told about a page that is no longer shown.
              // VISIBLE PAGE LOOKS ELIGIBLE != PRODUCT HAS PROVEN CURRENT PAGE IDENTITY: identity is
              // re-earned only by a Product-owned navigate(...) today. Never infer it from appearance.
              ui.pageFrame.addEventListener('load', () => {
                if (state.humanFrameLoadExpected) {
                  state.humanFrameLoadExpected = false;
                  if (state.contextTargetPageUrl && !state.browserContext) {
                    renderFrameStatus(workspaceText('workspace.status.browser-opened-context-available'), 'Direct');
                  } else if (!state.contextTargetPageUrl) {
                    renderFrameStatus(workspaceText('workspace.status.browser-opened-context-unavailable'), 'Direct');
                  }
                } else {
                  reportFact('BROWSER_PAGE_UNLOCATED', {
                    previousHost: pageRefs(state.humanPageUrl).host ?? 'none',
                    contextWasReady: String(Boolean(state.browserContext)),
                    contextWasLoading: String(Boolean(state.contextLoading))
                  });
                  state.browserContext = null;
                  state.includePage = false;
                  state.humanPageUrl = null;
                  state.contextTargetPageUrl = null;
                  state.contextLoading = false;
                  ui.contextFrame.removeAttribute('src');
                  ui.query.value = '';
                  ui.query.placeholder = workspaceText('workspace.placeholder.browser-query-unlocated');
                  renderFrameStatus(
                    workspaceText('workspace.status.browser-page-unlocated'),
                    'Unlocated'
                  );
                }
                renderComposer();
              });

              ui.visionControl.addEventListener('click', () => {
                void activateVision();
              });

              loadSpeechSettings();
              if (speech.systemSupported) {
                window.speechSynthesis.addEventListener('voiceschanged', () => {
                  renderSpeechVoices();
                  renderSpeech();
                });
              }
              ui.speechSwitch.addEventListener('click', () => {
                speech.settings.enabled = !speech.settings.enabled;
                saveSpeechSettings();
                if (speech.settings.enabled) {
                  audioContext();
                  if (chosenVoice()?.group === 'natural') kokoroWorker().postMessage({ type: 'prepare' });
                } else {
                  stopSpeech();
                }
                renderSpeech();
              });
              ui.speechVoice.addEventListener('change', () => {
                speech.settings.voice = ui.speechVoice.value;
                saveSpeechSettings();
                if (chosenVoice()?.group === 'natural') {
                  audioContext();
                  kokoroWorker().postMessage({ type: 'prepare' });
                }
                renderSpeech();
              });
              ui.speechThoughts.addEventListener('change', () => {
                speech.settings.readThoughts = ui.speechThoughts.checked;
                saveSpeechSettings();
                renderSpeech();
              });
              ui.speechRate.addEventListener('input', () => {
                speech.settings.rate = Math.min(1.6, Math.max(0.7, Number(ui.speechRate.value) || 1));
                saveSpeechSettings();
                if (speech.kokoro.source) speech.kokoro.source.playbackRate.value = speech.settings.rate;
                renderSpeech();
              });
              ui.speechPlay.addEventListener('click', pauseOrResumeSpeech);
              ui.speechStop.addEventListener('click', stopSpeech);
              ui.speechPrevious.addEventListener('click', () => stepReading(-1));
              ui.speechNext.addEventListener('click', () => stepReading(1));
              ui.speechChoose.addEventListener('click', () => {
                speech.choosing = !speech.choosing;
                renderSpeech();
              });
              ui.timeline.addEventListener('click', (event) => {
                if (!speech.choosing) return;
                const item = event.target.closest('.message');
                if (!item?.dataset.eventRef) return;
                event.preventDefault();
                startReading(item.dataset.eventRef);
              });
              document.addEventListener('keydown', (event) => {
                if (event.key !== 'Escape') return;
                if (state.releaseAlertsOpen) {
                  state.releaseAlertsOpen = false;
                  renderReleaseAlerts();
                  renderQuickActions();
                } else if (speech.choosing) {
                  speech.choosing = false;
                  renderSpeech();
                } else if (speech.open) {
                  speech.open = false;
                  renderSpeech();
                } else if (state.languageOpen) {
                  state.languageOpen = false;
                  renderLanguage();
                } else if (state.quickActionsOpen) {
                  state.quickActionsOpen = false;
                  renderQuickActions();
                }
              });

              const setCompanionMode = (next) => {
                if (next === state.companionMode) {
                  renderCompanionHead();
                  return;
                }
                state.companionMode = next;
                state.timelineFollowTail = true;
                if (next === 'LAB' && !state.vexLabs) {
                  void loadVexLabs().catch((error) =>
                    notify(error instanceof Error ? error.message : workspaceText('workspace.status.vex-labs-load-failed'))
                  );
                }
                render();
              };

              const selectEngagementMode = async (requested) => {
                if (state.privateInFlight || state.sendInFlight) {
                  renderCompanionHead();
                  return;
                }
                if (dictation.desiredActive) {
                  void applyVoiceInputControl({
                    controlRef: voiceInput.control.stop,
                    abort: true
                  });
                }
                state.timelineFollowTail = true;
                if (requested === 'PRIVATE') {
                  if (isVexLabs()) setCompanionMode('CONVERSATION');
                  if (!isPrivate()) await togglePrivate();
                  renderCompanionHead();
                  ui.draft.focus();
                  return;
                }
                if (isPrivate()) {
                  await togglePrivate();
                  if (isPrivate()) {
                    renderCompanionHead();
                    return;
                  }
                }
                setCompanionMode(requested === 'LAB' ? 'LAB' : 'CONVERSATION');
                renderCompanionHead();
                ui.draft.focus();
              };

              ui.companionMode.addEventListener('change', () => {
                void selectEngagementMode(ui.companionMode.value);
              });

              ui.conversationChoice?.addEventListener('change', () => {
                const option = ui.conversationChoice.selectedOptions?.[0] ?? null;
                const threadRef = String(option?.dataset?.threadRef ?? '');
                const channelRef = String(option?.dataset?.channelRef ?? '');
                if (!threadRef || !channelRef) {
                  renderConversationNavigation();
                  return;
                }
                void applyConversationNavigationControl({
                  controlRef: ${jsString(VexLifeConversationNavigationFamily.ControlSelect)},
                  threadRef,
                  channelRef
                });
              });

              ui.conversationNew?.addEventListener('click', () => {
                const requestRef =
                  'conversation-start.presentation.' +
                  crypto.randomUUID().toLowerCase();
                void applyConversationNavigationControl({
                  controlRef: ${jsString(VexLifeConversationNavigationFamily.ControlStartNewFresh)},
                  requestRef
                });
              });

              ui.viewSwitch.addEventListener('click', () => {
                state.view = state.view === 'settings' ? 'conversation' : 'settings';
                renderCompanionHead();
                if (state.view === 'settings') {
                  renderSettings();
                  renderLocalAsr();
                  void loadCurrentState().catch(() => {});
                  void loadMemory().catch(() => {});
                  void loadLocalSources().catch(() => {});
                  void loadWorkspaceEffects().catch(() => {});
                  void loadWorkspaceChecks().catch(() => {});
                  void loadWorkspaceRuns().catch(() => {});
                  void loadLocalAsr().catch(() => {});
                }
              });

              ui.localSourcesAdd?.addEventListener('click', () => {
                const controlRef = state.localSources?.display?.addControlRef ?? null;
                if (controlRef === localSources.control.add) {
                  void applyLocalSourcesControl(controlRef);
                }
              });
              ui.localSourcesList?.addEventListener('click', (event) => {
                const button = event.target.closest('button[data-control-ref][data-source-ref]');
                if (!button) return;
                const controlRef = String(button.dataset.controlRef ?? '');
                const sourceRef = String(button.dataset.sourceRef ?? '');
                if (controlRef === localSources.control.remove && sourceRef) {
                  void applyLocalSourcesControl(controlRef, sourceRef);
                  return;
                }
                if (
                  sourceRef &&
                  (controlRef === workspaceEffects.control.allow ||
                    controlRef === workspaceEffects.control.revoke)
                ) {
                  void applyWorkspaceEffectsControl(controlRef, sourceRef);
                  return;
                }
                if (
                  sourceRef &&
                  (controlRef === workspaceChecks.control.allow ||
                    controlRef === workspaceChecks.control.revoke)
                ) {
                  void applyWorkspaceChecksControl(controlRef, sourceRef);
                  return;
                }
                if (
                  sourceRef &&
                  (controlRef === workspaceRuns.control.allow ||
                    controlRef === workspaceRuns.control.revoke)
                ) {
                  void applyWorkspaceRunsControl(controlRef, sourceRef);
                }
              });

              ui.contextShare.addEventListener('click', () => {
                if (state.contextLoading) return;

                if (state.browserContext) {
                  state.includePage = !state.includePage;
                  renderComposer();
                  return;
                }

                if (!state.contextTargetPageUrl) return;
                const contextFrameUrl = contextFrameUrlFor(state.contextTargetPageUrl);
                if (!contextFrameUrl) return;

                state.contextLoading = true;
                state.includePage = false;
                reportFact('BROWSER_CONTEXT_REQUESTED', pageRefs(state.contextTargetPageUrl));
                ui.contextFrame.src = contextFrameUrl;
                renderFrameStatus(workspaceText('workspace.status.browser-reading-context'), 'Loading');
                renderComposer();
              });

              ui.voiceInput?.addEventListener('click', () => {
                void applyVoiceInputControl();
              });

              ui.stop.addEventListener('click', () => {
                void cancelSend();
              });

              const applyAttachmentControl = async (controlRef, draftRef) => {
                if (!controlRef || !draftRef || state.sendInFlight || state.pending) return;
                const observedSequence = attachmentDraftStreamSequence;
                try {
                  const response = await effectFetch(service.attachmentControlPath, {
                    method: 'POST',
                    headers: { accept: 'application/json', 'content-type': 'application/json' },
                    body: JSON.stringify({ controlRef, draftRef })
                  });
                  const result = await readJson(response);
                  if (result.draft) {
                    applyAttachmentDraftSnapshot(result.draft, observedSequence);
                  }
                  if (
                    result.outcome === attachmentDraft.controlOutcome.realized &&
                    controlRef === attachmentDraft.control.cancelStage
                  ) {
                    state.attachmentUploads.get(draftRef)?.xhr?.abort();
                  }
                } catch (error) {
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.attachment-refused'));
                } finally {
                  renderComposer();
                }
              };

              const stageAttachmentFile = (file) => {
                if (!file || state.sendInFlight || state.pending) return;
                const draftRef = 'draft.attachment.' + crypto.randomUUID().toLowerCase();
                const xhr = new XMLHttpRequest();
                const observedSequence = attachmentDraftStreamSequence;
                const upload = {
                  draftRef,
                  name: String(file.name || 'file'),
                  loaded: 0,
                  total: Number(file.size) || 0,
                  xhr
                };
                state.attachmentUploads.set(draftRef, upload);
                renderComposer();

                xhr.open('POST', service.attachmentStagePath);
                xhr.responseType = 'json';
                xhr.setRequestHeader('accept', 'application/json');
                xhr.setRequestHeader('content-type', 'application/octet-stream');
                xhr.setRequestHeader(service.attachmentDraftRefHeader, draftRef);
                xhr.setRequestHeader(service.attachmentNameHeader, encodeURIComponent(upload.name));
                if (service.presentationSourceSha) {
                  xhr.setRequestHeader(service.presentationSourceHeader, service.presentationSourceSha);
                }
                xhr.upload.addEventListener('progress', (event) => {
                  upload.loaded = Number(event.loaded) || upload.loaded;
                  upload.total = Number(event.total) || upload.total;
                  renderComposer();
                });
                const settle = () => {
                  state.attachmentUploads.delete(draftRef);
                  renderComposer();
                };
                xhr.addEventListener('load', () => {
                  try {
                    const result =
                      xhr.response && typeof xhr.response === 'object'
                        ? xhr.response
                        : null;
                    if (xhr.status === 409 && result?.code === service.stalePresentationCode) {
                      notify(
                        String(result?.message ?? workspaceText('workspace.status.product-updated')) +
                          ' ' + workspaceText('workspace.status.product-reloading')
                      );
                      window.setTimeout(() => window.location.reload(), 2500);
                    }
                    if (xhr.status >= 200 && xhr.status < 300 && result?.draft) {
                      applyAttachmentDraftSnapshot(result.draft, observedSequence);
                      if (result.outcome === attachmentDraft.stageOutcome.held && result.message) {
                        notify(resolveText(result.message));
                      }
                    } else {
                      notify(
                        result?.message
                          ? resolveText(result.message)
                          : workspaceText('workspace.status.attachment-refused')
                      );
                    }
                  } catch {
                    notify(workspaceText('workspace.status.attachment-refused'));
                  } finally {
                    settle();
                  }
                });
                xhr.addEventListener('error', () => {
                  settle();
                  notify(workspaceText('workspace.status.attachment-refused'));
                });
                xhr.addEventListener('abort', () => {
                  settle();
                });
                xhr.send(file);
              };

              const stageAttachmentFiles = (files) => {
                const selected = Array.from(files ?? []);
                if (!selected.length) return;
                const currentCount = Number(state.attachmentDraft?.items?.length ?? 0);
                const room = Math.max(
                  0,
                  ${VexLifeLocalArtifact.MaximumPerRequest} -
                    currentCount -
                    state.attachmentUploads.size
                );
                if (room <= 0) {
                  notify(workspaceText('workspace.status.attachment-limit'));
                  return;
                }
                selected.slice(0, room).forEach(stageAttachmentFile);
                if (selected.length > room) notify(workspaceText('workspace.status.attachment-limit'));
              };

              ui.attach?.addEventListener('click', () => {
                if (state.attachmentDraft?.display?.addControlRef !== attachmentDraft.control.add) return;
                ui.attachInput?.click();
              });
              ui.attachInput?.addEventListener('change', () => {
                const files = Array.from(ui.attachInput.files ?? []);
                ui.attachInput.value = '';
                stageAttachmentFiles(files);
              });
              ui.composerAttachments?.addEventListener('click', (event) => {
                const button = event.target.closest('button[data-control-ref][data-draft-ref]');
                if (!button) return;
                void applyAttachmentControl(
                  String(button.dataset.controlRef ?? ''),
                  String(button.dataset.draftRef ?? '')
                );
              });
              ui.draft.addEventListener('paste', (event) => {
                const files = Array.from(event.clipboardData?.files ?? []);
                if (!files.length || activeConversationController().kind !== 'canonical') return;
                event.preventDefault();
                stageAttachmentFiles(files);
              });
              ui.composeForm.addEventListener('dragover', (event) => {
                if (activeConversationController().kind === 'canonical' && !state.pending) {
                  event.preventDefault();
                }
              });
              ui.composeForm.addEventListener('drop', (event) => {
                const files = Array.from(event.dataTransfer?.files ?? []);
                if (!files.length || activeConversationController().kind !== 'canonical' || state.pending) return;
                event.preventDefault();
                stageAttachmentFiles(files);
              });

              ui.composeForm.addEventListener('submit', (event) => {
                event.preventDefault();
                if (dictation.desiredActive) {
                  void applyVoiceInputControl({
                    controlRef: voiceInput.control.stop,
                    abort: true
                  });
                }
                submitActiveConversation();
              });

              ui.draft.addEventListener('keydown', (event) => {
                if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
                  event.preventDefault();
                  if (dictation.desiredActive) {
                    void applyVoiceInputControl({
                      controlRef: voiceInput.control.stop,
                      abort: true
                    });
                  }
                  submitActiveConversation();
                }
              });

              ui.draft.addEventListener('input', () => {
                if (dictation.desiredActive) {
                  void applyVoiceInputControl({
                    controlRef: voiceInput.control.stop,
                    abort: true
                  });
                }
                sizeDraft();
              });
              ui.timeline.addEventListener('scroll', () => {
                state.timelineScrollTop = ui.timeline.scrollTop;
                const hasUnmountedNewer =
                  !isPrivate() && !isVexLabs() && conversationHasUnmountedNewer();
                state.timelineFollowTail =
                  !hasUnmountedNewer && isElementAtBottom(ui.timeline);
                ui.jumpLatest.hidden = state.timelineFollowTail;
                updateConversationDayJump();
                if (state.conversationDomAdjusting || isPrivate() || isVexLabs()) return;

                const threshold = Math.max(96, ui.timeline.clientHeight * 0.2);
                const topSpacer =
                  ui.timeline.querySelector('.timeline-spacer[data-direction="older-loaded"]');
                const bottomSpacer =
                  ui.timeline.querySelector('.timeline-spacer[data-direction="newer-loaded"]');

                if (
                  topSpacer &&
                  ui.timeline.scrollTop <= topSpacer.offsetHeight + threshold
                ) {
                  if (conversationDomInteractionPinned()) {
                    expandConversationDomInPlace('older-loaded');
                  } else {
                    shiftConversationDom('older-loaded');
                  }
                  return;
                }
                if (
                  bottomSpacer &&
                  ui.timeline.scrollTop + ui.timeline.clientHeight >=
                    bottomSpacer.offsetTop - threshold
                ) {
                  if (conversationDomInteractionPinned()) {
                    expandConversationDomInPlace('newer-loaded');
                  } else {
                    shiftConversationDom('newer-loaded');
                  }
                  return;
                }
                if (
                  !topSpacer &&
                  ui.timeline.scrollTop <= threshold &&
                  state.conversationWindowHasOlder &&
                  !state.conversationWindowLoadingOlder
                ) {
                  void loadOlderConversation().catch((error) => {
                    notify(error instanceof Error ? error.message : workspaceText('workspace.status.local-service-not-ready'));
                  });
                }
              });
              ui.timeline.addEventListener('click', (event) => {
                const retryFailed = event.target.closest('.failed-attempt-retry');
                if (retryFailed) {
                  if (state.sendInFlight) return;
                  const key = String(retryFailed.dataset.failedAttemptKey ?? '');
                  const failed = currentFailedAttempts()
                    .find((attempt) => attempt.idempotencyKey === key);
                  if (!failed) return;
                  void send({
                    content: failed.content,
                    // Try Again is one new Send, not a replay of the failed attempt. Re-read the
                    // current explicit browser-context choice so navigation/unlocation cannot
                    // smuggle stale page bytes into the successor attempt.
                    browserContext: state.includePage ? state.browserContext : null
                  });
                  return;
                }

                const liveToggle = event.target.closest('.live-process-toggle');
                if (liveToggle) {
                  state.liveProcessExpanded = !state.liveProcessExpanded;
                  state.liveProcessManuallyToggled = true;
                  updateLiveTurn();
                  return;
                }
                const toggle = event.target.closest('.thought-toggle');
                if (!toggle) return;
                const key = String(toggle.dataset.thoughtKey ?? '');
                if (
                  !key ||
                  (!state.humanReasoningByResponse.has(key) && !state.processEntriesByResponse.has(key))
                ) return;
                if (state.expandedThoughts.has(key)) state.expandedThoughts.delete(key);
                else state.expandedThoughts.add(key);
                renderTimeline();
              });
              ui.jumpLatest.addEventListener('click', () => {
                mountConversationTail();
                state.timelineFollowTail = true;
                applyTimelineViewport();
              });
              ui.conversationDayJump?.addEventListener('click', () => {
                void jumpConversationToDayStart(
                  String(ui.conversationDayJump.dataset.day ?? '')
                );
              });

              const timelineSelectionPointerTarget = (target) =>
                Boolean(
                  target instanceof Element &&
                  target.closest('.message[data-event-ref]') &&
                  !target.closest(
                    'button, input, textarea, select, a, [contenteditable="true"]'
                  )
                );

              const releaseTimelineSelectionPointer = (event = null) => {
                if (state.timelineSelectionPointerId === null) return;
                if (
                  event?.pointerId != null &&
                  Number(event.pointerId) !== Number(state.timelineSelectionPointerId)
                ) return;
                state.timelineSelectionPointerId = null;
                window.setTimeout(() => {
                  if (!conversationNativeSelectionActive()) {
                    recycleConversationDom(captureTimelineAnchor());
                  }
                }, 0);
              };

              ui.timeline.addEventListener('pointerdown', (event) => {
                if (
                  event.button !== 0 ||
                  event.isPrimary === false ||
                  !timelineSelectionPointerTarget(event.target)
                ) return;
                state.timelineSelectionPointerId = Number(event.pointerId);
              });
              document.addEventListener('pointerup', releaseTimelineSelectionPointer);
              document.addEventListener('pointercancel', releaseTimelineSelectionPointer);
              window.addEventListener('blur', () => releaseTimelineSelectionPointer());

              document.addEventListener('selectionchange', () => {
                const selection = window.getSelection?.();
                if (selection && !selection.isCollapsed) return;
                window.setTimeout(() => {
                  recycleConversationDom(captureTimelineAnchor());
                }, 0);
              });
              ui.timeline.addEventListener('focusout', () => {
                window.setTimeout(() => {
                  if (!ui.timeline.contains(document.activeElement)) {
                    recycleConversationDom(captureTimelineAnchor());
                  }
                }, 0);
              });

              ui.ticketView.addEventListener('click', openCurrentContext);
              ui.inspectorClose.addEventListener('click', () => ui.inspector.close());

              ui.thoughtVisibility.addEventListener('click', () => {
                state.thoughtsVisible = !state.thoughtsVisible;
                saveThoughtVisibility();
                renderSettings();
                renderTimeline();
              });

              ui.collapseBefore.addEventListener('click', () => {
                state.collapsed = state.collapsed === 'before' ? 'none' : 'before';
                applySplit();
              });
              ui.collapseAfter.addEventListener('click', () => {
                state.collapsed = state.collapsed === 'after' ? 'none' : 'after';
                applySplit();
              });

              ui.seam.addEventListener('pointerdown', (event) => {
                if (event.target.closest('button')) return;
                ui.seam.setPointerCapture(event.pointerId);
                ui.frame.classList.add('resizing');
              });
              ui.seam.addEventListener('pointermove', (event) => {
                if (!ui.seam.hasPointerCapture(event.pointerId)) return;
                setSplitFromPointer(event.clientX, event.clientY);
              });
              ui.seam.addEventListener('pointerup', (event) => {
                if (ui.seam.hasPointerCapture(event.pointerId)) ui.seam.releasePointerCapture(event.pointerId);
                ui.frame.classList.remove('resizing');
              });
              ui.seam.addEventListener('pointercancel', () => ui.frame.classList.remove('resizing'));
              ui.seam.addEventListener('dblclick', () => {
                state.allocation = null;
                state.collapsed = 'none';
                applySplit();
              });
              ui.seam.addEventListener('keydown', (event) => {
                const narrow = narrowWorkspace();
                const current = currentSplitShare(narrow);
                const decrease = narrow ? 'ArrowUp' : 'ArrowLeft';
                const increase = narrow ? 'ArrowDown' : 'ArrowRight';
                if (event.key === decrease || event.key === increase) {
                  event.preventDefault();
                  state.allocation = Math.min(0.85, Math.max(0.15, current + (event.key === decrease ? -0.05 : 0.05)));
                  state.collapsed = 'none';
                  applySplit();
                } else if (event.key === 'Home' || event.key === 'Enter') {
                  event.preventDefault();
                  state.allocation = null;
                  state.collapsed = 'none';
                  applySplit();
                }
              });
              window.addEventListener('resize', applySplit);
              document.addEventListener('visibilitychange', () => {
                if (document.hidden && dictation.desiredActive) {
                  void applyVoiceInputControl({
                    controlRef: voiceInput.control.stop,
                    abort: true
                  });
                } else if (!document.hidden) {
                  void loadReleaseAlerts().catch(() => {});
                }
              });

              observeVoiceInputCapability();
              renderVoiceInput();
              // Local ASR currentness is independent from Conversation/Context/Release startup.
              // StateFlow-backed SSE replays the current projection and future owner-known changes.
              void observeLocalAsr();

              void loadWorkspaceStrings().catch(() => applyStaticText());
              ui.modelImportCheck?.addEventListener('click', () => { void checkModelImport(); });
              ui.modelImportUrl?.addEventListener('keydown', (event) => { if (event.key === 'Enter') { event.preventDefault(); void checkModelImport(); } });
              ui.modelImportAdd?.addEventListener('click', () => { void addModelImport(); });


              ui.localAsrSelection?.addEventListener('change', () => {
                try {
                  const [providerRef, modelRef] =
                    JSON.parse(ui.localAsrSelection.value);
                  void selectLocalAsr(
                    String(providerRef),
                    String(modelRef)
                  );
                } catch {
                  notify(workspaceText('workspace.status.local-asr-unavailable'));
                }
              });
              ui.localAsrSpokenLanguage?.addEventListener('change', () => {
                try {
                  const [mode, languageCode] =
                    JSON.parse(ui.localAsrSpokenLanguage.value);
                  void selectLocalAsrSpokenLanguage(
                    String(mode),
                    languageCode == null ? null : String(languageCode)
                  );
                } catch {
                  notify(workspaceText('workspace.status.local-asr-unavailable'));
                }
              });
              ui.localAsrComposerOutput?.addEventListener('change', () => {
                void selectLocalAsrComposerOutput(
                  ui.localAsrComposerOutput.value
                );
              });

              ui.diagnosticsEnhanced?.addEventListener('click', () => {
                const controlRef = ui.diagnosticsEnhanced.dataset.controlRef;
                if (controlRef) void diagnosticsControl(controlRef);
              });
              ui.diagnosticsClear?.addEventListener('click', () => {
                if (window.confirm(workspaceText('workspace.description.diagnostics-clear-confirm'))) void diagnosticsControl('CLEAR_HISTORY');
              });
              ui.diagnosticsExport?.addEventListener('click', (event) => {
                event.preventDefault();
                void downloadProductArtifact(
                  service.diagnosticsExportPath,
                  'vexlife-debug.zip'
                ).catch((error) => {
                  notify(
                    error instanceof Error
                      ? error.message
                      : workspaceText('workspace.status.diagnostics-unavailable')
                  );
                });
              });

              void Promise.all([
                loadSourceCurrentness(),
                loadCurrentState(),
                loadConversationTurn(),
                loadAttachmentDraft(),
                loadLocalSources(),
                loadWorkspaceEffects(),
                loadWorkspaceChecks(),
                loadWorkspaceRuns(),
                loadConversationNavigation(),
                loadConversation(),
                loadVision()
              ])
                .then(() => {
                  render();
                  navigate(browser.initialPageUrl);
                  renderApp();
                  void loadContext().catch((error) => {
                    state.context = null;
                    renderSettings();
                    renderVexContext();
                    notify(
                      error instanceof Error
                        ? workspaceText('workspace.status.context-unavailable-detail')
                            .replace('{detail}', String(error.message))
                        : workspaceText('workspace.status.context-unavailable-build')
                    );
                  });
                  void observeConversationTurn();
                  void observeConversationChanges();
                  void observeConversationNavigationEvents();
                  void observeAttachmentDraft();
                  void observePrivate();
                  void loadContextProfiles().catch(() => {});
                  void loadVexLabs().catch((error) => {
                    state.vexLabs = null;
                    renderVexLabs();
                    notify(error instanceof Error
                      ? workspaceText('workspace.status.vex-labs-unavailable-detail')
                          .replace('{detail}', String(error.message))
                      : workspaceText('workspace.status.vex-labs-unavailable-build'));
                  });
                  void loadFoundationalField().catch(() => {});
                  void loadPrivate().catch(() => {});
                  void loadSettings().catch(() => {});
                  void loadMemory().catch(() => {});
                  void loadDiagnostics().catch(() => renderDiagnostics());
                  void loadModels().catch(() => {});
                  void observeModels();
                  void loadPartnerConnectionAvailability().catch(() => {
                    state.partnerConnectionAvailability = null;
                    renderPartnerApiConnection();
                  });
                  // Release truth is outside Product startup truth. Observe it only after the core
                  // presentation is already usable; its own freshness policy suppresses redundant
                  // remote checks on later visibility opportunities.
                  void loadReleaseAlerts().catch(() => {});
                  // Observed: the presentation rendered with current service data.
                  reportFact('PRESENTATION_ARRIVED', { presentation: 'workspace' });
                })
                .catch((error) => {
                  setCompanionStatus('Unavailable', workspaceText('workspace.status.companion-unavailable'), '');
                  notify(error instanceof Error ? error.message : workspaceText('workspace.status.local-service-not-ready'));
                });

              // Vision still crosses a native/OS boundary whose push relationship is not yet
              // established. Keep only that held observation here until its source boundary is proven.
              setInterval(() => {
                if (!state.visionInFlight) void loadVision().catch(() => {});
              }, 2500);
            })();
        """
    }

    private fun jsString(
        value: String,
    ): String =
        "\"" +
            value
                .replace(
                    "\\",
                    "\\\\",
                )
                .replace(
                    "\"",
                    "\\\"",
                )
                .replace(
                    "\n",
                    "\\n",
                ) +
            "\""
}

// [VXG RealForever]
