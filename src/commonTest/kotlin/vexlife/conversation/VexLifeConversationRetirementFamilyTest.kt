package vexlife.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class VexLifeConversationRetirementFamilyTest {
    private val a =
        VexLifeConversationRetirementFamily.Address(
            threadRef =
                "thread.self-development.retirement-a",
            channelRef =
                "channel.self-development.companion.retirement-a",
        )

    private val b =
        VexLifeConversationRetirementFamily.Address(
            threadRef =
                "thread.self-development.retirement-b",
            channelRef =
                "channel.self-development.companion.retirement-b",
        )

    @Test
    fun deleteRequestsRetirementOnlyForTheExactObservedConversation() {
        val state =
            VexLifeConversationRetirementFamily.Observed(
                a,
            )
        val act =
            requireNotNull(
                VexLifeConversationRetirementFamily.resolve(
                    currentState = state,
                    control =
                        VexLifeConversationRetirementFamily.Delete(
                            a,
                        ),
                ),
            )

        assertNull(
            act.admittedState,
        )
        assertEquals(
            VexLifeConversationRetirementFamily.Effect.Retire(
                a,
            ),
            act.effect,
        )
        assertEquals(
            VexLifeConversationRetirementFamily.ControlDelete,
            VexLifeConversationRetirementFamily.Delete(
                a,
            )
                .controlRef,
        )

        assertNull(
            VexLifeConversationRetirementFamily.resolve(
                currentState = state,
                control =
                    VexLifeConversationRetirementFamily.Delete(
                        b,
                    ),
            ),
        )
    }

    @Test
    fun retirementAddressUsesTheSameBoundedCanonicalAddressShapeAsConversationSelection() {
        assertEquals(
            VexLifeConversationSelection.Address(
                threadRef = a.threadRef,
                channelRef = a.channelRef,
            ),
            a.selection(),
        )

        assertFailsWith<IllegalArgumentException> {
            VexLifeConversationRetirementFamily.Address(
                threadRef = "Thread.Invalid",
                channelRef = a.channelRef,
            )
        }
    }
}

// [VXG RealForever]
