package vexlife.conversation

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.security.MessageDigest
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import vexlife.continuity.VexLifeContinuitySourceLocator
import vexlife.continuity.VexLifeFederatedContinuitySourceLocator
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.memory.VexLifeCurrentAcceptedSemanticProjection
import vexlife.memory.VexLifeCurrentMemoryReader
import vexlife.memory.VexLifeScoreContinuity
import vexlife.memory.VexLifeSemanticAcceptanceWriter

class VexLifeConversationHistoricalReachStoreTest {
    @Test
    fun excludeAndReallowChangeHistoricalSourceAdmissionWithoutChangingConversationOrMemory() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-conversation-historical-reach-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )
        val threadRef =
            "thread.self-development.historical-reach-preview"
        val channelRef =
            "channel.self-development.companion.historical-reach-preview"

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "historical-reach-device",
                lineageSuffix = "historical-reach-lineage",
            )
            val store =
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = threadRef,
                    channelRef = channelRef,
                )
            lateinit var request: DirectConversationStore.Event
            lateinit var response: DirectConversationStore.Event
            val head =
                store.withWriterLease(
                    instanceRef =
                        "instance.vexlife-prod.historical-reach.conversation",
                ) {
                    request =
                        beginRequest(
                            turnRef =
                                "turn.vexlife.browser-companion.historical-reach.001",
                            requestMessageRef =
                                "message.historical-reach.human.001",
                            content =
                                "The purple sand dollar belongs to this preserved conversation.",
                            formedAt =
                                Instant.parse(
                                    "2026-11-29T22:30:00Z",
                                ),
                        )
                    response =
                        appendResponse(
                            request = request,
                            responseMessageRef =
                                "message.historical-reach.vex.001",
                            content =
                                "This exact source remains canonical even if historical reach changes.",
                            model =
                                "default_model",
                            endpointOrigin =
                                "http://127.0.0.1:8765",
                            runtimeObservationRef =
                                "observation.vexlife-prod.historical-reach",
                            invocationEvidenceRef =
                                "evidence.vexlife-prod.historical-reach",
                            formedAt =
                                Instant.parse(
                                    "2026-11-29T22:30:01Z",
                                ),
                        )
                    val context =
                        CanonicalLivedContextFixture.write(
                            productHome = productHome,
                            request = request,
                            response = response,
                            formedAt =
                                Instant.parse(
                                    "2026-11-29T22:30:02Z",
                                ),
                        )
                    commitCompletedTurn(
                        request = request,
                        response = response,
                        contextSha256 = context.sha256,
                        formedAt =
                            Instant.parse(
                                "2026-11-29T22:30:03Z",
                            ),
                    )
                }

            val kept =
                VexLifeSemanticAcceptanceWriter.keep(
                    productHome = productHome,
                    invocation =
                        VexLifeSemanticAcceptanceWriter.KeepInvocation(
                            instanceRef =
                                "instance.vexlife-prod.historical-reach.memory",
                            proposal =
                                VexLifeSemanticAcceptanceWriter.Proposal(
                                    semanticSubjectRef =
                                        "subject.victor.historical-reach.preview",
                                    proposedSummary =
                                        "Victor may preserve a conversation while excluding its raw historical source from automatic reach.",
                                    memoryRelation =
                                        VexLifeSemanticAcceptanceWriter.MemoryRelation.SHARED_RELATIONSHIP_HISTORY,
                                    proposedStatementState =
                                        VexLifeSemanticAcceptanceWriter.InitialStatementState.HUMAN_CONFIRMED,
                                    proposerRef =
                                        "owner.vexlife-prod.historical-reach.test",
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
                                        "Victor may preserve a conversation while excluding its raw historical source from automatic reach.",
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
                                        "decision.memory.keep.historical-reach.001",
                                    decisionSha256 =
                                        sha256(
                                            "historical-reach-memory-keep",
                                        ),
                                    decidedAt =
                                        Instant.parse(
                                            "2026-11-29T22:30:04Z",
                                        ),
                                ),
                            expectedSemanticAuthorityHeadSha256 =
                                null,
                            formedAt =
                                Instant.parse(
                                    "2026-11-29T22:30:05Z",
                                ),
                        ),
                    threadRef =
                        threadRef,
                )
            val statementRef =
                "statement.vexlife-prod.historical-reach.001"
            VexLifeScoreContinuity.appendAcceptedStatement(
                productHome = productHome,
                invocation =
                    VexLifeScoreContinuity.AppendStatementInvocation(
                        instanceRef =
                            "instance.vexlife-prod.historical-reach.score",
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
                                "2026-11-29T22:30:06Z",
                            ),
                    ),
                threadRef =
                    threadRef,
            )

            val lifecycle =
                VexLifeCurrentMemoryReader
                    .readConversationRecallMembrane(
                        productHome = productHome,
                        threadRef = threadRef,
                    )
            val backend =
                VexLifeContinuitySourceLocator.InMemoryBackend()
            store.withWriterLease(
                instanceRef =
                    "instance.vexlife-prod.historical-reach.locator",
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

            val policy =
                VexLifeConversationHistoricalReachStore(
                    productHome,
                )
            assertTrue(
                policy
                    .read(
                        threadRef,
                    )
                    .allowed,
                "absence must preserve legacy historical-reach behavior",
            )

            val conversationHeadBefore =
                requireNotNull(
                    store.current().head,
                )
                    .conversationHeadSha256
            val memoryBefore =
                VexLifeCurrentAcceptedSemanticProjection.read(
                    productHome = productHome,
                    threadRef = threadRef,
                )
            assertEquals(
                listOf(
                    statementRef,
                ),
                memoryBefore.statements.map {
                    it.statementRef
                },
            )

            val requestSearch =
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
                        ),
                )
            val backendProvider =
                VexLifeFederatedContinuitySourceLocator.BackendProvider {
                    address ->
                    require(
                        address.threadRef ==
                            threadRef
                    )
                    backend
                }
            fun search():
                VexLifeFederatedContinuitySourceLocator.Result =
                VexLifeFederatedContinuitySourceLocator.locate(
                    productHome = productHome,
                    request = requestSearch,
                    backendProvider = backendProvider,
                    threadAdmission =
                        VexLifeFederatedContinuitySourceLocator.ThreadAdmission {
                            address ->
                            policy
                                .read(
                                    address.threadRef,
                                )
                                .allowed
                        },
                )

            assertEquals(
                VexLifeFederatedContinuitySourceLocator.StateReturned,
                search().state,
            )

            val excluded =
                policy.realize(
                    VexLifeConversationHistoricalReachFamily.Exclude(
                        VexLifeConversationHistoricalReachFamily.ThreadRef(
                            threadRef,
                        ),
                    ),
                    changedAt =
                        Instant.parse(
                            "2026-11-29T22:31:00Z",
                        ),
                )
            assertEquals(
                false,
                excluded.allowed,
            )
            assertEquals(
                conversationHeadBefore,
                requireNotNull(
                    store.current().head,
                )
                    .conversationHeadSha256,
                "reach policy must not mutate canonical Conversation",
            )
            val memoryAfterExclude =
                VexLifeCurrentAcceptedSemanticProjection.read(
                    productHome = productHome,
                    threadRef = threadRef,
                )
            assertEquals(
                memoryBefore.statements,
                memoryAfterExclude.statements,
                "reach policy must not rewrite accepted Memory",
            )
            assertEquals(
                memoryBefore.semanticAuthorityHeadSha256,
                memoryAfterExclude.semanticAuthorityHeadSha256,
            )
            val excludedSearch =
                search()
            assertEquals(
                VexLifeFederatedContinuitySourceLocator.StateNotFound,
                excludedSearch.state,
            )
            assertEquals(
                emptyList(),
                excludedSearch.outcomes,
                "excluded thread must be absent from Vex historical search terrain",
            )
            assertEquals(
                emptyList(),
                excludedSearch.scannedThreadRefs,
            )

            val allowed =
                policy.realize(
                    VexLifeConversationHistoricalReachFamily.Allow(
                        VexLifeConversationHistoricalReachFamily.ThreadRef(
                            threadRef,
                        ),
                    ),
                    changedAt =
                        Instant.parse(
                            "2026-11-29T22:32:00Z",
                        ),
                )
            assertTrue(
                allowed.allowed,
            )
            val restored =
                search()
            assertEquals(
                VexLifeFederatedContinuitySourceLocator.StateReturned,
                restored.state,
            )
            assertEquals(
                1,
                restored.foundCandidateCount,
            )
            assertEquals(
                threadRef,
                restored
                    .outcomes
                    .filterIsInstance<VexLifeFederatedContinuitySourceLocator.Found>()
                    .single()
                    .threadRef,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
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
