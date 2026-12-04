package vexlife.service

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.companion.DirectCompanionCancellation
import vexlife.companion.VexLifePromptPreparation
import vexlife.conversation.VexLifeConversationTurnFamily

class VexLifeConversationTurnServiceHostTest {
    @Test
    fun activeAttemptAndCancelReturnThroughConversationTurnFamily() {
        val host =
            host()
        val ready =
            host.projection()

        assertEquals(
            VexLifeConversationTurnFamily.StateReady,
            ready.state,
        )
        assertEquals(
            VexLifeConversationTurnFamily.Ready,
            host.observations.value.state,
        )
        assertEquals(
            VexLifeConversationTurnFamily.ControlSend,
            ready.display.primaryControlRef,
        )
        assertFalse(
            ready.effectsPerformed,
        )
        assertNull(
            ready.terminalAttemptRef,
        )

        val attempt =
            VexLifeConversationTurnFamily.Attempt(
                "attempt.test.turn-host.001",
            )
        val active =
            assertNotNull(
                host.beginStreaming(
                    attempt = attempt,
                    cancellation = DirectCompanionCancellation(),
                    localTurn = true,
                ),
            )

        val activeProjection =
            host.projection()
        assertEquals(
            VexLifeConversationTurnFamily.StateActive,
            activeProjection.state,
        )
        assertEquals(
            VexLifeConversationTurnFamily.ControlStop,
            activeProjection.display.primaryControlRef,
        )
        assertEquals(
            VexLifeConversationTurnFamily.Active(
                attempt,
            ),
            host.observations.value.state,
        )
        assertEquals(
            attempt.ref,
            activeProjection.display.targetAttemptRef,
        )
        assertNull(
            activeProjection.terminalAttemptRef,
        )
        assertEquals(
            active.initialPromptPreparationTurn,
            activeProjection.initialPromptPreparationForActiveTurn,
        )
        val activeFollowUpReadiness =
            assertNotNull(
                activeProjection.followUpReadiness,
            )
        assertEquals(
            VexLifeProdServiceContract.FollowUpReadinessPreparing,
            activeFollowUpReadiness.state,
        )

        assertFalse(
            host.requestCancel(
                VexLifeConversationTurnFamily.Attempt(
                    "attempt.test.turn-host.other",
                ),
            ),
        )
        assertTrue(
            host.requestCancel(
                attempt,
            ),
        )
        assertEquals(
            VexLifeConversationTurnFamily.StateCancelling,
            host.state().stateRef,
        )
        assertEquals(
            VexLifeConversationTurnFamily.Cancelling(
                attempt,
            ),
            host.observations.value.state,
        )

        host.retire(
            active,
        )
        assertEquals(
            VexLifeConversationTurnFamily.StateReady,
            host.state().stateRef,
        )
        assertEquals(
            VexLifeConversationTurnFamily.Ready,
            host.observations.value.state,
        )
        assertEquals(
            attempt.ref,
            host.observations.value.terminalAttemptRef,
        )
        assertEquals(
            attempt.ref,
            host.projection().terminalAttemptRef,
            "READY observation must name the exact attempt whose custody retired",
        )
    }

    @Test
    fun emittedFamilyStateProjectsWithoutReReadingLaterCurrentState() {
        val host =
            host()
        val attempt =
            VexLifeConversationTurnFamily.Attempt(
                "attempt.test.turn-host.emitted-state",
            )
        val active =
            assertNotNull(
                host.beginStreaming(
                    attempt = attempt,
                    cancellation = DirectCompanionCancellation(),
                    localTurn = true,
                ),
            )
        val emittedActive =
            host.observations.value

        host.retire(
            active,
        )
        assertEquals(
            VexLifeConversationTurnFamily.Ready,
            host.observations.value.state,
            "test pressure requires current owner State to have advanced after the emitted Active State",
        )
        assertEquals(
            attempt.ref,
            host.observations.value.terminalAttemptRef,
            "terminal READY observation must remain distinguishable from initial READY even if ACTIVE is conflated",
        )

        val projected =
            host.projection(
                emittedActive,
            )

        assertEquals(
            VexLifeConversationTurnFamily.StateActive,
            projected.state,
            "projection of an emitted State must not re-read a later Family State",
        )
        assertEquals(
            VexLifeConversationTurnFamily.ControlStop,
            projected.display.primaryControlRef,
            "the exact emitted Active State must preserve its lawful Stop Control",
        )
        assertEquals(
            VexLifeProdServiceContract.FollowUpReadinessPreparing,
            assertNotNull(
                projected.followUpReadiness,
            )
                .state,
            "supporting follow-up projection must derive active-ness from the emitted Family State",
        )
        assertNull(
            projected.terminalAttemptRef,
            "projection of the earlier ACTIVE observation must not re-read the later terminal attempt coordinate",
        )
        assertEquals(
            emittedActive.initialPromptPreparationForActiveTurn,
            projected.initialPromptPreparationForActiveTurn,
            "projection of the emitted observation must not re-read later active-turn custody",
        )
    }

