package vexlife.conversation

import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import vexlife.artifact.VexLifeLocalArtifact
import vexlife.artifact.VexLifeLocalArtifactStore
import vexlife.continuity.VexLifeFileBackedDenseSemanticBackend
import vexlife.continuity.VexLifeWorkingContinuityOwner
import vexlife.continuity.VexLifeWorkingFocusOwner
import vexlife.filesystem.VexOwnedPath
import vexlife.memory.VexLifeMemoryReviewOwner
import vexlife.memory.VexLifeSemanticAcceptanceWriter
import vexlife.companion.DirectTurnContextStore

/**
 * No-effect physical-retirement plan formed only after RETIRED_BY_PERSON is current.
 *
 * The prepared retirement receipt is the seed. This plan re-observes surviving Conversation resource
 * relationships and asks each storage owner for its exact coordinate. It creates no Trash directory
 * and moves/deletes no bytes.
 */
internal object VexLifeConversationRetirementQuarantinePlan {
    const val StateReady =
        "QUARANTINE_PLAN_READY"
    const val StateHeld =
        "QUARANTINE_PLAN_HELD"

    const val ArtifactMoveEligible =
        "MOVE_ELIGIBLE"
    const val ArtifactRetainSurvivingRequest =
        "RETAIN_SURVIVING_REQUEST"
    const val ArtifactRetainDraft =
        "RETAIN_CURRENT_DRAFT"
    const val ArtifactHeldRuntimeUnknown =
        "HELD_RUNTIME_RETENTION_UNKNOWN"
    const val ArtifactHeldRuntimeBusy =
        "HELD_RUNTIME_NOT_QUIESCENT"

    data class RuntimeResource(
        val artifactRef: String,
        val projectionRefOrNull: String?,
    )

    data class ArtifactRuntimeRetention(
        val stagingInFlight: Boolean,
        val sendLeased: Boolean,
        val resources: List<RuntimeResource>,
    )

    data class MoveCandidate(
        val ownerRef: String,
        val sourceRelativePath: String,
        val payloadRelativePath: String,
        val required: Boolean,
        val presentNow: Boolean,
    )

    data class ArtifactDecision(
        val artifactRef: String,
        val projectionRef: String,
        val sourceRequestEventHashes: List<String>,
        val artifactDisposition: String,
        val projectionDisposition: String,
        val artifactByteRelativePath: String,
        val artifactMetadataRelativePath: String,
        val projectionRelativePath: String,
    )

    data class Plan(
        val state: String,
        val retirementRef: String,
        val retirementSha256: String,
        val preparedPlanRef: String,
        val preparedPlanSha256: String,
        val trashDirectoryName: String,
        val payloadMoves: List<MoveCandidate>,
        val artifactDecisions: List<ArtifactDecision>,
        val heldReasons: List<String>,
        val effectsPerformed: Boolean = false,
    )

    data class ArtifactCustodyPlan(
        val state: String,
        val retirementRef: String,
        val retirementSha256: String,
        val preparedPlanRef: String,
        val preparedPlanSha256: String,
        val trashDirectoryName: String,
        val artifactDecisions: List<ArtifactDecision>,
        val heldReasons: List<String>,
        val effectsPerformed: Boolean = false,
    )

    private data class SurvivingResources(
        val addressThreadRefs: List<String>,
        val artifactRequestHashes: Map<String, List<String>>,
        val projectionRequestHashes: Map<String, List<String>>,
    )

