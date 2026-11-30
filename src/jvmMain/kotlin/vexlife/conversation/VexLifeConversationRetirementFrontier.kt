package vexlife.conversation

import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import kotlinx.serialization.Serializable
import vexlife.contract.VexContractJson
import vexlife.contract.VexDurableContractFile
import vexlife.filesystem.VexOwnedPath
import vexlife.home.VexLifeProdHomeFiles

/**
 * Content-free lifecycle custody for one whole Conversation retired by the person.
 *
 * The prepared plan receipt freezes the exact dependency closure before current source is cut off.
 * The frontier then changes lifecycle currentness atomically by pointing at that receipt. Physical
 * quarantine remains a later resumable effect.
 *
 * RETIRED_BY_PERSON != MISSING
 * RETIRED_BY_PERSON != NEVER_EXISTED
 * PLAN_PREPARED != RETIRED
 * FRONTIER_PUBLISHED != QUARANTINE_COMPLETE
 */
internal object VexLifeConversationRetirementFrontier {
    const val PlanSchema =
        "vexlife-prod.conversation-retirement-plan-receipt/v1"
    const val PlanTruthClass =
        "CONVERSATION_RETIREMENT_PLAN_RECEIPT"

    const val Schema =
        "vexlife-prod.conversation-retirement-frontier/v1"
    const val TruthClass =
        "CONVERSATION_RETIRED_BY_PERSON"
    const val SourceClass =
        "CONVERSATION"
    const val ScopeWholeThread =
        "WHOLE_THREAD"
    const val LifecycleState =
        "RETIREMENT_FRONTIER_PUBLISHED"

    @Serializable
    data class CanonicalSources(
        val conversationRoot: String,
        val contextRoot: String,
        val scoreRoot: String,
        val dailyMemoryRoot: String,
    )

    @Serializable
    data class HistoricalReach(
        val allowed: Boolean,
        val explicit: Boolean,
        val changedAt: String?,
    )

    @Serializable
    data class WorkingContinuity(
        val refs: List<String>,
    )

    @Serializable
    data class WorkingCycle(
        val refs: List<String>,
        val externalEffectsExecuted: Boolean,
        val externalEffectMayHaveExecuted: Boolean,
    )

    @Serializable
    data class WorkingFocus(
        val state: String,
        val refs: List<String>,
    )

    @Serializable
    data class MemoryFrontier(
        val conversationHeadSha256: String?,
        val priorConversationHeadSha256: String?,
        val conversationSequence: Long?,
        val scoreHeadSha256: String?,
        val scoreSourceConversationHeadSha256: String?,
        val semanticAuthorityHeadSha256: String?,
        val dailyDreamHeadSha256: String?,
        val dailySourceConversationHeadSha256: String?,
        val dailySourceScoreHeadSha256: String?,
        val dailySourceSemanticAuthorityHeadSha256: String?,
    )

    @Serializable
    data class AcceptedSemantic(
        val state: String,
        val projectionRef: String,
        val projectionFingerprint: String,
        val scoreHeadSha256: String?,
        val semanticAuthorityHeadSha256: String?,
        val statementRefs: List<String>,
        val semanticAcceptanceRefs: List<String>,
        val sourceConversationHeadSha256s: List<String>,
        val crossThreadObservationMustReobserve: Boolean,
    )

    @Serializable
    data class RequestResource(
        val requestEventRef: String,
        val requestEventHash: String,
        val requestResourceRef: String,
        val artifactRef: String,
        val projectionRef: String,
        val visualInterpretationRefOrNull: String?,
        val visualInterpretationSha256OrNull: String?,
        val survivingArtifactRequestEventHashes: List<String>,
        val survivingProjectionRequestEventHashes: List<String>,
    )

    @Serializable
    data class LocatorInvalidation(
        val sourceConversationHeadSha256: String?,
        val required: Boolean,
    )

