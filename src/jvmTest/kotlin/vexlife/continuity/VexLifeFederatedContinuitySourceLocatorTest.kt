package vexlife.continuity

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import vexlife.conversation.CanonicalLivedContextFixture
import vexlife.conversation.DirectConversationIdentity
import vexlife.conversation.DirectConversationStore
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.memory.VexLifeCurrentMemoryReader

class VexLifeFederatedContinuitySourceLocatorTest {
    private data class ThreadFixture(
        val threadRef: String,
        val channelRef: String,
        val store: DirectConversationStore,
        val backend: VexLifeContinuitySourceLocator.InMemoryBackend,
    )

    @Test
    fun oneThreadHitAndCurrentMissesReturnSourceQualifiedResult() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-federated-locator-hit-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "federated-locator-device",
                lineageSuffix = "federated-locator-lineage",
            )
            val a =
                thread(
                    productHome = productHome,
                    suffix = "a",
                    human =
                        "We talked about a purple sand dollar on the beach.",
                    vex =
                        "That source belongs to thread A.",
                    formedAt =
                        Instant.parse(
                            "2026-11-29T21:00:00Z",
                        ),
                )
            val b =
                thread(
                    productHome = productHome,
                    suffix = "b",
                    human =
                        "The memory lattice can reconnect around deleted source.",
                    vex =
                        "The memory lattice relationship belongs to thread B.",
                    formedAt =
                        Instant.parse(
                            "2026-11-29T21:10:00Z",
                        ),
                )
            val c =
                thread(
                    productHome = productHome,
                    suffix = "c",
                    human =
                        "This thread discusses Android presentation structure.",
                    vex =
                        "No requested historical-source wording is present here.",
                    formedAt =
                        Instant.parse(
                            "2026-11-29T21:20:00Z",
                        ),
                )
            val backends =
                listOf(
                    a,
                    b,
                    c,
                )
                    .associate {
                        it.threadRef to
                            it.backend
                    }

            val result =
                VexLifeFederatedContinuitySourceLocator.locate(
                    productHome = productHome,
                    request =
                        VexLifeFederatedContinuitySourceLocator.Request(
                            queryTerms =
                                listOf(
                                    "memory",
                                    "lattice",
                                ),
                            speakerScope =
                                VexLifeContinuitySourceLocator.SpeakerScope.ANY,
                            excludedThreadRefs =
                                setOf(
                                    DirectConversationIdentity.ThreadRef,
                                ),
                            maximumThreads =
                                8,
                        ),
                    backendProvider =
                        VexLifeFederatedContinuitySourceLocator.BackendProvider {
                            address ->
                            requireNotNull(
                                backends[
                                    address.threadRef
                                ],
                            )
                        },
                )

            assertEquals(
                VexLifeFederatedContinuitySourceLocator.StateReturned,
                result.state,
            )
            assertEquals(
                0,
                result.frontierThreadCount,
            )
            assertEquals(
                1,
                result.foundCandidateCount,
            )
            assertTrue(
                !result.wholeHistoryHeadTraversalPerformed,
            )
            val found =
                assertIs<VexLifeFederatedContinuitySourceLocator.Found>(
                    result.outcomes.single {
                        it.threadRef ==
                            b.threadRef
                    },
                )
            assertEquals(
                b.channelRef,
                found.channelRef,
            )
            assertEquals(
                1,
                found.candidates.size,
            )
            val candidate =
                found.candidates.single()
            assertEquals(
                b.threadRef,
                candidate.requestEvent.threadRef,
            )
            assertEquals(
                b.channelRef,
                candidate.requestEvent.channelRef,
            )
            assertEquals(
                b.threadRef,
                candidate.responseEvent.threadRef,
            )
            assertEquals(
                b.channelRef,
                candidate.responseEvent.channelRef,
            )
            assertTrue(
                found.sourceLifecycleBindingRef.isNotBlank(),
            )
            assertTrue(
                result.outcomes
                    .filter {
                        it.threadRef !=
                            b.threadRef
                    }
                    .all {
                        it is
                            VexLifeFederatedContinuitySourceLocator.CurrentMiss
                    },
            )

            val projection =
                VexLifeFederatedConversationSourceProjection.project(
                    result = result,
                    availableTokens =
                        VexLifeContextRevisit.MaximumTokens,
                )
            assertTrue(
                projection.included,
            )
            assertEquals(
                VexLifeFederatedContinuitySourceLocator.StateReturned,
                projection.sourceSearchState,
            )
            assertEquals(
                listOf(
                    "turn.vexlife.browser-companion.federated.b",
                ),
                projection.returnedTurnRefs,
            )
            assertEquals(
                listOf(
                    candidate.requestEvent.eventRef,
                    candidate.responseEvent.eventRef,
                ),
                projection.returnedSourceRefs,
            )
            assertTrue(
                projection.content
                    .orEmpty()
                    .contains(
                        VexLifeFederatedConversationSourceProjection.Header,
                    ),
            )
            assertTrue(
                projection.content
                    .orEmpty()
                    .contains(
                        b.threadRef,
                    ),
            )
            assertTrue(
                projection.content
                    .orEmpty()
                    .contains(
                        "memory lattice",
                    ),
            )

            val noRoom =
                VexLifeFederatedConversationSourceProjection.project(
                    result = result,
                    availableTokens =
                        1,
                )
            assertTrue(
                !noRoom.included,
            )
            assertEquals(
                listOf(
                    "turn.vexlife.browser-companion.federated.b",
                ),
                noRoom.boundedOutTurnRefs,
            )
            assertEquals(
                emptyList(),
                noRoom.returnedTurnRefs,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun exhaustiveCurrentMissMaySayNotFoundButFrontierOrFallbackForcesPartial() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-federated-locator-frontier-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "federated-frontier-device",
                lineageSuffix = "federated-frontier-lineage",
            )
            val a =
                thread(
                    productHome = productHome,
                    suffix = "frontier-a",
                    human =
                        "Apples belong in this thread.",
                    vex =
                        "Thread A contains apples.",
                    formedAt =
                        Instant.parse(
                            "2026-11-29T21:30:00Z",
                        ),
                )
            val b =
                thread(
                    productHome = productHome,
                    suffix = "frontier-b",
                    human =
                        "Bananas belong in this thread.",
                    vex =
                        "Thread B contains bananas.",
                    formedAt =
                        Instant.parse(
                            "2026-11-29T21:31:00Z",
                        ),
                )
            val backends =
                mapOf(
                    a.threadRef to
                        a.backend,
                    b.threadRef to
                        b.backend,
                )

            val exhaustiveMiss =
                VexLifeFederatedContinuitySourceLocator.locate(
                    productHome = productHome,
                    request =
                        VexLifeFederatedContinuitySourceLocator.Request(
                            queryTerms =
                                listOf(
                                    "oranges",
                                ),
                            speakerScope =
                                VexLifeContinuitySourceLocator.SpeakerScope.ANY,
                            excludedThreadRefs =
                                setOf(
                                    DirectConversationIdentity.ThreadRef,
                                ),
                        ),
                    backendProvider =
                        VexLifeFederatedContinuitySourceLocator.BackendProvider {
                            address ->
                            requireNotNull(
                                backends[
                                    address.threadRef
                                ],
                            )
                        },
                )
            assertEquals(
                VexLifeFederatedContinuitySourceLocator.StateNotFound,
                exhaustiveMiss.state,
            )
            assertEquals(
                0,
                exhaustiveMiss.frontierThreadCount,
            )
            assertTrue(
                exhaustiveMiss.outcomes.all {
                    it is
                        VexLifeFederatedContinuitySourceLocator.CurrentMiss
                },
            )

            val bounded =
                VexLifeFederatedContinuitySourceLocator.locate(
                    productHome = productHome,
                    request =
                        VexLifeFederatedContinuitySourceLocator.Request(
                            queryTerms =
                                listOf(
                                    "apples",
                                ),
                            speakerScope =
                                VexLifeContinuitySourceLocator.SpeakerScope.ANY,
                            excludedThreadRefs =
                                setOf(
                                    DirectConversationIdentity.ThreadRef,
                                ),
                            preferredThreadRefs =
                                listOf(
                                    a.threadRef,
                                ),
                            maximumThreads =
                                1,
                        ),
                    backendProvider =
                        VexLifeFederatedContinuitySourceLocator.BackendProvider {
                            address ->
                            requireNotNull(
                                backends[
                                    address.threadRef
                                ],
                            )
                        },
                )
            assertEquals(
                VexLifeFederatedContinuitySourceLocator.StatePartial,
                bounded.state,
                "a hit with an unscanned thread frontier is not exhaustive",
            )
            assertEquals(
                listOf(
                    a.threadRef,
                ),
                bounded.scannedThreadRefs,
            )
            assertEquals(
                1,
                bounded.frontierThreadCount,
            )
            assertEquals(
                listOf(
                    b.threadRef,
                ),
                bounded.frontierThreadRefs,
            )
            assertEquals(
                1,
                bounded.foundCandidateCount,
            )
            val boundedProjection =
                VexLifeFederatedConversationSourceProjection.project(
                    result = bounded,
                    availableTokens =
                        VexLifeContextRevisit.MaximumTokens,
                )
            assertTrue(
                boundedProjection.included,
            )
            assertEquals(
                VexLifeFederatedContinuitySourceLocator.StatePartial,
                boundedProjection.sourceSearchState,
            )
            assertEquals(
                listOf(
                    b.threadRef,
                ),
                boundedProjection.frontierThreadRefs,
            )
            assertEquals(
                1,
                boundedProjection.frontierThreadCount,
            )
            assertTrue(
                boundedProjection.content
                    .orEmpty()
                    .contains(
                        "PARTIAL",
                    ),
            )

            val fallback =
                VexLifeFederatedContinuitySourceLocator.locate(
                    productHome = productHome,
                    request =
                        VexLifeFederatedContinuitySourceLocator.Request(
                            queryTerms =
                                listOf(
                                    "oranges",
                                ),
                            speakerScope =
                                VexLifeContinuitySourceLocator.SpeakerScope.ANY,
                            excludedThreadRefs =
                                setOf(
                                    DirectConversationIdentity.ThreadRef,
                                ),
                            preferredThreadRefs =
                                listOf(
                                    a.threadRef,
                                    b.threadRef,
                                ),
                            maximumThreads =
                                2,
                        ),
                    backendProvider =
                        VexLifeFederatedContinuitySourceLocator.BackendProvider {
                            address ->
                            if (
                                address.threadRef ==
                                b.threadRef
                            ) {
                                VexLifeContinuitySourceLocator.InMemoryBackend()
                            } else {
                                requireNotNull(
                                    backends[
                                        address.threadRef
                                    ],
                                )
                            }
                        },
                )
            assertEquals(
                VexLifeFederatedContinuitySourceLocator.StatePartial,
                fallback.state,
                "one thread whose Locator generation is absent prevents global NOT_FOUND",
            )
            val bFallback =
                assertIs<VexLifeFederatedContinuitySourceLocator.FallbackRequired>(
                    fallback.outcomes.single {
                        it.threadRef ==
                            b.threadRef
                    },
                )
            assertEquals(
                VexLifeContinuitySourceLocator.FallbackReason.ABSENT,
                bFallback.reason,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun thread(
        productHome: java.nio.file.Path,
        suffix: String,
        human: String,
        vex: String,
        formedAt: Instant,
    ): ThreadFixture {
        val threadRef =
            "thread.self-development.federated-$suffix"
        val channelRef =
            "channel.self-development.companion.federated-$suffix"
        val store =
            DirectConversationStore(
                productHome = productHome,
                threadRef = threadRef,
                channelRef = channelRef,
            )
        store.withWriterLease(
            instanceRef =
                "instance.vexlife-prod.federated-fixture.$suffix",
        ) {
            val request =
                beginRequest(
                    turnRef =
                        "turn.vexlife.browser-companion.federated.$suffix",
                    requestMessageRef =
                        "message.federated.human.$suffix",
                    content =
                        human,
                    formedAt =
                        formedAt,
                )
            val response =
                appendResponse(
                    request = request,
                    responseMessageRef =
                        "message.federated.vex.$suffix",
                    content =
                        vex,
                    model =
                        "default_model",
                    endpointOrigin =
                        "http://127.0.0.1:8765",
                    runtimeObservationRef =
                        "observation.vexlife-prod.federated.$suffix",
                    invocationEvidenceRef =
                        "evidence.vexlife-prod.federated.$suffix",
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
                "instance.vexlife-prod.federated-index.$suffix",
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

        return ThreadFixture(
            threadRef = threadRef,
            channelRef = channelRef,
            store = store,
            backend = backend,
        )
    }
}

// [VXG RealForever]
