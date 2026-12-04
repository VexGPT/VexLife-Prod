package vexlife.conversation

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.companion.DirectPersonalCompanionExperienceEdge
import vexlife.companion.DirectPersonalCompanionExperienceRef
import vexlife.home.CanonicalVexLifeHomeFixture

@DirectPersonalCompanionExperienceRef(
    DirectPersonalCompanionExperienceEdge.ARCHIVES_SELECT_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.READY_SELECT_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.STOPPED_SELECT_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.READY_START_FRESH_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.STOPPED_START_FRESH_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.FRESH_CONVERSATION_READY,
    DirectPersonalCompanionExperienceEdge.SWITCH_LOADS_READY_CONVERSATION,
    DirectPersonalCompanionExperienceEdge.SWITCH_LOADS_STOPPED_CONVERSATION,
)
class VexLifeConversationNavigationOwnerTest {
    @Test
    fun freshStartIsDeterministicIdempotentAndDoesNotCreateMessageOrMemoryState() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-conversation-navigation-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )

        try {
            val formed =
                CanonicalVexLifeHomeFixture.form(
                    home = productHome,
                    deviceSuffix = "navigation-device",
                    lineageSuffix = "navigation-lineage",
                )
            val initial =
                assertIs<VexLifeConversationNavigationFamily.Current>(
                    VexLifeConversationNavigationOwner.observe(
                        productHome,
                    ),
                )
            assertEquals(
                DirectConversationIdentity.ThreadRef,
                initial.address.threadRef,
            )

            val missing =
                VexLifeConversationNavigationFamily.Address(
                    threadRef =
                        "thread.self-development.navigation-missing",
                    channelRef =
                        "channel.self-development.companion.navigation-missing",
                )
            assertFailsWith<IllegalArgumentException> {
                VexLifeConversationNavigationOwner.realize(
                    productHome = productHome,
                    control =
                        VexLifeConversationNavigationFamily.Select(
                            missing,
                        ),
                )
            }
            assertEquals(
                initial,
                VexLifeConversationNavigationOwner.observe(
                    productHome,
                ),
                "failed Select must leave the prior selection unchanged",
            )

            val request =
                VexLifeConversationNavigationFamily.StartRequestRef(
                    "conversation-start.navigation.001",
                )
            val expected =
                VexLifeConversationNavigationOwner.freshAddress(
                    productHome = productHome,
                    requestRef = request,
                )
            val first =
                VexLifeConversationNavigationOwner.realize(
                    productHome = productHome,
                    control =
                        VexLifeConversationNavigationFamily.StartNewFresh(
                            request,
                        ),
                    formedAt =
                        Instant.parse(
                            "2026-11-29T20:10:00Z",
                        ),
                )
            assertTrue(
                first.sourceMutationPerformed,
            )
            assertTrue(
                first.selectionMutationPerformed,
            )
            val firstCurrent =
                assertIs<VexLifeConversationNavigationFamily.Current>(
                    first.currentState,
                )
            assertEquals(
                expected,
                firstCurrent.address,
            )

            val store =
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = expected.threadRef,
                    channelRef = expected.channelRef,
                )
            assertNull(
                store.current().head,
                "Start New Fresh must not invent a Conversation head",
            )
            assertEquals(
                "2026-11-29T20:10:00Z",
                store
                    .readMaterializedAddress()
                    ?.formedAt,
            )
            assertFalse(
                Files.exists(
                    productHome.resolve(
                        "score/" +
                            formed.manifest.currentCompanionLineageRef +
                            "/" +
                            expected.threadRef,
                    ),
                ),
                "Start New Fresh must not create Score/Memory state",
            )
            assertFalse(
                Files.exists(
                    productHome.resolve(
                        "daily-memory-dream/" +
                            formed.manifest.currentCompanionLineageRef +
                            "/" +
                            expected.threadRef,
                    ),
                ),
                "Start New Fresh must not create Daily Memory state",
            )

            val retry =
                VexLifeConversationNavigationOwner.realize(
                    productHome = productHome,
                    control =
                        VexLifeConversationNavigationFamily.StartNewFresh(
                            request,
                        ),
                    formedAt =
                        Instant.parse(
                            "2026-11-29T20:11:00Z",
                        ),
                )
            assertFalse(
                retry.sourceMutationPerformed,
                "same start request must reuse the existing address",
            )
            assertFalse(
                retry.selectionMutationPerformed,
                "same start request must keep the same selected address",
            )
            assertEquals(
                expected,
                assertIs<VexLifeConversationNavigationFamily.Current>(
                    retry.currentState,
                )
                    .address,
            )
            assertEquals(
                "2026-11-29T20:10:00Z",
                store
                    .readMaterializedAddress()
                    ?.formedAt,
                "retry must preserve the first address formation time",
            )

            val secondRequest =
                VexLifeConversationNavigationFamily.StartRequestRef(
                    "conversation-start.navigation.002",
                )
            val second =
                VexLifeConversationNavigationOwner.realize(
                    productHome = productHome,
                    control =
                        VexLifeConversationNavigationFamily.StartNewFresh(
                            secondRequest,
                        ),
                    formedAt =
                        Instant.parse(
                            "2026-11-29T20:12:00Z",
                        ),
                )
            val secondAddress =
                assertIs<VexLifeConversationNavigationFamily.Current>(
                    second.currentState,
                )
                    .address
            assertTrue(
                secondAddress !=
                    expected,
            )

            val backToLegacy =
                VexLifeConversationNavigationOwner.realize(
                    productHome = productHome,
                    control =
                        VexLifeConversationNavigationFamily.Select(
                            VexLifeConversationNavigationFamily.Address(
                                threadRef =
                                    DirectConversationIdentity.ThreadRef,
                                channelRef =
                                    DirectConversationIdentity.ChannelRef,
                            ),
                        ),
                )
            assertEquals(
                DirectConversationIdentity.ThreadRef,
                assertIs<VexLifeConversationNavigationFamily.Current>(
                    backToLegacy.currentState,
                )
                    .address
                    .threadRef,
            )
            assertFalse(
                backToLegacy.sourceMutationPerformed,
            )
            assertTrue(
                backToLegacy.selectionMutationPerformed,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun existingThreadWithWrongChannelCannotBeSelected() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-conversation-navigation-mismatch-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )
        val threadRef =
            "thread.self-development.navigation-existing"
        val channelRef =
            "channel.self-development.companion.navigation-existing"

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "navigation-mismatch-device",
                lineageSuffix = "navigation-mismatch-lineage",
            )
            DirectConversationStore(
                productHome = productHome,
                threadRef = threadRef,
                channelRef = channelRef,
            )
                .withWriterLease(
                    instanceRef =
                        "instance.vexlife.navigation-existing",
                ) {
                    materializeAddress(
                        formedAt =
                            Instant.parse(
                                "2026-11-29T20:20:00Z",
                            ),
                    )
                }

            assertFailsWith<IllegalArgumentException> {
                VexLifeConversationNavigationOwner.realize(
                    productHome = productHome,
                    control =
                        VexLifeConversationNavigationFamily.Select(
                            VexLifeConversationNavigationFamily.Address(
                                threadRef = threadRef,
                                channelRef =
                                    "channel.self-development.companion.navigation-wrong",
                            ),
                        ),
                )
            }
            assertEquals(
                DirectConversationIdentity.ThreadRef,
                assertIs<VexLifeConversationNavigationFamily.Current>(
                    VexLifeConversationNavigationOwner.observe(
                        productHome,
                    ),
                )
                    .address
                    .threadRef,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }
}

// [VXG RealForever]
