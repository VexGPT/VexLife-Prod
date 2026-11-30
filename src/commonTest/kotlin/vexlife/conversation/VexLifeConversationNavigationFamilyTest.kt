package vexlife.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class VexLifeConversationNavigationFamilyTest {
    private val a =
        VexLifeConversationNavigationFamily.Address(
            threadRef =
                "thread.self-development.navigation-a",
            channelRef =
                "channel.self-development.companion.navigation-a",
        )

    private val b =
        VexLifeConversationNavigationFamily.Address(
            threadRef =
                "thread.self-development.navigation-b",
            channelRef =
                "channel.self-development.companion.navigation-b",
        )

    @Test
    fun selectSameAddressIsNoOpAndSelectOtherAddressRequestsExactEffect() {
        val current =
            VexLifeConversationNavigationFamily.Current(
                address = a,
            )

        assertNull(
            VexLifeConversationNavigationFamily.resolve(
                currentState = current,
                control =
                    VexLifeConversationNavigationFamily.Select(
                        a,
                    ),
            ),
        )

        val act =
            requireNotNull(
                VexLifeConversationNavigationFamily.resolve(
                    currentState = current,
                    control =
                        VexLifeConversationNavigationFamily.Select(
                            b,
                        ),
                ),
            )
        assertNull(
            act.admittedState,
        )
        assertEquals(
            VexLifeConversationNavigationFamily.Effect.SelectExisting(
                b,
            ),
            act.effect,
        )
    }

    @Test
    fun startNewFreshRemainsLawfulFromCurrentOrHeldWithoutImplyingOtherContinuity() {
        val request =
            VexLifeConversationNavigationFamily.StartRequestRef(
                "conversation-start.preview.001",
            )
        val control =
            VexLifeConversationNavigationFamily.StartNewFresh(
                request,
            )

        for (
            state in
            listOf(
                VexLifeConversationNavigationFamily.Current(
                    a,
                ),
                VexLifeConversationNavigationFamily.Held(
                    address = a,
                    reason =
                        "SELECTED_CONVERSATION_SOURCE_ABSENT",
                ),
            )
        ) {
            val act =
                requireNotNull(
                    VexLifeConversationNavigationFamily.resolve(
                        currentState = state,
                        control = control,
                    ),
                )
            assertEquals(
                VexLifeConversationNavigationFamily.Effect.MaterializeFreshAndSelect(
                    request,
                ),
                act.effect,
            )
            assertNull(
                act.admittedState,
            )
        }
    }

    @Test
    fun addressAndStartRequestAreBoundedPortableSemanticParameters() {
        assertTrue(
            a.threadRef.startsWith(
                "thread.",
            ),
        )
        assertEquals(
            VexLifeConversationNavigationFamily.ControlSelect,
            VexLifeConversationNavigationFamily.Select(
                a,
            )
                .controlRef,
        )
        assertEquals(
            VexLifeConversationNavigationFamily.ControlStartNewFresh,
            VexLifeConversationNavigationFamily.StartNewFresh(
                VexLifeConversationNavigationFamily.StartRequestRef(
                    "conversation-start.preview.002",
                ),
            )
                .controlRef,
        )
    }
}

// [VXG RealForever]
