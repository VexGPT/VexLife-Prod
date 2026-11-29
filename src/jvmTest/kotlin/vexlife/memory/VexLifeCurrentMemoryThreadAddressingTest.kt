package vexlife.memory

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationStore
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeCurrentMemoryThreadAddressingTest {
    @Test
    fun customThreadMemoryReadersDoNotObserveLegacyConversationHead() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-memory-thread-addressing-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                "VexLife-Prod",
            )
        val customThread =
            "thread.self-development.memory-preview-a"
        val customChannel =
            "channel.self-development.companion.memory-preview-a"

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "memory-thread-device",
                lineageSuffix = "memory-thread-lineage",
            )

            val legacy =
                DirectConversationStore(
                    productHome,
                )
            legacy.withWriterLease(
                instanceRef =
                    "instance.vexlife.memory-thread-legacy",
            ) {
                val request =
                    beginRequest(
                        turnRef =
                            "turn.vexlife.browser-companion.memory-thread-legacy",
                        requestMessageRef =
                            "message.memory-thread-legacy.human.001",
                        content =
                            "This completed head belongs only to the legacy conversation.",
                        formedAt =
                            Instant.parse(
                                "2026-11-29T18:40:00Z",
                            ),
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.memory-thread-legacy.vex.001",
                        content =
                            "Legacy-only head.",
                        model =
                            "default_model",
                        endpointOrigin =
                            "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.vexlife-prod.memory-thread-legacy",
                        invocationEvidenceRef =
                            "evidence.vexlife-prod.memory-thread-legacy",
                        formedAt =
                            Instant.parse(
                                "2026-11-29T18:40:01Z",
                            ),
                    )
                val context =
                    CanonicalLivedContextFixture.write(
                        productHome = productHome,
                        request = request,
                        response = response,
                        formedAt =
                            Instant.parse(
                                "2026-11-29T18:40:02Z",
                            ),
                    )
                commitCompletedTurn(
                    request = request,
                    response = response,
                    contextSha256 = context.sha256,
                    formedAt =
                        Instant.parse(
                            "2026-11-29T18:40:03Z",
                        ),
                )
            }

            val custom =
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = customThread,
                    channelRef = customChannel,
                )
            custom.withWriterLease(
                instanceRef =
                    "instance.vexlife.memory-thread-custom",
            ) {
                materializeAddress(
                    formedAt =
                        Instant.parse(
                            "2026-11-29T18:41:00Z",
                        ),
                )
            }

            val legacyFrontier =
                VexLifeCurrentMemoryReader
                    .readCurrentMemoryHotPathFrontier(
                        productHome,
                    )
            val customFrontier =
                VexLifeCurrentMemoryReader
                    .readCurrentMemoryHotPathFrontier(
                        productHome = productHome,
                        threadRef = customThread,
                    )

            assertNotNull(
                legacyFrontier.conversationHeadSha256,
            )
            assertEquals(
                customThread,
                customFrontier.threadRef,
            )
            assertNull(
                customFrontier.conversationHeadSha256,
                "custom thread Memory frontier must not inherit the legacy Conversation head",
            )
            assertNull(
                customFrontier.scoreHeadSha256,
            )
            assertNull(
                customFrontier.dailyDreamHeadSha256,
            )

            val customAccepted =
                VexLifeCurrentMemoryReader
                    .readCurrentAcceptedSemanticSnapshot(
                        productHome = productHome,
                        threadRef = customThread,
                    )
            assertEquals(
                customThread,
                customAccepted.threadRef,
            )
            assertNull(
                customAccepted.observedConversationHeadSha256,
            )
            assertEquals(
                emptyList(),
                customAccepted.statements,
            )

            val selected =
                VexLifeCurrentMemoryProviderSelection.read(
                    productHome = productHome,
                    threadRef = customThread,
                )
            assertEquals(
                0,
                selected.estimatedSelectedTokens,
            )
            assertEquals(
                listOf(
                    "NO_COMMITTED_DAILY_MEMORY",
                ),
                selected.dailyContext.reasons,
            )
            assertEquals(
                emptyList(),
                selected.currentAcceptedSemanticBlock.statementRefs,
            )

            val hotPath =
                VexLifeCurrentMemoryHotPath(
                    productHome = productHome,
                    threadRef = customThread,
                )
            val hotSelection =
                hotPath.readSelection()
            assertEquals(
                0,
                hotSelection.estimatedSelectedTokens,
            )
            assertEquals(
                emptyList(),
                hotSelection.currentAcceptedSemanticBlock.statementRefs,
            )
            assertEquals(
                1,
                hotPath
                    .diagnostics()
                    .canonicalRebuildCount,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }
}

// [VXG RealForever]
