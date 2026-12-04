package vexlife.web

import vexlife.browser.VexLifeProdBrowserContract
import vexlife.companion.DirectPersonalCompanionExperienceEdge
import vexlife.companion.DirectPersonalCompanionExperienceRef
import vexlife.partner.VexLifePartnerProviderCatalog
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
                runtimeJavascript(presentationSourceSha),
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
                    "  ",
                )

        return VexLifeWebP1RuntimeSource.assemble(
            jsString = this::jsString,
            slots =
                mapOf(
                    "admittedHosts" to admittedHosts,
                    "authoredBrowserShare" to authoredBrowserShare.toString(),
                    "humanPageSchemes" to humanPageSchemes,
                    "partnerProviders" to partnerProviders,
                    "presentationSourceSha" to jsNullable(presentationSourceSha),
                    "projectionConvergenceRuntime" to projectionConvergenceRuntime,
                    "rejectedHumanPageHosts" to rejectedHumanPageHosts,
                    "sourceTemplateHome" to sourceTemplateHome,
                    "sourceTemplateScopes" to sourceTemplateScopes,
                    "voiceActByState" to voiceActByState,
                    "voiceCapabilityStateByFacts" to voiceCapabilityStateByFacts,
                    "voiceFailureDisplays" to voiceFailureDisplays,
                    "voiceFailureStateByReason" to voiceFailureStateByReason,
                    "voiceHoldDisplays" to voiceHoldDisplays,
                    "voiceRecognitionStartedState" to voiceRecognitionStartedState,
                    "voiceStateDisplays" to voiceStateDisplays,
                    "workspaceApps" to workspaceApps,
                ),
        )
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
