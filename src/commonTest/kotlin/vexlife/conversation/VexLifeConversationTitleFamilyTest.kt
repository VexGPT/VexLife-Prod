package vexlife.conversation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VexLifeConversationTitleFamilyTest {
    private val address =
        VexLifeConversationTitleFamily.Address(
            threadRef = "thread.self-development.title-test",
            channelRef = "channel.self-development.title-test",
        )

    @Test
    fun renameAndClearOwnOnlyOptionalHumanTitleMeaning() {
        val title =
            VexLifeConversationTitleFamily.Title(
                "Weekend planning",
            )
        val rename =
            VexLifeConversationTitleFamily.resolve(
                currentState =
                    VexLifeConversationTitleFamily.Untitled(
                        address,
                    ),
                control =
                    VexLifeConversationTitleFamily.Rename(
                        address = address,
                        title = title,
                    ),
            )
        assertEquals(
            title,
            (rename?.effect as VexLifeConversationTitleFamily.Effect.Persist)
                .titleOrNull,
        )

        val unchanged =
            VexLifeConversationTitleFamily.resolve(
                currentState =
                    VexLifeConversationTitleFamily.Titled(
                        address = address,
                        title = title,
                    ),
                control =
                    VexLifeConversationTitleFamily.Rename(
                        address = address,
                        title = title,
                    ),
            )
        assertNull(
            unchanged,
        )

        val clear =
            VexLifeConversationTitleFamily.resolve(
                currentState =
                    VexLifeConversationTitleFamily.Titled(
                        address = address,
                        title = title,
                    ),
                control =
                    VexLifeConversationTitleFamily.Clear(
                        address,
                    ),
            )
        assertNull(
            (clear?.effect as VexLifeConversationTitleFamily.Effect.Persist)
                .titleOrNull,
        )
    }
}

// [VXG RealForever]