    @Serializable
    private data class PlanCore(
        val schemaVersion: String,
        val truthClass: String,
        val homeRef: String,
        val deviceRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val channelRef: String,
        val addressSource: String,
        val addressFormedAt: String?,
        val currentConversationHeadSha256: String?,
        val priorConversationHeadSha256: String?,
        val conversationSequence: Long?,
        val selected: Boolean,
        val canonicalSources: CanonicalSources,
        val writerState: String,
        val historicalReach: HistoricalReach,
        val workingContinuityOrNull: WorkingContinuity?,
        val workingCycleOrNull: WorkingCycle?,
        val workingFocusOrNull: WorkingFocus?,
        val memoryFrontier: MemoryFrontier,
        val acceptedSemantic: AcceptedSemantic,
        val requestResources: List<RequestResource>,
        val locatorInvalidation: LocatorInvalidation,
        val addressDirectoryCount: Int,
        val runtimeTurnAdmissionRequired: Boolean,
        val destructiveRealizationAdmitted: Boolean,
        val effectsPerformed: Boolean,
    )

    @Serializable
    data class PlanReceipt(
        val schemaVersion: String,
        val truthClass: String,
        val homeRef: String,
        val deviceRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val channelRef: String,
        val addressSource: String,
        val addressFormedAt: String?,
        val currentConversationHeadSha256: String?,
        val priorConversationHeadSha256: String?,
        val conversationSequence: Long?,
        val selected: Boolean,
        val canonicalSources: CanonicalSources,
        val writerState: String,
        val historicalReach: HistoricalReach,
        val workingContinuityOrNull: WorkingContinuity?,
        val workingCycleOrNull: WorkingCycle?,
        val workingFocusOrNull: WorkingFocus?,
        val memoryFrontier: MemoryFrontier,
        val acceptedSemantic: AcceptedSemantic,
        val requestResources: List<RequestResource>,
        val locatorInvalidation: LocatorInvalidation,
        val addressDirectoryCount: Int,
        val runtimeTurnAdmissionRequired: Boolean,
        val destructiveRealizationAdmitted: Boolean,
        val effectsPerformed: Boolean,
        val planRef: String,
        val planSha256: String,
    )

    @Serializable
    private data class Core(
        val schemaVersion: String,
        val truthClass: String,
        val retirementRef: String,
        val homeRef: String,
        val deviceRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val channelRef: String,
        val sourceConversationHeadSha256: String?,
        val planRef: String,
        val planSha256: String,
        val sourceClass: String,
        val scope: String,
        val retiredAt: String,
        val contentAvailable: Boolean,
        val lifecycleState: String,
    )

    @Serializable
    data class Marker(
        val schemaVersion: String,
        val truthClass: String,
        val retirementRef: String,
        val homeRef: String,
        val deviceRef: String,
        val companionLineageRef: String,
        val threadRef: String,
        val channelRef: String,
        val sourceConversationHeadSha256: String?,
        val planRef: String,
        val planSha256: String,
        val sourceClass: String,
        val scope: String,
        val retiredAt: String,
        val contentAvailable: Boolean,
        val lifecycleState: String,
        val retirementSha256: String,
    )

