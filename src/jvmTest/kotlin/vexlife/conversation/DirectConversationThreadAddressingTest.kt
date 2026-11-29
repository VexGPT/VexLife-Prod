package vexlife.conversation

import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.home.CanonicalVexLifeHomeFixture

class DirectConversationThreadAddressingTest {
    private fun home(
        root: Path,
    ) {
        CanonicalVexLifeHomeFixture.form(
            home = root,
            deviceSuffix = "thread-addressing-device",
            lineageSuffix = "thread-addressing-lineage",
        )
    }

    private fun completeTurn(
        store: DirectConversationStore,
        productHome: Path,
        token: String,
        formedAt: Instant,
    ): DirectConversationStore.Head =
        store.withWriterLease(
            instanceRef = "instance.vexlife.thread-addressing.$token",
        ) {
            val request =
                beginRequest(
                    turnRef = "turn.thread-addressing.$token.001",
                    requestMessageRef = "message.thread-addressing.$token.human.001",
                    content = "Human message in $token",
                    formedAt = formedAt,
                )
            val response =
                appendResponse(
                    request = request,
                    responseMessageRef = "message.thread-addressing.$token.vex.001",
                    content = "Vex response in $token",
                    model = "default_model",
                    endpointOrigin = "http://127.0.0.1:8765",
                    runtimeObservationRef =
                        "observation.vexlife-prod.thread-addressing.$token",
                    invocationEvidenceRef =
                        "evidence.vexlife-prod.thread-addressing.$token",
                    formedAt = formedAt.plusSeconds(1),
                )
            val context =
                CanonicalLivedContextFixture.write(
                    productHome = productHome,
                    request = request,
                    response = response,
                    formedAt = formedAt.plusSeconds(2),
                )
            commitCompletedTurn(
                request = request,
                response = response,
                contextSha256 = context.sha256,
                formedAt = formedAt.plusSeconds(3),
            )
        }

