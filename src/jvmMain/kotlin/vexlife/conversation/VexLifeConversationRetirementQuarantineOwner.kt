package vexlife.conversation

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import vexlife.attachment.VexLifeAttachmentDraftRuntime
import vexlife.continuity.VexLifeFileBackedDenseSemanticBackend
import vexlife.continuity.VexLifeWorkingContinuityOwner
import vexlife.continuity.VexLifeWorkingFocusOwner
import vexlife.contract.VexDurableContractFile
import vexlife.filesystem.VexExclusiveFileLease
import vexlife.filesystem.VexOwnedPath
import vexlife.memory.VexLifeDailyMemoryDream
import vexlife.memory.VexLifeMemoryReviewOwner
import vexlife.memory.VexLifeScoreContinuity
import vexlife.artifact.VexLifeLocalArtifactStore
import vexlife.companion.DirectTurnContextStore

/**
 * Resumable physical quarantine for one already-retired, non-selected Conversation.
 *
 * Relationship/source payload moves first. Content-addressed artifact/projection custody is a
 * separate second stage that may run only through the live attachment draft's quiescent retention
 * lease. Both stages preserve the marker and prepared Plan in canonical Home.
 */
internal object VexLifeConversationRetirementQuarantineOwner {
    const val StateHeld =
        "QUARANTINE_HELD"

    const val StateRelationshipPayloadCommitted =
        "RELATIONSHIP_PAYLOAD_QUARANTINED"

    const val StateArtifactCustodyPending =
        "RELATIONSHIP_PAYLOAD_QUARANTINED_ARTIFACT_CUSTODY_PENDING"

    const val StateArtifactCustodyHeld =
        "ARTIFACT_CUSTODY_HELD"

    const val StateArtifactCustodyCommitted =
        "ARTIFACT_CUSTODY_QUARANTINED"

    @Serializable
    data class ArtifactStatus(
        val artifactRef: String,
        val projectionRef: String,
        val artifactDisposition: String,
        val projectionDisposition: String,
    )

    @Serializable
    data class Manifest(
        val schemaVersion: String =
            "vexlife-prod.conversation-retirement-quarantine-manifest/v1",
        val retirementRef: String,
        val retirementSha256: String,
        val preparedPlanRef: String,
        val preparedPlanSha256: String,
        val sourceHomeRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val channelRef: String,
        val retiredAt: String,
        val payloadRelativePaths: List<String>,
        val absentOptionalSourceRelativePaths: List<String>,
        val artifactStatuses: List<ArtifactStatus>,
        val relationshipPayloadComplete: Boolean,
        val artifactCustodyPending: Boolean,
    )

    data class Result(
        val state: String,
        val effectPerformedNow: Boolean,
        val trashRoot: Path?,
        val retirementRoot: Path?,
        val movedNow: List<String>,
        val alreadyMoved: List<String>,
        val absentOptional: List<String>,
        val heldReasons: List<String>,
        val artifactCustodyPending: Boolean,
        val manifestOrNull: Manifest?,
    )

    @Serializable
    data class ArtifactCustodyPreparationEntry(
        val sourceRelativePath: String,
        val payloadRelativePath: String,
        val sha256: String,
    )

    @Serializable
    data class ArtifactCustodyPreparation(
        val schemaVersion: String =
            "vexlife-prod.conversation-retirement-artifact-custody-preparation/v1",
        val retirementRef: String,
        val retirementSha256: String,
        val preparedPlanRef: String,
        val preparedPlanSha256: String,
        val entries: List<ArtifactCustodyPreparationEntry>,
    )

    @Serializable
    data class ArtifactCustodyManifest(
        val schemaVersion: String =
            "vexlife-prod.conversation-retirement-artifact-custody-manifest/v1",
        val retirementRef: String,
        val retirementSha256: String,
        val preparedPlanRef: String,
        val preparedPlanSha256: String,
        val sourceHomeRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val channelRef: String,
        val preparationSha256: String,
        val artifactPayloadRelativePaths: List<String>,
        val artifactStatuses: List<ArtifactStatus>,
        val artifactCustodyComplete: Boolean,
    )

    data class ArtifactCustodyResult(
        val state: String,
        val effectPerformedNow: Boolean,
        val trashRoot: Path?,
        val retirementRoot: Path?,
        val movedNow: List<String>,
        val alreadyMoved: List<String>,
        val heldReasons: List<String>,
        val manifestOrNull: ArtifactCustodyManifest?,
    )

    private data class MoveState(
        val candidate: VexLifeConversationRetirementQuarantinePlan.MoveCandidate,
        val source: Path,
        val target: Path,
        val sourcePresent: Boolean,
        val targetPresent: Boolean,
    )

    fun realizeRelationshipPayload(
        productHome: Path,
        marker: VexLifeConversationRetirementFrontier.Marker,
        artifactRuntimeRetentionOrNull:
            VexLifeConversationRetirementQuarantinePlan.ArtifactRuntimeRetention? =
            null,
    ): Result {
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
                "Conversation quarantine requires one current retirement frontier"
            }
        require(
            currentMarker ==
                marker
        ) {
            "Conversation quarantine marker is not the exact current frontier"
        }

        val receipt =
            requireNotNull(
                VexLifeConversationRetirementFrontier.readPlanReceipt(
                    productHome = home,
                    marker = marker,
                ),
            ) {
                "Conversation quarantine requires one exact prepared retirement receipt"
            }
        val retirementPlan =
            receipt.plan
        require(
            !retirementPlan.scope.selected &&
                retirementPlan.scope.address.threadRef ==
                    marker.threadRef &&
                retirementPlan.scope.address.channelRef ==
                    marker.channelRef
        ) {
            "Conversation quarantine receipt is not the exact non-selected retired thread"
        }

