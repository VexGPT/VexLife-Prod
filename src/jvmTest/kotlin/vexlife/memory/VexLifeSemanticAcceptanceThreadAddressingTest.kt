package vexlife.memory

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.security.MessageDigest
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationStore
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeSemanticAcceptanceThreadAddressingTest {
    private data class ConversationFixture(
        val head: DirectConversationStore.Head,
        val request: DirectConversationStore.Event,
        val response: DirectConversationStore.Event,
    )

    @Test
    fun semanticAcceptanceAndScoreStayInsideExactCustomThread() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-semantic-thread-addressing-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )
        val threadRef =
            "thread.self-development.semantic-preview-a"
        val channelRef =
            "channel.self-development.companion.semantic-preview-a"

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "semantic-thread-device",
                lineageSuffix = "semantic-thread-lineage",
            )
            val conversation =
                completedConversation(
                    productHome = productHome,
                    threadRef = threadRef,
                    channelRef = channelRef,
                )
            val sourceEventHashes =
                listOf(
                    conversation.request.eventHash,
                    conversation.response.eventHash,
                )

            val kept =
                VexLifeSemanticAcceptanceWriter.keep(
                    productHome = productHome,
                    invocation =
                        VexLifeSemanticAcceptanceWriter.KeepInvocation(
                            instanceRef =
                                "instance.vexlife-prod.semantic-thread.writer",
                            proposal =
                                VexLifeSemanticAcceptanceWriter.Proposal(
                                    semanticSubjectRef =
                                        "subject.victor.preference.semantic-thread",
                                    proposedSummary =
                                        "Victor wants human-chosen conversation boundaries without losing relationship continuity.",
                                    memoryRelation =
                                        VexLifeSemanticAcceptanceWriter.MemoryRelation.SHARED_RELATIONSHIP_HISTORY,
                                    proposedStatementState =
                                        VexLifeSemanticAcceptanceWriter.InitialStatementState.HUMAN_CONFIRMED,
                                    proposerRef =
                                        "owner.vexlife-prod.semantic-thread.test",
                                    proposerClass =
                                        VexLifeSemanticAcceptanceWriter.ProposerClass.LINEAGE,
                                    sourceEventHashes =
                                        sourceEventHashes,
                                ),
                            classification =
                                VexLifeSemanticAcceptanceWriter.Classification.Initial(
                                    acceptedSummary =
                                        "Victor wants human-chosen conversation boundaries without losing relationship continuity.",
                                    memoryRelation =
                                        VexLifeSemanticAcceptanceWriter.MemoryRelation.SHARED_RELATIONSHIP_HISTORY,
                                    statementState =
                                        VexLifeSemanticAcceptanceWriter.InitialStatementState.HUMAN_CONFIRMED,
                                ),
                            humanDecision =
                                VexLifeSemanticAcceptanceWriter.HumanDecisionSource(
                                    humanSubjectRef =
                                        "person.victor",
                                    decisionRef =
                                        "decision.memory.keep.semantic-thread.001",
                                    decisionSha256 =
                                        sha256(
                                            "semantic-thread-keep-001",
                                        ),
                                    decidedAt =
                                        Instant.parse(
                                            "2026-11-29T19:00:01Z",
                                        ),
                                ),
                            expectedSemanticAuthorityHeadSha256 =
                                null,
                            formedAt =
                                Instant.parse(
                                    "2026-11-29T19:00:02Z",
                                ),
                        ),
                    threadRef =
                        threadRef,
                )

            val acceptance =
                VexLifeCurrentMemoryReader
                    .readCurrentScoreAcceptance(
                        productHome = productHome,
                        acceptanceRef = kept.acceptanceRef,
                        acceptanceSha256 = kept.acceptanceSha256,
                        threadRef = threadRef,
                    )
            assertEquals(
                threadRef,
                acceptance.candidate[
                    "sourceThreadRef"
                ]
                    ?.toString()
                    ?.trim(
                        '"',
                    ),
            )
            assertEquals(
                conversation.head.conversationHeadSha256,
                acceptance.candidate[
                    "sourceConversationHeadSha256"
                ]
                    ?.toString()
                    ?.trim(
                        '"',
                    ),
            )
            assertNull(
                VexLifeCurrentMemoryReader
                    .readCurrentSemanticAuthorityHead(
                        productHome = productHome,
                    ),
                "custom-thread semantic authority must not appear in the legacy direct thread",
            )

            val statementRef =
                "statement.vexlife-prod.semantic-thread.001"
            val score =
                VexLifeScoreContinuity
                    .appendAcceptedStatement(
                        productHome = productHome,
                        invocation =
                            VexLifeScoreContinuity.AppendStatementInvocation(
                                instanceRef =
                                    "instance.vexlife-prod.semantic-thread.score",
                                statementRef =
                                    statementRef,
                                semanticAcceptanceRef =
                                    kept.acceptanceRef,
                                semanticAcceptanceSha256 =
                                    kept.acceptanceSha256,
                                expectedScoreHeadSha256 =
                                    null,
                                formedAt =
                                    Instant.parse(
                                        "2026-11-29T19:00:03Z",
                                    ),
                            ),
                        threadRef =
                            threadRef,
                    )

            assertEquals(
                "COMMITTED",
                score.state,
            )
            assertEquals(
                listOf(
                    statementRef,
                ),
                score.currentStatementRefs,
            )

            val customProjection =
                VexLifeCurrentAcceptedSemanticProjection
                    .read(
                        productHome = productHome,
                        threadRef = threadRef,
                    )
            assertEquals(
                threadRef,
                customProjection.threadRef,
            )
            assertEquals(
                listOf(
                    statementRef,
                ),
                customProjection.statements
                    .map(
                        VexLifeCurrentAcceptedSemanticProjection.Statement::statementRef,
                    ),
            )
            assertNotNull(
                customProjection.semanticAuthorityHeadSha256,
            )

            val legacyProjection =
                VexLifeCurrentAcceptedSemanticProjection
                    .read(
                        productHome = productHome,
                    )
            assertEquals(
                emptyList(),
                legacyProjection.statements,
            )
            assertNull(
                legacyProjection.semanticAuthorityHeadSha256,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun completedConversation(
        productHome: java.nio.file.Path,
        threadRef: String,
        channelRef: String,
    ): ConversationFixture {
        val store =
            DirectConversationStore(
                productHome = productHome,
                threadRef = threadRef,
                channelRef = channelRef,
            )
        lateinit var result: ConversationFixture
        store.withWriterLease(
            instanceRef =
                "instance.vexlife-prod.semantic-thread.conversation",
        ) {
            val request =
                beginRequest(
                    turnRef =
                        "turn.vexlife.browser-companion.semantic-thread.001",
                    requestMessageRef =
                        "message.semantic-thread.human.001",
                    content =
                        "Keep this relationship meaning inside this exact conversation thread.",
                    formedAt =
                        Instant.parse(
                            "2026-11-29T18:59:57Z",
                        ),
                )
            val response =
                appendResponse(
                    request = request,
                    responseMessageRef =
                        "message.semantic-thread.vex.001",
                    content =
                        "I will preserve the source boundary.",
                    model =
                        "default_model",
                    endpointOrigin =
                        "http://127.0.0.1:8765",
                    runtimeObservationRef =
                        "observation.vexlife-prod.semantic-thread",
                    invocationEvidenceRef =
                        "evidence.vexlife-prod.semantic-thread",
                    formedAt =
                        Instant.parse(
                            "2026-11-29T18:59:58Z",
                        ),
                )
            val context =
                CanonicalLivedContextFixture.write(
                    productHome = productHome,
                    request = request,
                    response = response,
                    formedAt =
                        Instant.parse(
                            "2026-11-29T18:59:59Z",
                        ),
                )
            val head =
                commitCompletedTurn(
                    request = request,
                    response = response,
                    contextSha256 = context.sha256,
                    formedAt =
                        Instant.parse(
                            "2026-11-29T19:00:00Z",
                        ),
                )
            result =
                ConversationFixture(
                    head = head,
                    request = request,
                    response = response,
                )
        }
        return result
    }

    private fun sha256(
        value: String,
    ): String =
        MessageDigest
            .getInstance(
                "SHA-256",
            )
            .digest(
                value.toByteArray(
                    StandardCharsets.UTF_8,
                ),
            )
            .joinToString(
                "",
            ) {
                "%02x".format(
                    it.toInt() and
                        0xff,
                )
            }
}

// [VXG RealForever]
