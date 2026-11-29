package vexlife.memory

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.consideration.VexLifeConsiderationContract
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationStore
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeMemoryReviewThreadAddressingTest {
    private data class ConversationFixture(
        val request: DirectConversationStore.Event,
        val response: DirectConversationStore.Event,
    ) {
        val sourceEventHashes: List<String>
            get() =
                listOf(
                    request.eventHash,
                    response.eventHash,
                )
    }

    @Test
    fun pendingReviewAndKeepRemainInsideExactCustomThread() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-memory-review-thread-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )
        val threadRef =
            "thread.self-development.memory-review-preview-a"
        val channelRef =
            "channel.self-development.companion.memory-review-preview-a"

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "memory-review-thread-device",
                lineageSuffix = "memory-review-thread-lineage",
            )
            val conversation =
                completedConversation(
                    home = productHome,
                    threadRef = threadRef,
                    channelRef = channelRef,
                )

            val pending =
                VexLifeMemoryReviewOwner.proposeHumanCorrection(
                    productHome = productHome,
                    invocation =
                        VexLifeMemoryReviewOwner.ProposeHumanCorrectionInvocation(
                            semanticSubjectRef =
                                "subject.shared-language.thread-preview",
                            salience =
                                correctionSalience(),
                            sourceEventHashes =
                                conversation.sourceEventHashes,
                            formedAt =
                                Instant.parse(
                                    "2026-11-29T19:10:04Z",
                                ),
                        ),
                    threadRef =
                        threadRef,
                )

            assertEquals(
                VexLifeMemoryReviewFamily.Pending(
                    candidateRef = pending.candidateRef,
                    summary = Summary,
                    candidateClass =
                        VexLifeConsiderationContract.MemoryCandidateClass.CORRECTION,
                ),
                VexLifeMemoryReviewOwner.observe(
                    productHome = productHome,
                    threadRef = threadRef,
                ),
            )
            assertEquals(
                VexLifeMemoryReviewFamily.Idle,
                VexLifeMemoryReviewOwner.observe(
                    productHome,
                ),
                "legacy thread must not observe the custom thread's pending review",
            )

            val result =
                VexLifeMemoryReviewOwner.act(
                    productHome = productHome,
                    control =
                        VexLifeMemoryReviewFamily.Keep(
                            pending.candidateRef,
                        ),
                    humanSubjectRef =
                        "person.local-user",
                    decidedAt =
                        Instant.parse(
                            "2026-11-29T19:10:05Z",
                        ),
                    threadRef =
                        threadRef,
                ) as VexLifeMemoryReviewOwner.ActionResult.Kept

            assertEquals(
                VexLifeMemoryReviewFamily.Idle,
                VexLifeMemoryReviewOwner.observe(
                    productHome = productHome,
                    threadRef = threadRef,
                ),
            )
            assertEquals(
                VexLifeMemoryReviewFamily.Idle,
                VexLifeMemoryReviewOwner.observe(
                    productHome,
                ),
            )

            val customBinding =
                assertNotNull(
                    VexLifeCurrentMemoryReader
                        .readCurrentScoreStatementBinding(
                            productHome = productHome,
                            statementRef =
                                result.statementRef,
                            threadRef =
                                threadRef,
                        ),
                )
            assertEquals(
                result.semanticAcceptanceRef,
                customBinding.semanticAcceptanceRef,
            )
            assertEquals(
                result.semanticAcceptanceSha256,
                customBinding.semanticAcceptanceSha256,
            )

            val customCoordinates =
                VexLifeCurrentMemoryReader
                    .readCurrentScoreCoordinates(
                        productHome = productHome,
                        threadRef = threadRef,
                    )
            assertEquals(
                listOf(
                    result.statementRef,
                ),
                customCoordinates.currentStatementRefs,
            )
            assertNotNull(
                customCoordinates.semanticAuthorityHeadSha256,
            )

            val legacyCoordinates =
                VexLifeCurrentMemoryReader
                    .readCurrentScoreCoordinates(
                        productHome,
                    )
            assertEquals(
                emptyList(),
                legacyCoordinates.currentStatementRefs,
            )
            assertNull(
                legacyCoordinates.semanticAuthorityHeadSha256,
            )
            assertNull(
                VexLifeCurrentMemoryReader
                    .readCurrentSemanticAuthorityHead(
                        productHome,
                    ),
            )

            val customConversationHead =
                assertNotNull(
                    DirectConversationStore(
                        productHome = productHome,
                        threadRef = threadRef,
                        channelRef = channelRef,
                    )
                        .current()
                        .head,
                )
            val daily =
                VexLifeDailyMemoryDream.commit(
                    productHome = productHome,
                    invocation =
                        VexLifeDailyMemoryDream.Invocation(
                            instanceRef =
                                "instance.vexlife-prod.memory-review-thread.daily",
                            restInvocationAuthorityRef =
                                "authority.manual.memory-review-thread.daily",
                            dayRef =
                                "day.memory-review-thread.000",
                            dayIndex =
                                0,
                            calendarDateRef =
                                "2026-11-29",
                            timeZoneRef =
                                "America/Los_Angeles",
                            observedAt =
                                Instant.parse(
                                    "2026-11-29T19:10:06Z",
                                ),
                            expectedConversationHeadSha256 =
                                customConversationHead.conversationHeadSha256,
                            expectedScoreHeadSha256 =
                                result.scoreHeadSha256,
                            expectedDailyDreamHeadSha256 =
                                null,
                        ),
                    threadRef =
                        threadRef,
                )
            assertEquals(
                "COMMITTED",
                daily.state,
            )
            val customFrontier =
                VexLifeCurrentMemoryReader
                    .readCurrentMemoryHotPathFrontier(
                        productHome = productHome,
                        threadRef = threadRef,
                    )
            assertEquals(
                daily.dailyDreamHeadSha256,
                customFrontier.dailyDreamHeadSha256,
            )
            val legacyFrontier =
                VexLifeCurrentMemoryReader
                    .readCurrentMemoryHotPathFrontier(
                        productHome,
                    )
            assertNull(
                legacyFrontier.dailyDreamHeadSha256,
                "custom Daily Memory must not become the legacy thread's Daily head",
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun retryAfterSemanticAcceptanceRecoversInsideExactCustomThread() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-memory-review-thread-recovery-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )
        val threadRef =
            "thread.self-development.memory-review-recovery-a"
        val channelRef =
            "channel.self-development.companion.memory-review-recovery-a"

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "memory-review-recovery-device",
                lineageSuffix = "memory-review-recovery-lineage",
            )
            val conversation =
                completedConversation(
                    home = productHome,
                    threadRef = threadRef,
                    channelRef = channelRef,
                )
            val pending =
                VexLifeMemoryReviewOwner.proposeHumanCorrection(
                    productHome = productHome,
                    invocation =
                        VexLifeMemoryReviewOwner.ProposeHumanCorrectionInvocation(
                            semanticSubjectRef =
                                "subject.shared-language.thread-recovery",
                            salience =
                                correctionSalience(),
                            sourceEventHashes =
                                conversation.sourceEventHashes,
                            formedAt =
                                Instant.parse(
                                    "2026-11-29T19:20:04Z",
                                ),
                        ),
                    threadRef =
                        threadRef,
                )
            val decidedAt =
                Instant.parse(
                    "2026-11-29T19:20:05Z",
                )

            assertFailsWith<IllegalStateException> {
                VexLifeMemoryReviewOwner.act(
                    productHome = productHome,
                    control =
                        VexLifeMemoryReviewFamily.Keep(
                            pending.candidateRef,
                        ),
                    humanSubjectRef =
                        "person.local-user",
                    decidedAt =
                        decidedAt,
                    faults =
                        VexLifeMemoryReviewOwner.Faults(
                            failAfterSemanticAcceptance =
                                true,
                        ),
                    threadRef =
                        threadRef,
                )
            }

            assertNotNull(
                VexLifeCurrentMemoryReader
                    .readCurrentSemanticAuthorityHead(
                        productHome = productHome,
                        threadRef = threadRef,
                    ),
                "the accepted custom-thread meaning must be visible to retry recovery",
            )
            assertNull(
                VexLifeCurrentMemoryReader
                    .readCurrentSemanticAuthorityHead(
                        productHome,
                    ),
                "custom-thread acceptance must not appear in legacy semantic authority",
            )

            val recovered =
                VexLifeMemoryReviewOwner.act(
                    productHome = productHome,
                    control =
                        VexLifeMemoryReviewFamily.Keep(
                            pending.candidateRef,
                        ),
                    humanSubjectRef =
                        "person.local-user",
                    decidedAt =
                        decidedAt.plusSeconds(
                            5,
                        ),
                    threadRef =
                        threadRef,
                ) as VexLifeMemoryReviewOwner.ActionResult.Kept

            assertTrue(
                recovered.semanticAcceptanceRecovered,
            )
            assertFalse(
                recovered.scoreStatementRecovered,
            )
            assertNotNull(
                VexLifeCurrentMemoryReader
                    .readCurrentScoreStatementBinding(
                        productHome = productHome,
                        statementRef =
                            recovered.statementRef,
                        threadRef =
                            threadRef,
                    ),
            )
            val legacyCoordinates =
                VexLifeCurrentMemoryReader
                    .readCurrentScoreCoordinates(
                        productHome,
                    )
            assertEquals(
                emptyList(),
                legacyCoordinates.currentStatementRefs,
                "recovered custom-thread Score statement must not leak into legacy thread",
            )
            assertNull(
                legacyCoordinates.semanticAuthorityHeadSha256,
                "custom-thread recovery must not establish legacy semantic authority",
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun completedConversation(
        home: java.nio.file.Path,
        threadRef: String,
        channelRef: String,
    ): ConversationFixture {
        val store =
            DirectConversationStore(
                productHome = home,
                threadRef = threadRef,
                channelRef = channelRef,
            )
        lateinit var fixture: ConversationFixture
        store.withWriterLease(
            instanceRef =
                "instance.vexlife-prod.memory-review-thread.conversation",
        ) {
            val request =
                beginRequest(
                    turnRef =
                        "turn.vexlife.browser-companion.memory-review-thread.001",
                    requestMessageRef =
                        "message.memory-review-thread.human.001",
                    content =
                        "When I say fresh thread, I mean a new conversation boundary, not relationship amnesia.",
                    formedAt =
                        Instant.parse(
                            "2026-11-29T19:10:00Z",
                        ),
                )
            val response =
                appendResponse(
                    request = request,
                    responseMessageRef =
                        "message.memory-review-thread.vex.001",
                    content =
                        "I understand that correction.",
                    model =
                        "default_model",
                    endpointOrigin =
                        "http://127.0.0.1:8765",
                    runtimeObservationRef =
                        "observation.vexlife-prod.memory-review-thread",
                    invocationEvidenceRef =
                        "evidence.vexlife-prod.memory-review-thread",
                    formedAt =
                        Instant.parse(
                            "2026-11-29T19:10:01Z",
                        ),
                )
            val context =
                CanonicalLivedContextFixture.write(
                    productHome = home,
                    request = request,
                    response = response,
                    formedAt =
                        Instant.parse(
                            "2026-11-29T19:10:02Z",
                        ),
                )
            commitCompletedTurn(
                request = request,
                response = response,
                contextSha256 = context.sha256,
                formedAt =
                    Instant.parse(
                        "2026-11-29T19:10:03Z",
                    ),
            )
            fixture =
                ConversationFixture(
                    request = request,
                    response = response,
                )
        }
        return fixture
    }

    private fun correctionSalience(): VexLifeConsiderationContract.Salience =
        VexLifeConsiderationContract.Salience(
            selfAttributedVantage =
                VexLifeConsiderationContract.SelfAttributedVantage(
                    feltImportance =
                        VexLifeConsiderationContract.Level.HIGH,
                    feltUncertainty =
                        VexLifeConsiderationContract.Level.LOW,
                    feltRelationshipShift =
                        VexLifeConsiderationContract.RelationshipShift.CORRECTION,
                    feltNeedToReturn =
                        VexLifeConsiderationContract.ReturnNeed.YES,
                ),
            continuitySignals =
                VexLifeConsiderationContract.ContinuitySignals(
                    olderSharedContextWasNeeded =
                        false,
                    currentExternalTruthWasNeeded =
                        false,
                    humanCorrectionObserved =
                        true,
                    explicitHumanMemoryIntent =
                        false,
                    futureUsefulness =
                        VexLifeConsiderationContract.Level.HIGH,
                    unresolvedOpenLoop =
                        false,
                ),
            memoryCandidate =
                VexLifeConsiderationContract.MemoryCandidate(
                    disposition =
                        VexLifeConsiderationContract.MemoryCandidateDisposition.CANDIDATE,
                    candidateClass =
                        VexLifeConsiderationContract.MemoryCandidateClass.CORRECTION,
                    summary =
                        Summary,
                    scopeHint =
                        "conversation boundary meaning",
                ),
        )

    private companion object {
        const val Summary =
            "A fresh thread is a new conversation boundary, not relationship amnesia."
    }
}

// [VXG RealForever]
