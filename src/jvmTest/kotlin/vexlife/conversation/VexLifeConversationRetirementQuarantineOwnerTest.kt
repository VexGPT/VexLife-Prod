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
import vexlife.artifact.VexLifeLocalArtifact
import vexlife.artifact.VexLifeLocalArtifactStore
import vexlife.attachment.VexLifeAttachmentDraftRuntime
import vexlife.continuity.VexLifeWorkingFocus
import vexlife.continuity.VexLifeWorkingFocusOwner
import vexlife.filesystem.VexOwnedPath
import vexlife.home.CanonicalVexLifeHomeFixture
import vexlife.memory.VexLifeScoreContinuity
import vexlife.filesystem.VexExclusiveFileLease
import vexlife.memory.VexLifeDailyMemoryDream
import vexlife.companion.DirectTurnContextStore

class VexLifeConversationRetirementQuarantineOwnerTest {
    @Test
    fun relationshipPayloadMovesResumablyWhileSharedArtifactAndLifecycleStayCurrent() {
        val parent =
            Files.createTempDirectory(
                "vexlife-retirement-quarantine-owner-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val retiring =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-quarantine-owner.target",
                channelRef =
                    "channel.retirement-quarantine-owner.target",
            )
        val surviving =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-quarantine-owner.surviving",
                channelRef =
                    "channel.retirement-quarantine-owner.surviving",
            )

        try {
            val formed =
                CanonicalVexLifeHomeFixture.form(
                    home = home,
                    deviceSuffix = "retirement-quarantine-owner-device",
                    lineageSuffix = "retirement-quarantine-owner-lineage",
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
                    "shared-physical-quarantine-resource"
                        .toByteArray(),
                )
            val projection =
                artifactStore.storeTextProjection(
                    artifactRef =
                        original.artifactRef,
                    converterRef =
                        "converter.retirement-quarantine-owner.test",
                    text =
                        "shared physical quarantine projection",
                )
            val attachment =
                VexLifeLocalArtifact.RequestAttachment(
                    artifactRef =
                        original.artifactRef,
                    projectionRef =
                        projection.projectionRef,
                    displayName =
                        "shared-owner.txt",
                )
            val retiringRequest =
                completedTurn(
                    home = home,
                    address = retiring,
                    suffix = "target",
                    baseTime =
                        Instant.parse(
                            "2026-11-30T07:00:00Z",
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
                        "2026-11-30T07:01:00Z",
                    ),
                artifactStore =
                    artifactStore,
                attachment =
                    attachment.copy(
                        displayName =
                            "shared-owner-surviving.txt",
                    ),
            )

            val focusOwner =
                VexLifeWorkingFocusOwner(
                    home,
                )
            val focus =
                focusOwner.setCurrent(
                    draft =
                        VexLifeWorkingFocus.Draft(
                            lineageRef =
                                formed.manifest.currentCompanionLineageRef,
                            threadRef =
                                retiring.threadRef,
                            formationRef =
                                "receipt.retirement-quarantine-owner.focus.001",
                            priorRevisionRefOrNull =
                                null,
                            subjectScopeRefs =
                                listOf(
                                    "subject.retirement-quarantine-owner",
                                ),
                            objective =
                                "Prove physical quarantine lock custody.",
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
                                    retiringRequest.eventRef,
                                ),
                            sourceRefs =
                                listOf(
                                    retiringRequest.eventRef,
                                ),
                        ),
                    formedAt =
                        Instant.parse(
                            "2026-11-30T07:01:30Z",
                        ),
                )

            VexLifeConversationHistoricalReachStore(
                home,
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
                            "2026-11-30T07:01:40Z",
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
                        "instance.retirement-quarantine-owner.frontier",
                    retirementRef =
                        "retirement.conversation.quarantine-owner.001",
                    retiredAt =
                        Instant.parse(
                            "2026-11-30T07:02:00Z",
                        ),
                )
            assertNull(
                DirectConversationAddressDirectory.resolve(
                    productHome = home,
                    threadRef = retiring.threadRef,
                ),
            )