    fun form(
        productHome: Path,
        marker: VexLifeConversationRetirementFrontier.Marker,
        artifactRuntimeRetentionOrNull: ArtifactRuntimeRetention? =
            null,
    ): Plan {
        val home =
            VexOwnedPath.requireRoot(
                productHome,
                "canonical VexLife Home",
            )
        val currentMarker =
            requireNotNull(
                VexLifeConversationRetirementFrontier.readCurrent(
                    productHome = home,
                    threadRef = marker.threadRef,
                ),
            ) {
                "Conversation quarantine planning requires one current retirement frontier"
            }
        require(
            currentMarker ==
                marker
        ) {
            "Conversation quarantine planning marker is not the exact current frontier"
        }

        val receipt =
            requireNotNull(
                VexLifeConversationRetirementFrontier.readPlanReceipt(
                    productHome = home,
                    marker = marker,
                ),
            ) {
                "Conversation quarantine planning requires the exact prepared retirement receipt"
            }
        val retirementPlan =
            receipt.plan
        require(
            retirementPlan.scope.address.threadRef ==
                marker.threadRef &&
                retirementPlan.scope.address.channelRef ==
                    marker.channelRef &&
                retirementPlan.scope.currentConversationHeadSha256 ==
                    marker.sourceConversationHeadSha256
        ) {
            "Conversation quarantine planning receipt differs from the current retirement frontier"
        }

        val survivingBefore =
            observeSurvivingResources(
                home,
            )
        val moves =
            sourceMoves(
                home = home,
                retirementPlan = retirementPlan,
            )
        val survivingAfter =
            observeSurvivingResources(
                home,
            )
        require(
            survivingAfter ==
                survivingBefore
        ) {
            "surviving Conversation resource relationships changed during quarantine planning"
        }

        val decisions =
            artifactDecisions(
                retirementPlan = retirementPlan,
                surviving = survivingAfter,
                runtimeRetentionOrNull =
                    artifactRuntimeRetentionOrNull,
            )
        val held =
            buildList {
                moves
                    .filter {
                        it.required &&
                            !it.presentNow
                    }
                    .forEach {
                        add(
                            "REQUIRED_SOURCE_MISSING:" +
                                it.sourceRelativePath,
                        )
                    }
                if (
                    decisions.any {
                        it.artifactDisposition ==
                            ArtifactHeldRuntimeUnknown ||
                            it.projectionDisposition ==
                            ArtifactHeldRuntimeUnknown
                    }
                ) {
                    add(
                        "ARTIFACT_RUNTIME_RETENTION_UNKNOWN",
                    )
                }
                if (
                    decisions.any {
                        it.artifactDisposition ==
                            ArtifactHeldRuntimeBusy ||
                            it.projectionDisposition ==
                            ArtifactHeldRuntimeBusy
                    }
                ) {
                    add(
                        "ARTIFACT_RUNTIME_NOT_QUIESCENT",
                    )
                }
            }
                .distinct()
                .sorted()

        return Plan(
            state =
                if (
                    held.isEmpty()
                ) {
                    StateReady
                } else {
                    StateHeld
                },
            retirementRef =
                marker.retirementRef,
            retirementSha256 =
                marker.retirementSha256,
            preparedPlanRef =
                receipt.planRef,
            preparedPlanSha256 =
                receipt.planSha256,
            trashDirectoryName =
                "retire." +
                    marker.retirementSha256.take(
                        24,
                    ),
            payloadMoves =
                moves,
            artifactDecisions =
                decisions,
            heldReasons =
                held,
        )
    }

    fun formArtifactCustody(
        productHome: Path,
        marker: VexLifeConversationRetirementFrontier.Marker,
        artifactRuntimeRetention: ArtifactRuntimeRetention,
    ): ArtifactCustodyPlan {
        val home =
            VexOwnedPath.requireRoot(
                productHome,
                "canonical VexLife Home",
            )
        val currentMarker =
            requireNotNull(
                VexLifeConversationRetirementFrontier.readCurrent(
                    productHome = home,
                    threadRef = marker.threadRef,
                ),
            ) {
                "artifact custody planning requires one current retirement frontier"
            }
        require(
            currentMarker ==
                marker,
        ) {
            "artifact custody planning marker is not the exact current frontier"
        }
        val receipt =
            requireNotNull(
                VexLifeConversationRetirementFrontier.readPlanReceipt(
                    productHome = home,
                    marker = marker,
                ),
            ) {
                "artifact custody planning requires the exact prepared retirement receipt"
            }
        val retirementPlan =
            receipt.plan
        require(
            retirementPlan.scope.address.threadRef ==
                marker.threadRef &&
                retirementPlan.scope.address.channelRef ==
                    marker.channelRef &&
                retirementPlan.scope.currentConversationHeadSha256 ==
                    marker.sourceConversationHeadSha256,
        ) {
            "artifact custody planning receipt differs from the current retirement frontier"
        }

        val survivingBefore =
            observeSurvivingResources(
                home,
            )
        val decisions =
            artifactDecisions(
                retirementPlan = retirementPlan,
                surviving = survivingBefore,
                runtimeRetentionOrNull = artifactRuntimeRetention,
            )
        val survivingAfter =
            observeSurvivingResources(
                home,
            )
        require(
            survivingAfter ==
                survivingBefore,
        ) {
            "surviving Conversation resource relationships changed during artifact custody planning"
        }
        val held =
            buildList {
                if (
                    decisions.any {
                        it.artifactDisposition ==
                            ArtifactHeldRuntimeBusy ||
                            it.projectionDisposition ==
                                ArtifactHeldRuntimeBusy
                    }
                ) {
                    add(
                        "ARTIFACT_RUNTIME_NOT_QUIESCENT",
                    )
                }
            }

        return ArtifactCustodyPlan(
            state =
                if (
                    held.isEmpty()
                ) {
                    StateReady
                } else {
                    StateHeld
                },
            retirementRef = marker.retirementRef,
            retirementSha256 = marker.retirementSha256,
            preparedPlanRef = receipt.planRef,
            preparedPlanSha256 = receipt.planSha256,
            trashDirectoryName =
                "retire." +
                    marker.retirementSha256.take(
                        24,
                    ),
            artifactDecisions = decisions,
            heldReasons = held,
        )
    }