    @Test
    fun oneActiveAttemptOwnsCustodyUntilReleased() {
        val host =
            host()
        val first =
            assertNotNull(
                host.beginStreaming(
                    attempt =
                        VexLifeConversationTurnFamily.Attempt(
                            "attempt.test.turn-host.first",
                        ),
                    cancellation = DirectCompanionCancellation(),
                    localTurn = true,
                ),
            )

        assertNull(
            host.beginStreaming(
                attempt =
                    VexLifeConversationTurnFamily.Attempt(
                        "attempt.test.turn-host.second",
                    ),
                cancellation = DirectCompanionCancellation(),
                localTurn = true,
            ),
        )

        host.retire(
            first,
        )

        assertNotNull(
            host.beginStreaming(
                attempt =
                    VexLifeConversationTurnFamily.Attempt(
                        "attempt.test.turn-host.second",
                    ),
                cancellation = DirectCompanionCancellation(),
                localTurn = true,
            ),
        )
    }

    @Test
    fun streamingSessionBindsCancellationAndReleasesActiveCustody() {
        val host =
            host()
        val attempt =
            VexLifeConversationTurnFamily.Attempt(
                "attempt.test.turn-host.session",
            )
        val session =
            assertNotNull(
                host.beginStreamingSession(
                    attempt = attempt,
                    localTurn = true,
                ),
            )

        try {
            assertEquals(
                VexLifeConversationTurnFamily.StateActive,
                host.state().stateRef,
            )
            assertTrue(
                host.requestCancel(
                    attempt,
                ),
            )
            assertTrue(
                session.cancellation.cancellationRequested,
            )
            session.clearCancellationInterruptForPresentation()
            assertFalse(
                Thread.currentThread().isInterrupted,
            )
        } finally {
            Thread.interrupted()
            session.close()
        }

        assertEquals(
            VexLifeConversationTurnFamily.StateReady,
            host.state().stateRef,
        )
    }

    @Test
    fun firstLocalStartPresentationIsOneWayAndPartnerTurnDoesNotConsumeIt() {
        val preparation =
            VexLifePromptPreparation()
        val host =
            host(
                promptPreparation = preparation,
            )

        assertTrue(
            host.projection().initialPromptPreparationPendingForNextTurn,
        )

        val partner =
            assertNotNull(
                host.beginStreaming(
                    attempt =
                        VexLifeConversationTurnFamily.Attempt(
                            "attempt.test.turn-host.partner",
                        ),
                    cancellation = DirectCompanionCancellation(),
                    localTurn = false,
                ),
            )
        assertFalse(
            partner.initialPromptPreparationTurn,
        )
        host.retire(
            partner,
        )
        assertTrue(
            host.projection().initialPromptPreparationPendingForNextTurn,
        )

        val firstLocal =
            assertNotNull(
                host.beginStreaming(
                    attempt =
                        VexLifeConversationTurnFamily.Attempt(
                            "attempt.test.turn-host.local-first",
                        ),
                    cancellation = DirectCompanionCancellation(),
                    localTurn = true,
                ),
            )
        assertTrue(
            firstLocal.initialPromptPreparationTurn,
        )
        assertTrue(
            host.projection().initialPromptPreparationForActiveTurn,
        )
        assertFalse(
            host.projection().initialPromptPreparationPendingForNextTurn,
        )
        host.retire(
            firstLocal,
        )

        val laterLocal =
            assertNotNull(
                host.beginStreaming(
                    attempt =
                        VexLifeConversationTurnFamily.Attempt(
                            "attempt.test.turn-host.local-later",
                        ),
                    cancellation = DirectCompanionCancellation(),
                    localTurn = true,
                ),
            )
        assertFalse(
            laterLocal.initialPromptPreparationTurn,
        )
        host.retire(
            laterLocal,
        )
        preparation.close()
    }

    private fun host(
        promptPreparation: VexLifePromptPreparation? = null,
    ): VexLifeConversationTurnServiceHost =
        VexLifeConversationTurnServiceHost(
            promptPreparation = promptPreparation,
            followUpReadiness = {
                active ->
                VexLifeProdServiceContract.FollowUpReadinessProjection(
                    state =
                        if (
                            active
                        ) {
                            VexLifeProdServiceContract.FollowUpReadinessPreparing
                        } else {
                            VexLifeProdServiceContract.FollowUpReadinessNotYetPrepared
                        },
                    lastCompletedProviderMeasurement = null,
                )
            },
        )
}

// [VXG RealForever]
