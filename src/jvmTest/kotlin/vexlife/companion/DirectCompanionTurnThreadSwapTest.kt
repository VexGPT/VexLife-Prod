package vexlife.companion

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import vexlife.conversation.DirectConversationStore
import vexlife.conversation.VexLifeConversationSelection
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.model.heretic.HereticModelCatalog
import vexlife.model.heretic.HereticModelConfiguration
import vexlife.model.heretic.HereticRuntimeQualification
import vexlife.model.heretic.HereticRuntimeRealization
import vexlife.model.heretic.HereticRuntimeState
import vexlife.service.VexLifeProdLocalSetup

class DirectCompanionTurnThreadSwapTest {
    @Test
    fun idempotencyIdentityIsStableInsideAddressAndDistinctAcrossThreads() {
        val a =
            VexLifeConversationSelection.Address(
                threadRef =
                    "thread.self-development.swap-a",
                channelRef =
                    "channel.self-development.companion.swap-a",
            )
        val b =
            VexLifeConversationSelection.Address(
                threadRef =
                    "thread.self-development.swap-b",
                channelRef =
                    "channel.self-development.companion.swap-b",
            )
        val key =
            "send.self-development.swap-same-key.001"

        val a1 =
            DirectCompanionTurn.requestMessageRefFor(
                idempotencyKey = key,
                address = a,
            )
        val a2 =
            DirectCompanionTurn.requestMessageRefFor(
                idempotencyKey = key,
                address = a,
            )
        val b1 =
            DirectCompanionTurn.requestMessageRefFor(
                idempotencyKey = key,
                address = b,
            )

        assertEquals(
            a1,
            a2,
        )
        assertNotEquals(
            a1,
            b1,
            "same human Send key in another Conversation must not alias the first thread",
        )
    }