    private fun sourceMoves(
        home: Path,
        retirementPlan: VexLifeConversationRetirementPlan.Plan,
    ): List<MoveCandidate> {
        val scope =
            retirementPlan.scope
        val lineageRef =
            scope.homeIdentity.companionLineageRef
        val threadRef =
            scope.address.threadRef
        val workingContinuity =
            VexLifeWorkingContinuityOwner(
                home,
            )
        val workingFocus =
            VexLifeWorkingFocusOwner(
                home,
            )
        val historical =
            VexLifeConversationHistoricalReachStore(
                home,
            )
        val contextStore =
            DirectTurnContextStore(
                productHome = home,
                threadRef = threadRef,
            )

        val candidates =
            mutableListOf<Pair<String, Pair<String, Boolean>>>()
        fun add(
            ownerRef: String,
            relativePath: String,
            required: Boolean,
        ) {
            candidates +=
                ownerRef to
                (
                    relativePath to
                        required
                )
        }

        add(
            "owner.vexlife-prod.conversation",
            scope.canonicalSources.conversationRoot,
            true,
        )
        add(
            "owner.vexlife-prod.context",
            scope.canonicalSources.contextRoot,
            false,
        )
        add(
            "owner.vexlife-prod.score",
            scope.canonicalSources.scoreRoot,
            false,
        )
        add(
            "owner.vexlife-prod.daily-memory",
            scope.canonicalSources.dailyMemoryRoot,
            false,
        )
        add(
            "owner.vexlife-prod.semantic-authority",
            relative(
                home,
                VexLifeSemanticAcceptanceWriter.retirementRoot(
                    productHome = home,
                    lineageRef = lineageRef,
                    threadRef = threadRef,
                ),
            ),
            false,
        )
        add(
            "owner.vexlife-prod.memory-review",
            relative(
                home,
                VexLifeMemoryReviewOwner.retirementRoot(
                    productHome = home,
                    threadRef = threadRef,
                ),
            ),
            false,
        )
        add(
            "owner.vexlife-prod.working-continuity",
            relative(
                home,
                workingContinuity.retirementRoot(
                    lineageRef = lineageRef,
                    threadRef = threadRef,
                ),
            ),
            false,
        )
        add(
            "owner.vexlife-prod.working-focus",
            relative(
                home,
                workingFocus.retirementRoot(
                    lineageRef = lineageRef,
                    threadRef = threadRef,
                ),
            ),
            false,
        )
        add(
            "owner.vexlife-prod.historical-reach",
            relative(
                home,
                historical.retirementPath(
                    threadRef,
                ),
            ),
            false,
        )
        add(
            "owner.vexlife-prod.continuity-locator",
            relative(
                home,
                VexLifeFileBackedDenseSemanticBackend.retirementSnapshotPath(
                    productHome = home,
                    threadRef = threadRef,
                ),
            ),
            false,
        )
        retirementPlan.turnRefs
            .forEach {
                turnRef ->
                add(
                    "owner.vexlife-prod.turn-context-runtime-evidence",
                    relative(
                        home,
                        contextStore.retirementRuntimeEvidencePath(
                            turnRef,
                        ),
                    ),
                    false,
                )
            }

        retirementPlan.requestResources
            .map(
                VexLifeConversationRetirementPlan.RequestResource::requestEventHash,
            )
            .distinct()
            .sorted()
            .forEach {
                requestHash ->
                add(
                    "owner.vexlife-prod.request-resource-binding",
                    VexLifeLocalArtifact.requestBindingRelativePath(
                        requestHash,
                    ),
                    true,
                )
            }
        retirementPlan.requestResources
            .filter {
                it.visualInterpretationRefOrNull !=
                    null
            }
            .distinctBy {
                it.requestEventHash to
                    it.projectionRef
            }
            .sortedWith(
                compareBy(
                    VexLifeConversationRetirementPlan.RequestResource::requestEventHash,
                    VexLifeConversationRetirementPlan.RequestResource::projectionRef,
                ),
            )
            .forEach {
                resource ->
                add(
                    "owner.vexlife-prod.request-resource-visual",
                    VexLifeLocalArtifact.requestVisualInterpretationRelativePath(
                        requestEventHash =
                            resource.requestEventHash,
                        projectionRef =
                            resource.projectionRef,
                    ),
                    true,
                )
            }

        return candidates
            .distinctBy {
                it.second.first
            }
            .map {
                (
                    ownerRef,
                    pathAndRequired,
                    ) ->
                val relativePath =
                    pathAndRequired.first
                MoveCandidate(
                    ownerRef =
                        ownerRef,
                    sourceRelativePath =
                        relativePath,
                    payloadRelativePath =
                        "payload/" +
                        relativePath,
                    required =
                        pathAndRequired.second,
                    presentNow =
                        Files.exists(
                            VexOwnedPath.resolveInside(
                                home,
                                relativePath,
                            ),
                            LinkOption.NOFOLLOW_LINKS,
                        ),
                )
            }
            .sortedBy(
                MoveCandidate::sourceRelativePath,
            )
    }

