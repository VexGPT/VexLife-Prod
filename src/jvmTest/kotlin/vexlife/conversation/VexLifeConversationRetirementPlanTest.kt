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
import vexlife.continuity.VexLifeWorkingFocus
import vexlife.continuity.VexLifeWorkingFocusOwner
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.model.VexLifeVisualInputQualification
import vexlife.model.heretic.HereticModelCatalog

class VexLifeConversationRetirementPlanTest {
    @Test
    fun planComposesOwnerRefsAndSharedResourceAccountingWithoutAdmittingDestruction() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-conversation-retirement-plan-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )
        val retiring =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.self-development.retirement-plan",
                channelRef =
                    "channel.self-development.companion.retirement-plan",
            )
        val surviving =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.self-development.retirement-surviving",
                channelRef =
                    "channel.self-development.companion.retirement-surviving",
            )

        try {
            val formed =
                CanonicalVexLifeHomeFixture.form(
                    home = productHome,
                    deviceSuffix = "retirement-plan-device",
                    lineageSuffix = "retirement-plan-lineage",
                )

            materialize(
                productHome = productHome,
                address = retiring,
                formedAt =
                    Instant.parse(
                        "2026-11-30T04:00:00Z",
                    ),
            )
            materialize(
                productHome = productHome,
                address = surviving,
                formedAt =
                    Instant.parse(
                        "2026-11-30T04:00:01Z",
                    ),
            )
            VexLifeConversationSelectionStore(
                productHome,
            )
                .select(
                    retiring.selection(),
                )

            VexLifeConversationHistoricalReachStore(
                productHome,
            )
                .realize(
                    control =
                        VexLifeConversationHistoricalReachFamily.Exclude(
                            VexLifeConversationHistoricalReachFamily.ThreadRef(
                                retiring.threadRef,
                            ),
                        ),
                    changedAt =
                        Instant.parse(
                            "2026-11-30T04:00:02Z",
                        ),
                )

            val focus =
                VexLifeWorkingFocusOwner(
                    productHome,
                )
                    .setCurrent(
                        draft =
                            VexLifeWorkingFocus.Draft(
                                lineageRef =
                                    formed.manifest.currentCompanionLineageRef,
                                threadRef =
                                    retiring.threadRef,
                                formationRef =
                                    "receipt.retirement-plan.focus.001",
                                priorRevisionRefOrNull =
                                    null,
                                subjectScopeRefs =
                                    listOf(
                                        "subject.retirement-plan",
                                    ),
                                objective =
                                    "Keep the retirement-plan test focus current.",
                                currentQuestionOrNull =
                                    null,
                                retainedRelationships =
                                    emptyList(),
                                openEdges =
                                    emptyList(),
                                nextProbeOrNull =
                                    null,
                                sourceBindingRefs =
                                    listOf(
                                        "binding.retirement-plan.focus.001",
                                    ),
                                sourceRefs =
                                    listOf(
                                        "source.retirement-plan.focus.001",
                                    ),
                            ),
                        formedAt =
                            Instant.parse(
                                "2026-11-30T04:00:03Z",
                            ),
                    )
                    .current

            val artifactStore =
                VexLifeLocalArtifactStore(
                    productHome,
                )
            val original =
                artifactStore.storeOriginal(
                    "shared retirement resource".toByteArray(),
                )
            val projection =
                artifactStore.storeStaticImageProjection(
                    artifactRef =
                        original.artifactRef,
                    adapterRef =
                        "adapter.vexlife-prod.static-image.retirement-plan.v1",
                    mediaType =
                        "image/png",
                    widthPixels =
                        512,
                    heightPixels =
                        512,
                )

            val retiringRequest =
                completedTurn(
                    productHome = productHome,
                    address = retiring,
                    instanceRef =
                        "instance.vexlife.retirement-plan.retiring",
                    turnRef =
                        "turn.retirement-plan.001",
                    requestMessageRef =
                        "message.retirement-plan.human.001",
                    responseMessageRef =
                        "message.retirement-plan.vex.001",
                    requestText =
                        "Use the shared resource in the retiring thread.",
                    responseText =
                        "Retiring response.",
                    formedAt =
                        Instant.parse(
                            "2026-11-30T04:01:00Z",
                        ),
                    artifactStore =
                        artifactStore,
                    attachment =
                        VexLifeLocalArtifact.RequestAttachment(
                            artifactRef =
                                original.artifactRef,
                            projectionRef =
                                projection.projectionRef,
                            displayName =
                                "retiring.txt",
                        ),
                )
            val visualInterpretation =
                artifactStore.storeVisualInterpretation(
                    request = retiringRequest,
                    attachment =
                        VexLifeLocalArtifact.RequestAttachment(
                            artifactRef =
                                original.artifactRef,
                            projectionRef =
                                projection.projectionRef,
                            displayName =
                                "retiring.txt",
                        ),
                    interpreterRef =
                        "interpreter.vexlife-prod.retirement-plan.v1",
                    evidence =
                        VexLifeVisualInputQualification.QualifiedRuntimeEvidence(
                            evidenceRef =
                                "evidence.vexlife-prod.visual.retirement-plan.001",
                            modelRef =
                                HereticModelCatalog.Models.Qwen4B.modelRef,
                            artifactRef =
                                HereticModelCatalog.Models.Qwen4B.identity.artifactSetRef,
                            artifactContentSetSha256 =
                                HereticModelCatalog.Models.Qwen4B.identity.artifactContentSetSha256,
                            environmentFingerprintSha256 =
                                "b".repeat(
                                    64,
                                ),
                        ),
                    text =
                        "A shared retirement-plan image.",
                )

            val survivingRequest =
                completedTurn(
                    productHome = productHome,
                    address = surviving,
                    instanceRef =
                        "instance.vexlife.retirement-plan.surviving",
                    turnRef =
                        "turn.retirement-surviving.001",
                    requestMessageRef =
                        "message.retirement-surviving.human.001",
                    responseMessageRef =
                        "message.retirement-surviving.vex.001",
                    requestText =
                        "Reuse the same shared resource in the surviving thread.",
                    responseText =
                        "Surviving response.",
                    formedAt =
                        Instant.parse(
                            "2026-11-30T04:02:00Z",
                        ),
                    artifactStore =
                        artifactStore,
                    attachment =
                        VexLifeLocalArtifact.RequestAttachment(
                            artifactRef =
                                original.artifactRef,
                            projectionRef =
                                projection.projectionRef,
                            displayName =
                                "surviving.txt",
                        ),
                )

            val plan =
                VexLifeConversationRetirementPlan.form(
                    productHome = productHome,
                    address = retiring,
                )

            assertTrue(
                plan.scope.selected,
            )
            assertEquals(
                "IDLE",
                plan.writerCustody.state,
            )
            assertFalse(
                plan.historicalReach.allowed,
            )
            assertTrue(
                plan.historicalReach.explicit,
            )
            assertEquals(
                "2026-11-30T04:00:02Z",
                plan.historicalReach.changedAt,
            )
            assertNull(
                plan.workingContinuityOrNull,
            )
            assertNull(
                plan.workingCycleOrNull,
            )

            val plannedFocus =
                assertNotNull(
                    plan.workingFocusOrNull,
                )
            assertEquals(
                focus.stateRef,
                plannedFocus.stateRef,
            )
            assertEquals(
                focus.state.semanticFingerprint,
                plannedFocus.stateFingerprint,
            )
            assertEquals(
                focus.revisionRefOrNull,
                plannedFocus.revisionRefOrNull,
            )

            assertEquals(
                plan.scope.currentConversationHeadSha256,
                plan.memoryFrontier.conversationHeadSha256,
            )
            assertEquals(
                plan.scope.priorConversationHeadSha256,
                plan.memoryFrontier.priorConversationHeadSha256,
            )
            assertEquals(
                plan.scope.conversationSequence,
                plan.memoryFrontier.conversationSequence,
            )
            assertNull(
                plan.memoryFrontier.dailyDreamHeadSha256,
            )
            assertNull(
                plan.memoryFrontier.dailySourceConversationHeadSha256,
            )
            assertNull(
                plan.memoryFrontier.dailySourceScoreHeadSha256,
            )
            assertNull(
                plan.memoryFrontier.dailySourceSemanticAuthorityHeadSha256,
            )

            assertEquals(
                "EMPTY",
                plan.acceptedSemantic.state,
            )
            assertTrue(
                plan.acceptedSemantic.statementRefs.isEmpty(),
            )
            assertTrue(
                plan.acceptedSemantic.crossThreadObservationMustReobserve,
                "retiring even an EMPTY semantic thread changes cross-thread thread-source observation",
            )

            assertEquals(
                listOf(
                    "turn.retirement-plan.001",
                ),
                plan.turnRefs,
            )

            val resource =
                plan.requestResources.single()
            assertEquals(
                retiringRequest.eventRef,
                resource.requestEventRef,
            )
            assertEquals(
                retiringRequest.eventHash,
                resource.requestEventHash,
            )
            assertEquals(
                VexLifeLocalArtifact.requestResourceRef(
                    requestEventHash =
                        retiringRequest.eventHash,
                    ordinal =
                        1,
                ),
                resource.requestResourceRef,
            )
            assertEquals(
                original.artifactRef,
                resource.artifactRef,
            )
            assertEquals(
                projection.projectionRef,
                resource.projectionRef,
            )
            assertEquals(
                visualInterpretation.interpretationRef,
                resource.visualInterpretationRefOrNull,
            )
            assertEquals(
                visualInterpretation.interpretationSha256,
                resource.visualInterpretationSha256OrNull,
            )
            assertEquals(
                listOf(
                    survivingRequest.eventHash,
                ),
                resource.survivingArtifactRequestEventHashes,
            )
            assertEquals(
                listOf(
                    survivingRequest.eventHash,
                ),
                resource.survivingProjectionRequestEventHashes,
            )
            assertTrue(
                resource.originalArtifactShared,
            )
            assertTrue(
                resource.projectionShared,
            )

            assertTrue(
                plan.locatorInvalidation.required,
            )
            assertEquals(
                retiring.threadRef,
                plan.locatorInvalidation.threadRef,
            )
            assertEquals(
                plan.scope.currentConversationHeadSha256,
                plan.locatorInvalidation.sourceConversationHeadSha256,
            )
            assertTrue(
                plan.runtimeTurnAdmissionRequired,
            )
            assertFalse(
                plan.destructiveRealizationAdmitted,
            )
            assertFalse(
                plan.effectsPerformed,
            )
            assertTrue(
                plan.addressDirectoryCount >=
                    3,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun activeWriterCustodyIsObservedButNeverConvertedIntoDestructiveAdmission() {
        val parent =
            Files.createTempDirectory(
                "vexlife-prod-conversation-retirement-plan-writer-",
            )
                .toAbsolutePath()
        val productHome =
            parent.resolve(
                ".vexlife",
            )
        val address =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.self-development.retirement-writer",
                channelRef =
                    "channel.self-development.companion.retirement-writer",
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = productHome,
                deviceSuffix = "retirement-writer-device",
                lineageSuffix = "retirement-writer-lineage",
            )
            val store =
                DirectConversationStore(
                    productHome = productHome,
                    threadRef = address.threadRef,
                    channelRef = address.channelRef,
                )
            store.withWriterLease(
                instanceRef =
                    "instance.vexlife.retirement-writer.active",
            ) {
                materializeAddress(
                    formedAt =
                        Instant.parse(
                            "2026-11-30T04:10:00Z",
                        ),
                )

                val plan =
                    VexLifeConversationRetirementPlan.form(
                        productHome = productHome,
                        address = address,
                    )

                assertEquals(
                    "ACTIVE",
                    plan.writerCustody.state,
                )
                assertEquals(
                    "instance.vexlife.retirement-writer.active",
                    plan.writerCustody.instanceRef,
                )
                assertFalse(
                    plan.destructiveRealizationAdmitted,
                )
                assertTrue(
                    plan.runtimeTurnAdmissionRequired,
                )
            }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    private fun materialize(
        productHome: java.nio.file.Path,
        address: VexLifeConversationRetirementFamily.Address,
        formedAt: Instant,
    ) {
        DirectConversationStore(
            productHome = productHome,
            threadRef = address.threadRef,
            channelRef = address.channelRef,
        )
            .withWriterLease(
                instanceRef =
                    "instance.vexlife.materialize." +
                        address.threadRef
                            .substringAfterLast(
                                ".",
                            ),
            ) {
                materializeAddress(
                    formedAt = formedAt,
                )
            }
    }

    private fun completedTurn(
        productHome: java.nio.file.Path,
        address: VexLifeConversationRetirementFamily.Address,
        instanceRef: String,
        turnRef: String,
        requestMessageRef: String,
        responseMessageRef: String,
        requestText: String,
        responseText: String,
        formedAt: Instant,
        artifactStore: VexLifeLocalArtifactStore,
        attachment: VexLifeLocalArtifact.RequestAttachment,
    ): DirectConversationStore.Event {
        val store =
            DirectConversationStore(
                productHome = productHome,
                threadRef = address.threadRef,
                channelRef = address.channelRef,
            )
        return store.withWriterLease(
            instanceRef = instanceRef,
        ) {
            val request =
                beginRequest(
                    turnRef = turnRef,
                    requestMessageRef = requestMessageRef,
                    content = requestText,
                    formedAt = formedAt,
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
                    responseMessageRef = responseMessageRef,
                    content = responseText,
                    model = "default_model",
                    endpointOrigin = "http://127.0.0.1:8765",
                    runtimeObservationRef =
                        "observation.vexlife-prod.model-runtime." +
                            turnRef,
                    invocationEvidenceRef =
                        "evidence.vexlife-prod.model-runtime-invocation." +
                            turnRef,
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
            request
        }
    }
}

// [VXG RealForever]
