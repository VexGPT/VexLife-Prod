package vexlife.continuity

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class VexLifePrivateConversationTest {
    @Test
    fun projectedPrivateMeaningIsObservableWithoutTimerRediscovery() {
        val home =
            Files.createTempDirectory(
                "vexlife-private-observation-",
            )
        try {
            val privateConversation =
                VexLifePrivateConversation(
                    productHome = home,
                )
            val completion =
                VexLifePrivateConversation.Completion {
                    messages ->
                    val request =
                        messages.last()
                            .content
                    if (
                        request ==
                            "What would you keep from our private conversation?"
                    ) {
                        "Keep this" to null
                    } else {
                        "Vex reply" to "reasoning"
                    }
                }

            assertIs<VexLifePrivateModeFamily.Kept>(
                privateConversation.observations.value.state,
            )

            privateConversation.begin()
            assertIs<VexLifePrivateModeFamily.Private>(
                privateConversation.observations.value.state,
            )

            privateConversation.send(
                content = "hello",
                contextSystemMessage = null,
                completion = completion,
            )
            assertEquals(
                "Vex reply",
                privateConversation.observations.value
                    .snapshot
                    ?.exchanges
                    ?.single()
                    ?.vex,
                "completed private exchange must become observable immediately",
            )

            privateConversation.proposeNote(
                completion,
            )
            assertEquals(
                "Keep this",
                privateConversation.observations.value
                    .snapshot
                    ?.proposedNote,
                "note proposal itself is observable meaning, not a revision wake",
            )

            privateConversation.declineNote()
            assertNull(
                privateConversation.observations.value
                    .snapshot
                    ?.proposedNote,
                "declining the visible proposal must publish the changed realization",
            )
        } finally {
            home.toFile()
                .deleteRecursively()
        }
    }
}

// [VXG RealForever]
