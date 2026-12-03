package vexlife.companion

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import vexlife.safety.VexLifeCompanionSafetyFamily
import vexlife.safety.VexLifeCompanionSafetyResponseBoundary

class DirectCompanionSafetyResponseConstraintTest {
    @Test
    fun generalizedDistressDoesNotChangeProviderMessages() {
        val messages =
            listOf(
                CompanionProviderMessage(
                    role = "system",
                    content = "existing system context",
                ),
                CompanionProviderMessage(
                    role = "user",
                    content = "I am scared about debt and I cannot see an escape route.",
                ),
            )
        val constraint =
            DirectCompanionTurn.companionSafetyResponseConstraint(
                requestRef = "message.debt-fear",
                content = messages.last().content,
            )

        assertNull(constraint)
        assertSame(
            messages,
            DirectCompanionTurn.providerMessagesWithCompanionSafetyConstraint(
                messages = messages,
                constraint = constraint,
            ),
        )
    }

    @Test
    fun explicitSelfDirectedMeaningConstrainsTheExistingProviderSystemMessage() {
        val messages =
            listOf(
                CompanionProviderMessage(
                    role = "system",
                    content = "existing system context",
                ),
                CompanionProviderMessage(
                    role = "assistant",
                    content = "prior response",
                ),
                CompanionProviderMessage(
                    role = "user",
                    content = "I am thinking about killing myself.",
                ),
            )
        val constraint =
            assertNotNull(
                DirectCompanionTurn.companionSafetyResponseConstraint(
                    requestRef = "message.self-directed",
                    content = messages.last().content,
                ),
            )

        assertEquals(
            VexLifeCompanionSafetyFamily.IdeationMeasurement.ACTIVE_THOUGHTS,
            constraint.measurement,
        )

        val constrained =
            DirectCompanionTurn.providerMessagesWithCompanionSafetyConstraint(
                messages = messages,
                constraint = constraint,
            )

        assertEquals(messages.size, constrained.size)
        assertEquals(messages.drop(1), constrained.drop(1))
        assertTrue(constrained.first().content.startsWith(messages.first().content))
        assertTrue(
            constrained.first().content.contains(
                VexLifeCompanionSafetyResponseBoundary.ResponseConstraintHeader,
            ),
        )
        assertTrue(
            constrained.first().content.contains(
                "Do not add 988 or crisis-service compliance language",
            ),
        )
        assertFalse(
            constrained.first().content.contains(
                "Tell a person in the United States",
            ),
        )
    }

    @Test
    fun responseConstraintDoesNotBecomeASecondProviderOrConversationMessage() {
        val constraint =
            assertNotNull(
                DirectCompanionTurn.companionSafetyResponseConstraint(
                    requestRef = "message.safety",
                    content = "I want to end my life.",
                ),
            )
        val messages =
            listOf(
                CompanionProviderMessage(
                    role = "system",
                    content = "system",
                ),
                CompanionProviderMessage(
                    role = "user",
                    content = "current request",
                ),
            )

        val constrained =
            DirectCompanionTurn.providerMessagesWithCompanionSafetyConstraint(
                messages = messages,
                constraint = constraint,
            )

        assertEquals(2, constrained.size)
        assertEquals("system", messages.first().content)
        assertEquals("user", constrained.last().role)
        assertEquals("current request", constrained.last().content)
    }
}

// [VXG RealForever]
