package vexlife.conversation

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeConversationTitleStoreTest {
    @Test
    fun titleLivesInsideConversationRootAndClearRestoresFallbackState() {
        val parent =
            Files.createTempDirectory(
                "vexlife-conversation-title-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                "VexLife-Prod",
            )
        try {
            val fixture =
                CanonicalVexLifeHomeFixture.form(
                    home = home,
                    deviceSuffix = "title-test",
                    lineageSuffix = "title-test",
                )
            val address =
                (
                    VexLifeConversationNavigationOwner.realize(
                        productHome = home,
                        control =
                            VexLifeConversationNavigationFamily.StartNewFresh(
                                VexLifeConversationNavigationFamily.StartRequestRef(
                                    "request.title-test.001",
                                ),
                            ),
                        formedAt =
                            Instant.parse(
                                "2026-11-30T20:00:00Z",
                            ),
                    )
                        .currentState as
                        VexLifeConversationNavigationFamily.Current
                    )
                    .address
            val titleAddress =
                VexLifeConversationTitleFamily.Address(
                    threadRef = address.threadRef,
                    channelRef = address.channelRef,
                )
            val store =
                VexLifeConversationTitleStore(
                    home,
                )

            assertNull(
                store.read(
                    titleAddress,
                )
                    .titleOrNull,
            )

            val renamed =
                store.realize(
                    VexLifeConversationTitleFamily.Rename(
                        address = titleAddress,
                        title =
                            VexLifeConversationTitleFamily.Title(
                                "Weekend planning",
                            ),
                    ),
                    changedAt =
                        Instant.parse(
                            "2026-11-30T20:01:00Z",
                        ),
                )
            assertEquals(
                "Weekend planning",
                renamed.titleOrNull,
            )
            val titlePath =
                home.resolve(
                    "conversations/" +
                        fixture.manifest.currentCompanionLineageRef +
                        "/" +
                        address.threadRef +
                        "/" +
                        VexLifeConversationTitleStore.TitleFilename,
                )
            assertTrue(
                Files.isRegularFile(
                    titlePath,
                ),
                "title custody must live inside the canonical Conversation root",
            )

            val cleared =
                store.realize(
                    VexLifeConversationTitleFamily.Clear(
                        titleAddress,
                    ),
                    changedAt =
                        Instant.parse(
                            "2026-11-30T20:02:00Z",
                        ),
                )
            assertNull(
                cleared.titleOrNull,
            )
            assertFalse(
                Files.exists(
                    titlePath,
                ),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }
}

// [VXG RealForever]
