package vexlife.conversation

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeConversationSelectionStoreTest {
    @Test
    fun selectionDefaultsToLegacyAndCustomChoiceDoesNotCreateConversationSource() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-conversation-selection-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            val formed =
                CanonicalVexLifeHomeFixture.form(
                    home = productHome,
                    deviceSuffix = "selection-device",
                    lineageSuffix = "selection-lineage",
                )
            val store =
                VexLifeConversationSelectionStore(
                    productHome,
                )

            assertEquals(
                VexLifeConversationSelection.LegacyDirect,
                store.read(),
            )
            assertFalse(
                Files.exists(
                    store.path(),
                ),
                "default selection should not require a persisted override",
            )

            val selected =
                VexLifeConversationSelection.Address(
                    threadRef =
                        "thread.self-development.selection-preview-a",
                    channelRef =
                        "channel.self-development.companion.selection-preview-a",
                )
            assertEquals(
                selected,
                store.select(
                    selected,
                ),
            )
            assertNotNull(
                store.readPersistedOrNull(),
            )
            assertEquals(
                selected,
                VexLifeConversationSelectionStore(
                    productHome,
                )
                    .read(),
                "selection must survive a fresh Store instance",
            )

            assertFalse(
                Files.exists(
                    productHome.resolve(
                        "conversations/" +
                            formed.manifest.currentCompanionLineageRef +
                            "/" +
                            selected.threadRef,
                    ),
                ),
                "selecting an address must not create canonical Conversation source",
            )

            assertEquals(
                VexLifeConversationSelection.LegacyDirect,
                store.restoreLegacyDirect(),
            )
            assertEquals(
                VexLifeConversationSelection.LegacyDirect,
                store.read(),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }
}

// [VXG RealForever]
