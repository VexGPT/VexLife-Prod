package vexlife.service

import vexlife.companion.DirectCompanionTurn
import vexlife.companion.DirectPromptContext

/**
 * Read-only wire projection for one terminal Conversation Send result.
 *
 * Durable turn truth remains with Conversation/Context owners. This projector only translates one
 * already-observed [DirectCompanionTurn.Result] into the local Product service contract.
 */
internal class VexLifeConversationTurnResponseProjection(
    private val promptContextProjection:
        (DirectPromptContext.Receipt) -> VexLifeProdServiceContract.PromptContextProjection,
) {
    fun project(
        result: DirectCompanionTurn.Result,
    ): VexLifeProdServiceContract.SendResponse =
        VexLifeProdServiceContract.SendResponse(
            schemaVersion = VexLifeProdServiceContract.SendResponseSchema,
            state = result.state,
            recoveredCompletedTurn = result.recoveredCompletedTurn,
            modelCallPerformed = result.modelCallPerformed,
            actualHttpCallPerformedNow = result.actualHttpCallPerformedNow,
            turnRef = result.turnRef,
            requestMessageRef = result.requestMessageRef,
            responseMessageRef = result.responseMessageRef,
            requestEventRef = result.requestEventRef,
            responseEventRef = result.responseEventRef,
            content = result.content,
            model = result.model,
            currentConversationHeadSha256 = result.currentConversationHeadSha256,
            contextPath = result.contextPath,
            promptContext =
                promptContextProjection(
                    result.promptContextReceipt,
                ),
            humanReasoning =
                humanReasoningProjection(
                    result,
                ),
            providerRequests =
                result.providerRequests.map {
                    request ->
                    VexLifeProdServiceContract.ProviderRequestProjection(
                        stageIndex = request.stageIndex,
                        requestBodySha256 = request.requestBodySha256,
                        requestBody = request.requestBody,
                        persisted = false,
                    )
                },
            capabilityUses =
                result.capabilityUses.map {
                    VexLifeProdServiceContract.CapabilityUse(
                        handle = it.handle,
                        action = it.action,
                        target = it.target,
                        state = it.state.name,
                    )
                },
        )

    private fun humanReasoningProjection(
        result: DirectCompanionTurn.Result,
    ): VexLifeProdServiceContract.HumanReasoningProjection {
        val localRuntimeObservation =
            result.localRuntimeObservation
        if (
            localRuntimeObservation ==
            null
        ) {
            require(
                result.providerObservation.sourceKind ==
                    vexlife.model.VexLifeModelSourceProjection.SourceKind.PARTNER &&
                    result.localInvocationEvidence ==
                    null &&
                    result.humanReasoning ==
                    null &&
                    !result.providerObservation.rawReasoningPersisted
            ) {
                "Partner Send reasoning projection requires source-neutral no-raw-reasoning evidence"
            }

            return VexLifeProdServiceContract.HumanReasoningProjection(
                state = "ABSENT",
                text = null,
                contentSha256 = null,
                characterCount = 0,
                persisted = false,
            )
        }

        val trace =
            localRuntimeObservation.reasoningTrace

        if (
            result.recoveredCompletedTurn
        ) {
            if (
                !trace.present
            ) {
                require(
                    trace.contentSha256 ==
                        null &&
                        trace.characterCount ==
                        0,
                ) {
                    "absent recovered reasoning trace carries unexpected fingerprint material"
                }

                return VexLifeProdServiceContract.HumanReasoningProjection(
                    state = "ABSENT",
                    text = null,
                    contentSha256 = null,
                    characterCount = 0,
                    persisted = false,
                )
            }

            return VexLifeProdServiceContract.HumanReasoningProjection(
                state = "UNAVAILABLE_AFTER_IDEMPOTENT_RECOVERY",
                text = null,
                contentSha256 =
                    requireNotNull(
                        trace.contentSha256,
                    ) {
                        "recovered present reasoning trace is missing its content hash"
                    },
                characterCount =
                    trace.characterCount,
                persisted = false,
            )
        }

        val reasoning =
            result.humanReasoning

        if (
            reasoning ==
                null
        ) {
            require(
                !trace.present &&
                    trace.contentSha256 ==
                    null &&
                    trace.characterCount ==
                    0,
            ) {
                "fresh human reasoning disappeared before local service projection"
            }

            return VexLifeProdServiceContract.HumanReasoningProjection(
                state = "ABSENT",
                text = null,
                contentSha256 = null,
                characterCount = 0,
                persisted = false,
            )
        }

        require(
            trace.present &&
                trace.contentSha256 !=
                null &&
                trace.characterCount ==
                reasoning.codePointCount(
                    0,
                    reasoning.length,
                ) &&
                !trace.rawPersisted &&
                trace.humanProjection ==
                "SEALED_EXPLICIT_OPEN_ONLY" &&
                trace.modelProjection in
                setOf(
                    "NONE",
                    "RESPONSE_BOUND_CONTEXT_WHEN_SELECTED",
                ) &&
                trace.trainingProjection ==
                "NONE",
        ) {
            "fresh human reasoning does not match the sealed runtime observation"
        }

        return VexLifeProdServiceContract.HumanReasoningProjection(
            state = "PRESENT_EPHEMERAL",
            text = reasoning,
            contentSha256 =
                trace.contentSha256,
            characterCount =
                trace.characterCount,
            persisted = false,
        )
    }



}

// [VXG RealForever]