            val relationship =
                VexLifeConversationRetirementQuarantineOwner.realizeRelationshipPayload(
                    productHome = home,
                    marker = begun.marker,
                )
            assertEquals(
                VexLifeConversationRetirementQuarantineOwner.StateRelationshipPayloadCommitted,
                relationship.state,
            )
            assertTrue(
                relationship.effectPerformedNow,
            )
            assertFalse(
                relationship.artifactCustodyPending,
            )
            assertTrue(
                relationship.heldReasons.isEmpty(),
            )

            val trashRoot =
                requireNotNull(
                    relationship.trashRoot,
                )
            assertEquals(
                parent.resolve(
                    ".vexlife-trash",
                ),
                trashRoot,
            )
            val retirementRoot =
                requireNotNull(
                    relationship.retirementRoot,
                )
            val conversationSource =
                home.resolve(
                    retirementPlan.scope.canonicalSources.conversationRoot,
                )
            val conversationTarget =
                retirementRoot.resolve(
                    "payload/" +
                        retirementPlan.scope.canonicalSources.conversationRoot,
                )
            assertFalse(
                Files.exists(
                    conversationSource,
                ),
            )
            assertTrue(
                Files.isDirectory(
                    conversationTarget,
                ),
            )

            val requestBinding =
                VexLifeLocalArtifact.requestBindingRelativePath(
                    retiringRequest.eventHash,
                )
            assertFalse(
                Files.exists(
                    home.resolve(
                        requestBinding,
                    ),
                ),
            )
            assertTrue(
                Files.isRegularFile(
                    retirementRoot.resolve(
                        "payload/" +
                            requestBinding,
                    ),
                ),
            )

            val focusRoot =
                focusOwner.retirementRoot(
                    lineageRef =
                        formed.manifest.currentCompanionLineageRef,
                    threadRef =
                        retiring.threadRef,
                )
            assertFalse(
                Files.exists(
                    focusRoot,
                ),
            )
            assertTrue(
                Files.isDirectory(
                    retirementRoot.resolve(
                        "payload/" +
                            home.relativize(
                                focusRoot,
                            )
                                .joinToString(
                                    "/",
                                ),
                    ),
                ),
            )

            assertTrue(
                Files.isRegularFile(
                    home.resolve(
                        original.custodyRelativePath,
                    ),
                ),
                "shared artifact bytes must remain in current custody",
            )
            assertTrue(
                Files.isRegularFile(
                    home.resolve(
                        VexLifeLocalArtifact.projectionRelativePath(
                            artifactSha256 =
                                original.sha256,
                            projectionIdentitySha256 =
                                requireNotNull(
                                    VexLifeLocalArtifact.projectionIdentitySha256FromRef(
                                        projection.projectionRef,
                                    ),
                                ),
                        ),
                    ),
                ),
            )

            assertNotNull(
                VexLifeConversationRetirementFrontier.readCurrent(
                    productHome = home,
                    threadRef = retiring.threadRef,
                ),
            )
            assertNotNull(
                VexLifeConversationRetirementFrontier.readPlanReceipt(
                    productHome = home,
                    marker = begun.marker,
                ),
            )
            val manifest =
                assertNotNull(
                    relationship.manifestOrNull,
                )
            val absentRuntimeEvidence =
                "runtime/vexlife-prod/turn-evidence/turn.retirement-quarantine-owner.target.json"
            assertTrue(
                absentRuntimeEvidence in
                    manifest.absentOptionalSourceRelativePaths,
            )
            assertTrue(
                manifest.payloadRelativePaths.none {
                    it.endsWith(
                        "turn.retirement-quarantine-owner.target.json",
                    )
                },
                "optional absent turn evidence must not be claimed as Trash payload",
            )