    @Test
    fun frozenIntentAddressWinsOverLaterHookSelectionAndSwapBackResumesExactChain() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-direct-turn-thread-swap-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                "VexLife-Prod",
            )
        val a =
            VexLifeConversationSelection.Address(
                threadRef =
                    "thread.self-development.swap-live-a",
                channelRef =
                    "channel.self-development.companion.swap-live-a",
            )
        val b =
            VexLifeConversationSelection.Address(
                threadRef =
                    "thread.self-development.swap-live-b",
                channelRef =
                    "channel.self-development.companion.swap-live-b",
            )
        var providerCalls =
            0

        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "turn-swap-device",
                lineageSuffix = "turn-swap-lineage",
            )
            val setup =
                setup(
                    home,
                )
            val transport =
                DirectCompanionConnection.Transport {
                    _ ->
                    providerCalls +=
                        1
                    DirectCompanionConnection.HttpResult(
                        status = 200,
                        body =
                            """
                            {
                              "model": "default_model",
                              "choices": [
                                {
                                  "message": {
                                    "role": "assistant",
                                    "content": "Thread-specific reply $providerCalls."
                                  }
                                }
                              ]
                            }
                            """.trimIndent(),
                    )
                }

            val firstA =
                DirectCompanionTurn.performWithHooks(
                    setup = setup,
                    intent =
                        DirectCompanionTurn.Intent(
                            idempotencyKey =
                                "send.self-development.swap-live-a.001",
                            content =
                                "First A turn.",
                            conversationAddress =
                                a,
                        ),
                    hooks =
                        DirectCompanionTurn.Hooks(
                            transport =
                                transport,
                            conversationAddress = {
                                b
                            },
                            now = {
                                Instant.parse(
                                    "2026-11-29T22:40:00Z",
                                )
                            },
                        ),
                )

            val aAfterFirst =
                DirectConversationStore(
                    productHome = home,
                    threadRef = a.threadRef,
                    channelRef = a.channelRef,
                )
                    .current()
            val bBefore =
                DirectConversationStore(
                    productHome = home,
                    threadRef = b.threadRef,
                    channelRef = b.channelRef,
                )
                    .current()
            assertEquals(
                2,
                aAfterFirst.canonicalEvents.size,
            )
            assertNull(
                bBefore.head,
                "later hook selection must not move an already-admitted A turn to B",
            )
            assertEquals(
                a.threadRef,
                firstA.promptContextReceipt.threadRef,
            )
            val firstAHead =
                assertNotNull(
                    aAfterFirst.head,
                )

            val firstB =
                DirectCompanionTurn.performWithHooks(
                    setup = setup,
                    intent =
                        DirectCompanionTurn.Intent(
                            idempotencyKey =
                                "send.self-development.swap-live-b.001",
                            content =
                                "Now B.",
                            conversationAddress =
                                b,
                        ),
                    hooks =
                        DirectCompanionTurn.Hooks(
                            transport =
                                transport,
                            conversationAddress = {
                                a
                            },
                            now = {
                                Instant.parse(
                                    "2026-11-29T22:41:00Z",
                                )
                            },
                        ),
                )
            val bAfterFirst =
                DirectConversationStore(
                    productHome = home,
                    threadRef = b.threadRef,
                    channelRef = b.channelRef,
                )
                    .current()
            assertEquals(
                2,
                bAfterFirst.canonicalEvents.size,
            )
            assertEquals(
                b.threadRef,
                firstB.promptContextReceipt.threadRef,
            )
            val firstBHead =
                assertNotNull(
                    bAfterFirst.head,
                )
            assertEquals(
                firstAHead.conversationHeadSha256,
                assertNotNull(
                    DirectConversationStore(
                        productHome = home,
                        threadRef = a.threadRef,
                        channelRef = a.channelRef,
                    )
                        .current()
                        .head,
                )
                    .conversationHeadSha256,
                "advancing B must not move A",
            )

            val secondA =
                DirectCompanionTurn.performWithHooks(
                    setup = setup,
                    intent =
                        DirectCompanionTurn.Intent(
                            idempotencyKey =
                                "send.self-development.swap-live-a.002",
                            content =
                                "Return to A.",
                            conversationAddress =
                                a,
                        ),
                    hooks =
                        DirectCompanionTurn.Hooks(
                            transport =
                                transport,
                            conversationAddress = {
                                b
                            },
                            now = {
                                Instant.parse(
                                    "2026-11-29T22:42:00Z",
                                )
                            },
                        ),
                )
            val aAfterSecond =
                DirectConversationStore(
                    productHome = home,
                    threadRef = a.threadRef,
                    channelRef = a.channelRef,
                )
                    .current()
            assertEquals(
                4,
                aAfterSecond.canonicalEvents.size,
            )
            val secondAHead =
                assertNotNull(
                    aAfterSecond.head,
                )
            assertEquals(
                firstAHead.conversationHeadSha256,
                secondAHead.priorConversationHeadSha256,
                "swap back must continue A's exact prior head",
            )
            assertEquals(
                a.threadRef,
                secondA.promptContextReceipt.threadRef,
            )
            assertEquals(
                firstBHead.conversationHeadSha256,
                assertNotNull(
                    DirectConversationStore(
                        productHome = home,
                        threadRef = b.threadRef,
                        channelRef = b.channelRef,
                    )
                        .current()
                        .head,
                )
                    .conversationHeadSha256,
                "returning to A must leave B at its exact prior head",
            )
            assertEquals(
                3,
                providerCalls,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun setup(
        home: java.nio.file.Path,
    ): VexLifeProdLocalSetup.Result {
        val model =
            HereticModelCatalog.Models.Qwen27B
        val realization =
            requireNotNull(
                HereticRuntimeRealization.resolve(
                    model = model,
                    target = HereticRuntimeRealization.MacArm64,
                ),
            )
        return VexLifeProdLocalSetup.Result(
            state =
                "LOCAL_HERETIC_FOUNDATION_READY",
            productHome =
                home.toString(),
            homeDisposition =
                "EXISTING_HOME_PRESERVED",
            modelSelectionDisposition =
                "BOUND",
            managedPythonDisposition =
                "REUSED_VERIFIED",
            artifactDisposition =
                "REUSED_VERIFIED",
            environmentDisposition =
                "REUSED_VERIFIED",
            runtimeDisposition =
                "REUSED_EXACT_OWNED_MLX_RUNTIME",
            modelBindingDisposition =
                "BOUND_CURRENT",
            modelConfigurationState =
                HereticModelConfiguration.State.BoundProductModel,
            qualifiedRuntimeEvidence =
                HereticModelConfiguration.QualifiedRuntimeEvidence(
                    runtimeReceiptRef =
                        "receipt.vexlife-prod.heretic.turn-swap",
                    runtimeState =
                        HereticRuntimeState.Qualified,
                    modelRef =
                        model.modelRef,
                    realizationRef =
                        realization.realizationRef,
                    modelProfileRef =
                        realization.modelProfileRef,
                    artifactRef =
                        realization.artifact.artifactRef,
                    artifactContentSetSha256 =
                        realization.artifact.contentSetSha256,
                    runtimeAdapterRef =
                        realization.runtime.runtimeAdapterRef,
                    runtimeClass =
                        realization.runtime.runtimeClass,
                    endpoint =
                        realization.runtime.endpoint,
                    requestModel =
                        realization.runtime.requestModel,
                    qualification =
                        HereticRuntimeQualification.qualified(),
                    contextWindowTokens =
                        realization.runtime.livedLaunchProfile?.contextTokens,
                ),
            endpoint =
                realization.runtime.endpoint,
            requestModel =
                realization.runtime.requestModel,
        )
    }
}

// [VXG RealForever]