    private fun observeSurvivingResources(
        home: Path,
    ): SurvivingResources {
        val addresses =
            DirectConversationAddressDirectory.list(
                productHome = home,
                limit =
                    VexLifeConversationRetirementPlan.AddressDirectoryPlanningLimit,
            )
        require(
            addresses.size <
                VexLifeConversationRetirementPlan.AddressDirectoryPlanningLimit
        ) {
            "quarantine planning cannot prove exhaustive surviving Conversation addresses"
        }
        val store =
            VexLifeLocalArtifactStore(
                home,
            )
        val artifactRefs =
            linkedMapOf<String, MutableSet<String>>()
        val projectionRefs =
            linkedMapOf<String, MutableSet<String>>()

        addresses.forEach {
            address ->
            DirectConversationStore(
                productHome = home,
                threadRef = address.threadRef,
                channelRef = address.channelRef,
            )
                .current()
                .canonicalEvents
                .asSequence()
                .filter {
                    it.eventKind ==
                        VexLifeConversationContract.RequestKind
                }
                .forEach {
                    event ->
                    store.historicalBindingFor(
                        event.eventHash,
                    )
                        ?.attachments
                        ?.forEach {
                            attachment ->
                            artifactRefs
                                .getOrPut(
                                    attachment.artifactRef,
                                    { linkedSetOf() },
                                )
                                .add(
                                    event.eventHash,
                                )
                            projectionRefs
                                .getOrPut(
                                    attachment.artifactRef +
                                        "|" +
                                        attachment.projectionRef,
                                    { linkedSetOf() },
                                )
                                .add(
                                    event.eventHash,
                                )
                        }
                }
        }

        return SurvivingResources(
            addressThreadRefs =
                addresses
                    .map(
                        DirectConversationAddressDirectory.Binding::threadRef,
                    )
                    .sorted(),
            artifactRequestHashes =
                artifactRefs
                    .mapValues {
                        it.value
                            .toList()
                            .sorted()
                    }
                    .toSortedMap(),
            projectionRequestHashes =
                projectionRefs
                    .mapValues {
                        it.value
                            .toList()
                            .sorted()
                    }
                    .toSortedMap(),
        )
    }

