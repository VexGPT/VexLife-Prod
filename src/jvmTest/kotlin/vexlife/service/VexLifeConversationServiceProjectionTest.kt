package vexlife.service

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import vexlife.artifact.VexLifeLocalArtifact
import vexlife.artifact.VexLifeLocalArtifactStore
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationStore
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeConversationServiceProjectionTest {
    @Test
    fun conversationWindowContractRejectsPartialReorderedOrMismatchedSource() {
        fun message(
            role: String,
            turnRef: String,
            sequence: Long,
            suffix: String,
        ): VexLifeProdServiceContract.ConversationMessage =
            VexLifeProdServiceContract.ConversationMessage(
                eventRef =
                    "event.vexlife." +
                        suffix,
                eventSha256 =
                    (
                        if (
                            sequence %
                            2L ==
                            0L
                        ) {
                            "a"
                        } else {
                            "b"
                        }
                    )
                        .repeat(
                            64,
                        ),
                messageRef =
                    "message.vexlife." +
                        suffix,
                turnRef =
                    turnRef,
                role =
                    role,
                content =
                    suffix,
                sequence =
                    sequence,
                formedAt =
                    "2026-12-01T04:00:00Z",
                model =
                    if (
                        role ==
                            "vex"
                    ) {
                        "default_model"
                    } else {
                        null
                    },
            )

        val human =
            message(
                role = "human",
                turnRef = "turn.window.contract.001",
                sequence = 0,
                suffix = "request.window.contract.001",
            )
        val vex =
            message(
                role = "vex",
                turnRef = "turn.window.contract.001",
                sequence = 1,
                suffix = "response.window.contract.001",
            )
        val coordinate =
            VexLifeProdServiceContract.ConversationCompletedTurnCoordinateProjection(
                conversationHeadSha256 =
                    "c".repeat(
                        64,
                    ),
                turnRef =
                    "turn.window.contract.001",
                responseSequence =
                    1,
            )

        fun projection(
            messages: List<VexLifeProdServiceContract.ConversationMessage>,
            oldest: VexLifeProdServiceContract.ConversationCompletedTurnCoordinateProjection? =
                coordinate,
            newest: VexLifeProdServiceContract.ConversationCompletedTurnCoordinateProjection? =
                coordinate,
        ): VexLifeProdServiceContract.ConversationWindowProjection =
            VexLifeProdServiceContract.ConversationWindowProjection(
                schemaVersion =
                    VexLifeProdServiceContract.ConversationWindowProjectionSchema,
                projectRef =
                    "project.vexlife",
                threadRef =
                    "thread.window.contract",
                channelRef =
                    "channel.window.contract",
                currentConversationHeadSha256 =
                    "d".repeat(
                        64,
                    ),
                messages =
                    messages,
                oldestReturned =
                    oldest,
                newestReturned =
                    newest,
                hasOlder =
                    false,
                exactEventFileReadCount =
                    messages.size,
                exactHeadFileReadCount =
                    messages.size /
                        2,
                exactContextFileReadCount =
                    messages.size /
                        2,
                wholeHistoryEventEnumerationPerformed =
                    false,
                effectsPerformed =
                    false,
            )

        projection(
            listOf(
                human,
                vex,
            ),
        )

        assertFailsWith<IllegalArgumentException> {
            projection(
                listOf(
                    human,
                ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            projection(
                listOf(
                    vex,
                    human,
                ),
            )
        }

        val gapHuman =
            message(
                role = "human",
                turnRef = "turn.window.contract.002",
                sequence = 3,
                suffix = "request.window.contract.002",
            )
        val gapVex =
            message(
                role = "vex",
                turnRef = "turn.window.contract.002",
                sequence = 4,
                suffix = "response.window.contract.002",
            )
        assertFailsWith<IllegalArgumentException> {
            projection(
                messages =
                    listOf(
                        human,
                        vex,
                        gapHuman,
                        gapVex,
                    ),
                newest =
                    coordinate.copy(
                        turnRef = "turn.window.contract.002",
                        responseSequence = 4,
                    ),
            )
        }
        assertFailsWith<IllegalArgumentException> {
            projection(
                messages =
                    listOf(
                        human,
                        vex,
                    ),
                newest =
                    coordinate.copy(
                        responseSequence =
                            3,
                    ),
            )
        }
    }

    @Test
    fun boundedWindowProjectsExactNewestAndOlderConversationSource() {
        val parent =
            Files.createTempDirectory(
                "vexlife-conversation-window-projection-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "conversation-window-projection",
                lineageSuffix = "conversation-window-projection",
            )
            val store =
                DirectConversationStore(
                    home,
                )
            store.withWriterLease {
                for (
                    ordinal in
                    1..3
                ) {
                    val base =
                        Instant.parse(
                            "2026-12-01T02:00:00Z",
                        )
                            .plusSeconds(
                                ordinal.toLong() *
                                    4,
                            )
                    val request =
                        beginRequest(
                            turnRef =
                                "turn.conversation-window-projection." +
                                    ordinal,
                            requestMessageRef =
                                "message.conversation-window-projection.human." +
                                    ordinal,
                            content =
                                "Human " +
                                    ordinal,
                            formedAt =
                                base,
                        )
                    val response =
                        appendResponse(
                            request = request,
                            responseMessageRef =
                                "message.conversation-window-projection.vex." +
                                    ordinal,
                            content =
                                "Vex " +
                                    ordinal,
                            model = "default_model",
                            endpointOrigin = "http://127.0.0.1:8765",
                            runtimeObservationRef =
                                "observation.vexlife-prod.model-runtime.conversation-window-projection." +
                                    ordinal,
                            invocationEvidenceRef =
                                "evidence.vexlife-prod.model-runtime-invocation.conversation-window-projection." +
                                    ordinal,
                            formedAt =
                                base.plusSeconds(
                                    1,
                                ),
                        )
                    val context =
                        CanonicalLivedContextFixture.write(
                            productHome = home,
                            request = request,
                            response = response,
                            formedAt =
                                base.plusSeconds(
                                    2,
                                ),
                        )
                    commitCompletedTurn(
                        request = request,
                        response = response,
                        contextSha256 =
                            context.sha256,
                        formedAt =
                            base.plusSeconds(
                                3,
                            ),
                    )
                }
            }

            val newest =
                VexLifeConversationServiceProjection.observeWindow(
                    productHome = home,
                    maxCompletedTurns = 2,
                )
            assertEquals(
                VexLifeProdServiceContract.ConversationWindowProjectionSchema,
                newest.schemaVersion,
            )
            assertEquals(
                listOf(
                    "Human 2",
                    "Vex 2",
                    "Human 3",
                    "Vex 3",
                ),
                newest.messages.map {
                    it.content
                },
            )
            assertTrue(
                newest.hasOlder,
            )
            assertEquals(
                4,
                newest.exactEventFileReadCount,
            )
            assertEquals(
                2,
                newest.exactHeadFileReadCount,
            )
            assertEquals(
                2,
                newest.exactContextFileReadCount,
            )
            assertTrue(
                !newest.wholeHistoryEventEnumerationPerformed,
            )
            val boundary =
                requireNotNull(
                    newest.oldestReturned,
                )
            assertEquals(
                "turn.conversation-window-projection.2",
                boundary.turnRef,
            )

            val older =
                VexLifeConversationServiceProjection.observeWindow(
                    productHome = home,
                    maxCompletedTurns = 2,
                    before =
                        DirectConversationStore.CompletedTurnCoordinate(
                            conversationHeadSha256 =
                                boundary.conversationHeadSha256,
                            turnRef =
                                boundary.turnRef,
                            responseSequence =
                                boundary.responseSequence,
                        ),
                )
            assertEquals(
                listOf(
                    "Human 1",
                    "Vex 1",
                ),
                older.messages.map {
                    it.content
                },
            )
            assertTrue(
                !older.hasOlder,
            )
            assertEquals(
                newest.currentConversationHeadSha256,
                older.currentConversationHeadSha256,
                "older human reads stay bound to the same current Conversation while returning earlier source",
            )
            assertEquals(
                false,
                older.effectsPerformed,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun canonicalHumanWordsAndSentResourceRelationshipSurviveLaterCustodyDamage() {
        val parent =
            Files.createTempDirectory(
                "vexlife-conversation-resource-projection-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                "VexLife-Prod",
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "conversation-resource-projection",
                lineageSuffix = "conversation-resource-projection",
            )
            val artifacts =
                VexLifeLocalArtifactStore(
                    home,
                )
            val original =
                artifacts.storeOriginal(
                    byteArrayOf(
                        1,
                        3,
                        5,
                        7,
                    ),
                )
            val imageProjection =
                artifacts.storeStaticImageProjection(
                    artifactRef = original.artifactRef,
                    adapterRef = "adapter.vexlife-prod.static-image.png.v1",
                    mediaType = "image/png",
                    widthPixels = 800,
                    heightPixels = 600,
                )

            lateinit var request: DirectConversationStore.Event
            DirectConversationStore(
                home,
            )
                .withWriterLease {
                    request =
                        beginRequest(
                            turnRef = "turn.conversation-resource-projection.001",
                            requestMessageRef =
                                "message.conversation-resource-projection.human.001",
                            content = "What do you see in this screenshot?",
                            formedAt =
                                Instant.parse(
                                    "2026-11-21T11:00:00Z",
                                ),
                        )
                    artifacts.bindRequest(
                        request = request,
                        attachments =
                            listOf(
                                VexLifeLocalArtifact.RequestAttachment(
                                    artifactRef = original.artifactRef,
                                    projectionRef = imageProjection.projectionRef,
                                    displayName = "screen.png",
                                ),
                            ),
                    )
                    val response =
                        appendResponse(
                            request = request,
                            responseMessageRef =
                                "message.conversation-resource-projection.vex.001",
                            content = "I can see the screenshot.",
                            model = "default_model",
                            endpointOrigin = "http://127.0.0.1:8765",
                            runtimeObservationRef =
                                "observation.vexlife-prod.model-runtime.conversation-resource-projection.001",
                            invocationEvidenceRef =
                                "evidence.vexlife-prod.model-runtime-invocation.conversation-resource-projection.001",
                            formedAt =
                                Instant.parse(
                                    "2026-11-21T11:00:01Z",
                                ),
                        )
                    val context =
                        CanonicalLivedContextFixture.write(
                            productHome = home,
                            request = request,
                            response = response,
                            formedAt =
                                Instant.parse(
                                    "2026-11-21T11:00:02Z",
                                ),
                        )
                    commitCompletedTurn(
                        request = request,
                        response = response,
                        contextSha256 = context.sha256,
                        formedAt =
                            Instant.parse(
                                "2026-11-21T11:00:03Z",
                            ),
                    )
                }

            Files.delete(
                home.resolve(
                    original.custodyRelativePath,
                ),
            )
            val projectionIdentity =
                requireNotNull(
                    VexLifeLocalArtifact.projectionIdentitySha256FromRef(
                        imageProjection.projectionRef,
                    ),
                )
            Files.writeString(
                home.resolve(
                    VexLifeLocalArtifact.projectionRelativePath(
                        artifactSha256 = original.sha256,
                        projectionIdentitySha256 = projectionIdentity,
                    ),
                ),
                "{\"schemaVersion\":\"corrupt\"}\n",
                StandardCharsets.UTF_8,
            )

            val projection =
                VexLifeConversationServiceProjection.observe(
                    home,
                )

            assertEquals(
                VexLifeProdServiceContract.ConversationProjectionSchema,
                projection.schemaVersion,
            )
            assertEquals(
                listOf(
                    "What do you see in this screenshot?",
                    "I can see the screenshot.",
                ),
                projection.messages.map {
                    it.content
                },
                "historical resource projection must never rewrite canonical Conversation words",
            )
            assertEquals(
                listOf(
                    "human",
                    "vex",
                ),
                projection.messages.map {
                    it.role
                },
            )
            val human =
                projection.messages.first()
            assertEquals(
                request.eventHash,
                human.eventSha256,
            )
            assertEquals(
                1,
                human.resources.size,
            )
            assertEquals(
                "screen.png",
                human.resources.single()
                    .displayName,
            )
            assertEquals(
                VexLifeLocalArtifact.requestResourceRef(
                    requestEventHash = request.eventHash,
                    ordinal = 1,
                ),
                human.resources.single()
                    .resourceRef,
            )
            assertTrue(
                projection.messages.last()
                    .resources
                    .isEmpty(),
                "Vex replies must not inherit the human REQUEST resource relationship",
            )
            assertEquals(
                0,
                projection.abandonedAttemptCount,
            )
            assertEquals(
                false,
                projection.effectsPerformed,
            )

            // Relationship corruption is different from later artifact-custody damage. Conversation
            // remains healthy, but this message's resource-history projection becomes unavailable
            // rather than pretending that no binding ever existed.
            Files.writeString(
                home.resolve(
                    VexLifeLocalArtifact.requestBindingRelativePath(
                        request.eventHash,
                    ),
                ),
                "{\"schemaVersion\":\"corrupt\"}\n",
                StandardCharsets.UTF_8,
            )

            val unavailable =
                VexLifeConversationServiceProjection.observe(
                    home,
                )

            assertEquals(
                listOf(
                    "What do you see in this screenshot?",
                    "I can see the screenshot.",
                ),
                unavailable.messages.map {
                    it.content
                },
                "unreadable resource history must not erase canonical Conversation",
            )
            assertTrue(
                unavailable.messages.first()
                    .resources
                    .isEmpty(),
                "unreadable resource history must not invent resource descriptors",
            )
            assertEquals(
                VexLifeProdServiceContract.ConversationResourceHistoryState.UNAVAILABLE,
                unavailable.messages.first()
                    .resourceHistoryState,
            )
            assertEquals(
                VexLifeProdServiceContract.ConversationResourceHistoryState.AVAILABLE,
                unavailable.messages.last()
                    .resourceHistoryState,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }
}

// [VXG RealForever]