    fun formPlanReceipt(
        plan: VexLifeConversationRetirementPlan.Plan,
    ): PlanReceipt {
        require(
            !plan.scope.selected &&
                plan.writerCustody.state ==
                "IDLE" &&
                !plan.writerCustody.recoveryRequired &&
                plan.writerCustody.instanceRef ==
                null &&
                plan.writerCustody.leaseSha256 ==
                null &&
                !plan.destructiveRealizationAdmitted &&
                !plan.effectsPerformed
        ) {
            "Conversation retirement plan receipt requires one non-selected idle read-only plan"
        }

        val core =
            PlanCore(
                schemaVersion = PlanSchema,
                truthClass = PlanTruthClass,
                homeRef =
                    plan.scope.homeIdentity.homeRef,
                deviceRef =
                    plan.scope.homeIdentity.deviceRef,
                companionLineageRef =
                    plan.scope.homeIdentity.companionLineageRef,
                threadRef =
                    plan.scope.address.threadRef,
                channelRef =
                    plan.scope.address.channelRef,
                addressSource =
                    plan.scope.addressSource,
                addressFormedAt =
                    plan.scope.addressFormedAt,
                currentConversationHeadSha256 =
                    plan.scope.currentConversationHeadSha256,
                priorConversationHeadSha256 =
                    plan.scope.priorConversationHeadSha256,
                conversationSequence =
                    plan.scope.conversationSequence,
                selected =
                    plan.scope.selected,
                canonicalSources =
                    CanonicalSources(
                        conversationRoot =
                            plan.scope.canonicalSources.conversationRoot,
                        contextRoot =
                            plan.scope.canonicalSources.contextRoot,
                        scoreRoot =
                            plan.scope.canonicalSources.scoreRoot,
                        dailyMemoryRoot =
                            plan.scope.canonicalSources.dailyMemoryRoot,
                    ),
                writerState =
                    plan.writerCustody.state,
                historicalReach =
                    HistoricalReach(
                        allowed =
                            plan.historicalReach.allowed,
                        explicit =
                            plan.historicalReach.explicit,
                        changedAt =
                            plan.historicalReach.changedAt,
                    ),
                workingContinuityOrNull =
                    plan.workingContinuityOrNull
                        ?.let {
                            current ->
                            WorkingContinuity(
                                refs =
                                    listOf(
                                        current.checkpointRef,
                                        current.checkpointFingerprint,
                                        current.commitReceiptRef,
                                        current.commitReceiptFingerprint,
                                        current.headRef,
                                        current.headFingerprint,
                                    )
                                        .sorted(),
                            )
                        },
                workingCycleOrNull =
                    plan.workingCycleOrNull
                        ?.let {
                            current ->
                            WorkingCycle(
                                refs =
                                    listOfNotNull(
                                        current.cycleCheckpointRef,
                                        current.cycleFingerprint,
                                        current.requestEventRef,
                                        current.requestEventSha256,
                                        current.workingFocusRefOrNull,
                                        current.workingFocusStateRefOrNull,
                                        current.workingFocusRevisionRefOrNull,
                                    )
                                        .sorted(),
                                externalEffectsExecuted =
                                    current.externalEffectsExecuted,
                                externalEffectMayHaveExecuted =
                                    current.externalEffectMayHaveExecuted,
                            )
                        },
                workingFocusOrNull =
                    plan.workingFocusOrNull
                        ?.let {
                            current ->
                            WorkingFocus(
                                state =
                                    current.state,
                                refs =
                                    listOfNotNull(
                                        current.stateRef,
                                        current.stateFingerprint,
                                        current.revisionRefOrNull,
                                        current.revisionFingerprintOrNull,
                                        current.headFingerprint,
                                    )
                                        .sorted(),
                            )
                        },
                memoryFrontier =
                    MemoryFrontier(
                        conversationHeadSha256 =
                            plan.memoryFrontier.conversationHeadSha256,
                        priorConversationHeadSha256 =
                            plan.memoryFrontier.priorConversationHeadSha256,
                        conversationSequence =
                            plan.memoryFrontier.conversationSequence,
                        scoreHeadSha256 =
                            plan.memoryFrontier.scoreHeadSha256,
                        scoreSourceConversationHeadSha256 =
                            plan.memoryFrontier.scoreSourceConversationHeadSha256,
                        semanticAuthorityHeadSha256 =
                            plan.memoryFrontier.semanticAuthorityHeadSha256,
                        dailyDreamHeadSha256 =
                            plan.memoryFrontier.dailyDreamHeadSha256,
                        dailySourceConversationHeadSha256 =
                            plan.memoryFrontier.dailySourceConversationHeadSha256,
                        dailySourceScoreHeadSha256 =
                            plan.memoryFrontier.dailySourceScoreHeadSha256,
                        dailySourceSemanticAuthorityHeadSha256 =
                            plan.memoryFrontier.dailySourceSemanticAuthorityHeadSha256,
                    ),
                acceptedSemantic =
                    AcceptedSemantic(
                        state =
                            plan.acceptedSemantic.state,
                        projectionRef =
                            plan.acceptedSemantic.projectionRef,
                        projectionFingerprint =
                            plan.acceptedSemantic.projectionFingerprint,
                        scoreHeadSha256 =
                            plan.acceptedSemantic.scoreHeadSha256,
                        semanticAuthorityHeadSha256 =
                            plan.acceptedSemantic.semanticAuthorityHeadSha256,
                        statementRefs =
                            plan.acceptedSemantic.statementRefs.sorted(),
                        semanticAcceptanceRefs =
                            plan.acceptedSemantic.semanticAcceptanceRefs.sorted(),
                        sourceConversationHeadSha256s =
                            plan.acceptedSemantic.sourceConversationHeadSha256s.sorted(),
                        crossThreadObservationMustReobserve =
                            plan.acceptedSemantic.crossThreadObservationMustReobserve,
                    ),
                requestResources =
                    plan.requestResources
                        .map {
                            resource ->
                            RequestResource(
                                requestEventRef =
                                    resource.requestEventRef,
                                requestEventHash =
                                    resource.requestEventHash,
                                requestResourceRef =
                                    resource.requestResourceRef,
                                artifactRef =
                                    resource.artifactRef,
                                projectionRef =
                                    resource.projectionRef,
                                visualInterpretationRefOrNull =
                                    resource.visualInterpretationRefOrNull,
                                visualInterpretationSha256OrNull =
                                    resource.visualInterpretationSha256OrNull,
                                survivingArtifactRequestEventHashes =
                                    resource.survivingArtifactRequestEventHashes.sorted(),
                                survivingProjectionRequestEventHashes =
                                    resource.survivingProjectionRequestEventHashes.sorted(),
                            )
                        }
                        .sortedWith(
                            compareBy<RequestResource>(
                                RequestResource::requestEventHash,
                                RequestResource::requestResourceRef,
                            ),
                        ),
                locatorInvalidation =
                    LocatorInvalidation(
                        sourceConversationHeadSha256 =
                            plan.locatorInvalidation.sourceConversationHeadSha256,
                        required =
                            plan.locatorInvalidation.required,
                    ),
                addressDirectoryCount =
                    plan.addressDirectoryCount,
                runtimeTurnAdmissionRequired =
                    plan.runtimeTurnAdmissionRequired,
                destructiveRealizationAdmitted =
                    plan.destructiveRealizationAdmitted,
                effectsPerformed =
                    plan.effectsPerformed,
            )
        val digest =
            sha256(
                VexContractJson.canonicalEncode(
                    core,
                ),
            )
        return PlanReceipt(
            schemaVersion = core.schemaVersion,
            truthClass = core.truthClass,
            homeRef = core.homeRef,
            deviceRef = core.deviceRef,
            companionLineageRef =
                core.companionLineageRef,
            threadRef = core.threadRef,
            channelRef = core.channelRef,
            addressSource = core.addressSource,
            addressFormedAt = core.addressFormedAt,
            currentConversationHeadSha256 =
                core.currentConversationHeadSha256,
            priorConversationHeadSha256 =
                core.priorConversationHeadSha256,
            conversationSequence =
                core.conversationSequence,
            selected = core.selected,
            canonicalSources = core.canonicalSources,
            writerState = core.writerState,
            historicalReach = core.historicalReach,
            workingContinuityOrNull =
                core.workingContinuityOrNull,
            workingCycleOrNull =
                core.workingCycleOrNull,
            workingFocusOrNull =
                core.workingFocusOrNull,
            memoryFrontier =
                core.memoryFrontier,
            acceptedSemantic =
                core.acceptedSemantic,
            requestResources =
                core.requestResources,
            locatorInvalidation =
                core.locatorInvalidation,
            addressDirectoryCount =
                core.addressDirectoryCount,
            runtimeTurnAdmissionRequired =
                core.runtimeTurnAdmissionRequired,
            destructiveRealizationAdmitted =
                core.destructiveRealizationAdmitted,
            effectsPerformed =
                core.effectsPerformed,
            planRef =
                "retirement-plan." +
                    digest.take(
                        32,
                    ),
            planSha256 =
                digest,
        )
            .also(
                ::validatePlanReceipt,
            )
    }

