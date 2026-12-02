package vexlife.service

import vexlife.companion.DirectCompanionTurn

/**
 * Read-only presentation projection for one streaming Conversation turn.
 *
 * Provider execution and durable Conversation truth remain elsewhere. These values are transient
 * browser observations of already-owned turn progress/outcome.
 */
internal object VexLifeConversationTurnStreamProjection {
    fun progress(
        progress: DirectCompanionTurn.Progress,
    ): VexLifeProdServiceContract.SendStreamEvent =
        when (
            progress.phase
        ) {
            DirectCompanionTurn.ProgressPhase.CheckingRuntime,
            DirectCompanionTurn.ProgressPhase.Reconnecting,
            DirectCompanionTurn.ProgressPhase.Generating,
            ->
                VexLifeProdServiceContract.SendStreamEvent(
                    type = "PHASE",
                    phase = progress.phase.name,
                )

            DirectCompanionTurn.ProgressPhase.Reasoning ->
                VexLifeProdServiceContract.SendStreamEvent(
                    type = "REASONING_DELTA",
                    delta = progress.delta,
                    accumulatedCharacters = progress.accumulatedCharacters,
                )

            DirectCompanionTurn.ProgressPhase.Responding ->
                VexLifeProdServiceContract.SendStreamEvent(
                    type = "CONTENT_DELTA",
                    delta = progress.delta,
                    accumulatedCharacters = progress.accumulatedCharacters,
                )

            DirectCompanionTurn.ProgressPhase.Reaching,
            DirectCompanionTurn.ProgressPhase.Reached,
            ->
                VexLifeProdServiceContract.SendStreamEvent(
                    type = "REACH",
                    reach =
                        progress.reach?.let {
                            VexLifeProdServiceContract.CapabilityUse(
                                handle = it.handle,
                                action = it.action,
                                target = it.target,
                                state =
                                    if (
                                        progress.phase ==
                                            DirectCompanionTurn.ProgressPhase.Reached
                                    ) {
                                        it.state.name
                                    } else {
                                        null
                                    },
                            )
                        },
                )
        }

    fun completed(
        response: VexLifeProdServiceContract.SendResponse,
    ): VexLifeProdServiceContract.SendStreamEvent =
        VexLifeProdServiceContract.SendStreamEvent(
            type = "COMPLETED",
            response = response,
        )

    fun failed(
        error: DirectCompanionTurn.TurnException,
    ): VexLifeProdServiceContract.SendStreamEvent =
        VexLifeProdServiceContract.SendStreamEvent(
            type = "FAILED",
            error =
                VexLifeProdServiceContract.ErrorResponse(
                    schemaVersion = VexLifeProdServiceContract.ErrorSchema,
                    code = error.failureCode,
                    message = "direct Companion turn failed",
                    retrySameSendAttemptAllowed = error.retrySameSendAttemptAllowed,
                    exactNextSafeRoute = error.exactNextSafeRoute,
                ),
        )

    fun serviceFailure():
        VexLifeProdServiceContract.SendStreamEvent =
        VexLifeProdServiceContract.SendStreamEvent(
            type = "FAILED",
            error =
                VexLifeProdServiceContract.ErrorResponse(
                    schemaVersion = VexLifeProdServiceContract.ErrorSchema,
                    code = "SERVICE_FAILURE",
                    message = "VexLife local service failed without a completed product result",
                    retrySameSendAttemptAllowed = null,
                    exactNextSafeRoute = null,
                ),
        )
}

// [VXG RealForever]
