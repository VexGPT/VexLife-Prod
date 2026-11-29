package vexlife.companion

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.security.MessageDigest
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import vexlife.continuity.VexLifeContextRevisit
import vexlife.continuity.VexLifeContinuitySourceLocator
import vexlife.continuity.VexLifeFederatedContinuitySourceLocator
import vexlife.continuity.VexLifeFederatedConversationSourceProjection
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationIdentity
import vexlife.conversation.DirectConversationStore
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.memory.VexLifeConversationMemoryProviderSelection
import vexlife.memory.VexLifeCrossThreadAcceptedSemanticPromptBlock
import vexlife.memory.VexLifeCurrentMemoryReader
import vexlife.memory.VexLifeMemoryContract
import vexlife.memory.VexLifeScoreContinuity
import vexlife.memory.VexLifeSemanticAcceptanceWriter

class DirectPromptCrossThreadContextTest {
    private data class SourceThread(
        val threadRef: String,
        val channelRef: String,
        val store: DirectConversationStore,
        val backend: VexLifeContinuitySourceLocator.InMemoryBackend,
        val request: DirectConversationStore.Event,
        val response: DirectConversationStore.Event,
        val statementRef: String,
    )

    @Test
    fun freshReceivingThreadKeepsSourceThreadMemoryAndExactConversationDistinct() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-prompt-cross-thread-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )
        val receivingThread =
            "thread.self-development.prompt-receiving"
        val receivingChannel =
            "channel.self-development.companion.prompt-receiving"

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "prompt-cross-thread-device",
                lineageSuffix = "prompt-cross-thread-lineage",
            )
            val source =
                sourceThread(
                    productHome,
                )

            val receivingStore =
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = receivingThread,
                    channelRef = receivingChannel,
                )
            receivingStore.withWriterLease(
                instanceRef =
                    "instance.vexlife.prompt-cross-thread.materialize-receiving",
            ) {
                materializeAddress(
                    formedAt =
                        Instant.parse(
                            "2026-11-29T22:00:00Z",
                        ),
                )
            }

            val sourceResult =
                VexLifeFederatedContinuitySourceLocator.locate(
                    productHome = productHome,
                    request =
                        VexLifeFederatedContinuitySourceLocator.Request(
                            queryTerms =
                                listOf(
                                    "purple",
                                    "sand",
                                ),
                            speakerScope =
                                VexLifeContinuitySourceLocator.SpeakerScope.ANY,
                            excludedThreadRefs =
                                setOf(
                                    DirectConversationIdentity.ThreadRef,
                                    receivingThread,
                                ),
                        ),
                    backendProvider =
                        VexLifeFederatedContinuitySourceLocator.BackendProvider {
                            address ->
                            require(
                                address.threadRef ==
                                    source.threadRef
                            )
                            source.backend
                        },
                )
            assertEquals(
                VexLifeFederatedContinuitySourceLocator.StateReturned,
                sourceResult.state,
            )
            val sourceProjection =
                VexLifeFederatedConversationSourceProjection.project(
                    result = sourceResult,
                    availableTokens =
                        VexLifeContextRevisit.MaximumTokens,
                )
            assertTrue(
                sourceProjection.included,
            )

            val availability =
                VexLifeCurrentMemoryReader.readCurrent(
                    productHome = productHome,
                    threadRef = receivingThread,
                    memoryTokenCap =
                        VexLifeMemoryContract.MaximumMemoryTokens,
                )

            receivingStore.withWriterLease(
                instanceRef =
                    "instance.vexlife.prompt-cross-thread.turn",
            ) {
                val request =
                    beginRequest(
                        turnRef =
                            "turn.vexlife.browser-companion.prompt-cross-thread",
                        requestMessageRef =
                            "message.prompt-cross-thread.human.001",
                        content =
                            "What did we already understand about that beach object?",
                        formedAt =
                            Instant.parse(
                                "2026-11-29T22:01:00Z",
                            ),
                    )

                val materialized =
                    DirectPromptContext.materializeContinuity(
                        conversationOwner = this,
                        prior = null,
                        currentRequest = request,
                        memoryAvailabilityContext =
                            availability,
                        memoryContextAtCap = {
                            memoryTokenCap ->
                            VexLifeCurrentMemoryReader.readCurrent(
                                productHome = productHome,
                                threadRef = receivingThread,
                                memoryTokenCap = memoryTokenCap,
                            )
                        },
                        federatedConversationSourceProjection =
                            sourceProjection,
                        conversationMemoryProviderSelectionAtCap = {
                            memoryTokenCap ->
                            VexLifeConversationMemoryProviderSelection.read(
                                productHome = productHome,
                                receivingThreadRef = receivingThread,
                                memoryTokenCap = memoryTokenCap,
                            )
                        },
                    )

                val receipt =
                    materialized.receipt
                assertTrue(
                    receipt.memoryIncluded,
                    "source-thread accepted continuity is still Memory even when receiving Daily is empty",
                )
                assertEquals(
                    listOf(
                        source.statementRef,
                    ),
                    receipt.crossThreadMemoryStatementRefs,
                )
                assertEquals(
                    listOf(
                        source.threadRef,
                    ),
                    receipt.crossThreadMemorySourceThreadRefs,
                )
                assertNotNull(
                    receipt.crossThreadMemorySystemMessageSha256,
                )
                assertTrue(
                    receipt.crossThreadMemoryEstimatedSystemMessageTokens >
                        0,
                )

                assertEquals(
                    VexLifeFederatedContinuitySourceLocator.StateReturned,
                    receipt.federatedConversationSourceState,
                )
                assertEquals(
                    listOf(
                        source.threadRef,
                    ),
                    receipt.federatedConversationSourceThreadRefs,
                )
                assertEquals(
                    listOf(
                        source.request.eventRef,
                        source.response.eventRef,
                    ),
                    receipt.federatedConversationSourceEventRefs,
                )
                assertEquals(
                    0,
                    receipt.federatedConversationSourceFrontierThreadCount,
                )
                assertNotNull(
                    receipt.federatedConversationSourceSystemMessageSha256,
                )
                assertTrue(
                    receipt.federatedConversationSourceEstimatedSystemMessageTokens >
                        0,
                )

                val components =
                    receipt.contextComponents
                val crossThreadMemory =
                    components.single {
                        it.componentRef ==
                            DirectPromptContext.ComponentRefs.MemoryCrossThreadAcceptedSemantic
                    }
                assertEquals(
                    DirectPromptContext.ComponentPlacement.SYSTEM_PREFIX,
                    crossThreadMemory.placementClass,
                )
                assertEquals(
                    0,
                    crossThreadMemory.providerMessageIndex,
                )
                assertTrue(
                    source.statementRef in
                        crossThreadMemory.sourceRefs,
                )

                val crossThreadConversation =
                    components.single {
                        it.componentRef ==
                            DirectPromptContext.ComponentRefs.FederatedConversationSource
                    }
                assertEquals(
                    DirectPromptContext.ComponentPlacement.HYDRATED_CONTEXT,
                    crossThreadConversation.placementClass,
                )
                assertTrue(
                    crossThreadConversation.providerMessageIndex >
                        0,
                )
                assertEquals(
                    listOf(
                        source.request.eventRef,
                        source.response.eventRef,
                    ),
                    crossThreadConversation.sourceRefs,
                )

                assertTrue(
                    materialized.messages
                        .first()
                        .content
                        .contains(
                            VexLifeCrossThreadAcceptedSemanticPromptBlock.Header,
                        ),
                )
                assertTrue(
                    materialized.messages
                        .any {
                            it.role ==
                                "user" &&
                                it.content.contains(
                                    VexLifeFederatedConversationSourceProjection.Header,
                                ) &&
                                it.content.contains(
                                    "purple sand dollar",
                                )
                        },
                    "exact historical source must remain hydrated user-context rather than system authority",
                )

                DirectPromptContext.reverifyContinuity(
                    materialization = materialized,
                    conversationOwner = this,
                    prior = null,
                    currentRequest = request,
                    memoryAvailabilityContext =
                        VexLifeCurrentMemoryReader.readCurrent(
                            productHome = productHome,
                            threadRef = receivingThread,
                            memoryTokenCap =
                                VexLifeMemoryContract.MaximumMemoryTokens,
                        ),
                    memoryContextAtCap = {
                        memoryTokenCap ->
                        VexLifeCurrentMemoryReader.readCurrent(
                            productHome = productHome,
                            threadRef = receivingThread,
                            memoryTokenCap = memoryTokenCap,
                        )
                    },
                    federatedConversationSourceProjection =
                        sourceProjection,
                    conversationMemoryProviderSelectionAtCap = {
                        memoryTokenCap ->
                        VexLifeConversationMemoryProviderSelection.read(
                            productHome = productHome,
                            receivingThreadRef = receivingThread,
                            memoryTokenCap = memoryTokenCap,
                        )
                    },
                )
            }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun sourceThread(
        productHome: java.nio.file.Path,
    ): SourceThread {
        val threadRef =
            "thread.self-development.prompt-source"
        val channelRef =
            "channel.self-development.companion.prompt-source"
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
                "instance.vexlife.prompt-cross-thread.source",
        ) {
            request =
                beginRequest(
                    turnRef =
                        "turn.vexlife.browser-companion.prompt-source",
                    requestMessageRef =
                        "message.prompt-source.human.001",
                    content =
                        "I found a purple sand dollar on the beach and placed it in wet sand.",
                    formedAt =
                        Instant.parse(
                            "2026-11-29T21:50:00Z",
                        ),
                )
            response =
                appendResponse(
                    request = request,
                    responseMessageRef =
                        "message.prompt-source.vex.001",
                    content =
                        "The purple sand dollar remains exact source in this conversation.",
                    model =
                        "default_model",
                    endpointOrigin =
                        "http://127.0.0.1:8765",
                    runtimeObservationRef =
                        "observation.vexlife-prod.prompt-source",
                    invocationEvidenceRef =
                        "evidence.vexlife-prod.prompt-source",
                    formedAt =
                        Instant.parse(
                            "2026-11-29T21:50:01Z",
                        ),
                )
            val context =
                CanonicalLivedContextFixture.write(
                    productHome = productHome,
                    request = request,
                    response = response,
                    formedAt =
                        Instant.parse(
                            "2026-11-29T21:50:02Z",
                        ),
                )
            commitCompletedTurn(
                request = request,
                response = response,
                contextSha256 = context.sha256,
                formedAt =
                    Instant.parse(
                        "2026-11-29T21:50:03Z",
                    ),
            )
        }

        val kept =
            VexLifeSemanticAcceptanceWriter.keep(
                productHome = productHome,
                invocation =
                    VexLifeSemanticAcceptanceWriter.KeepInvocation(
                        instanceRef =
                            "instance.vexlife.prompt-cross-thread.acceptance",
                        proposal =
                            VexLifeSemanticAcceptanceWriter.Proposal(
                                semanticSubjectRef =
                                    "subject.victor.beach-object.meaning",
                                proposedSummary =
                                    "Victor associated the purple sand dollar with recognizing life from stillness.",
                                memoryRelation =
                                    VexLifeSemanticAcceptanceWriter.MemoryRelation.SHARED_RELATIONSHIP_HISTORY,
                                proposedStatementState =
                                    VexLifeSemanticAcceptanceWriter.InitialStatementState.HUMAN_CONFIRMED,
                                proposerRef =
                                    "owner.vexlife-prod.prompt-cross-thread.test",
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
                                    "Victor associated the purple sand dollar with recognizing life from stillness.",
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
                                    "decision.memory.keep.prompt-cross-thread.001",
                                decisionSha256 =
                                    sha256(
                                        "prompt-cross-thread-keep",
                                    ),
                                decidedAt =
                                    Instant.parse(
                                        "2026-11-29T21:50:04Z",
                                    ),
                            ),
                        expectedSemanticAuthorityHeadSha256 =
                            null,
                        formedAt =
                            Instant.parse(
                                "2026-11-29T21:50:05Z",
                            ),
                    ),
                threadRef =
                    threadRef,
            )
        val statementRef =
            "statement.vexlife-prod.prompt-cross-thread.001"
        VexLifeScoreContinuity.appendAcceptedStatement(
            productHome = productHome,
            invocation =
                VexLifeScoreContinuity.AppendStatementInvocation(
                    instanceRef =
                        "instance.vexlife.prompt-cross-thread.score",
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
                            "2026-11-29T21:50:06Z",
                        ),
                ),
            threadRef =
                threadRef,
        )

        val backend =
            VexLifeContinuitySourceLocator.InMemoryBackend()
        val lifecycle =
            VexLifeCurrentMemoryReader
                .readConversationRecallMembrane(
                    productHome = productHome,
                    threadRef = threadRef,
                )
        store.withWriterLease(
            instanceRef =
                "instance.vexlife.prompt-cross-thread.locator",
        ) {
            VexLifeContinuitySourceLocator.rebuild(
                conversationOwner = this,
                backend = backend,
                sourceLifecycleBindingRef =
                    lifecycle.bindingRef,
                excludedEventRefs =
                    lifecycle.blockedEventRefs,
            )
        }

        return SourceThread(
            threadRef = threadRef,
            channelRef = channelRef,
            store = store,
            backend = backend,
            request = request,
            response = response,
            statementRef = statementRef,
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