    fun preparePlanReceipt(
        productHome: Path,
        receipt: PlanReceipt,
    ): PlanReceipt {
        validatePlanReceipt(
            receipt,
        )
        val home =
            currentHome(
                productHome,
            )
        requireCurrentHomeIdentity(
            current = home.second,
            homeRef = receipt.homeRef,
            deviceRef = receipt.deviceRef,
            lineageRef =
                receipt.companionLineageRef,
        )

        val existingFrontier =
            readCurrent(
                productHome = home.first,
                threadRef = receipt.threadRef,
            )
        if (
            existingFrontier !=
            null
        ) {
            require(
                existingFrontier.planRef ==
                    receipt.planRef &&
                    existingFrontier.planSha256 ==
                    receipt.planSha256
            ) {
                "published Conversation retirement frontier binds a different prepared plan"
            }
            return requireNotNull(
                readPlanReceipt(
                    productHome = home.first,
                    marker = existingFrontier,
                ),
            )
        }

        VexDurableContractFile.write(
            ownedRoot = home.first,
            path =
                planPath(
                    home = home.first,
                    lineageRef =
                        receipt.companionLineageRef,
                    threadRef =
                        receipt.threadRef,
                ),
            value = receipt,
        )

        return requireNotNull(
            readPreparedPlanReceipt(
                productHome = home.first,
                threadRef =
                    receipt.threadRef,
            ),
        ) {
            "Conversation retirement plan receipt did not re-observe"
        }
            .also {
                require(
                    it ==
                        receipt
                ) {
                    "Conversation retirement plan receipt readback differs from prepared closure"
                }
            }
    }

