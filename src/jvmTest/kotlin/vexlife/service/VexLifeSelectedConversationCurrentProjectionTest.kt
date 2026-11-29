package vexlife.service

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import vexlife.conversation.DirectConversationAddressDirectory
import vexlife.conversation.DirectConversationIdentity
import vexlife.conversation.DirectConversationStore
import vexlife.conversation.VexLifeConversationSelection
import vexlife.conversation.VexLifeConversationSelectionStore
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeSelectedConversationCurrentProjectionTest {
    @Test
    fun selectedConversationNeverFallsBackAcrossAddressFailure() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-selected-conversation-current-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )
        val threadRef =
            "thread.self-development.selected-preview-a"
        val channelRef =
            "channel.self-development.companion.selected-preview-a"

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "selected-conversation-device",
                lineageSuffix = "selected-conversation-lineage",
            )
            val selections =
                VexLifeConversationSelectionStore(
                    productHome,
                )

            val legacy =
                assertIs<VexLifeSelectedConversationCurrentProjection.Current>(
                    VexLifeSelectedConversationCurrentProjection.observe(
                        productHome,
                    ),
                )
            assertEquals(
                VexLifeConversationSelection.LegacyDirect,
                legacy.selection,
            )
            assertEquals(
                DirectConversationAddressDirectory.SourceLegacyIdentity,
                legacy.addressSource,
            )
            assertNull(
                legacy.conversationHeadSha256,
            )
            assertEquals(
                DirectConversationIdentity.ThreadRef,
                legacy.memorySelection.receivingThreadRef,
            )

            DirectConversationStore(
                productHome = productHome,
                threadRef = threadRef,
                channelRef = channelRef,
            )
                .withWriterLease(
                    instanceRef =
                        "instance.vexlife.selected-preview-a",
                ) {
                    materializeAddress(
                        formedAt =
                            Instant.parse(
                                "2026-11-29T20:00:00Z",
                            ),
                    )
                }
            val selected =
                VexLifeConversationSelection.Address(
                    threadRef = threadRef,
                    channelRef = channelRef,
                )
            selections.select(
                selected,
            )
            val custom =
                assertIs<VexLifeSelectedConversationCurrentProjection.Current>(
                    VexLifeSelectedConversationCurrentProjection.observe(
                        productHome,
                    ),
                )
            assertEquals(
                selected,
                custom.selection,
            )
            assertEquals(
                DirectConversationAddressDirectory.SourceMaterializedAddress,
                custom.addressSource,
            )
            assertEquals(
                "2026-11-29T20:00:00Z",
                custom.addressFormedAt,
            )
            assertNull(
                custom.conversationHeadSha256,
            )
            assertEquals(
                threadRef,
                custom.memorySelection.receivingThreadRef,
            )

            val absent =
                VexLifeConversationSelection.Address(
                    threadRef =
                        "thread.self-development.selected-preview-absent",
                    channelRef =
                        "channel.self-development.companion.selected-preview-absent",
                )
            selections.select(
                absent,
            )
            val heldAbsent =
                assertIs<VexLifeSelectedConversationCurrentProjection.Held>(
                    VexLifeSelectedConversationCurrentProjection.observe(
                        productHome,
                    ),
                )
            assertEquals(
                absent,
                heldAbsent.selection,
            )
            assertEquals(
                VexLifeSelectedConversationCurrentProjection.ReasonSelectedSourceAbsent,
                heldAbsent.reason,
            )
            assertNull(
                heldAbsent.observedChannelRef,
            )

            val mismatch =
                VexLifeConversationSelection.Address(
                    threadRef = threadRef,
                    channelRef =
                        "channel.self-development.companion.selected-preview-wrong",
                )
            selections.select(
                mismatch,
            )
            val heldMismatch =
                assertIs<VexLifeSelectedConversationCurrentProjection.Held>(
                    VexLifeSelectedConversationCurrentProjection.observe(
                        productHome,
                    ),
                )
            assertEquals(
                mismatch,
                heldMismatch.selection,
            )
            assertEquals(
                VexLifeSelectedConversationCurrentProjection.ReasonSelectedAddressMismatch,
                heldMismatch.reason,
            )
            assertEquals(
                channelRef,
                heldMismatch.observedChannelRef,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }
}

// [VXG RealForever]
