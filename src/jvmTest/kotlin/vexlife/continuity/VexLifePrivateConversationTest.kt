package vexlife.continuity

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class VexLifePrivateConversationTest {
    @Test
    fun projectedPrivateChangesPublishWithoutTimerRediscovery() {
        val home =
            Files.createTempDirectory(
                "vexlife-private-observation-",
            )
        try {
            var observedChanges =
                0
            val privateConversation =
                VexLifePrivateConversation(
                    productHome = home,
                    onChanged = {
                        observedChanges +=
                            1
                    },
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

            privateConversation.begin()
            assertEquals(
                1,
                observedChanges,
            )
            assertIs<VexLifePrivateModeFamily.Private>(
                privateConversation.state(),
            )

            privateConversation.send(
                content = "hello",
                contextSystemMessage = null,
                completion = completion,
            )
            assertEquals(
                2,
                observedChanges,
                "completed private exchange must publish its new projection immediately",
            )

            privateConversation.proposeNote(
                completion,
            )
            assertEquals(
                3,
                observedChanges,
                "note proposal must publish when the owner changes it",
            )

            privateConversation.declineNote()
            assertEquals(
                4,
                observedChanges,
                "declining the visible proposal must publish the changed projection",
            )
        } finally {
            home.toFile()
                .deleteRecursively()
        }
    }
}

// [VXG RealForever]
