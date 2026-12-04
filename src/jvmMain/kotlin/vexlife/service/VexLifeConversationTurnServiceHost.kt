package vexlife.service

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    /**
     * One exact service-lifetime turn observation.
     *
     * [state] remains Family-authored semantic meaning. [terminalAttemptRef] exists only when READY
     * was reached by retiring that exact attempt, so a subscriber can distinguish initial/stale
     * READY from terminal readiness even when StateFlow legitimately conflates intermediate State.
     */
    internal data class Observation(
        val state: VexLifeConversationTurnFamily.State,
        val terminalAttemptRef: String?,
        val initialPromptPreparationForActiveTurn: Boolean,
    ) {
        init {
            require(
                terminalAttemptRef == null ||
                    state == VexLifeConversationTurnFamily.Ready,
            ) {
                "ConversationTurn terminal attempt can only accompany READY observation"
            }
            require(
                !initialPromptPreparationForActiveTurn ||
                    state is VexLifeConversationTurnFamily.Active ||
                    state is VexLifeConversationTurnFamily.Cancelling,
            ) {
                "initial prompt-preparation presentation can only accompany an active ConversationTurn observation"
            }
        }
    }

    /**
     * One admitted streaming turn bound to the exact thread currently realizing provider work.
     *
     * This is execution custody only. Closing the session releases the active-turn observation and
     * the cancellation/thread binding; it never owns the durable Conversation result.
     */
    internal inner class StreamingSession(
        val active: Active,
        val cancellation: DirectCompanionCancellation,
        private val executionBinding: AutoCloseable,
    ) : AutoCloseable {
        fun retire() {
            this@VexLifeConversationTurnServiceHost.retire(
                active,
            )
        }

        fun clearCancellationInterruptForPresentation() {
            if (
                cancellation.cancellationRequested
            ) {
                Thread.interrupted()
            }
        }

        override fun close() {
            retire()
            executionBinding.close()
        }
    }

    private val activeTurn =
        AtomicReference<Active?>(
            null,
        )

    private val mutableObservations =
        MutableStateFlow(
            Observation(
                state = VexLifeConversationTurnFamily.Ready,
                terminalAttemptRef = null,
                initialPromptPreparationForActiveTurn = false,
            ),
        )

    /**
     * Read-only observable realization of the ConversationTurn Family plus the exact terminal
     * attempt coordinate owned by this service realization.
     *
     * The Family remains semantic authority. This flow carries one coherent emitted observation so
     * presentation subscribers react to owner changes instead of sampling or joining mutable facts.
     */
    val observations: StateFlow<Observation> =
        mutableObservations.asStateFlow()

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
        VexLifeConversationTurnFamily.State =
        observations.value.state

    private fun publishObservedState(
        active: Active?,
        terminalAttemptRef: String? = null,
    ) {
        val state =
            VexLifeConversationTurnFamily.observe(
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
        mutableObservations.value =
            Observation(
                state = state,
                terminalAttemptRef = terminalAttemptRef,
                initialPromptPreparationForActiveTurn =
                    active
                        ?.initialPromptPreparationTurn ==
                    true,
            )
    }

    fun projection(
        observation: Observation =
            observations.value,
    ): VexLifeProdServiceContract.ConversationTurnProjection {
        val state =
            observation.state
        val turnActive =
            state is VexLifeConversationTurnFamily.Active ||
                state is VexLifeConversationTurnFamily.Cancelling
        return VexLifeProdServiceContract.ConversationTurnProjection(
            schemaVersion =
                VexLifeProdServiceContract.ConversationTurnProjectionSchema,
            state = state.stateRef,
            display =
                VexLifeConversationTurnFamily.displayStateFor(
                    state,
                ),
            effectsPerformed = false,
            terminalAttemptRef =
                observation.terminalAttemptRef,
            initialPromptPreparationPendingForNextTurn =
                initialLocalStartPresentationPending.get() &&
                    promptPreparation
                        ?.nextTurnPreparationPending() ==
                    true,
            initialPromptPreparationForActiveTurn =
                observation.initialPromptPreparationForActiveTurn,
            followUpReadiness =
                followUpReadiness(
                    turnActive,
                ),
        )
    }

    fun consumeInitialLocalStartPresentation() {
        initialLocalStartPresentationPending.set(
            false,
        )
    }

    fun beginStreamingSession(
        attempt: VexLifeConversationTurnFamily.Attempt,
        localTurn: Boolean,
    ): StreamingSession? {
        val cancellation =
            DirectCompanionCancellation()
        val active =
            beginStreaming(
                attempt = attempt,
                cancellation = cancellation,
                localTurn = localTurn,
            )
                ?: return null
        val executionBinding =
            try {
                cancellation.bindCurrentThread()
            } catch (
                error: Throwable,
            ) {
                retire(
                    active,
                )
                throw error
            }
        return StreamingSession(
            active = active,
            cancellation = cancellation,
            executionBinding = executionBinding,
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

        publishObservedState(
            active,
        )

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
        if (
            activeTurn.compareAndSet(
                active,
                null,
            )
        ) {
            publishObservedState(
                active = null,
                terminalAttemptRef =
                    active.attempt.ref,
            )
        }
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
        if (
            active ==
                null ||
            active.attempt !=
                effect.attempt ||
            !active.cancellation.request()
        ) {
            return false
        }

        if (
            activeTurn.get() ==
                active
        ) {
            publishObservedState(
                active,
            )
        }
        return true
    }
}

// [VXG RealForever]
