package vexlife.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class VexLifeConversationExecutionGateTest {
    @Test
    fun oneCrossThreadLeaseExcludesSendAndRetirementUntilExactRelease() {
        val gate =
            VexLifeConversationExecutionGate()
        val retirement =
            assertNotNull(
                gate.tryAcquire(
                    kind =
                        VexLifeConversationExecutionGate.Kind.RETIREMENT,
                    executionRef =
                        "retirement.execution-gate.001",
                ),
            )
        assertEquals(
            VexLifeConversationExecutionGate.Active(
                kind =
                    VexLifeConversationExecutionGate.Kind.RETIREMENT,
                executionRef =
                    "retirement.execution-gate.001",
            ),
            gate.observe(),
        )
        assertNull(
            gate.tryAcquire(
                kind =
                    VexLifeConversationExecutionGate.Kind.SEND,
                executionRef =
                    "send.execution-gate.001",
            ),
        )
        assertNull(
            gate.tryAcquire(
                kind =
                    VexLifeConversationExecutionGate.Kind.NAVIGATION,
                executionRef =
                    "navigation.execution-gate.001",
            ),
        )

        val releaser =
            Thread(
                {
                    retirement.close()
                },
                "conversation-execution-gate-release-test",
            )
        releaser.start()
        releaser.join(
            5_000L,
        )
        assertNull(
            gate.observe(),
        )

        assertNotNull(
            gate.tryAcquire(
                kind =
                    VexLifeConversationExecutionGate.Kind.SEND,
                executionRef =
                    "send.execution-gate.002",
            ),
        )
            .close()
        assertNull(
            gate.observe(),
        )
    }
    @Test
    fun sealingPreventsAClosingServiceFromAdmittingAnotherConversationEffect() {
        val gate =
            VexLifeConversationExecutionGate()
        val active =
            assertNotNull(
                gate.tryAcquire(
                    kind =
                        VexLifeConversationExecutionGate.Kind.SEND,
                    executionRef =
                        "send.execution-gate.close.001",
                ),
            )
        assertEquals(
            active.observed,
            gate.stopAccepting(),
        )

        active.close()
        assertNull(
            gate.observe(),
        )
        assertNull(
            gate.tryAcquire(
                kind =
                    VexLifeConversationExecutionGate.Kind.SEND,
                executionRef =
                    "send.execution-gate.close.002",
            ),
        )
        assertNull(
            gate.tryAcquire(
                kind =
                    VexLifeConversationExecutionGate.Kind.RETIREMENT,
                executionRef =
                    "retirement.execution-gate.close.001",
            ),
        )
        assertNull(
            gate.tryAcquire(
                kind =
                    VexLifeConversationExecutionGate.Kind.NAVIGATION,
                executionRef =
                    "navigation.execution-gate.close.001",
            ),
        )
    }

}

// [VXG RealForever]