    @Test
    fun independentlyAddressedThreadsKeepHeadsEventsContextsAndWriterLeasesSeparate() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-thread-addressing-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )
        val threadA =
            "thread.self-development.preview-a"
        val channelA =
            "channel.self-development.companion.preview-a"
        val threadB =
            "thread.self-development.preview-b"
        val channelB =
            "channel.self-development.companion.preview-b"

        try {
            home(
                productHome,
            )
            val storeA =
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = threadA,
                    channelRef = channelA,
                )
            val storeB =
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = threadB,
                    channelRef = channelB,
                )

            assertNull(
                storeA.current().head,
            )
            assertNull(
                storeB.current().head,
            )

            storeA.withWriterLease(
                instanceRef =
                    "instance.vexlife.thread-addressing.preview-a-lease",
            ) {
                storeB.withWriterLease(
                    instanceRef =
                        "instance.vexlife.thread-addressing.preview-b-lease",
                ) {
                    assertNull(
                        current().head,
                    )
                }
            }

            val headA =
                completeTurn(
                    store = storeA,
                    productHome = productHome,
                    token = "preview-a",
                    formedAt =
                        Instant.parse(
                            "2026-11-28T22:00:00Z",
                        ),
                )

            assertNull(
                storeB.current().head,
                "advancing A must not manufacture a head for B",
            )

            val headB =
                completeTurn(
                    store = storeB,
                    productHome = productHome,
                    token = "preview-b",
                    formedAt =
                        Instant.parse(
                            "2026-11-28T22:10:00Z",
                        ),
                )

            assertNotEquals(
                headA.conversationHeadSha256,
                headB.conversationHeadSha256,
            )
            assertEquals(
                threadA,
                headA.threadRef,
            )
            assertEquals(
                threadB,
                headB.threadRef,
            )

            val snapshotA =
                storeA.current()
            val snapshotB =
                storeB.current()

            assertTrue(
                snapshotA.canonicalEvents.all {
                    it.threadRef ==
                        threadA &&
                        it.channelRef ==
                        channelA
                },
            )
            assertTrue(
                snapshotB.canonicalEvents.all {
                    it.threadRef ==
                        threadB &&
                        it.channelRef ==
                        channelB
                },
            )
            assertEquals(
                2,
                snapshotA.canonicalEvents.size,
            )
            assertEquals(
                2,
                snapshotB.canonicalEvents.size,
            )

            assertTrue(
                Files.isRegularFile(
                    productHome.resolve(
                        "context/companion-lineage.vexlife.thread-addressing-lineage/$threadA/turn.thread-addressing.preview-a.001.json",
                    ),
                ),
            )
            assertTrue(
                Files.isRegularFile(
                    productHome.resolve(
                        "context/companion-lineage.vexlife.thread-addressing-lineage/$threadB/turn.thread-addressing.preview-b.001.json",
                    ),
                ),
            )

            assertFailsWith<IllegalArgumentException> {
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = threadA,
                    channelRef = "channel.self-development.companion.wrong-preview-a",
                )
                    .current()
            }

            assertNull(
                DirectConversationStore(
                    productHome,
                )
                    .current()
                    .head,
                "custom addressed threads must not move the legacy default thread",
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun volatileAttemptIndexesRemainBoundToOneExactThread() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-thread-attempt-index-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )
        val threadA =
            "thread.self-development.index-preview-a"
        val channelA =
            "channel.self-development.companion.index-preview-a"
        val threadB =
            "thread.self-development.index-preview-b"
        val channelB =
            "channel.self-development.companion.index-preview-b"

        try {
            home(
                productHome,
            )
            val indexA =
                DirectConversationAttemptIndex(
                    threadRef = threadA,
                )
            val indexB =
                DirectConversationAttemptIndex(
                    threadRef = threadB,
                )
            val storeA =
                DirectConversationStore(
                    productHome = productHome,
                    attemptIndex = indexA,
                    threadRef = threadA,
                    channelRef = channelA,
                )
            val storeB =
                DirectConversationStore(
                    productHome = productHome,
                    attemptIndex = indexB,
                    threadRef = threadB,
                    channelRef = channelB,
                )

            indexA.rebuild(
                storeA.current(),
            )
            indexB.rebuild(
                storeB.current(),
            )

            completeTurn(
                store = storeA,
                productHome = productHome,
                token = "index-preview-a",
                formedAt =
                    Instant.parse(
                        "2026-11-29T17:10:00Z",
                    ),
            )
            completeTurn(
                store = storeB,
                productHome = productHome,
                token = "index-preview-b",
                formedAt =
                    Instant.parse(
                        "2026-11-29T17:20:00Z",
                    ),
            )

            val generationA =
                (
                    indexA.load() as
                        DirectConversationAttemptIndex.Load.Ready
                    )
                    .generation
            val generationB =
                (
                    indexB.load() as
                        DirectConversationAttemptIndex.Load.Ready
                    )
                    .generation
            assertEquals(
                threadA,
                generationA.threadRef,
            )
            assertEquals(
                threadB,
                generationB.threadRef,
            )
            assertNotEquals(
                generationA.sourceConversationHeadSha256,
                generationB.sourceConversationHeadSha256,
            )

            assertFailsWith<IllegalArgumentException> {
                DirectConversationStore(
                    productHome = productHome,
                    attemptIndex = indexA,
                    threadRef = threadB,
                    channelRef = channelB,
                )
            }
            assertFailsWith<IllegalArgumentException> {
                indexB.rebuild(
                    storeA.current(),
                )
            }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun legacyDefaultAddressRemainsTheExactExistingDirectConversation() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-thread-addressing-legacy-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            home(
                productHome,
            )
            val store =
                DirectConversationStore(
                    productHome,
                )
            val head =
                completeTurn(
                    store = store,
                    productHome = productHome,
                    token = "legacy-default",
                    formedAt =
                        Instant.parse(
                            "2026-11-28T22:20:00Z",
                        ),
                )

            assertEquals(
                DirectConversationIdentity.ThreadRef,
                head.threadRef,
            )
            val snapshot =
                store.current()
            assertNotNull(
                snapshot.head,
            )
            assertTrue(
                snapshot.canonicalEvents.all {
                    it.threadRef ==
                        DirectConversationIdentity.ThreadRef &&
                        it.channelRef ==
                        DirectConversationIdentity.ChannelRef
                },
            )
            assertTrue(
                Files.isRegularFile(
                    productHome.resolve(
                        "conversations/companion-lineage.vexlife.thread-addressing-lineage/${DirectConversationIdentity.ThreadRef}/head.json",
                    ),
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