    fun readPreparedPlanReceipt(
        productHome: Path,
        threadRef: String,
    ): PlanReceipt? {
        requirePortableRef(
            threadRef,
            "threadRef",
        )
        val (
            home,
            current,
        ) =
            currentHome(
                productHome,
            )
        val receipt =
            VexDurableContractFile.read<PlanReceipt>(
                ownedRoot = home,
                path =
                    planPath(
                        home = home,
                        lineageRef =
                            current.manifest.currentCompanionLineageRef,
                        threadRef = threadRef,
                    ),
            )
                ?: return null
        validatePlanReceipt(
            receipt,
        )
        requireCurrentHomeIdentity(
            current = current,
            homeRef = receipt.homeRef,
            deviceRef = receipt.deviceRef,
            lineageRef =
                receipt.companionLineageRef,
        )
        require(
            receipt.threadRef ==
                threadRef
        ) {
            "Conversation retirement plan receipt thread differs from its lifecycle coordinate"
        }
        return receipt
    }

    fun form(
        plan: VexLifeConversationRetirementPlan.Plan,
        planReceipt: PlanReceipt,
        retirementRef: String,
        retiredAt: Instant,
    ): Marker {
        val expectedReceipt =
            formPlanReceipt(
                plan,
            )
        require(
            expectedReceipt ==
                planReceipt
        ) {
            "Conversation retirement frontier requires the exact prepared plan receipt"
        }
        requirePortableRef(
            retirementRef,
            "retirementRef",
        )
        val scope =
            plan.scope
        val core =
            Core(
                schemaVersion = Schema,
                truthClass = TruthClass,
                retirementRef = retirementRef,
                homeRef = scope.homeIdentity.homeRef,
                deviceRef = scope.homeIdentity.deviceRef,
                companionLineageRef =
                    scope.homeIdentity.companionLineageRef,
                threadRef = scope.address.threadRef,
                channelRef = scope.address.channelRef,
                sourceConversationHeadSha256 =
                    scope.currentConversationHeadSha256,
                planRef =
                    planReceipt.planRef,
                planSha256 =
                    planReceipt.planSha256,
                sourceClass = SourceClass,
                scope = ScopeWholeThread,
                retiredAt = retiredAt.toString(),
                contentAvailable = false,
                lifecycleState = LifecycleState,
            )
        return Marker(
            schemaVersion = core.schemaVersion,
            truthClass = core.truthClass,
            retirementRef = core.retirementRef,
            homeRef = core.homeRef,
            deviceRef = core.deviceRef,
            companionLineageRef =
                core.companionLineageRef,
            threadRef = core.threadRef,
            channelRef = core.channelRef,
            sourceConversationHeadSha256 =
                core.sourceConversationHeadSha256,
            planRef = core.planRef,
            planSha256 = core.planSha256,
            sourceClass = core.sourceClass,
            scope = core.scope,
            retiredAt = core.retiredAt,
            contentAvailable = core.contentAvailable,
            lifecycleState = core.lifecycleState,
            retirementSha256 =
                sha256(
                    VexContractJson.canonicalEncode(
                        core,
                    ),
                ),
        )
            .also(
                ::validateMarker,
            )
    }