    private fun artifactDecisions(
        retirementPlan: VexLifeConversationRetirementPlan.Plan,
        surviving: SurvivingResources,
        runtimeRetentionOrNull: ArtifactRuntimeRetention?,
    ): List<ArtifactDecision> =
        retirementPlan.requestResources
            .groupBy {
                it.artifactRef to
                    it.projectionRef
            }
            .map {
                (
                    identity,
                    resources,
                    ) ->
                val (
                    artifactRef,
                    projectionRef,
                    ) =
                    identity
                val artifactSha =
                    requireNotNull(
                        VexLifeLocalArtifact.sha256FromArtifactRef(
                            artifactRef,
                        ),
                    )
                val projectionSha =
                    requireNotNull(
                        VexLifeLocalArtifact.projectionIdentitySha256FromRef(
                            projectionRef,
                        ),
                    )
                val runtimeArtifactRetained =
                    runtimeRetentionOrNull
                        ?.resources
                        ?.any {
                            it.artifactRef ==
                                artifactRef
                        }
                        ?: false
                val runtimeProjectionRetained =
                    runtimeRetentionOrNull
                        ?.resources
                        ?.any {
                            it.artifactRef ==
                                artifactRef &&
                                it.projectionRefOrNull ==
                                projectionRef
                        }
                        ?: false
                val artifactDisposition =
                    disposition(
                        runtimeRetentionOrNull =
                            runtimeRetentionOrNull,
                        retainedByRuntime =
                            runtimeArtifactRetained,
                        retainedBySurvivingRequest =
                            surviving.artifactRequestHashes[
                                artifactRef
                            ]
                                .orEmpty()
                                .isNotEmpty(),
                    )
                val projectionDisposition =
                    disposition(
                        runtimeRetentionOrNull =
                            runtimeRetentionOrNull,
                        retainedByRuntime =
                            runtimeProjectionRetained,
                        retainedBySurvivingRequest =
                            surviving.projectionRequestHashes[
                                artifactRef +
                                    "|" +
                                    projectionRef
                            ]
                                .orEmpty()
                                .isNotEmpty(),
                    )

                ArtifactDecision(
                    artifactRef =
                        artifactRef,
                    projectionRef =
                        projectionRef,
                    sourceRequestEventHashes =
                        resources
                            .map {
                                it.requestEventHash
                            }
                            .distinct()
                            .sorted(),
                    artifactDisposition =
                        artifactDisposition,
                    projectionDisposition =
                        projectionDisposition,
                    artifactByteRelativePath =
                        VexLifeLocalArtifact.artifactBytesRelativePath(
                            artifactSha,
                        ),
                    artifactMetadataRelativePath =
                        VexLifeLocalArtifact.artifactMetadataRelativePath(
                            artifactSha,
                        ),
                    projectionRelativePath =
                        VexLifeLocalArtifact.projectionRelativePath(
                            artifactSha256 =
                                artifactSha,
                            projectionIdentitySha256 =
                                projectionSha,
                        ),
                )
            }
            .sortedWith(
                compareBy<ArtifactDecision>(
                    ArtifactDecision::artifactRef,
                    ArtifactDecision::projectionRef,
                ),
            )

    private fun disposition(
        runtimeRetentionOrNull: ArtifactRuntimeRetention?,
        retainedByRuntime: Boolean,
        retainedBySurvivingRequest: Boolean,
    ): String =
        when {
            retainedBySurvivingRequest ->
                ArtifactRetainSurvivingRequest

            runtimeRetentionOrNull ==
                null ->
                ArtifactHeldRuntimeUnknown

            runtimeRetentionOrNull.stagingInFlight ||
                runtimeRetentionOrNull.sendLeased ->
                ArtifactHeldRuntimeBusy

            retainedByRuntime ->
                ArtifactRetainDraft

            else ->
                ArtifactMoveEligible
        }

    private fun relative(
        home: Path,
        target: Path,
    ): String {
        val root =
            home
                .toAbsolutePath()
                .normalize()
        val normalized =
            target
                .toAbsolutePath()
                .normalize()
        require(
            normalized.startsWith(
                root,
            )
        ) {
            "quarantine source coordinate escaped canonical Home"
        }
        return root
            .relativize(
                normalized,
            )
            .joinToString(
                "/",
            ) {
                it.toString()
            }
    }
}

// [VXG RealForever]
