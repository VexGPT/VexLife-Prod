package vexlife.conversation

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.continuity.VexLifeContinuity
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeConversationRetirementScopeTest {
    @Test
    fun scopeBindsVerifiedCurrentConversationIdentityWithoutPerformingEffects() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-conversation-retirement-scope-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )
        val address =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.self-development.retirement-scope",
                channelRef =
                    "channel.self-development.companion.retirement-scope",
            )

        try {
            val formed =
                CanonicalVexLifeHomeFixture.form(
                    home = productHome,
                    deviceSuffix = "retirement-scope-device",
                    lineageSuffix = "retirement-scope-lineage",
                )
            val store =
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = address.threadRef,
                    channelRef = address.channelRef,
                )
            store.withWriterLease(
                instanceRef =
                    "instance.vexlife.retirement-scope",
            ) {
                materializeAddress(
                    formedAt =
                        Instant.parse(
                            "2026-11-30T03:00:00Z",
                        ),
                )
            }

            val beforeSelection =
                VexLifeConversationRetirementScope.observe(
                    productHome = productHome,
                    address = address,
                )
            val expectedIdentity =
                VexLifeContinuity.HomeIdentity(
                    homeRef = formed.manifest.homeRef,
                    familyRef = formed.manifest.familyRef,
                    deviceRef = formed.manifest.currentDeviceRef,
                    companionLineageRef = formed.manifest.currentCompanionLineageRef,
                )

            assertEquals(
                expectedIdentity,
                beforeSelection.homeIdentity,
            )
            assertEquals(
                DirectConversationAddressDirectory.SourceMaterializedAddress,
                beforeSelection.addressSource,
            )
            assertEquals(
                "2026-11-30T03:00:00Z",
                beforeSelection.addressFormedAt,
            )
            assertFalse(
                beforeSelection.selected,
            )
            assertNull(
                beforeSelection.currentConversationHeadSha256,
            )
            assertNull(
                beforeSelection.priorConversationHeadSha256,
            )
            assertNull(
                beforeSelection.conversationSequence,
            )
            val canonical =
                VexLifeContinuity.coordinates(
                    identity = expectedIdentity,
                    threadRef = address.threadRef,
                )
            assertEquals(
                VexLifeConversationRetirementScope.CanonicalSources(
                    conversationRoot = canonical.conversationRoot,
                    contextRoot = canonical.contextRoot,
                    scoreRoot = canonical.scoreRoot,
                    dailyMemoryRoot = canonical.dailyMemoryRoot,
                ),
                beforeSelection.canonicalSources,
            )
            assertTrue(
                beforeSelection.canonicalSources.conversationRoot.startsWith(
                    "conversations/",
                ),
            )
            assertFalse(
                beforeSelection.effectsPerformed,
            )

            VexLifeConversationSelectionStore(
                productHome,
            )
                .select(
                    address.selection(),
                )

            store.withWriterLease(
                instanceRef =
                    "instance.vexlife.retirement-scope-turn",
            ) {
                val request =
                    beginRequest(
                        turnRef =
                            "turn.self-development.retirement-scope.001",
                        requestMessageRef =
                            "message.self-development.human.retirement-scope.001",
                        content = "Retirement scope currentness test.",
                        formedAt =
                            Instant.parse(
                                "2026-11-30T03:01:00Z",
                            ),
                    )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.self-development.companion.retirement-scope.001",
                        content = "Currentness captured without entering retirement effects.",
                        model = "default_model",
                        endpointOrigin = "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.vexlife-prod.model-runtime.retirement-scope",
                        invocationEvidenceRef =
                            "evidence.vexlife-prod.model-runtime-invocation.retirement-scope",
                        formedAt =
                            Instant.parse(
                                "2026-11-30T03:01:01Z",
                            ),
                    )
                val context =
                    CanonicalLivedContextFixture.write(
                        productHome = productHome,
                        request = request,
                        response = response,
                        formedAt =
                            Instant.parse(
                                "2026-11-30T03:01:02Z",
                            ),
                    )
                commitCompletedTurn(
                    request = request,
                    response = response,
                    contextSha256 = context.sha256,
                    formedAt =
                        Instant.parse(
                            "2026-11-30T03:01:03Z",
                        ),
                )
            }

            val current =
                VexLifeConversationRetirementScope.observe(
                    productHome = productHome,
                    address = address,
                )
            assertTrue(
                current.selected,
            )
            assertNotNull(
                current.currentConversationHeadSha256,
            )
            assertNull(
                current.priorConversationHeadSha256,
            )
            assertEquals(
                1L,
                current.conversationSequence,
            )
            assertFalse(
                current.effectsPerformed,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun missingOrMismatchedAddressCannotBecomeARetirementScope() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-conversation-retirement-scope-held-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )
        val threadRef =
            "thread.self-development.retirement-scope-existing"
        val channelRef =
            "channel.self-development.companion.retirement-scope-existing"

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "retirement-held-device",
                lineageSuffix = "retirement-held-lineage",
            )
            DirectConversationStore(
                productHome = productHome,
                threadRef = threadRef,
                channelRef = channelRef,
            )
                .withWriterLease(
                    instanceRef =
                        "instance.vexlife.retirement-scope-existing",
                ) {
                    materializeAddress(
                        formedAt =
                            Instant.parse(
                                "2026-11-30T03:10:00Z",
                            ),
                    )
                }

            assertFailsWith<IllegalArgumentException> {
                VexLifeConversationRetirementScope.observe(
                    productHome = productHome,
                    address =
                        VexLifeConversationRetirementFamily.Address(
                            threadRef = threadRef,
                            channelRef =
                                "channel.self-development.companion.retirement-scope-wrong",
                        ),
                )
            }
            assertFailsWith<IllegalArgumentException> {
                VexLifeConversationRetirementScope.observe(
                    productHome = productHome,
                    address =
                        VexLifeConversationRetirementFamily.Address(
                            threadRef =
                                "thread.self-development.retirement-scope-missing",
                            channelRef =
                                "channel.self-development.companion.retirement-scope-missing",
                        ),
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