    fun readCurrent(
        productHome: Path,
        threadRef: String,
    ): Marker? {
        requirePortableRef(
            threadRef,
            "threadRef",
        )
        val (
            home,
            current,
        ) =
            currentHome(
                productHome,
            )
        val marker =
            VexDurableContractFile.read<Marker>(
                ownedRoot = home,
                path =
                    markerPath(
                        home = home,
                        lineageRef =
                            current.manifest.currentCompanionLineageRef,
                        threadRef = threadRef,
                    ),
            )
                ?: return null
        validateMarker(
            marker,
        )
        requireCurrentHomeIdentity(
            current = current,
            homeRef = marker.homeRef,
            deviceRef = marker.deviceRef,
            lineageRef =
                marker.companionLineageRef,
        )
        require(
            marker.threadRef ==
                threadRef
        ) {
            "Conversation retirement frontier thread differs from its lifecycle coordinate"
        }
        return marker
    }

    fun readPlanReceipt(
        productHome: Path,
        marker: Marker,
    ): PlanReceipt? {
        validateMarker(
            marker,
        )
        val receipt =
            readPreparedPlanReceipt(
                productHome = productHome,
                threadRef =
                    marker.threadRef,
            )
                ?: return null
        require(
            receipt.planRef ==
                marker.planRef &&
                receipt.planSha256 ==
                    marker.planSha256 &&
                receipt.homeRef ==
                    marker.homeRef &&
                receipt.deviceRef ==
                    marker.deviceRef &&
                receipt.companionLineageRef ==
                    marker.companionLineageRef &&
                receipt.threadRef ==
                    marker.threadRef &&
                receipt.channelRef ==
                    marker.channelRef &&
                receipt.currentConversationHeadSha256 ==
                    marker.sourceConversationHeadSha256
        ) {
            "Conversation retirement frontier and prepared plan receipt disagree"
        }
        return receipt
    }

    fun publish(
        productHome: Path,
        marker: Marker,
    ): Marker {
        validateMarker(
            marker,
        )
        val (
            home,
            current,
        ) =
            currentHome(
                productHome,
            )
        requireCurrentHomeIdentity(
            current = current,
            homeRef = marker.homeRef,
            deviceRef = marker.deviceRef,
            lineageRef =
                marker.companionLineageRef,
        )
        requireNotNull(
            readPlanReceipt(
                productHome = home,
                marker = marker,
            ),
        ) {
            "Conversation retirement frontier requires one exact prepared plan receipt"
        }

        val existing =
            readCurrent(
                productHome = home,
                threadRef = marker.threadRef,
            )
        if (
            existing !=
            null
        ) {
            require(
                existing ==
                    marker
            ) {
                "Conversation retirement frontier already contains different lifecycle truth"
            }
            return existing
        }

        VexDurableContractFile.write(
            ownedRoot = home,
            path =
                markerPath(
                    home = home,
                    lineageRef =
                        marker.companionLineageRef,
                    threadRef =
                        marker.threadRef,
                ),
            value = marker,
        )

        return requireNotNull(
            readCurrent(
                productHome = home,
                threadRef = marker.threadRef,
            ),
        ) {
            "Conversation retirement frontier did not re-observe"
        }
            .also {
                require(
                    it ==
                        marker
                ) {
                    "Conversation retirement frontier readback differs from the published marker"
                }
            }
    }

