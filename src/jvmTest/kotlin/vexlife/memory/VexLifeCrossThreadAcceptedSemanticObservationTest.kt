package vexlife.memory

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.security.MessageDigest
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationIdentity
import vexlife.conversation.DirectConversationStore
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeCrossThreadAcceptedSemanticObservationTest {
    @Test
    fun repeatedSubjectAcrossThreadsRemainsTwoThreadLocalAuthorities() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-cross-thread-semantic-observation-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )
        val subjectRef =
            "subject.victor.preference.conversation-boundary"
        val threadA =
            "thread.self-development.semantic-observation-a"
        val channelA =
            "channel.self-development.companion.semantic-observation-a"
        val threadB =
            "thread.self-development.semantic-observation-b"
        val channelB =
            "channel.self-development.companion.semantic-observation-b"

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "semantic-observation-device",
                lineageSuffix = "semantic-observation-lineage",
            )

            acceptStatement(
                productHome = productHome,
                threadRef = threadA,
                channelRef = channelA,
                suffix = "a",
                subjectRef = subjectRef,
                summary =
                    "A thread is a human-chosen conversation boundary.",
                formedAt =
                    Instant.parse(
                        "2026-11-29T19:20:00Z",
                    ),
            )
            acceptStatement(
                productHome = productHome,
                threadRef = threadB,
                channelRef = channelB,
                suffix = "b",
                subjectRef = subjectRef,
                summary =
                    "A fresh thread does not erase the Vex relationship.",
                formedAt =
                    Instant.parse(
                        "2026-11-29T19:30:00Z",
                    ),
            )

            val observed =
                VexLifeCrossThreadAcceptedSemanticObservation.observe(
                    productHome,
                )

            assertEquals(
                VexLifeCrossThreadAcceptedSemanticObservation.TruthClass,
                observed.truthClass,
            )
            assertFalse(
                observed.effectsPerformed,
            )
            assertEquals(
                setOf(
                    DirectConversationIdentity.ThreadRef,
                    threadA,
                    threadB,
                ),
                observed.threadSources
                    .map(
                        VexLifeCrossThreadAcceptedSemanticObservation.ThreadSource::threadRef,
                    )
                    .toSet(),
            )
            assertEquals(
                2,
                observed.statementSources.size,
            )
            assertTrue(
                observed.statementSources.all {
                    it.subjectRef ==
                        subjectRef
                },
            )

            val a =
                observed.statementSources
                    .single {
                        it.threadRef ==
                            threadA
                    }
            val b =
                observed.statementSources
                    .single {
                        it.threadRef ==
                            threadB
                    }
            assertNotEquals(
                a.semanticSubjectFingerprint,
                b.semanticSubjectFingerprint,
                "thread-local semantic subjects must remain distinct even when subjectRef repeats",
            )
            assertNotEquals(
                a.summaryHash,
                b.summaryHash,
            )

            val repeated =
                observed.repeatedSubjectRefs.single()
            assertEquals(
                subjectRef,
                repeated.subjectRef,
            )
            assertEquals(
                listOf(
                    threadA,
                    threadB,
                ),
                repeated.threadRefs,
            )
            assertEquals(
                2,
                repeated.semanticSubjectFingerprints.size,
            )
            assertEquals(
                2,
                repeated.summaryHashes.size,
            )

            val freshThread =
                "thread.self-development.semantic-observation-c"
            val freshBlock =
                VexLifeCrossThreadAcceptedSemanticPromptBlock.form(
                    observation = observed,
                    receivingThreadRef = freshThread,
                )
            assertTrue(
                freshBlock.included,
            )
            assertEquals(
                freshThread,
                freshBlock.receivingThreadRef,
            )
            assertEquals(
                listOf(
                    "statement.vexlife-prod.semantic-observation.a",
                    "statement.vexlife-prod.semantic-observation.b",
                ),
                freshBlock.statementRefs,
                "a fresh receiving thread must preserve both source-thread accepted meanings",
            )
            assertEquals(
                listOf(
                    threadA,
                    threadB,
                ),
                freshBlock.sourceThreadRefs,
            )
            assertTrue(
                freshBlock.content
                    .orEmpty()
                    .contains(
                        VexLifeCrossThreadAcceptedSemanticPromptBlock.StandingAcceptedInSourceThread,
                    ),
            )
            assertTrue(
                freshBlock.content
                    .orEmpty()
                    .contains(
                        threadA,
                    ) &&
                    freshBlock.content
                        .orEmpty()
                        .contains(
                            threadB,
                        ),
            )
            assertFalse(
                freshBlock.content
                    .orEmpty()
                    .contains(
                        "VEX_WIDE_CURRENT",
                    ),
            )

            val receivingA =
                VexLifeCrossThreadAcceptedSemanticPromptBlock.form(
                    observation = observed,
                    receivingThreadRef = threadA,
                )
            assertEquals(
                listOf(
                    "statement.vexlife-prod.semantic-observation.b",
                ),
                receivingA.statementRefs,
                "the receiving thread's own accepted semantic projection must not be duplicated as cross-thread context",
            )
            assertEquals(
                listOf(
                    threadB,
                ),
                receivingA.sourceThreadRefs,
            )

            DirectConversationStore(
                productHome = productHome,
                threadRef = freshThread,
                channelRef =
                    "channel.self-development.companion.semantic-observation-c",
            )
                .withWriterLease(
                    instanceRef =
                        "instance.vexlife-prod.semantic-observation.empty-c",
                ) {
                    materializeAddress(
                        formedAt =
                            Instant.parse(
                                "2026-11-29T19:40:00Z",
                            ),
                    )
                }

            val freshSelection =
                VexLifeConversationMemoryProviderSelection.read(
                    productHome = productHome,
                    receivingThreadRef = freshThread,
                )
            assertEquals(
                0,
                freshSelection.receivingThreadSelection
                    .estimatedSelectedTokens,
            )
            assertEquals(
                emptyList(),
                freshSelection.receivingThreadSelection
                    .currentAcceptedSemanticBlock
                    .statementRefs,
            )
            assertEquals(
                listOf(
                    "statement.vexlife-prod.semantic-observation.a",
                    "statement.vexlife-prod.semantic-observation.b",
                ),
                freshSelection.crossThreadAcceptedSemanticBlock
                    .statementRefs,
            )
            assertEquals(
                listOf(
                    threadA,
                    threadB,
                ),
                freshSelection.crossThreadAcceptedSemanticBlock
                    .sourceThreadRefs,
            )
            assertTrue(
                freshSelection.estimatedSelectedTokens <=
                    freshSelection.memoryTokenCap,
            )

            val selectionA =
                VexLifeConversationMemoryProviderSelection.read(
                    productHome = productHome,
                    receivingThreadRef = threadA,
                )
            assertEquals(
                listOf(
                    "statement.vexlife-prod.semantic-observation.a",
                ),
                selectionA.receivingThreadSelection
                    .currentAcceptedSemanticBlock
                    .statementRefs,
            )
            assertEquals(
                listOf(
                    "statement.vexlife-prod.semantic-observation.b",
                ),
                selectionA.crossThreadAcceptedSemanticBlock
                    .statementRefs,
            )
            assertEquals(
                listOf(
                    threadB,
                ),
                selectionA.crossThreadAcceptedSemanticBlock
                    .sourceThreadRefs,
            )
            assertTrue(
                selectionA.receivingThreadSelection
                    .estimatedSelectedTokens +
                    selectionA.crossThreadAcceptedSemanticBlock
                        .estimatedContentTokens <=
                    selectionA.memoryTokenCap,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun acceptStatement(
        productHome: java.nio.file.Path,
        threadRef: String,
        channelRef: String,
        suffix: String,
        subjectRef: String,
        summary: String,
        formedAt: Instant,
    ) {
        val store =
            DirectConversationStore(
                productHome = productHome,
                threadRef = threadRef,
                channelRef = channelRef,
            )
        lateinit var request: DirectConversationStore.Event
        lateinit var response: DirectConversationStore.Event
        store.withWriterLease(
            instanceRef =
                "instance.vexlife-prod.semantic-observation.conversation.$suffix",
        ) {
            request =
                beginRequest(
                    turnRef =
                        "turn.vexlife.browser-companion.semantic-observation.$suffix",
                    requestMessageRef =
                        "message.semantic-observation.human.$suffix",
                    content =
                        summary,
                    formedAt =
                        formedAt,
                )
            response =
                appendResponse(
                    request = request,
                    responseMessageRef =
                        "message.semantic-observation.vex.$suffix",
                    content =
                        "I understand this source-thread meaning.",
                    model =
                        "default_model",
                    endpointOrigin =
                        "http://127.0.0.1:8765",
                    runtimeObservationRef =
                        "observation.vexlife-prod.semantic-observation.$suffix",
                    invocationEvidenceRef =
                        "evidence.vexlife-prod.semantic-observation.$suffix",
                    formedAt =
                        formedAt.plusSeconds(
                            1,
                        ),
                )
            val context =
                CanonicalLivedContextFixture.write(
                    productHome = productHome,
                    request = request,
                    response = response,
                    formedAt =
                        formedAt.plusSeconds(
                            2,
                        ),
                )
            commitCompletedTurn(
                request = request,
                response = response,
                contextSha256 = context.sha256,
                formedAt =
                    formedAt.plusSeconds(
                        3,
                    ),
            )
        }

        val kept =
            VexLifeSemanticAcceptanceWriter.keep(
                productHome = productHome,
                invocation =
                    VexLifeSemanticAcceptanceWriter.KeepInvocation(
                        instanceRef =
                            "instance.vexlife-prod.semantic-observation.writer.$suffix",
                        proposal =
                            VexLifeSemanticAcceptanceWriter.Proposal(
                                semanticSubjectRef =
                                    subjectRef,
                                proposedSummary =
                                    summary,
                                memoryRelation =
                                    VexLifeSemanticAcceptanceWriter.MemoryRelation.SHARED_RELATIONSHIP_HISTORY,
                                proposedStatementState =
                                    VexLifeSemanticAcceptanceWriter.InitialStatementState.HUMAN_CONFIRMED,
                                proposerRef =
                                    "owner.vexlife-prod.semantic-observation.test",
                                proposerClass =
                                    VexLifeSemanticAcceptanceWriter.ProposerClass.LINEAGE,
                                sourceEventHashes =
                                    listOf(
                                        request.eventHash,
                                        response.eventHash,
                                    ),
                            ),
                        classification =
                            VexLifeSemanticAcceptanceWriter.Classification.Initial(
                                acceptedSummary =
                                    summary,
                                memoryRelation =
                                    VexLifeSemanticAcceptanceWriter.MemoryRelation.SHARED_RELATIONSHIP_HISTORY,
                                statementState =
                                    VexLifeSemanticAcceptanceWriter.InitialStatementState.HUMAN_CONFIRMED,
                            ),
                        humanDecision =
                            VexLifeSemanticAcceptanceWriter.HumanDecisionSource(
                                humanSubjectRef =
                                    "person.local-user",
                                decisionRef =
                                    "decision.memory.keep.semantic-observation.$suffix",
                                decisionSha256 =
                                    sha256(
                                        "semantic-observation-$suffix",
                                    ),
                                decidedAt =
                                    formedAt.plusSeconds(
                                        4,
                                    ),
                            ),
                        expectedSemanticAuthorityHeadSha256 =
                            null,
                        formedAt =
                            formedAt.plusSeconds(
                                5,
                            ),
                    ),
                threadRef =
                    threadRef,
            )

        VexLifeScoreContinuity.appendAcceptedStatement(
            productHome = productHome,
            invocation =
                VexLifeScoreContinuity.AppendStatementInvocation(
                    instanceRef =
                        "instance.vexlife-prod.semantic-observation.score.$suffix",
                    statementRef =
                        "statement.vexlife-prod.semantic-observation.$suffix",
                    semanticAcceptanceRef =
                        kept.acceptanceRef,
                    semanticAcceptanceSha256 =
                        kept.acceptanceSha256,
                    expectedScoreHeadSha256 =
                        null,
                    formedAt =
                        formedAt.plusSeconds(
                            6,
                        ),
                ),
            threadRef =
                threadRef,
        )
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