            assertFailsWith<IllegalArgumentException> {
                focusOwner.setCurrent(
                    draft =
                        VexLifeWorkingFocus.Draft(
                            lineageRef =
                                formed.manifest.currentCompanionLineageRef,
                            threadRef =
                                retiring.threadRef,
                            formationRef =
                                "receipt.retirement-quarantine-owner.focus.after",
                            priorRevisionRefOrNull =
                                null,
                            subjectScopeRefs =
                                listOf(
                                    "subject.retirement-quarantine-owner",
                                ),
                            objective =
                                "This retired thread must not gain new Working Focus.",
                            currentQuestionOrNull =
                                null,
                            retainedRelationships =
                                emptyList(),
                            openEdges =
                                emptyList(),
                            nextProbeOrNull =
                                null,
                            sourceBindingRefs =
                                emptyList(),
                            sourceRefs =
                                emptyList(),
                        ),
                )
            }

            val retry =
                VexLifeConversationRetirementQuarantineOwner.realizeRelationshipPayload(
                    productHome = home,
                    marker = begun.marker,
                )
            assertEquals(
                VexLifeConversationRetirementQuarantineOwner.StateRelationshipPayloadCommitted,
                retry.state,
            )
            assertFalse(
                retry.effectPerformedNow,
            )
            assertTrue(
                retry.movedNow.isEmpty(),
            )
            assertTrue(
                retirementPlan.scope.canonicalSources.conversationRoot in
                    retry.alreadyMoved,
            )
            assertEquals(
                relationship.manifestOrNull,
                retry.manifestOrNull,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun invalidExistingRetryTargetHoldsBeforeRecoveryCompletion() {
        val parent =
            Files.createTempDirectory(
                "vexlife-retirement-quarantine-owner-invalid-retry-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val target =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-quarantine-owner.invalid-retry",
                channelRef =
                    "channel.retirement-quarantine-owner.invalid-retry",
            )
        val selected =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-quarantine-owner.invalid-retry-selected",
                channelRef =
                    "channel.retirement-quarantine-owner.invalid-retry-selected",
            )

        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "retirement-quarantine-owner-invalid-retry-device",
                lineageSuffix = "retirement-quarantine-owner-invalid-retry-lineage",
            )
            materialize(
                home = home,
                address = target,
                suffix = "invalid-retry",
            )
            materialize(
                home = home,
                address = selected,
                suffix = "invalid-retry-selected",
            )
            VexLifeConversationSelectionStore(
                home,
            )
                .select(
                    selected.selection(),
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
                        "instance.retirement-quarantine-owner.invalid-retry-frontier",
                    retirementRef =
                        "retirement.conversation.quarantine-owner.invalid-retry",
                )
            val quarantinePlan =
                VexLifeConversationRetirementQuarantinePlan.form(
                    productHome = home,
                    marker = begun.marker,
                )
            val retirementRoot =
                parent.resolve(
                    ".vexlife-trash",
                )
                    .resolve(
                        quarantinePlan.trashDirectoryName,
                    )
            val conversationSource =
                home.resolve(
                    plan.scope.canonicalSources.conversationRoot,
                )
            val conversationTarget =
                retirementRoot.resolve(
                    "payload/" +
                        plan.scope.canonicalSources.conversationRoot,
                )
            val outside =
                parent.resolve(
                    "invalid-retry-outside",
                )

            Files.createDirectories(
                conversationTarget.parent,
            )
            Files.createDirectory(
                outside,
            )
            conversationSource
                .toFile()
                .deleteRecursively()
            Files.createSymbolicLink(
                conversationTarget,
                outside,
            )