    private fun validatePlanReceipt(
        receipt: PlanReceipt,
    ) {
        require(
            receipt.schemaVersion ==
                PlanSchema &&
                receipt.truthClass ==
                    PlanTruthClass &&
                !receipt.selected &&
                receipt.writerState ==
                    "IDLE" &&
                receipt.runtimeTurnAdmissionRequired &&
                !receipt.destructiveRealizationAdmitted &&
                !receipt.effectsPerformed &&
                receipt.locatorInvalidation.required
        ) {
            "Conversation retirement plan receipt identity is invalid"
        }
        listOf(
            receipt.homeRef,
            receipt.deviceRef,
            receipt.companionLineageRef,
            receipt.threadRef,
            receipt.channelRef,
            receipt.addressSource,
            receipt.acceptedSemantic.state,
            receipt.acceptedSemantic.projectionRef,
        )
            .forEachIndexed {
                index,
                value,
                ->
                requirePortableRef(
                    value,
                    "planRefField[$index]",
                )
            }
        listOfNotNull(
            receipt.currentConversationHeadSha256,
            receipt.priorConversationHeadSha256,
            receipt.memoryFrontier.conversationHeadSha256,
            receipt.memoryFrontier.priorConversationHeadSha256,
            receipt.memoryFrontier.scoreHeadSha256,
            receipt.memoryFrontier.scoreSourceConversationHeadSha256,
            receipt.memoryFrontier.semanticAuthorityHeadSha256,
            receipt.memoryFrontier.dailyDreamHeadSha256,
            receipt.memoryFrontier.dailySourceConversationHeadSha256,
            receipt.memoryFrontier.dailySourceScoreHeadSha256,
            receipt.memoryFrontier.dailySourceSemanticAuthorityHeadSha256,
            receipt.acceptedSemantic.scoreHeadSha256,
            receipt.acceptedSemantic.semanticAuthorityHeadSha256,
            receipt.locatorInvalidation.sourceConversationHeadSha256,
        )
            .forEach {
                requireSha256(
                    it,
                    "planShaField",
                )
            }
        receipt.addressFormedAt
            ?.let(
                Instant::parse,
            )
        receipt.historicalReach.changedAt
            ?.let(
                Instant::parse,
            )
        require(
            receipt.addressDirectoryCount >=
                1 &&
                receipt.acceptedSemantic.crossThreadObservationMustReobserve
        ) {
            "Conversation retirement plan receipt currentness envelope is invalid"
        }
        receipt.requestResources.forEach {
            resource ->
            listOf(
                resource.requestEventRef,
                resource.requestResourceRef,
                resource.artifactRef,
                resource.projectionRef,
            )
                .forEach {
                    requirePortableRef(
                        it,
                        "requestResourceRef",
                    )
                }
            requireSha256(
                resource.requestEventHash,
                "requestEventHash",
            )
            resource.visualInterpretationRefOrNull
                ?.let {
                    requirePortableRef(
                        it,
                        "visualInterpretationRef",
                    )
                }
            resource.visualInterpretationSha256OrNull
                ?.let {
                    requireSha256(
                        it,
                        "visualInterpretationSha256",
                    )
                }
            (
                resource.survivingArtifactRequestEventHashes +
                    resource.survivingProjectionRequestEventHashes
            )
                .forEach {
                    requireSha256(
                        it,
                        "survivingRequestEventHash",
                    )
                }
        }

        val core =
            PlanCore(
                schemaVersion = receipt.schemaVersion,
                truthClass = receipt.truthClass,
                homeRef = receipt.homeRef,
                deviceRef = receipt.deviceRef,
                companionLineageRef =
                    receipt.companionLineageRef,
                threadRef = receipt.threadRef,
                channelRef = receipt.channelRef,
                addressSource = receipt.addressSource,
                addressFormedAt = receipt.addressFormedAt,
                currentConversationHeadSha256 =
                    receipt.currentConversationHeadSha256,
                priorConversationHeadSha256 =
                    receipt.priorConversationHeadSha256,
                conversationSequence =
                    receipt.conversationSequence,
                selected = receipt.selected,
                canonicalSources =
                    receipt.canonicalSources,
                writerState = receipt.writerState,
                historicalReach =
                    receipt.historicalReach,
                workingContinuityOrNull =
                    receipt.workingContinuityOrNull,
                workingCycleOrNull =
                    receipt.workingCycleOrNull,
                workingFocusOrNull =
                    receipt.workingFocusOrNull,
                memoryFrontier =
                    receipt.memoryFrontier,
                acceptedSemantic =
                    receipt.acceptedSemantic,
                requestResources =
                    receipt.requestResources,
                locatorInvalidation =
                    receipt.locatorInvalidation,
                addressDirectoryCount =
                    receipt.addressDirectoryCount,
                runtimeTurnAdmissionRequired =
                    receipt.runtimeTurnAdmissionRequired,
                destructiveRealizationAdmitted =
                    receipt.destructiveRealizationAdmitted,
                effectsPerformed =
                    receipt.effectsPerformed,
            )
        val expectedSha =
            sha256(
                VexContractJson.canonicalEncode(
                    core,
                ),
            )
        require(
            receipt.planSha256 ==
                expectedSha &&
                receipt.planRef ==
                    "retirement-plan." +
                    expectedSha.take(
                        32,
                    )
        ) {
            "Conversation retirement plan receipt fingerprint is invalid"
        }
    }

