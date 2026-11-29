package vexlife.conversation

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.home.CanonicalVexLifeHomeFixture

class DirectConversationAddressDirectoryTest {
    @Test
    fun emptyCustomThreadIsDurablyAddressableBeforeAnyMessage() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-direct-conversation-address-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )
        val threadRef =
            "thread.self-development.empty-preview-a"
        val channelRef =
            "channel.self-development.companion.empty-preview-a"

        try {
            val formed =
                CanonicalVexLifeHomeFixture.form(
                    home = productHome,
                    deviceSuffix = "address-device",
                    lineageSuffix = "address-lineage",
                )
            val legacy =
                assertNotNull(
                    DirectConversationAddressDirectory.resolve(
                        productHome = productHome,
                        threadRef =
                            DirectConversationIdentity.ThreadRef,
                    ),
                )
            assertEquals(
                DirectConversationIdentity.ChannelRef,
                legacy.channelRef,
            )
            assertEquals(
                DirectConversationAddressDirectory.SourceLegacyIdentity,
                legacy.source,
            )

            val store =
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = threadRef,
                    channelRef = channelRef,
                )
            assertNull(
                store.readMaterializedAddress(),
            )
            val address =
                store.withWriterLease(
                    instanceRef =
                        "instance.vexlife.address-preview-a",
                ) {
                    materializeAddress(
                        formedAt =
                            Instant.parse(
                                "2026-11-29T18:00:00Z",
                            ),
                    )
                }

            assertEquals(
                threadRef,
                address.threadRef,
            )
            assertEquals(
                channelRef,
                address.channelRef,
            )
            assertEquals(
                "2026-11-29T18:00:00Z",
                address.formedAt,
            )
            assertTrue(
                Files.isRegularFile(
                    productHome.resolve(
                        "conversations/" +
                            formed.manifest.currentCompanionLineageRef +
                            "/" +
                            threadRef +
                            "/address.json",
                    ),
                ),
            )
            assertFalse(
                Files.exists(
                    productHome.resolve(
                        "conversations/" +
                            formed.manifest.currentCompanionLineageRef +
                            "/" +
                            threadRef +
                            "/head.json",
                    ),
                ),
                "materializing a thread address must not invent a Conversation head",
            )

            assertFailsWith<IllegalArgumentException> {
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = threadRef,
                    channelRef =
                        "channel.self-development.companion.wrong-empty-preview-a",
                )
                    .current()
            }

            val reopened =
                assertNotNull(
                    DirectConversationAddressDirectory.resolve(
                        productHome = productHome,
                        threadRef = threadRef,
                    ),
                )
            assertEquals(
                channelRef,
                reopened.channelRef,
            )
            assertEquals(
                DirectConversationAddressDirectory.SourceMaterializedAddress,
                reopened.source,
            )
            assertEquals(
                "2026-11-29T18:00:00Z",
                reopened.formedAt,
            )

            val listed =
                DirectConversationAddressDirectory.list(
                    productHome,
                )
            assertEquals(
                setOf(
                    DirectConversationIdentity.ThreadRef,
                    threadRef,
                ),
                listed
                    .map(
                        DirectConversationAddressDirectory.Binding::threadRef,
                    )
                    .toSet(),
            )

            val later =
                store.withWriterLease(
                    instanceRef =
                        "instance.vexlife.address-preview-a-later",
                ) {
                    materializeAddress(
                        formedAt =
                            Instant.parse(
                                "2026-11-29T19:00:00Z",
                            ),
                    )
                }
            assertEquals(
                address,
                later,
                "later address materialization must preserve the first formation coordinate",
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun requestFormationAutomaticallyMaterializesCustomAddressOnce() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-direct-conversation-address-request-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )
        val threadRef =
            "thread.self-development.auto-address-preview"
        val channelRef =
            "channel.self-development.companion.auto-address-preview"

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "auto-address-device",
                lineageSuffix = "auto-address-lineage",
            )
            val store =
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = threadRef,
                    channelRef = channelRef,
                )
            val firstAddress =
                store.withWriterLease(
                    instanceRef =
                        "instance.vexlife.auto-address-preview",
                ) {
                    beginRequest(
                        turnRef =
                            "turn.vexlife.browser-companion.auto-address-preview",
                        requestMessageRef =
                            "message.auto-address-preview.human.001",
                        content =
                            "Materialize the custom address before this request.",
                        formedAt =
                            Instant.parse(
                                "2026-11-29T18:30:00Z",
                            ),
                    )
                    assertNotNull(
                        store.readMaterializedAddress(),
                    )
                }
            assertEquals(
                threadRef,
                firstAddress.threadRef,
            )

            val resolved =
                assertNotNull(
                    DirectConversationAddressDirectory.resolve(
                        productHome = productHome,
                        threadRef = threadRef,
                    ),
                )
            assertEquals(
                channelRef,
                resolved.channelRef,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }
}

// [VXG RealForever]