            try {
                assertTrue(
                    Files.isSymbolicLink(
                        conversationTarget,
                    ),
                )
                val result =
                    VexLifeConversationRetirementQuarantineOwner.realizeRelationshipPayload(
                        productHome = home,
                        marker = begun.marker,
                    )
                assertEquals(
                    VexLifeConversationRetirementQuarantineOwner.StateHeld,
                    result.state,
                )
                assertEquals(
                    listOf(
                        "INVALID_EXISTING_TARGET:" +
                            plan.scope.canonicalSources.conversationRoot,
                    ),
                    result.heldReasons,
                )
                assertFalse(
                    result.effectPerformedNow,
                )
                assertFalse(
                    Files.exists(
                        retirementRoot.resolve(
                            "manifest.json",
                        ),
                    ),
                    "invalid retry target must not become completed quarantine truth",
                )
            } finally {
                Files.deleteIfExists(
                    conversationTarget,
                )
            }
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun targetOnlyArtifactCustodyMovesAfterRelationshipPayloadAndRetriesIdempotently() {
        val parent =
            Files.createTempDirectory(
                "vexlife-retirement-artifact-custody-owner-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val target =
            VexLifeConversationRetirementFamily.Address(
                threadRef = "thread.retirement-artifact-custody.target",
                channelRef = "channel.retirement-artifact-custody.target",
            )
        val selected =
            VexLifeConversationRetirementFamily.Address(
                threadRef = "thread.retirement-artifact-custody.selected",
                channelRef = "channel.retirement-artifact-custody.selected",
            )
        try {
            CanonicalVexLifeHomeFixture.form(
                home = home,
                deviceSuffix = "retirement-artifact-custody-device",
                lineageSuffix = "retirement-artifact-custody-lineage",
            )
            materialize(
                home = home,
                address = target,
                suffix = "artifact-custody-target",
            )
            materialize(
                home = home,
                address = selected,
                suffix = "artifact-custody-selected",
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
                    "target-only artifact custody"
                        .toByteArray(),
                )
            val projection =
                store.storeTextProjection(
                    artifactRef = original.artifactRef,
                    converterRef = "converter.retirement-artifact-custody.test",
                    text = "target-only artifact custody",
                )
            val attachment =
                VexLifeLocalArtifact.RequestAttachment(
                    artifactRef = original.artifactRef,
                    projectionRef = projection.projectionRef,
                    displayName = "target-only.txt",
                )
            completedTurn(
                home = home,
                address = target,
                suffix = "artifact-custody-target",
                baseTime =
                    Instant.parse(
                        "2026-11-30T08:10:00Z",
                    ),
                artifactStore = store,
                attachment = attachment,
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
                    instanceRef = "instance.retirement-artifact-custody.frontier",
                    retirementRef = "retirement.conversation.artifact-custody.001",
                )
            val relationship =
                VexLifeConversationRetirementQuarantineOwner.realizeRelationshipPayload(
                    productHome = home,
                    marker = begun.marker,
                )
            assertEquals(
                VexLifeConversationRetirementQuarantineOwner.StateArtifactCustodyPending,
                relationship.state,
            )
            val artifactPaths =
                listOf(
                    original.custodyRelativePath,
                    VexLifeLocalArtifact.artifactMetadataRelativePath(
                        original.sha256,
                    ),
                    VexLifeLocalArtifact.projectionRelativePath(
                        artifactSha256 = original.sha256,
                        projectionIdentitySha256 =
                            requireNotNull(
                                VexLifeLocalArtifact.projectionIdentitySha256FromRef(
                                    projection.projectionRef,
                                ),
                            ),
                    ),
                )
                    .sorted()
            artifactPaths.forEach {
                assertTrue(
                    Files.isRegularFile(
                        home.resolve(
                            it,
                        ),
                    ),
                )
            }

            val draft =
                VexLifeAttachmentDraftRuntime()
            val lockPath =
                store.retirementArtifactCustodyLockPath(
                    original.artifactRef,
                )
            VexExclusiveFileLease
                .acquire(
                    lockPath,
                )
                .use {
                    val held =
                        VexLifeConversationRetirementQuarantineOwner.realizeArtifactCustody(
                            productHome = home,
                            marker = begun.marker,
                            attachmentDraft = draft,
                        )
                    assertEquals(
                        VexLifeConversationRetirementQuarantineOwner.StateArtifactCustodyHeld,
                        held.state,
                    )
                    assertEquals(
                        listOf(
                            "ARTIFACT_CUSTODY_LOCK_BUSY_OR_INVALID:" +
                                original.artifactRef,
                        ),
                        held.heldReasons,
                    )
                }

            val artifactCustody =
                VexLifeConversationRetirementQuarantineOwner.realizeArtifactCustody(
                    productHome = home,
                    marker = begun.marker,
                    attachmentDraft = draft,
                )
            assertEquals(
                VexLifeConversationRetirementQuarantineOwner.StateArtifactCustodyCommitted,
                artifactCustody.state,
            )
            assertTrue(
                artifactCustody.effectPerformedNow,
            )
            assertEquals(
                artifactPaths,
                artifactCustody.movedNow,
            )
            val retirementRoot =
                requireNotNull(
                    artifactCustody.retirementRoot,
                )
            artifactPaths.forEach {
                relativePath ->
                assertFalse(
                    Files.exists(
                        home.resolve(
                            relativePath,
                        ),
                    ),
                )
                assertTrue(
                    Files.isRegularFile(
                        retirementRoot.resolve(
                            "artifact-payload/" +
                                relativePath,
                        ),
                    ),
                )
            }
            assertTrue(
                requireNotNull(
                    artifactCustody.manifestOrNull,
                )
                    .artifactCustodyComplete,
            )

            val preparationPath =
                retirementRoot.resolve(
                    "artifact-custody-preparation.json",
                )
            val preparationBytes =
                Files.readAllBytes(
                    preparationPath,
                )
            val rawTarget =
                retirementRoot.resolve(
                    "artifact-payload/" +
                        original.custodyRelativePath,
                )
            val rawTargetBytes =
                Files.readAllBytes(
                    rawTarget,
                )
            val projectionRelativePath =
                artifactPaths.single {
                    it.startsWith(
                        "attachments/projections/",
                    )
                }
            val projectionTarget =
                retirementRoot.resolve(
                    "artifact-payload/" +
                        projectionRelativePath,
                )
            val projectionTargetBytes =
                Files.readAllBytes(
                    projectionTarget,
                )

            Files.delete(
                preparationPath,
            )
            val missingPreparation =
                VexLifeConversationRetirementQuarantineOwner.realizeArtifactCustody(
                    productHome = home,
                    marker = begun.marker,
                    attachmentDraft = draft,
                )
            assertEquals(
                VexLifeConversationRetirementQuarantineOwner.StateArtifactCustodyHeld,
                missingPreparation.state,
            )
            assertEquals(
                listOf(
                    "ARTIFACT_CUSTODY_PREPARATION_MISSING_FOR_EXISTING_TARGET",
                ),
                missingPreparation.heldReasons,
            )
            Files.write(
                preparationPath,
                preparationBytes,
            )

            Files.write(
                rawTarget,
                "corrupt artifact custody retry"
                    .toByteArray(),
            )
            val corruptedRetry =
                VexLifeConversationRetirementQuarantineOwner.realizeArtifactCustody(
                    productHome = home,
                    marker = begun.marker,
                    attachmentDraft = draft,
                )
            assertEquals(
                VexLifeConversationRetirementQuarantineOwner.StateArtifactCustodyHeld,
                corruptedRetry.state,
            )
            assertEquals(
                listOf(
                    "INVALID_EXISTING_ARTIFACT_TARGET:" +
                        original.custodyRelativePath,
                ),
                corruptedRetry.heldReasons,
            )
            Files.write(
                rawTarget,
                rawTargetBytes,
            )

            Files.delete(
                projectionTarget,
            )
            Files.createDirectory(
                projectionTarget,
            )
            val wrongKindRetry =
                VexLifeConversationRetirementQuarantineOwner.realizeArtifactCustody(
                    productHome = home,
                    marker = begun.marker,
                    attachmentDraft = draft,
                )
            assertEquals(
                VexLifeConversationRetirementQuarantineOwner.StateArtifactCustodyHeld,
                wrongKindRetry.state,
            )
            assertEquals(
                listOf(
                    "INVALID_EXISTING_ARTIFACT_TARGET:" +
                        projectionRelativePath,
                ),
                wrongKindRetry.heldReasons,
            )
            Files.delete(
                projectionTarget,
            )
            Files.write(
                projectionTarget,
                projectionTargetBytes,
            )

            val retry =
                VexLifeConversationRetirementQuarantineOwner.realizeArtifactCustody(
                    productHome = home,
                    marker = begun.marker,
                    attachmentDraft = draft,
                )
            assertEquals(
                VexLifeConversationRetirementQuarantineOwner.StateArtifactCustodyCommitted,
                retry.state,
            )
            assertFalse(
                retry.effectPerformedNow,
            )
            assertTrue(
                retry.movedNow.isEmpty(),
            )
            assertEquals(
                artifactPaths,
                retry.alreadyMoved,
            )
            assertEquals(
                artifactCustody.manifestOrNull,
                retry.manifestOrNull,
            )
        } finally {
            parent
                .toFile()
                .deleteRecursively()
        }
    }

    @Test
    fun scoreWriterPresenceHoldsBeforeTrashOrPayloadMovement() {
        val parent =
            Files.createTempDirectory(
                "vexlife-retirement-quarantine-owner-held-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val target =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-quarantine-owner.held",
                channelRef =
                    "channel.retirement-quarantine-owner.held",
            )
        val selected =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-quarantine-owner.held-selected",
                channelRef =
                    "channel.retirement-quarantine-owner.held-selected",
            )

        try {
            val formed =
                CanonicalVexLifeHomeFixture.form(
                    home = home,
                    deviceSuffix = "retirement-quarantine-owner-held-device",
                    lineageSuffix = "retirement-quarantine-owner-held-lineage",
                )
            materialize(
                home = home,
                address = target,
                suffix = "held",
            )
            materialize(
                home = home,
                address = selected,
                suffix = "held-selected",
            )
            VexLifeConversationSelectionStore(
                home,
            )
                .select(
                    selected.selection(),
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
                        "instance.retirement-quarantine-owner.held-frontier",
                    retirementRef =
                        "retirement.conversation.quarantine-owner.held",
                )

            val scoreLock =
                VexLifeScoreContinuity.retirementWriterLockPath(
                    productHome = home,
                    lineageRef =
                        formed.manifest.currentCompanionLineageRef,
                    threadRef =
                        target.threadRef,
                )
            VexOwnedPath.ensureParent(
                home,
                scoreLock,
            )
            Files.writeString(
                scoreLock,
                "synthetic active writer hold",
            )

            val result =
                VexLifeConversationRetirementQuarantineOwner.realizeRelationshipPayload(
                    productHome = home,
                    marker = begun.marker,
                )
            assertEquals(
                VexLifeConversationRetirementQuarantineOwner.StateHeld,
                result.state,
            )
            assertTrue(
                "SCORE_WRITER_PRESENT" in
                    result.heldReasons,
            )
            assertFalse(
                result.effectPerformedNow,
            )
            assertFalse(
                Files.exists(
                    parent.resolve(
                        ".vexlife-trash",
                    ),
                ),
                "held writer must stop before Trash formation",
            )
            assertTrue(
                Files.isDirectory(
                    home.resolve(
                        plan.scope.canonicalSources.conversationRoot,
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
    fun scoreAndDailyOwnerMutexesHoldBeforeTrashOrPayloadMovement() {
        val parent =
            Files.createTempDirectory(
                "vexlife-retirement-quarantine-owner-mutex-",
            )
                .toAbsolutePath()
        val home =
            parent.resolve(
                ".vexlife",
            )
        val target =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-quarantine-owner.mutex",
                channelRef =
                    "channel.retirement-quarantine-owner.mutex",
            )
        val selected =
            VexLifeConversationRetirementFamily.Address(
                threadRef =
                    "thread.retirement-quarantine-owner.mutex-selected",
                channelRef =
                    "channel.retirement-quarantine-owner.mutex-selected",
            )

        try {
            val formed =
                CanonicalVexLifeHomeFixture.form(
                    home = home,
                    deviceSuffix = "retirement-quarantine-owner-mutex-device",
                    lineageSuffix = "retirement-quarantine-owner-mutex-lineage",
                )
            materialize(
                home = home,
                address = target,
                suffix = "mutex",
            )
            materialize(
                home = home,
                address = selected,
                suffix = "mutex-selected",
            )
            VexLifeConversationSelectionStore(
                home,
            )
                .select(
                    selected.selection(),
                )

            val coordinatePlan =
                VexLifeConversationRetirementPlan.form(
                    productHome = home,
                    address = target,
                )
            VexOwnedPath.ensureDirectory(
                home,
                home.resolve(
                    coordinatePlan.scope.canonicalSources.scoreRoot,
                ),
            )
            VexOwnedPath.ensureDirectory(
                home,
                home.resolve(
                    coordinatePlan.scope.canonicalSources.dailyMemoryRoot,
                ),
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
                        "instance.retirement-quarantine-owner.mutex-frontier",
                    retirementRef =
                        "retirement.conversation.quarantine-owner.mutex",
                )

            val scoreOwnerLock =
                VexLifeScoreContinuity.retirementOwnerLockPath(
                    productHome = home,
                    lineageRef =
                        formed.manifest.currentCompanionLineageRef,
                    threadRef =
                        target.threadRef,
                )
            VexOwnedPath.ensureParent(
                home,
                scoreOwnerLock,
            )
            VexExclusiveFileLease
                .acquire(
                    scoreOwnerLock,
                )
                .use {
                    val held =
                        VexLifeConversationRetirementQuarantineOwner
                            .realizeRelationshipPayload(
                                productHome = home,
                                marker = begun.marker,
                            )
                    assertEquals(
                        VexLifeConversationRetirementQuarantineOwner.StateHeld,
                        held.state,
                    )
                    assertEquals(
                        listOf(
                            "SCORE_LOCK_BUSY_OR_INVALID",
                        ),
                        held.heldReasons,
                    )
                    assertFalse(
                        held.effectPerformedNow,
                    )
                    assertFalse(
                        Files.exists(
                            parent.resolve(
                                ".vexlife-trash",
                            ),
                        ),
                    )
                }

            val dailyOwnerLock =
                VexLifeDailyMemoryDream.retirementOwnerLockPath(
                    productHome = home,
                    lineageRef =
                        formed.manifest.currentCompanionLineageRef,
                    threadRef =
                        target.threadRef,
                )
            VexOwnedPath.ensureParent(
                home,
                dailyOwnerLock,
            )
            VexExclusiveFileLease
                .acquire(
                    dailyOwnerLock,
                )
                .use {
                    val held =
                        VexLifeConversationRetirementQuarantineOwner
                            .realizeRelationshipPayload(
                                productHome = home,
                                marker = begun.marker,
                            )
                    assertEquals(
                        VexLifeConversationRetirementQuarantineOwner.StateHeld,
                        held.state,
                    )
                    assertEquals(
                        listOf(
                            "DAILY_MEMORY_LOCK_BUSY_OR_INVALID",
                        ),
                        held.heldReasons,
                    )
                    assertFalse(
                        held.effectPerformedNow,
                    )
                    assertFalse(
                        Files.exists(
                            parent.resolve(
                                ".vexlife-trash",
                            ),
                        ),
                    )
                }

            val focusOwnerLock =
                VexLifeWorkingFocusOwner(
                    home,
                )
                    .retirementLockPath(
                        lineageRef =
                            formed.manifest.currentCompanionLineageRef,
                        threadRef =
                            target.threadRef,
                    )
            VexOwnedPath.ensureParent(
                home,
                focusOwnerLock,
            )
            VexExclusiveFileLease
                .acquire(
                    focusOwnerLock,
                )
                .use {
                    val held =
                        VexLifeConversationRetirementQuarantineOwner
                            .realizeRelationshipPayload(
                                productHome = home,
                                marker = begun.marker,
                            )
                    assertEquals(
                        VexLifeConversationRetirementQuarantineOwner.StateHeld,
                        held.state,
                    )
                    assertEquals(
                        listOf(
                            "WORKING_FOCUS_LOCK_BUSY_OR_INVALID",
                        ),
                        held.heldReasons,
                    )
                    assertFalse(
                        Files.exists(
                            parent.resolve(
                                ".vexlife-trash",
                            ),
                        ),
                        "absent optional Working Focus root must still be synchronized",
                    )
                }

            val contextOwnerLock =
                DirectTurnContextStore(
                    productHome = home,
                    threadRef = target.threadRef,
                )
                    .retirementMutationLockPath()
            VexOwnedPath.ensureParent(
                home,
                contextOwnerLock,
            )
            VexExclusiveFileLease
                .acquire(
                    contextOwnerLock,
                )
                .use {
                    val held =
                        VexLifeConversationRetirementQuarantineOwner
                            .realizeRelationshipPayload(
                                productHome = home,
                                marker = begun.marker,
                            )
                    assertEquals(
                        listOf(
                            "TURN_CONTEXT_LOCK_BUSY_OR_INVALID",
                        ),
                        held.heldReasons,
                    )
                    assertFalse(
                        Files.exists(
                            parent.resolve(
                                ".vexlife-trash",
                            ),
                        ),
                    )
                }

            val requestResourceOwnerLock =
                VexLifeLocalArtifactStore(
                    home,
                )
                    .retirementRequestRelationshipLockPath(
                        companionLineageRef =
                            formed.manifest.currentCompanionLineageRef,
                        threadRef =
                            target.threadRef,
                    )
            VexOwnedPath.ensureParent(
                home,
                requestResourceOwnerLock,
            )
            VexExclusiveFileLease
                .acquire(
                    requestResourceOwnerLock,
                )
                .use {
                    val held =
                        VexLifeConversationRetirementQuarantineOwner
                            .realizeRelationshipPayload(
                                productHome = home,
                                marker = begun.marker,
                            )
                    assertEquals(
                        listOf(
                            "REQUEST_RESOURCE_LOCK_BUSY_OR_INVALID",
                        ),
                        held.heldReasons,
                    )
                    assertFalse(
                        Files.exists(
                            parent.resolve(
                                ".vexlife-trash",
                            ),
                        ),
                    )
                }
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
                    "instance.retirement-quarantine-owner.materialize." +
                        suffix,
            ) {
                materializeAddress(
                    formedAt =
                        Instant.parse(
                            "2026-11-30T06:59:00Z",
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
    ): DirectConversationStore.Event {
        return DirectConversationStore(
            productHome = home,
            threadRef = address.threadRef,
            channelRef = address.channelRef,
        )
            .withWriterLease(
                instanceRef =
                    "instance.retirement-quarantine-owner.turn." +
                        suffix,
            ) {
                val request =
                    beginRequest(
                        turnRef =
                            "turn.retirement-quarantine-owner." +
                                suffix,
                        requestMessageRef =
                            "message.retirement-quarantine-owner.human." +
                                suffix,
                        content =
                            "Physical quarantine request " +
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
                            "message.retirement-quarantine-owner.vex." +
                                suffix,
                        content =
                            "Physical quarantine response " +
                                suffix,
                        model =
                            "default_model",
                        endpointOrigin =
                            "http://127.0.0.1:8765",
                        runtimeObservationRef =
                            "observation.retirement-quarantine-owner." +
                                suffix,
                        invocationEvidenceRef =
                            "evidence.retirement-quarantine-owner." +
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
                request
            }
    }
}

// [VXG RealForever]