    private fun validateMarker(
        marker: Marker,
    ) {
        require(
            marker.schemaVersion ==
                Schema &&
                marker.truthClass ==
                    TruthClass &&
                marker.sourceClass ==
                    SourceClass &&
                marker.scope ==
                    ScopeWholeThread &&
                marker.lifecycleState ==
                    LifecycleState &&
                !marker.contentAvailable
        ) {
            "Conversation retirement frontier identity is invalid"
        }
        listOf(
            marker.retirementRef,
            marker.homeRef,
            marker.deviceRef,
            marker.companionLineageRef,
            marker.threadRef,
            marker.channelRef,
            marker.planRef,
        )
            .forEachIndexed {
                index,
                value,
                ->
                requirePortableRef(
                    value,
                    "markerRef[$index]",
                )
            }
        marker.sourceConversationHeadSha256
            ?.let {
                requireSha256(
                    it,
                    "sourceConversationHeadSha256",
                )
            }
        requireSha256(
            marker.planSha256,
            "planSha256",
        )
        Instant.parse(
            marker.retiredAt,
        )

        val core =
            Core(
                schemaVersion = marker.schemaVersion,
                truthClass = marker.truthClass,
                retirementRef = marker.retirementRef,
                homeRef = marker.homeRef,
                deviceRef = marker.deviceRef,
                companionLineageRef =
                    marker.companionLineageRef,
                threadRef = marker.threadRef,
                channelRef = marker.channelRef,
                sourceConversationHeadSha256 =
                    marker.sourceConversationHeadSha256,
                planRef = marker.planRef,
                planSha256 = marker.planSha256,
                sourceClass = marker.sourceClass,
                scope = marker.scope,
                retiredAt = marker.retiredAt,
                contentAvailable = marker.contentAvailable,
                lifecycleState = marker.lifecycleState,
            )
        require(
            marker.retirementSha256 ==
                sha256(
                    VexContractJson.canonicalEncode(
                        core,
                    ),
                )
        ) {
            "Conversation retirement frontier fingerprint is invalid"
        }
    }

    private fun planPath(
        home: Path,
        lineageRef: String,
        threadRef: String,
    ): Path =
        lifecycleRoot(
            home = home,
            lineageRef = lineageRef,
            threadRef = threadRef,
        )
            .resolve(
                "plan.json",
            )

    private fun markerPath(
        home: Path,
        lineageRef: String,
        threadRef: String,
    ): Path =
        lifecycleRoot(
            home = home,
            lineageRef = lineageRef,
            threadRef = threadRef,
        )
            .resolve(
                "frontier.json",
            )

    private fun lifecycleRoot(
        home: Path,
        lineageRef: String,
        threadRef: String,
    ): Path =
        VexOwnedPath.resolveInside(
            home,
            "lifecycle/conversation-retirements/" +
                lineageRef +
                "/" +
                threadRef,
        )

    private fun currentHome(
        productHome: Path,
    ): Pair<Path, VexLifeProdHomeFiles.Result> {
        val home =
            VexOwnedPath.requireRoot(
                productHome,
                "canonical VexLife Home",
            )
        val current =
            requireNotNull(
                VexLifeProdHomeFiles.observeExisting(
                    home,
                ),
            ) {
                "Conversation retirement lifecycle requires one current canonical VexLife Home"
            }
        return home to
            current
    }

    private fun requireCurrentHomeIdentity(
        current: VexLifeProdHomeFiles.Result,
        homeRef: String,
        deviceRef: String,
        lineageRef: String,
    ) {
        require(
            homeRef ==
                current.manifest.homeRef &&
                deviceRef ==
                    current.manifest.currentDeviceRef &&
                lineageRef ==
                    current.manifest.currentCompanionLineageRef
        ) {
            "Conversation retirement lifecycle target differs from the current Home/lineage"
        }
    }

    private fun requirePortableRef(
        value: String,
        label: String,
    ) {
        require(
            value.matches(
                Regex(
                    "[A-Za-z0-9][A-Za-z0-9._:/-]{0,240}",
                ),
            ),
        ) {
            "$label must be one portable stable ref"
        }
    }

    private fun requireSha256(
        value: String,
        label: String,
    ) {
        require(
            value.matches(
                Regex(
                    "[0-9a-f]{64}",
                ),
            ),
        ) {
            "$label must be one SHA-256"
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