        val initialPlan =
            VexLifeConversationRetirementQuarantinePlan.form(
                productHome = home,
                marker = marker,
                artifactRuntimeRetentionOrNull =
                    artifactRuntimeRetentionOrNull,
            )
        val trashRoot =
            trashRoot(
                home,
            )
        val retirementRoot =
            trashRoot.resolve(
                initialPlan.trashDirectoryName,
            )
                .normalize()
        require(
            retirementRoot.parent ==
                trashRoot
        ) {
            "Conversation quarantine retirement root escaped VexLife Trash"
        }

        val initialStates =
            moveStates(
                home = home,
                retirementRoot = retirementRoot,
                plan = initialPlan,
            )
        val initialHeld =
            preflightHeldReasons(
                home = home,
                retirementRoot = retirementRoot,
                marker = marker,
                retirementPlan = retirementPlan,
                states = initialStates,
            )
        if (
            initialHeld.isNotEmpty()
        ) {
            return held(
                heldReasons = initialHeld,
            )
        }

        val locks =
            mutableListOf<VexExclusiveFileLease.Held>()
        try {
            val lockFailure =
                acquireOwnerLocks(
                    home = home,
                    marker = marker,
                    retirementPlan = retirementPlan,
                    acquired = locks,
                )
            if (
                lockFailure !=
                null
            ) {
                return held(
                    heldReasons =
                        listOf(
                            lockFailure,
                        ),
                )
            }

            val rebound =
                VexLifeConversationRetirementQuarantinePlan.form(
                    productHome = home,
                    marker = marker,
                    artifactRuntimeRetentionOrNull =
                        artifactRuntimeRetentionOrNull,
                )
            val reboundStates =
                moveStates(
                    home = home,
                    retirementRoot = retirementRoot,
                    plan = rebound,
                )
            val reboundHeld =
                preflightHeldReasons(
                    home = home,
                    retirementRoot = retirementRoot,
                    marker = marker,
                    retirementPlan = retirementPlan,
                    states = reboundStates,
                )
            if (
                reboundHeld.isNotEmpty()
            ) {
                return held(
                    heldReasons =
                        reboundHeld,
                )
            }

            requireNoNestedMoveCandidates(
                reboundStates,
            )

            ensureTrashRoot(
                home = home,
                trashRoot = trashRoot,
                retirementRoot =
                    retirementRoot,
            )

            val movedNow =
                mutableListOf<String>()
            val alreadyMoved =
                mutableListOf<String>()
            val absentOptional =
                mutableListOf<String>()

            reboundStates
                .sortedBy {
                    it.candidate.sourceRelativePath
                }
                .forEach {
                    state ->
                    when {
                        state.sourcePresent &&
                            !state.targetPresent -> {
                            moveAtomic(
                                retirementRoot =
                                    retirementRoot,
                                source =
                                    state.source,
                                target =
                                    state.target,
                            )
                            movedNow +=
                                state.candidate.sourceRelativePath
                        }

                        !state.sourcePresent &&
                            state.targetPresent ->
                            alreadyMoved +=
                                state.candidate.sourceRelativePath

                        !state.sourcePresent &&
                            !state.targetPresent &&
                            !state.candidate.required ->
                            absentOptional +=
                                state.candidate.sourceRelativePath

                        else ->
                            error(
                                "Conversation quarantine preflight changed during atomic move: " +
                                    state.candidate.sourceRelativePath,
                            )
                    }
                }

            reboundStates
                .filter {
                    it.sourcePresent ||
                        it.targetPresent
                }
                .forEach {
                    state ->
                    require(
                        !Files.exists(
                            state.source,
                            LinkOption.NOFOLLOW_LINKS,
                        ) &&
                            isRealQuarantineTarget(
                                retirementRoot = retirementRoot,
                                target = state.target,
                            )
                    ) {
                        "Conversation quarantine move did not converge: " +
                            state.candidate.sourceRelativePath
                    }
                }

            val artifactPending =
                rebound.artifactDecisions.any {
                    decision ->
                    decision.artifactDisposition !in
                        setOf(
                            VexLifeConversationRetirementQuarantinePlan.ArtifactRetainSurvivingRequest,
                            VexLifeConversationRetirementQuarantinePlan.ArtifactRetainDraft,
                        ) ||
                        decision.projectionDisposition !in
                        setOf(
                            VexLifeConversationRetirementQuarantinePlan.ArtifactRetainSurvivingRequest,
                            VexLifeConversationRetirementQuarantinePlan.ArtifactRetainDraft,
                        )
                }
            val manifest =
                Manifest(
                    retirementRef =
                        marker.retirementRef,
                    retirementSha256 =
                        marker.retirementSha256,
                    preparedPlanRef =
                        receipt.planRef,
                    preparedPlanSha256 =
                        receipt.planSha256,
                    sourceHomeRef =
                        retirementPlan.scope.homeIdentity.homeRef,
                    companionLineageRef =
                        retirementPlan.scope.homeIdentity.companionLineageRef,
                    threadRef =
                        marker.threadRef,
                    channelRef =
                        marker.channelRef,
                    retiredAt =
                        marker.retiredAt,
                    payloadRelativePaths =
                        reboundStates
                            .filter {
                                it.sourcePresent ||
                                    it.targetPresent
                            }
                            .map {
                                it.candidate.payloadRelativePath
                            }
                            .sorted(),
                    absentOptionalSourceRelativePaths =
                        absentOptional
                            .sorted(),
                    artifactStatuses =
                        rebound.artifactDecisions
                            .map {
                                ArtifactStatus(
                                    artifactRef =
                                        it.artifactRef,
                                    projectionRef =
                                        it.projectionRef,
                                    artifactDisposition =
                                        it.artifactDisposition,
                                    projectionDisposition =
                                        it.projectionDisposition,
                                )
                            }
                            .sortedWith(
                                compareBy<ArtifactStatus>(
                                    ArtifactStatus::artifactRef,
                                    ArtifactStatus::projectionRef,
                                ),
                            ),
                    relationshipPayloadComplete =
                        true,
                    artifactCustodyPending =
                        artifactPending,
                )
            val manifestPath =
                retirementRoot.resolve(
                    "manifest.json",
                )
            val manifestBefore =
                VexDurableContractFile.read<Manifest>(
                    ownedRoot = retirementRoot,
                    path = manifestPath,
                )
            if (
                manifestBefore !=
                null
            ) {
                require(
                    manifestBefore ==
                        manifest
                ) {
                    "Conversation quarantine manifest already contains different truth"
                }
            } else {
                VexDurableContractFile.write(
                    ownedRoot = retirementRoot,
                    path = manifestPath,
                    value = manifest,
                )
            }
            val readback =
                requireNotNull(
                    VexDurableContractFile.read<Manifest>(
                        ownedRoot = retirementRoot,
                        path = manifestPath,
                    ),
                ) {
                    "Conversation quarantine manifest did not persist"
                }
            require(
                readback ==
                    manifest
            ) {
                "Conversation quarantine manifest readback differs from formed truth"
            }

            requireNotNull(
                VexLifeConversationRetirementFrontier.readCurrent(
                    productHome = home,
                    threadRef = marker.threadRef,
                ),
            ) {
                "Conversation quarantine must preserve the canonical lifecycle frontier"
            }
            requireNotNull(
                VexLifeConversationRetirementFrontier.readPlanReceipt(
                    productHome = home,
                    marker = marker,
                ),
            ) {
                "Conversation quarantine must preserve the canonical prepared Plan receipt"
            }

            return Result(
                state =
                    if (
                        artifactPending
                    ) {
                        StateArtifactCustodyPending
                    } else {
                        StateRelationshipPayloadCommitted
                    },
                effectPerformedNow =
                    movedNow.isNotEmpty() ||
                        manifestBefore ==
                        null,
                trashRoot =
                    trashRoot,
                retirementRoot =
                    retirementRoot,
                movedNow =
                    movedNow.sorted(),
                alreadyMoved =
                    alreadyMoved.sorted(),
                absentOptional =
                    absentOptional.sorted(),
                heldReasons =
                    emptyList(),
                artifactCustodyPending =
                    artifactPending,
                manifestOrNull =
                    manifest,
            )
        } finally {
            locks
                .asReversed()
                .forEach {
                    it.close()
                }
        }
    }

    fun realizeArtifactCustody(
        productHome: Path,
        marker: VexLifeConversationRetirementFrontier.Marker,
        attachmentDraft: VexLifeAttachmentDraftRuntime,
    ): ArtifactCustodyResult =
        attachmentDraft.withArtifactRetirementLease {
            retention ->
            realizeArtifactCustody(
                productHome = productHome,
                marker = marker,
                artifactRuntimeRetention =
                    VexLifeConversationRetirementQuarantinePlan.ArtifactRuntimeRetention(
                        stagingInFlight = false,
                        sendLeased = false,
                        resources =
                            retention.resources.map {
                                resource ->
                                VexLifeConversationRetirementQuarantinePlan.RuntimeResource(
                                    artifactRef = resource.artifactRef,
                                    projectionRefOrNull = resource.projectionRefOrNull,
                                )
                            },
                    ),
            )
        }
            ?: artifactHeld(
                listOf(
                    "ARTIFACT_RUNTIME_NOT_QUIESCENT",
                ),
            )

    private fun realizeArtifactCustody(
        productHome: Path,
        marker: VexLifeConversationRetirementFrontier.Marker,
        artifactRuntimeRetention:
            VexLifeConversationRetirementQuarantinePlan.ArtifactRuntimeRetention,
    ): ArtifactCustodyResult {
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
                "artifact custody requires one current retirement frontier"
            }
        require(
            currentMarker ==
                marker,
        ) {
            "artifact custody marker is not the exact current frontier"
        }
        val receipt =
            requireNotNull(
                VexLifeConversationRetirementFrontier.readPlanReceipt(
                    productHome = home,
                    marker = marker,
                ),
            ) {
                "artifact custody requires one exact prepared retirement receipt"
            }
        val retirementPlan =
            receipt.plan
        val trashRoot =
            trashRoot(
                home,
            )
        val retirementRoot =
            trashRoot.resolve(
                "retire." +
                    marker.retirementSha256.take(
                        24,
                    ),
            )
                .normalize()
        if (
            !Files.exists(
                retirementRoot,
                LinkOption.NOFOLLOW_LINKS,
            )
        ) {
            return artifactHeld(
                listOf(
                    "RELATIONSHIP_PAYLOAD_NOT_QUARANTINED",
                ),
            )
        }
        requireRealDirectory(
            retirementRoot,
            "Conversation retirement root",
        )
        val relationshipManifest =
            VexDurableContractFile.read<Manifest>(
                ownedRoot = retirementRoot,
                path =
                    retirementRoot.resolve(
                        "manifest.json",
                    ),
            )
                ?: return artifactHeld(
                    listOf(
                        "RELATIONSHIP_PAYLOAD_NOT_QUARANTINED",
                    ),
                )
        require(
            relationshipManifest.retirementRef ==
                marker.retirementRef &&
                relationshipManifest.retirementSha256 ==
                    marker.retirementSha256 &&
                relationshipManifest.preparedPlanRef ==
                    receipt.planRef &&
                relationshipManifest.preparedPlanSha256 ==
                    receipt.planSha256 &&
                relationshipManifest.relationshipPayloadComplete,
        ) {
            "artifact custody relationship manifest is not the exact completed retirement"
        }

        val artifactStore =
            VexLifeLocalArtifactStore(
                home,
            )
        val locks =
            mutableListOf<VexExclusiveFileLease.Held>()
        try {
            val lockFailure =
                acquireArtifactCustodyLocks(
                    home = home,
                    artifactStore = artifactStore,
                    artifactRefs =
                        retirementPlan.requestResources
                            .map(
                                VexLifeConversationRetirementPlan.RequestResource::artifactRef,
                            )
                            .distinct()
                            .sorted(),
                    acquired = locks,
                )
            if (
                lockFailure !=
                null
            ) {
                return artifactHeld(
                    listOf(
                        lockFailure,
                    ),
                )
            }
            val plan =
                VexLifeConversationRetirementQuarantinePlan.formArtifactCustody(
                    productHome = home,
                    marker = marker,
                    artifactRuntimeRetention = artifactRuntimeRetention,
                )
            if (
                plan.heldReasons.isNotEmpty()
            ) {
                return artifactHeld(
                    plan.heldReasons,
                )
            }

            val candidates =
                artifactMoveCandidates(
                    home = home,
                    plan = plan,
                )
            val states =
                moveStates(
                    home = home,
                    retirementRoot = retirementRoot,
                    candidates = candidates,
                )
            val presenceHeldReasons =
                artifactPresenceHeldReasons(
                    states,
                )
            if (
                presenceHeldReasons.isNotEmpty()
            ) {
                return artifactHeld(
                    presenceHeldReasons,
                )
            }

            val preparationPath =
                retirementRoot.resolve(
                    "artifact-custody-preparation.json",
                )
            val preparationBefore =
                VexDurableContractFile.read<ArtifactCustodyPreparation>(
                    ownedRoot = retirementRoot,
                    path = preparationPath,
                )
            val preparation =
                when {
                    preparationBefore !=
                        null ->
                        preparationBefore

                    states.any {
                        it.targetPresent
                    } ->
                        return artifactHeld(
                            listOf(
                                "ARTIFACT_CUSTODY_PREPARATION_MISSING_FOR_EXISTING_TARGET",
                            ),
                        )

                    else -> {
                        val invalidSource =
                            states.firstOrNull {
                                !isRealRegularFile(
                                    it.source,
                                )
                            }
                        if (
                            invalidSource !=
                            null
                        ) {
                            return artifactHeld(
                                listOf(
                                    "INVALID_ARTIFACT_SOURCE:" +
                                        invalidSource.candidate.sourceRelativePath,
                                ),
                            )
                        }

                        val formed =
                            ArtifactCustodyPreparation(
                                retirementRef = marker.retirementRef,
                                retirementSha256 = marker.retirementSha256,
                                preparedPlanRef = receipt.planRef,
                                preparedPlanSha256 = receipt.planSha256,
                                entries =
                                    states
                                        .sortedBy {
                                            it.candidate.sourceRelativePath
                                        }
                                        .map {
                                            state ->
                                            ArtifactCustodyPreparationEntry(
                                                sourceRelativePath =
                                                    state.candidate.sourceRelativePath,
                                                payloadRelativePath =
                                                    state.candidate.payloadRelativePath,
                                                sha256 =
                                                    sha256File(
                                                        state.source,
                                                    ),
                                            )
                                        },
                            )
                        VexDurableContractFile.write(
                            ownedRoot = retirementRoot,
                            path = preparationPath,
                            value = formed,
                        )
                        requireNotNull(
                            VexDurableContractFile.read<ArtifactCustodyPreparation>(
                                ownedRoot = retirementRoot,
                                path = preparationPath,
                            ),
                        ) {
                            "artifact custody preparation did not persist"
                        }
                    }
                }

            val expectedPreparation =
                ArtifactCustodyPreparation(
                    retirementRef = marker.retirementRef,
                    retirementSha256 = marker.retirementSha256,
                    preparedPlanRef = receipt.planRef,
                    preparedPlanSha256 = receipt.planSha256,
                    entries =
                        preparation.entries
                            .sortedBy(
                                ArtifactCustodyPreparationEntry::sourceRelativePath,
                            ),
                )
            val expectedPaths =
                states
                    .sortedBy {
                        it.candidate.sourceRelativePath
                    }
                    .map {
                        it.candidate.sourceRelativePath to
                            it.candidate.payloadRelativePath
                    }
            val preparedPaths =
                expectedPreparation.entries
                    .map {
                        it.sourceRelativePath to
                            it.payloadRelativePath
                    }
            if (
                preparation !=
                    expectedPreparation ||
                preparedPaths !=
                    expectedPaths
            ) {
                return artifactHeld(
                    listOf(
                        "ARTIFACT_CUSTODY_PREPARATION_DRIFT",
                    ),
                )
            }

            val heldReasons =
                artifactPreflightHeldReasons(
                    retirementRoot = retirementRoot,
                    states = states,
                    preparation = preparation,
                )
            if (
                heldReasons.isNotEmpty()
            ) {
                return artifactHeld(
                    heldReasons,
                )
            }
            requireNoNestedMoveCandidates(
                states,
            )
            VexOwnedPath.ensureDirectory(
                retirementRoot,
                retirementRoot.resolve(
                    "artifact-payload",
                ),
            )

            val movedNow =
                mutableListOf<String>()
            val alreadyMoved =
                mutableListOf<String>()
            states
                .sortedBy {
                    it.candidate.sourceRelativePath
                }
                .forEach {
                    state ->
                    when {
                        state.sourcePresent &&
                            !state.targetPresent -> {
                            moveAtomic(
                                retirementRoot = retirementRoot,
                                source = state.source,
                                target = state.target,
                            )
                            movedNow +=
                                state.candidate.sourceRelativePath
                        }
                        !state.sourcePresent &&
                            state.targetPresent ->
                            alreadyMoved +=
                                state.candidate.sourceRelativePath
                        else ->
                            error(
                                "artifact custody preflight changed during atomic move: " +
                                    state.candidate.sourceRelativePath,
                            )
                    }
                }
            val preparedBySource =
                preparation.entries
                    .associateBy(
                        ArtifactCustodyPreparationEntry::sourceRelativePath,
                    )
            states.forEach {
                state ->
                val prepared =
                    requireNotNull(
                        preparedBySource[
                            state.candidate.sourceRelativePath
                        ],
                    ) {
                        "artifact custody preparation lost one move candidate"
                    }
                require(
                    !Files.exists(
                        state.source,
                        LinkOption.NOFOLLOW_LINKS,
                    ) &&
                        isExactPreparedArtifactTarget(
                            retirementRoot = retirementRoot,
                            target = state.target,
                            expectedSha256 = prepared.sha256,
                        ),
                ) {
                    "artifact custody move did not converge: " +
                        state.candidate.sourceRelativePath
                }
            }

            val preparationSha256 =
                sha256File(
                    preparationPath,
                )

            val manifest =
                ArtifactCustodyManifest(
                    retirementRef = marker.retirementRef,
                    retirementSha256 = marker.retirementSha256,
                    preparedPlanRef = receipt.planRef,
                    preparedPlanSha256 = receipt.planSha256,
                    sourceHomeRef = retirementPlan.scope.homeIdentity.homeRef,
                    companionLineageRef =
                        retirementPlan.scope.homeIdentity.companionLineageRef,
                    threadRef = marker.threadRef,
                    channelRef = marker.channelRef,
                    preparationSha256 = preparationSha256,
                    artifactPayloadRelativePaths =
                        candidates
                            .map(
                                VexLifeConversationRetirementQuarantinePlan.MoveCandidate::payloadRelativePath,
                            )
                            .sorted(),
                    artifactStatuses =
                        plan.artifactDecisions
                            .map {
                                ArtifactStatus(
                                    artifactRef = it.artifactRef,
                                    projectionRef = it.projectionRef,
                                    artifactDisposition = it.artifactDisposition,
                                    projectionDisposition = it.projectionDisposition,
                                )
                            }
                            .sortedWith(
                                compareBy<ArtifactStatus>(
                                    ArtifactStatus::artifactRef,
                                    ArtifactStatus::projectionRef,
                                ),
                            ),
                    artifactCustodyComplete = true,
                )
            val manifestPath =
                retirementRoot.resolve(
                    "artifact-custody-manifest.json",
                )
            val manifestBefore =
                VexDurableContractFile.read<ArtifactCustodyManifest>(
                    ownedRoot = retirementRoot,
                    path = manifestPath,
                )
            if (
                manifestBefore !=
                null
            ) {
                require(
                    manifestBefore ==
                        manifest,
                ) {
                    "artifact custody manifest already contains different truth"
                }
            } else {
                VexDurableContractFile.write(
                    ownedRoot = retirementRoot,
                    path = manifestPath,
                    value = manifest,
                )
            }
            val readback =
                requireNotNull(
                    VexDurableContractFile.read<ArtifactCustodyManifest>(
                        ownedRoot = retirementRoot,
                        path = manifestPath,
                    ),
                ) {
                    "artifact custody manifest did not persist"
                }
            require(
                readback ==
                    manifest,
            ) {
                "artifact custody manifest readback differs from formed truth"
            }
            requireNotNull(
                VexLifeConversationRetirementFrontier.readCurrent(
                    productHome = home,
                    threadRef = marker.threadRef,
                ),
            ) {
                "artifact custody must preserve the canonical lifecycle frontier"
            }
            requireNotNull(
                VexLifeConversationRetirementFrontier.readPlanReceipt(
                    productHome = home,
                    marker = marker,
                ),
            ) {
                "artifact custody must preserve the canonical prepared Plan receipt"
            }

            return ArtifactCustodyResult(
                state = StateArtifactCustodyCommitted,
                effectPerformedNow =
                    movedNow.isNotEmpty() ||
                        manifestBefore ==
                            null,
                trashRoot = trashRoot,
                retirementRoot = retirementRoot,
                movedNow = movedNow.sorted(),
                alreadyMoved = alreadyMoved.sorted(),
                heldReasons = emptyList(),
                manifestOrNull = manifest,
            )
        } finally {
            locks
                .asReversed()
                .forEach {
                    it.close()
                }
        }
    }

    private fun preflightHeldReasons(
        home: Path,
        retirementRoot: Path,
        marker: VexLifeConversationRetirementFrontier.Marker,
        retirementPlan: VexLifeConversationRetirementPlan.Plan,
        states: List<MoveState>,
    ): List<String> =
        buildList {
            states
                .filter {
                    it.sourcePresent &&
                        it.targetPresent
                }
                .forEach {
                    add(
                        "SOURCE_AND_TARGET_BOTH_PRESENT:" +
                            it.candidate.sourceRelativePath,
                    )
                }
            states
                .filter {
                    !it.sourcePresent &&
                        !it.targetPresent &&
                        it.candidate.required
                }
                .forEach {
                    add(
                        "REQUIRED_SOURCE_AND_TARGET_MISSING:" +
                            it.candidate.sourceRelativePath,
                    )
                }
            states
                .filter {
                    !it.sourcePresent &&
                        it.targetPresent
                }
                .filterNot {
                    isRealQuarantineTarget(
                        retirementRoot = retirementRoot,
                        target = it.target,
                    )
                }
                .forEach {
                    add(
                        "INVALID_EXISTING_TARGET:" +
                            it.candidate.sourceRelativePath,
                    )
                }

            val conversationWriter =
                DirectConversationStore(
                    productHome = home,
                    threadRef = marker.threadRef,
                    channelRef = marker.channelRef,
                )
                    .threadWriterCurrentness()
            if (
                conversationWriter.state !=
                "IDLE"
            ) {
                add(
                    "CONVERSATION_WRITER_" +
                        conversationWriter.state,
                )
            }

            val lineageRef =
                retirementPlan.scope.homeIdentity.companionLineageRef
            val scoreWriter =
                VexLifeScoreContinuity.retirementWriterLockPath(
                    productHome = home,
                    lineageRef = lineageRef,
                    threadRef = marker.threadRef,
                )
            if (
                Files.exists(
                    scoreWriter,
                    LinkOption.NOFOLLOW_LINKS,
                )
            ) {
                add(
                    "SCORE_WRITER_PRESENT",
                )
            }

            val dailyWriter =
                VexLifeDailyMemoryDream.retirementWriterLockPath(
                    productHome = home,
                    lineageRef = lineageRef,
                    threadRef = marker.threadRef,
                )
            if (
                Files.exists(
                    dailyWriter,
                    LinkOption.NOFOLLOW_LINKS,
                )
            ) {
                add(
                    "DAILY_MEMORY_WRITER_PRESENT",
                )
            }
        }
            .distinct()
            .sorted()

    private fun acquireOwnerLocks(
        home: Path,
        marker: VexLifeConversationRetirementFrontier.Marker,
        retirementPlan: VexLifeConversationRetirementPlan.Plan,
        acquired: MutableList<VexExclusiveFileLease.Held>,
    ): String? {
        // Source presence is deliberately not an admission predicate for these locks.
        // A pre-frontier writer may have passed its first check before an optional root existed.
        val lineageRef =
            retirementPlan.scope.homeIdentity.companionLineageRef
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
        val titleStore =
            VexLifeConversationTitleStore(
                home,
            )
        val contextStore =
            DirectTurnContextStore(
                productHome = home,
                threadRef = marker.threadRef,
            )
        val artifactStore =
            VexLifeLocalArtifactStore(
                home,
            )

        val lockCoordinates =
            listOf(
                "WORKING_CONTINUITY" to
                    workingContinuity.retirementLockPath(
                        lineageRef = lineageRef,
                        threadRef = marker.threadRef,
                    ),
                "WORKING_FOCUS" to
                    workingFocus.retirementLockPath(
                        lineageRef = lineageRef,
                        threadRef = marker.threadRef,
                    ),
                "SCORE" to
                    VexLifeScoreContinuity.retirementOwnerLockPath(
                        productHome = home,
                        lineageRef = lineageRef,
                        threadRef = marker.threadRef,
                    ),
                "DAILY_MEMORY" to
                    VexLifeDailyMemoryDream.retirementOwnerLockPath(
                        productHome = home,
                        lineageRef = lineageRef,
                        threadRef = marker.threadRef,
                    ),
                "MEMORY_REVIEW" to
                    VexLifeMemoryReviewOwner.retirementLockPath(
                        productHome = home,
                        threadRef = marker.threadRef,
                    ),
                "HISTORICAL_REACH" to
                    historical.retirementLockPath(
                        marker.threadRef,
                    ),
                "CONVERSATION_TITLE" to
                    titleStore.retirementLockPath(
                        marker.threadRef,
                    ),
                "CONTINUITY_LOCATOR" to
                    VexLifeFileBackedDenseSemanticBackend.retirementLockPath(
                        productHome = home,
                        threadRef = marker.threadRef,
                    ),
                "TURN_CONTEXT" to
                    contextStore.retirementMutationLockPath(),
                "REQUEST_RESOURCE" to
                    artifactStore.retirementRequestRelationshipLockPath(
                        companionLineageRef = lineageRef,
                        threadRef = marker.threadRef,
                    ),
            )
                .sortedBy {
                    it.first
                }

        for (
            (
                label,
                lockPath,
                ) in
            lockCoordinates
        ) {
            try {
                VexOwnedPath.ensureParent(
                    home,
                    lockPath,
                )
                acquired +=
                    VexExclusiveFileLease.acquire(
                        lockPath,
                    )
            } catch (
                _: RuntimeException,
            ) {
                return label +
                    "_LOCK_BUSY_OR_INVALID"
            }
        }
        return null
    }

    private fun acquireArtifactCustodyLocks(
        home: Path,
        artifactStore: VexLifeLocalArtifactStore,
        artifactRefs: List<String>,
        acquired: MutableList<VexExclusiveFileLease.Held>,
    ): String? {
        artifactRefs.forEach {
            artifactRef ->
            try {
                val lockPath =
                    artifactStore.retirementArtifactCustodyLockPath(
                        artifactRef,
                    )
                VexOwnedPath.ensureParent(
                    home,
                    lockPath,
                )
                acquired +=
                    VexExclusiveFileLease.acquire(
                        lockPath,
                    )
            } catch (
                _: RuntimeException,
            ) {
                return "ARTIFACT_CUSTODY_LOCK_BUSY_OR_INVALID:" +
                    artifactRef
            }
        }
        return null
    }

    private fun artifactMoveCandidates(
        home: Path,
        plan: VexLifeConversationRetirementQuarantinePlan.ArtifactCustodyPlan,
    ): List<VexLifeConversationRetirementQuarantinePlan.MoveCandidate> {
        val relativePaths =
            linkedMapOf<String, String>()
        plan.artifactDecisions.forEach {
            decision ->
            if (
                decision.artifactDisposition ==
                VexLifeConversationRetirementQuarantinePlan.ArtifactMoveEligible
            ) {
                relativePaths[
                    decision.artifactByteRelativePath
                ] =
                    "owner.vexlife-prod.artifact-bytes"
                relativePaths[
                    decision.artifactMetadataRelativePath
                ] =
                    "owner.vexlife-prod.artifact-metadata"
            }
            if (
                decision.projectionDisposition ==
                VexLifeConversationRetirementQuarantinePlan.ArtifactMoveEligible
            ) {
                relativePaths[
                    decision.projectionRelativePath
                ] =
                    "owner.vexlife-prod.artifact-projection"
            }
        }

        return relativePaths
            .map {
                (
                    relativePath,
                    ownerRef,
                    ) ->
                VexLifeConversationRetirementQuarantinePlan.MoveCandidate(
                    ownerRef = ownerRef,
                    sourceRelativePath = relativePath,
                    payloadRelativePath =
                        "artifact-payload/" +
                            relativePath,
                    required = true,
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
                VexLifeConversationRetirementQuarantinePlan.MoveCandidate::sourceRelativePath,
            )
    }

    private fun artifactPresenceHeldReasons(
        states: List<MoveState>,
    ): List<String> =
        buildList {
            states
                .filter {
                    it.sourcePresent &&
                        it.targetPresent
                }
                .forEach {
                    add(
                        "ARTIFACT_SOURCE_AND_TARGET_BOTH_PRESENT:" +
                            it.candidate.sourceRelativePath,
                    )
                }
            states
                .filter {
                    !it.sourcePresent &&
                        !it.targetPresent
                }
                .forEach {
                    add(
                        "ARTIFACT_SOURCE_AND_TARGET_MISSING:" +
                            it.candidate.sourceRelativePath,
                    )
                }
        }
            .distinct()
            .sorted()

    private fun artifactPreflightHeldReasons(
        retirementRoot: Path,
        states: List<MoveState>,
        preparation: ArtifactCustodyPreparation,
    ): List<String> {
        val preparedBySource =
            preparation.entries
                .associateBy(
                    ArtifactCustodyPreparationEntry::sourceRelativePath,
                )
        return buildList {
            states.forEach {
                state ->
                val prepared =
                    preparedBySource[
                        state.candidate.sourceRelativePath
                    ]
                if (
                    prepared ==
                        null
                ) {
                    add(
                        "ARTIFACT_CUSTODY_PREPARATION_DRIFT",
                    )
                    return@forEach
                }

                when {
                    state.sourcePresent &&
                        !state.targetPresent &&
                        !isExactRegularFile(
                            path = state.source,
                            expectedSha256 = prepared.sha256,
                        ) ->
                        add(
                            "INVALID_ARTIFACT_SOURCE:" +
                                state.candidate.sourceRelativePath,
                        )

                    !state.sourcePresent &&
                        state.targetPresent &&
                        !isExactPreparedArtifactTarget(
                            retirementRoot = retirementRoot,
                            target = state.target,
                            expectedSha256 = prepared.sha256,
                        ) ->
                        add(
                            "INVALID_EXISTING_ARTIFACT_TARGET:" +
                                state.candidate.sourceRelativePath,
                        )
                }
            }
        }
            .distinct()
            .sorted()
    }

    private fun isRealRegularFile(
        path: Path,
    ): Boolean =
        runCatching {
            val attributes =
                Files.readAttributes(
                    path,
                    BasicFileAttributes::class.java,
                    LinkOption.NOFOLLOW_LINKS,
                )
            attributes.isRegularFile &&
                !attributes.isSymbolicLink
        }
            .getOrDefault(
                false,
            )

    private fun isExactRegularFile(
        path: Path,
        expectedSha256: String,
    ): Boolean =
        isRealRegularFile(
            path,
        ) &&
            runCatching {
                sha256File(
                    path,
                ) ==
                    expectedSha256
            }
                .getOrDefault(
                    false,
                )

    private fun isExactPreparedArtifactTarget(
        retirementRoot: Path,
        target: Path,
        expectedSha256: String,
    ): Boolean =
        runCatching {
            val root =
                VexOwnedPath.requireRoot(
                    retirementRoot,
                    "Conversation quarantine retirement root",
                )
            val normalized =
                target.normalize()
            require(
                normalized.startsWith(
                    root,
                )
            ) {
                "artifact custody target escaped retirement root"
            }
            val parent =
                requireNotNull(
                    normalized.parent,
                ) {
                    "artifact custody target requires one parent"
                }
            require(
                VexOwnedPath.observeDirectory(
                    root = root,
                    directory = parent,
                ) ==
                    VexOwnedPath.DirectoryState.Present,
            ) {
                "artifact custody target parent is not one real owned directory chain"
            }
            require(
                isExactRegularFile(
                    path = normalized,
                    expectedSha256 = expectedSha256,
                ),
            ) {
                "artifact custody target is not the exact prepared regular file"
            }
        }
            .isSuccess

    private fun sha256File(
        path: Path,
    ): String {
        val digest =
            MessageDigest.getInstance(
                "SHA-256",
            )
        Files.newInputStream(
            path,
        )
            .use {
                input ->
                val buffer =
                    ByteArray(
                        64 * 1024,
                    )
                while (
                    true
                ) {
                    val read =
                        input.read(
                            buffer,
                        )
                    if (
                        read <
                        0
                    ) {
                        break
                    }
                    digest.update(
                        buffer,
                        0,
                        read,
                    )
                }
            }
        return digest.digest()
            .joinToString(
                "",
            ) {
                byte ->
                "%02x".format(
                    byte.toInt() and
                        0xff,
                )
            }
    }

    private fun moveStates(
        home: Path,
        retirementRoot: Path,
        plan: VexLifeConversationRetirementQuarantinePlan.Plan,
    ): List<MoveState> =
        moveStates(
            home = home,
            retirementRoot = retirementRoot,
            candidates = plan.payloadMoves,
        )

    private fun moveStates(
        home: Path,
        retirementRoot: Path,
        candidates: List<VexLifeConversationRetirementQuarantinePlan.MoveCandidate>,
    ): List<MoveState> =
        candidates
            .map {
                candidate ->
                val source =
                    VexOwnedPath.resolveInside(
                        home,
                        candidate.sourceRelativePath,
                    )
                val target =
                    retirementRoot.resolve(
                        candidate.payloadRelativePath,
                    )
                        .normalize()
                require(
                    target.startsWith(
                        retirementRoot,
                    )
                ) {
                    "Conversation quarantine target escaped retirement root"
                }
                MoveState(
                    candidate =
                        candidate,
                    source =
                        source,
                    target =
                        target,
                    sourcePresent =
                        Files.exists(
                            source,
                            LinkOption.NOFOLLOW_LINKS,
                        ),
                    targetPresent =
                        Files.exists(
                            target,
                            LinkOption.NOFOLLOW_LINKS,
                        ),
                )
            }

    private fun isRealQuarantineTarget(
        retirementRoot: Path,
        target: Path,
    ): Boolean =
        runCatching {
            val root =
                VexOwnedPath.requireRoot(
                    retirementRoot,
                    "Conversation quarantine retirement root",
                )
            val normalized =
                target.normalize()
            require(
                normalized.startsWith(
                    root,
                )
            ) {
                "Conversation quarantine target escaped retirement root"
            }
            val parent =
                requireNotNull(
                    normalized.parent,
                ) {
                    "Conversation quarantine target requires one parent"
                }
            require(
                VexOwnedPath.observeDirectory(
                    root = root,
                    directory = parent,
                ) ==
                    VexOwnedPath.DirectoryState.Present
            ) {
                "Conversation quarantine target parent is not one real owned directory chain"
            }
            val attributes =
                Files.readAttributes(
                    normalized,
                    BasicFileAttributes::class.java,
                    LinkOption.NOFOLLOW_LINKS,
                )
            require(
                !attributes.isSymbolicLink &&
                    (
                        attributes.isDirectory ||
                            attributes.isRegularFile
                    )
            ) {
                "Conversation quarantine target must be one real file or directory"
            }
        }
            .isSuccess

    private fun requireNoNestedMoveCandidates(
        states: List<MoveState>,
    ) {
        val sources =
            states
                .map {
                    it.source
                        .normalize()
                }
        sources.forEachIndexed {
            index,
            left,
            ->
            sources
                .drop(
                    index +
                        1,
                )
                .forEach {
                    right ->
                    require(
                        !left.startsWith(
                            right,
                        ) &&
                            !right.startsWith(
                                left,
                            )
                    ) {
                        "Conversation quarantine move candidates overlap: " +
                            left +
                            " <> " +
                            right
                    }
                }
        }
    }

    private fun ensureTrashRoot(
        home: Path,
        trashRoot: Path,
        retirementRoot: Path,
    ) {
        val parent =
            requireNotNull(
                home.parent,
            ) {
                "canonical VexLife Home requires one parent"
            }
        requireRealDirectory(
            parent,
            "VexLife Home parent",
        )
        if (
            !Files.exists(
                trashRoot,
                LinkOption.NOFOLLOW_LINKS,
            )
        ) {
            Files.createDirectory(
                trashRoot,
            )
        }
        requireRealDirectory(
            trashRoot,
            "VexLife Trash",
        )
        VexOwnedPath.ensureDirectory(
            trashRoot,
            retirementRoot,
        )
        VexOwnedPath.ensureDirectory(
            retirementRoot,
            retirementRoot.resolve(
                "payload",
            ),
        )
    }

    private fun moveAtomic(
        retirementRoot: Path,
        source: Path,
        target: Path,
    ) {
        val attributes =
            Files.readAttributes(
                source,
                BasicFileAttributes::class.java,
                LinkOption.NOFOLLOW_LINKS,
            )
        require(
            !attributes.isSymbolicLink &&
                (
                    attributes.isDirectory ||
                        attributes.isRegularFile
                )
        ) {
            "Conversation quarantine source must be one real file or directory"
        }
        VexOwnedPath.ensureParent(
            retirementRoot,
            target,
        )
        try {
            Files.move(
                source,
                target,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (
            _: AtomicMoveNotSupportedException,
        ) {
            error(
                "atomic Conversation quarantine move is unavailable for " +
                    source,
            )
        }
    }

    private fun trashRoot(
        home: Path,
    ): Path {
        val parent =
            requireNotNull(
                home.parent,
            ) {
                "canonical VexLife Home requires one parent"
            }
        return parent.resolve(
            home.fileName
                .toString() +
                "-trash",
        )
            .normalize()
    }

    private fun requireRealDirectory(
        path: Path,
        label: String,
    ) {
        val attributes =
            Files.readAttributes(
                path,
                BasicFileAttributes::class.java,
                LinkOption.NOFOLLOW_LINKS,
            )
        require(
            attributes.isDirectory &&
                !attributes.isSymbolicLink
        ) {
            "$label must be one real non-symlink directory"
        }
    }

    private fun artifactHeld(
        heldReasons: List<String>,
    ): ArtifactCustodyResult =
        ArtifactCustodyResult(
            state = StateArtifactCustodyHeld,
            effectPerformedNow = false,
            trashRoot = null,
            retirementRoot = null,
            movedNow = emptyList(),
            alreadyMoved = emptyList(),
            heldReasons =
                heldReasons
                    .distinct()
                    .sorted(),
            manifestOrNull = null,
        )

    private fun held(
        heldReasons: List<String>,
    ): Result =
        Result(
            state =
                StateHeld,
            effectPerformedNow =
                false,
            trashRoot =
                null,
            retirementRoot =
                null,
            movedNow =
                emptyList(),
            alreadyMoved =
                emptyList(),
            absentOptional =
                emptyList(),
            heldReasons =
                heldReasons
                    .distinct()
                    .sorted(),
            artifactCustodyPending =
                true,
            manifestOrNull =
                null,
        )
}

// [VXG RealForever]
