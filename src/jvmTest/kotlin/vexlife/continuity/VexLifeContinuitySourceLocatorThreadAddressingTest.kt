package vexlife.continuity

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import vexlife.conversation.DirectConversationStore
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeContinuitySourceLocatorThreadAddressingTest {
    @Test
    fun emptyGenerationFromOneThreadCannotBecomeAuthoritativeMissForAnother() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-locator-thread-addressing-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )
        val threadA =
            "thread.self-development.locator-preview-a"
        val channelA =
            "channel.self-development.companion.locator-preview-a"
        val threadB =
            "thread.self-development.locator-preview-b"
        val channelB =
            "channel.self-development.companion.locator-preview-b"

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "locator-thread-device",
                lineageSuffix = "locator-thread-lineage",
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
            val backend =
                VexLifeContinuitySourceLocator.InMemoryBackend(
                    secret =
                        ByteArray(
                            32,
                        ) {
                            7
                        },
                    fingerprintBindingRef =
                        "fingerprint.thread-addressing.preview",
                )

            storeA.withWriterLease(
                instanceRef =
                    "instance.vexlife.locator-thread-addressing.preview-a",
            ) {
                VexLifeContinuitySourceLocator.rebuild(
                    conversationOwner = this,
                    backend = backend,
                )
            }

            val generation =
                assertIs<VexLifeContinuitySourceLocator.BackendLoad.Ready>(
                    backend.load(),
                )
                    .generation
            assertEquals(
                threadA,
                generation.threadRef,
            )
            assertEquals(
                null,
                generation.sourceConversationHeadSha256,
            )

            storeA.withWriterLease(
                instanceRef =
                    "instance.vexlife.locator-thread-addressing.preview-a-read",
            ) {
                assertIs<VexLifeContinuitySourceLocator.LocateOutcome.CurrentMiss>(
                    VexLifeContinuitySourceLocator.locate(
                        conversationOwner = this,
                        queryTerms =
                            listOf(
                                "memory",
                            ),
                        speakerScope =
                            VexLifeContinuitySourceLocator.SpeakerScope.ANY,
                        backend = backend,
                    ),
                )
            }

            storeB.withWriterLease(
                instanceRef =
                    "instance.vexlife.locator-thread-addressing.preview-b-read",
            ) {
                val crossThread =
                    assertIs<VexLifeContinuitySourceLocator.LocateOutcome.FallbackRequired>(
                        VexLifeContinuitySourceLocator.locate(
                            conversationOwner = this,
                            queryTerms =
                                listOf(
                                    "memory",
                                ),
                            speakerScope =
                                VexLifeContinuitySourceLocator.SpeakerScope.ANY,
                            backend = backend,
                        ),
                    )
                assertEquals(
                    VexLifeContinuitySourceLocator.FallbackReason.SOURCE_COORDINATE_MISMATCH,
                    crossThread.reason,
                )
                assertEquals(
                    null,
                    crossThread.currentConversationHeadSha256,
                )
                assertEquals(
                    null,
                    crossThread.generationConversationHeadSha256,
                )
            }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }
}

// [VXG RealForever]
