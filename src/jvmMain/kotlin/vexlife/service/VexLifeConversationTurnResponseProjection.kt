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
    private val humanReasoningProjection:
        (DirectCompanionTurn.Result) -> VexLifeProdServiceContract.HumanReasoningProjection,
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
}

// [VXG RealForever]
