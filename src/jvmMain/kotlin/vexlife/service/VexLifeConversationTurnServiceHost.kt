package vexlife.service

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import vexlife.companion.DirectCompanionCancellation
import vexlife.companion.VexLifePromptPreparation
import vexlife.conversation.VexLifeConversationTurnFamily

/**
 * Sustained service-lifetime realization custody for one human-facing Conversation turn.
 *
 * Conversation meaning remains with [VexLifeConversationTurnFamily]. Durable request/response truth
 * remains with Conversation owners, and provider execution remains with DirectCompanionTurn and its
 * provider/runtime relationships. This host owns only the ephemeral active-attempt/cancellation
 * realization that must remain observable while the initiating browser transport may disappear.
 */
internal class VexLifeConversationTurnServiceHost(
    private val promptPreparation: VexLifePromptPreparation?,
    private val followUpReadiness:
        (active: Boolean) -> VexLifeProdServiceContract.FollowUpReadinessProjection,
) {
    internal data class Active(
        val attempt: VexLifeConversationTurnFamily.Attempt,
        val cancellation: DirectCompanionCancellation,
        /**
         * Presentation-only truth for the one first canonical local Send. This does not mirror
         * preparation lifetime and is never re-armed by later model/runtime switches.
         */
        val initialPromptPreparationTurn: Boolean,
    )

    private val activeTurn =
        AtomicReference<Active?>(
            null,
        )

    /**
     * One-way presentation history only. Prompt Preparation may re-arm for future local Sessions;
     * this bit never re-arms, so a later model switch cannot masquerade as first startup.
     */
    private val initialLocalStartPresentationPending =
        AtomicBoolean(
            promptPreparation !=
                null,
        )

    fun state():
        VexLifeConversationTurnFamily.State {
        val active =
            activeTurn.get()
        return VexLifeConversationTurnFamily.observe(
            activeAttemptRef =
                active
                    ?.attempt
                    ?.ref,
            cancellationRequested =
                active
                    ?.cancellation
                    ?.cancellationRequested
                    ?: false,
        )
    }

    fun projection():
        VexLifeProdServiceContract.ConversationTurnProjection {
        val state =
            state()
        val active =
            activeTurn.get()
        return VexLifeProdServiceContract.ConversationTurnProjection(
            schemaVersion =
                VexLifeProdServiceContract.ConversationTurnProjectionSchema,
            state = state.stateRef,
            display =
                VexLifeConversationTurnFamily.displayStateFor(
                    state,
                ),
            effectsPerformed = false,
            initialPromptPreparationPendingForNextTurn =
                initialLocalStartPresentationPending.get() &&
                    promptPreparation
                        ?.nextTurnPreparationPending() ==
                    true,
            initialPromptPreparationForActiveTurn =
                active
                    ?.initialPromptPreparationTurn ==
                    true,
            followUpReadiness =
                followUpReadiness(
                    active !=
                        null,
                ),
        )
    }

    fun consumeInitialLocalStartPresentation() {
        initialLocalStartPresentationPending.set(
            false,
        )
    }

    fun beginStreaming(
        attempt: VexLifeConversationTurnFamily.Attempt,
        cancellation: DirectCompanionCancellation,
        localTurn: Boolean,
    ): Active? {
        val active =
            Active(
                attempt = attempt,
                cancellation = cancellation,
                initialPromptPreparationTurn =
                    localTurn &&
                        initialLocalStartPresentationPending.get() &&
                        promptPreparation
                            ?.nextTurnPreparationPending() ==
                        true,
            )
        if (
            !activeTurn.compareAndSet(
                null,
                active,
            )
        ) {
            return null
        }

        // Only a Local canonical Send consumes this one-way presentation fact. Partner turns share
        // Conversation ownership but do not consume Local startup history.
        if (
            localTurn
        ) {
            consumeInitialLocalStartPresentation()
        }

        check(
            state() ==
                VexLifeConversationTurnFamily.Active(
                    attempt,
                ),
        ) {
            "active Send realization did not return through ConversationTurn Family observation"
        }

        return active
    }

    fun retire(
        active: Active,
    ) {
        activeTurn.compareAndSet(
            active,
            null,
        )
    }

    fun requestCancel(
        attempt: VexLifeConversationTurnFamily.Attempt,
    ): Boolean {
        val effect =
            VexLifeConversationTurnFamily.resolve(
                currentState =
                    state(),
                control =
                    VexLifeConversationTurnFamily.Stop(
                        attempt,
                    ),
            )
                ?.effect as?
                VexLifeConversationTurnFamily.RequestCancel
                ?: return false

        val active =
            activeTurn.get()
        return active !=
            null &&
            active.attempt ==
            effect.attempt &&
            active.cancellation.request()
    }
}

// [VXG RealForever]
