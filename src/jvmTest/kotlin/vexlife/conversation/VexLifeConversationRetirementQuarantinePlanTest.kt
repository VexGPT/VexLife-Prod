package vexlife.conversation

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import vexlife.artifact.VexLifeLocalArtifact
import vexlife.artifact.VexLifeLocalArtifactStore
import vexlife.home.CanonicalVexLifeHomeFixture

class VexLifeConversationRetirementQuarantinePlanTest {
    @Test
    fun markerBoundPlanFindsOwnerCoordinatesWithoutMovingBytesAndPreservesSharedArtifact() {
        val parent =
            Files.createTempDirectory(
                "vexlife-retirement-quarantine-plan-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val retiring =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-quarantine.target",
                channelRef =
                    "channel.retirement-quarantine.target",
            )
        val surviving =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-quarantine.surviving",
                channelRef =
                    "channel.retirement-quarantine.surviving",
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "retirement-quarantine-device",
                lineageSuffix = "retirement-quarantine-lineage",
            )
            materialize(
                home = home,
                address = retiring,
                suffix = "target",
            )
            materialize(
                home = home,
                address = surviving,
                suffix = "surviving",
            )
            VexLifeConversationSelectionStore(
                home,
            )
                .select(
                    surviving.selection(),
                )

            val artifactStore =
                VexLifeLocalArtifactStore(
                    home,
                )
            val original =
                artifactStore.storeOriginal(
                    "shared-quarantine-resource"
                        .toByteArray(),
                )
            val projection =
                artifactStore.storeTextProjection(
                    artifactRef =
                        original.artifactRef,
                    converterRef =
                        "converter.retirement-quarantine.test",
                    text =
                        "shared quarantine projection",
                )
            val attachment =
                VexLifeLocalArtifact.RequestAttachment(
                    artifactRef =
                        original.artifactRef,
                    projectionRef =
                        projection.projectionRef,
                    displayName =
                        "shared.txt",
                )
            completedTurn(
                home = home,
                address = retiring,
                suffix = "target",
                baseTime =
                    Instant.parse(
                        "2026-11-30T06:00:00Z",
                    ),
                artifactStore =
                    artifactStore,
                attachment =
                    attachment,
            )
            completedTurn(
                home = home,
                address = surviving,
                suffix = "surviving",
                baseTime =
                    Instant.parse(
                        "2026-11-30T06:01:00Z",
                    ),
                artifactStore =
                    artifactStore,
                attachment =
                    attachment.copy(
                        displayName =
                            "shared-surviving.txt",
                    ),
            )

            val retirementPlan =
                VexLifeConversationRetirementPlan.form(
                    productHome = home,
                    address = retiring,
                )
            val begun =
                VexLifeConversationRetirementOwner.beginNonSelected(
                    productHome = home,
                    plan = retirementPlan,
                    effect =
                        VexLifeConversationRetirementFamily.Effect.Retire(
                            retiring,
                        ),
                    runtimeTurnState =
                        VexLifeConversationTurnFamily.Ready,
                    instanceRef =
                        "instance.retirement-quarantine.frontier",
                    retirementRef =
                        "retirement.conversation.quarantine.001",
                    retiredAt =
                        Instant.parse(
                            "2026-11-30T06:02:00Z",
                        ),
                )

            assertNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = home,
                    threadRef = retiring.threadRef,
                ),
            )
            val trash =
                parent.resolve(
                    ".vexlife-trash",
                )
            assertFalse(
                Files.exists(
                    trash,
                ),
            )

            val withoutRuntimeObservation =
                VexLifeConversationRetirementQuarantinePlan.form(
                    productHome = home,
                    marker = begun.marker,
                )
            assertEquals(
                VexLifeConversationRetirementQuarantinePlan.StateReady,
                withoutRuntimeObservation.state,
                "surviving request custody already proves shared artifact/projection retention",
            )
            assertTrue(
                withoutRuntimeObservation.heldReasons.isEmpty(),
            )
            assertEquals(
                VexLifeConversationRetirementQuarantinePlan.ArtifactRetainSurvivingRequest,
                withoutRuntimeObservation.artifactDecisions.single().artifactDisposition,
            )

            val quarantine =
                VexLifeConversationRetirementQuarantinePlan.form(
                    productHome = home,
                    marker = begun.marker,
                    artifactRuntimeRetentionOrNull =
                        VexLifeConversationRetirementQuarantinePlan.ArtifactRuntimeRetention(
                            stagingInFlight = false,
                            sendLeased = false,
                            resources =
                                emptyList(),
                        ),
                )

            assertEquals(
                VexLifeConversationRetirementQuarantinePlan.StateReady,
                quarantine.state,
            )
            assertTrue(
                quarantine.heldReasons.isEmpty(),
            )
            assertFalse(
                quarantine.effectsPerformed,
            )
            assertEquals(
                begun.planReceipt.planRef,
                quarantine.preparedPlanRef,
            )
            assertEquals(
                begun.planReceipt.planSha256,
                quarantine.preparedPlanSha256,
            )
            assertFalse(
                Files.exists(
                    trash,
                ),
                "read-only quarantine planning must not create Trash",
            )

            val conversationMove =
                quarantine.payloadMoves.single {
                    it.ownerRef ==
                        "owner.vexlife-prod.conversation"
                }
            assertEquals(
                retirementPlan.scope.canonicalSources.conversationRoot,
                conversationMove.sourceRelativePath,
            )
            assertTrue(
                conversationMove.required,
            )
            assertTrue(
                conversationMove.presentNow,
            )

            assertTrue(
                quarantine.payloadMoves.any {
                    it.ownerRef ==
                        "owner.vexlife-prod.request-resource-binding" &&
                        it.presentNow
                },
            )
            val runtimeEvidence =
                quarantine.payloadMoves.single {
                    it.ownerRef ==
                        "owner.vexlife-prod.turn-context-runtime-evidence"
                }
            assertEquals(
                "runtime/vexlife-prod/turn-evidence/turn.retirement-quarantine.target.json",
                runtimeEvidence.sourceRelativePath,
            )
            assertFalse(
                runtimeEvidence.required,
            )
            assertFalse(
                runtimeEvidence.presentNow,
            )

            val decision =
                quarantine.artifactDecisions.single()
            assertEquals(
                original.artifactRef,
                decision.artifactRef,
            )
            assertEquals(
                projection.projectionRef,
                decision.projectionRef,
            )
            assertEquals(
                VexLifeConversationRetirementQuarantinePlan.ArtifactRetainSurvivingRequest,
                decision.artifactDisposition,
            )
            assertEquals(
                VexLifeConversationRetirementQuarantinePlan.ArtifactRetainSurvivingRequest,
                decision.projectionDisposition,
            )
            assertTrue(
                Files.exists(
                    home.resolve(
                        decision.artifactByteRelativePath,
                    ),
                ),
            )
            assertTrue(
                Files.exists(
                    home.resolve(
                        decision.projectionRelativePath,
                    ),
                ),
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun unknownOrBusyDraftCustodyHoldsUnderlyingArtifactMovement() {
        val parent =
            Files.createTempDirectory(
                "vexlife-retirement-quarantine-plan-runtime-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val target =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-quarantine.runtime-target",
                channelRef =
                    "channel.retirement-quarantine.runtime-target",
            )
        val selected =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-quarantine.runtime-selected",
                channelRef =
                    "channel.retirement-quarantine.runtime-selected",
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "retirement-quarantine-runtime-device",
                lineageSuffix = "retirement-quarantine-runtime-lineage",
            )
            materialize(
                home = home,
                address = target,
                suffix = "runtime-target",
            )
            materialize(
                home = home,
                address = selected,
                suffix = "runtime-selected",
            )
            VexLifeConversationSelectionStore(
                home,
            )
                .select(
                    selected.selection(),
                )
            val store =
                VexLifeLocalArtifactStore(
                    home,
                )
            val original =
                store.storeOriginal(
                    "target-only-quarantine-resource"
                        .toByteArray(),
                )
            val projection =
                store.storeTextProjection(
                    artifactRef =
                        original.artifactRef,
                    converterRef =
                        "converter.retirement-quarantine.runtime-test",
                    text =
                        "target only projection",
                )
            val attachment =
                VexLifeLocalArtifact.RequestAttachment(
                    artifactRef =
                        original.artifactRef,
                    projectionRef =
                        projection.projectionRef,
                    displayName =
                        "target-only.txt",
                )
            completedTurn(
                home = home,
                address = target,
                suffix = "runtime-target",
                baseTime =
                    Instant.parse(
                        "2026-11-30T06:10:00Z",
                    ),
                artifactStore =
                    store,
                attachment =
                    attachment,
            )
            val plan =
                VexLifeConversationRetirementPlan.form(
                    productHome = home,
                    address = target,
                )
            val begun =
                VexLifeConversationRetirementOwner.beginNonSelected(
                    productHome = home,
                    plan = plan,
                    effect =
                        VexLifeConversationRetirementFamily.Effect.Retire(
                            target,
                        ),
                    runtimeTurnState =
                        VexLifeConversationTurnFamily.Ready,
                    instanceRef =
                        "instance.retirement-quarantine.runtime-frontier",
                    retirementRef =
                        "retirement.conversation.quarantine.runtime.001",
                )

            val unknown =
                VexLifeConversationRetirementQuarantinePlan.form(
                    productHome = home,
                    marker = begun.marker,
                )
            assertEquals(
                VexLifeConversationRetirementQuarantinePlan.StateHeld,
                unknown.state,
            )
            assertTrue(
                "ARTIFACT_RUNTIME_RETENTION_UNKNOWN" in
                    unknown.heldReasons,
            )
            assertEquals(
                VexLifeConversationRetirementQuarantinePlan.ArtifactHeldRuntimeUnknown,
                unknown.artifactDecisions.single().artifactDisposition,
            )

            val busy =
                VexLifeConversationRetirementQuarantinePlan.form(
                    productHome = home,
                    marker = begun.marker,
                    artifactRuntimeRetentionOrNull =
                        VexLifeConversationRetirementQuarantinePlan.ArtifactRuntimeRetention(
                            stagingInFlight = true,
                            sendLeased = false,
                            resources =
                                listOf(
                                    VexLifeConversationRetirementQuarantinePlan.RuntimeResource(
                                        artifactRef =
                                            original.artifactRef,
                                        projectionRefOrNull =
                                            projection.projectionRef,
                                    ),
                                ),
                        ),
                )
            assertEquals(
                VexLifeConversationRetirementQuarantinePlan.StateHeld,
                busy.state,
            )
            assertEquals(
                VexLifeConversationRetirementQuarantinePlan.ArtifactHeldRuntimeBusy,
                busy.artifactDecisions.single().artifactDisposition,
            )

            val retainedDraft =
                VexLifeConversationRetirementQuarantinePlan.form(
                    productHome = home,
                    marker = begun.marker,
                    artifactRuntimeRetentionOrNull =
                        VexLifeConversationRetirementQuarantinePlan.ArtifactRuntimeRetention(
                            stagingInFlight = false,
                            sendLeased = false,
                            resources =
                                listOf(
                                    VexLifeConversationRetirementQuarantinePlan.RuntimeResource(
                                        artifactRef =
                                            original.artifactRef,
                                        projectionRefOrNull =
                                            projection.projectionRef,
                                    ),
                                ),
                        ),
                )
            assertEquals(
                VexLifeConversationRetirementQuarantinePlan.StateReady,
                retainedDraft.state,
            )
            assertEquals(
                VexLifeConversationRetirementQuarantinePlan.ArtifactRetainDraft,
                retainedDraft.artifactDecisions.single().artifactDisposition,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun materialize(
        home: java.nio.file.Path,
        address: VexLifeConversationRetirementFamily.Address,
        suffix: String,
    ) {
        DirectConversationStore(
            productHome = home,
            threadRef = address.threadRef,
            channelRef = address.channelRef,
        )
            .withWriterLease(
                instanceRef =
                    "instance.retirement-quarantine.materialize." +
                        suffix,
            ) {
                materializeAddress(
                    formedAt =
                        Instant.parse(
                            "2026-11-30T05:59:00Z",
                        ),
                )
            }
    }

    private fun completedTurn(
        home: java.nio.file.Path,
        address: VexLifeConversationRetirementFamily.Address,
        suffix: String,
        baseTime: Instant,
        artifactStore: VexLifeLocalArtifactStore,
        attachment: VexLifeLocalArtifact.RequestAttachment,
    ) {
        DirectConversationStore(
            productHome = home,
            threadRef = address.threadRef,
            channelRef = address.channelRef,
        )
            .withWriterLease(
                instanceRef =
                    "instance.retirement-quarantine.turn." +
                        suffix,
            ) {
                val request =
                    beginRequest(
                        turnRef =
                            "turn.retirement-quarantine." +
                                suffix,
                        requestMessageRef =
                            "message.retirement-quarantine.human." +
                                suffix,
                        content =
                            "Quarantine request " +
                                suffix,
                        formedAt =
                            baseTime,
                    )
                artifactStore.bindRequest(
                    request = request,
                    attachments =
                        listOf(
                            attachment,
                        ),
                )
                val response =
                    appendResponse(
                        request = request,
                        responseMessageRef =
                            "message.retirement-quarantine.vex." +
                                suffix,
                        content =
                            "Quarantine response " +
                                suffix,
                        model =
                            "default_model",
                        endpointOrigin =
                            "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.retirement-quarantine." +
                                suffix,
                        invocationEvidenceRef =
                            "evidence.retirement-quarantine." +
                                suffix,
                        formedAt =
                            baseTime.plusSeconds(
                                1,
                            ),
                    )
                val context =
                    CanonicalLivedContextFixture.write(
                        productHome = home,
                        request = request,
                        response = response,
                        formedAt =
                            baseTime.plusSeconds(
                                2,
                            ),
                    )
                commitCompletedTurn(
                    request = request,
                    response = response,
                    contextSha256 =
                        context.sha256,
                    formedAt =
                        baseTime.plusSeconds(
                            3,
                        ),
                )
            }
    }
}

// [VXG RealForever]
