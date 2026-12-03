package vexlife.conversation

import java.nio.file.Path
import kotlinx.serialization.Serializable
import vexlife.artifact.VexLifeLocalArtifact
import vexlife.artifact.VexLifeLocalArtifactStore
import vexlife.continuity.VexLifeWorkingContinuityOwner
import vexlife.continuity.VexLifeWorkingFocusOwner
import vexlife.memory.VexLifeCurrentAcceptedSemanticProjection
import vexlife.memory.VexLifeCurrentMemoryReader

/**
 * Read-only composition of the current owner relationships implicated by retiring one whole direct
 * Conversation.
 *
 * This is deliberately not a destruction engine. It copies no private path formulas from the
 * participating owners and retains no Conversation body, Memory summary, attachment display name,
 * Working Focus prose or provider/runtime content. It projects only exact identities, fingerprints
 * and relationship refs needed to explain the retirement closure.
 *
 * A formed plan never authorizes destructive realization. Runtime active-turn admission, fresh
 * currentness revalidation and each rightful owner's retirement effect remain later questions.
 */
internal object VexLifeConversationRetirementPlan {
    const val AddressDirectoryPlanningLimit =
        1000

    @Serializable
    data class WriterCustody(
        val state: String,
        val ownerState: String?,
        val instanceRef: String?,
        val leaseSha256: String?,
        val recoveryRequired: Boolean,
    )

    @Serializable
    data class HistoricalReach(
        val allowed: Boolean,
        val explicit: Boolean,
        val changedAt: String?,
    )

    @Serializable
    data class WorkingContinuity(
        val checkpointRef: String,
        val checkpointFingerprint: String,
        val commitReceiptRef: String,
        val commitReceiptFingerprint: String,
        val headRef: String,
        val headFingerprint: String,
    )

    @Serializable
    data class WorkingCycle(
        val cycleCheckpointRef: String,
        val cycleFingerprint: String,
        val requestEventRef: String,
        val requestEventSha256: String,
        val workingFocusRefOrNull: String?,
        val workingFocusStateRefOrNull: String?,
        val workingFocusRevisionRefOrNull: String?,
        val externalEffectsExecuted: Boolean,
        val externalEffectMayHaveExecuted: Boolean,
    )

    @Serializable
    data class WorkingFocus(
        val state: String,
        val stateRef: String,
        val stateFingerprint: String,
        val revisionRefOrNull: String?,
        val revisionFingerprintOrNull: String?,
        val headFingerprint: String,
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
    ) {
        val originalArtifactShared: Boolean
            get() =
                survivingArtifactRequestEventHashes.isNotEmpty()

        val projectionShared: Boolean
            get() =
                survivingProjectionRequestEventHashes.isNotEmpty()
    }

    @Serializable
    data class LocatorInvalidation(
        val threadRef: String,
        val sourceConversationHeadSha256: String?,
        val required: Boolean = true,
    )

    @Serializable
    data class Plan(
        val scope: VexLifeConversationRetirementScope.Current,
        val writerCustody: WriterCustody,
        val historicalReach: HistoricalReach,
        val workingContinuityOrNull: WorkingContinuity?,
        val workingCycleOrNull: WorkingCycle?,
        val workingFocusOrNull: WorkingFocus?,
        val memoryFrontier: MemoryFrontier,
        val acceptedSemantic: AcceptedSemantic,
        val turnRefs: List<String>,
        val requestResources: List<RequestResource>,
        val locatorInvalidation: LocatorInvalidation,
        val addressDirectoryCount: Int,
        val runtimeTurnAdmissionRequired: Boolean = true,
        val destructiveRealizationAdmitted: Boolean = false,
        val effectsPerformed: Boolean = false,
    ) {
        init {
            require(
                !destructiveRealizationAdmitted &&
                    !effectsPerformed
            ) {
                "read-only Conversation retirement plan cannot admit or perform destructive effects"
            }
        }
    }

    private data class Frontier(
        val scope: VexLifeConversationRetirementScope.Current,
        val writerCustody: WriterCustody,
        val historicalReach: HistoricalReach,
        val workingContinuityOrNull: WorkingContinuity?,
        val workingCycleOrNull: WorkingCycle?,
        val workingFocusOrNull: WorkingFocus?,
        val memoryFrontier: MemoryFrontier,
        val acceptedSemantic: AcceptedSemantic,
    )

    private data class RequestBindingObservation(
        val threadRef: String,
        val requestEventRef: String,
        val requestEventHash: String,
        val binding: VexLifeLocalArtifact.RequestBinding,
    )

    fun form(
        productHome: Path,
        address: VexLifeConversationRetirementFamily.Address,
    ): Plan {
        val addressesBefore =
            DirectConversationAddressDirectory.list(
                productHome = productHome,
                limit = AddressDirectoryPlanningLimit,
            )
        require(
            addressesBefore.size <
                AddressDirectoryPlanningLimit
        ) {
            "Conversation retirement planning cannot prove an exhaustive address directory at the configured bound"
        }

        val before =
            observeFrontier(
                productHome = productHome,
                address = address,
            )
        val turnRefsBefore =
            turnRefs(
                productHome = productHome,
                address = address,
            )
        val requestResourcesBefore =
            requestResources(
                productHome = productHome,
                retiringThreadRef = address.threadRef,
                addresses = addressesBefore,
            )
        val after =
            observeFrontier(
                productHome = productHome,
                address = address,
            )
        val addressesAfter =
            DirectConversationAddressDirectory.list(
                productHome = productHome,
                limit = AddressDirectoryPlanningLimit,
            )
        val turnRefsAfter =
            turnRefs(
                productHome = productHome,
                address = address,
            )
        val requestResourcesAfter =
            requestResources(
                productHome = productHome,
                retiringThreadRef = address.threadRef,
                addresses = addressesAfter,
            )

        require(
            addressesAfter ==
                addressesBefore
        ) {
            "Conversation address directory changed during retirement plan formation"
        }
        require(
            after ==
                before
        ) {
            "Conversation retirement owner frontier changed during plan formation"
        }
        require(
            turnRefsAfter ==
                turnRefsBefore
        ) {
            "Conversation turn identities changed during retirement plan formation"
        }
        require(
            requestResourcesAfter ==
                requestResourcesBefore
        ) {
            "Conversation request-resource sharing changed during retirement plan formation"
        }

        return Plan(
            scope = after.scope,
            writerCustody = after.writerCustody,
            historicalReach = after.historicalReach,
            workingContinuityOrNull =
                after.workingContinuityOrNull,
            workingCycleOrNull =
                after.workingCycleOrNull,
            workingFocusOrNull =
                after.workingFocusOrNull,
            memoryFrontier =
                after.memoryFrontier,
            acceptedSemantic =
                after.acceptedSemantic,
            turnRefs =
                turnRefsAfter,
            requestResources =
                requestResourcesAfter,
            locatorInvalidation =
                LocatorInvalidation(
                    threadRef = address.threadRef,
                    sourceConversationHeadSha256 =
                        after.scope.currentConversationHeadSha256,
                ),
            addressDirectoryCount =
                addressesAfter.size,
        )
    }

    private fun observeFrontier(
        productHome: Path,
        address: VexLifeConversationRetirementFamily.Address,
    ): Frontier {
        val scope =
            VexLifeConversationRetirementScope.observe(
                productHome = productHome,
                address = address,
            )
        val store =
            DirectConversationStore(
                productHome = productHome,
                threadRef = address.threadRef,
                channelRef = address.channelRef,
            )
        val writer =
            store.threadWriterCurrentness()
        val historical =
            VexLifeConversationHistoricalReachStore(
                productHome,
            )
                .read(
                    address.threadRef,
                )
        val lineageRef =
            scope.homeIdentity.companionLineageRef
        val workingOwner =
            VexLifeWorkingContinuityOwner(
                productHome,
            )
        val working =
            workingOwner.readCurrent(
                lineageRef = lineageRef,
                threadRef = address.threadRef,
            )
        val cycle =
            workingOwner.readCurrentCycle(
                lineageRef = lineageRef,
                threadRef = address.threadRef,
            )
        val focus =
            VexLifeWorkingFocusOwner(
                productHome,
            )
                .readCurrent(
                    lineageRef = lineageRef,
                    threadRef = address.threadRef,
                )
        val semantic =
            VexLifeCurrentAcceptedSemanticProjection.read(
                productHome = productHome,
                threadRef = address.threadRef,
            )
        val memory =
            VexLifeCurrentMemoryReader.readCurrentMemoryHotPathFrontier(
                productHome = productHome,
                threadRef = address.threadRef,
            )

        require(
            memory.homeRef ==
                scope.homeIdentity.homeRef &&
                memory.deviceRef ==
                    scope.homeIdentity.deviceRef &&
                memory.companionLineageRef ==
                    scope.homeIdentity.companionLineageRef &&
                memory.threadRef ==
                    address.threadRef
        ) {
            "Conversation retirement Memory frontier belongs to another Home/lineage/thread"
        }
        require(
            memory.conversationHeadSha256 ==
                scope.currentConversationHeadSha256 &&
                memory.priorConversationHeadSha256 ==
                    scope.priorConversationHeadSha256 &&
                memory.conversationSequence ==
                    scope.conversationSequence
        ) {
            "Conversation retirement Memory frontier differs from the exact Conversation scope"
        }
        require(
            memory.scoreHeadSha256 ==
                semantic.scoreHeadSha256 &&
                memory.semanticAuthorityHeadSha256 ==
                    semantic.semanticAuthorityHeadSha256
        ) {
            "Conversation retirement Memory frontier differs from current accepted semantic authority"
        }

        return Frontier(
            scope = scope,
            writerCustody =
                WriterCustody(
                    state = writer.state,
                    ownerState = writer.ownerState,
                    instanceRef = writer.instanceRef,
                    leaseSha256 = writer.leaseSha256,
                    recoveryRequired = writer.recoveryRequired,
                ),
            historicalReach =
                HistoricalReach(
                    allowed = historical.allowed,
                    explicit = historical.explicit,
                    changedAt = historical.changedAt,
                ),
            workingContinuityOrNull =
                working
                    ?.let {
                        current ->
                        WorkingContinuity(
                            checkpointRef =
                                current.checkpoint.checkpointRef,
                            checkpointFingerprint =
                                current.checkpoint.semanticFingerprint,
                            commitReceiptRef =
                                current.commitReceipt.commitReceiptRef,
                            commitReceiptFingerprint =
                                current.commitReceipt.semanticFingerprint,
                            headRef =
                                current.head.headRef,
                            headFingerprint =
                                current.head.semanticFingerprint,
                        )
                    },
            workingCycleOrNull =
                cycle
                    ?.let {
                        current ->
                        WorkingCycle(
                            cycleCheckpointRef =
                                current.cycleCheckpointRef,
                            cycleFingerprint =
                                current.semanticFingerprint,
                            requestEventRef =
                                current.requestEventRef,
                            requestEventSha256 =
                                current.requestEventSha256,
                            workingFocusRefOrNull =
                                current.workingFocusRefOrNull,
                            workingFocusStateRefOrNull =
                                current.workingFocusStateRefOrNull,
                            workingFocusRevisionRefOrNull =
                                current.workingFocusRevisionRefOrNull,
                            externalEffectsExecuted =
                                current.externalEffectsExecuted,
                            externalEffectMayHaveExecuted =
                                current.externalEffectMayHaveExecuted,
                        )
                    },
            workingFocusOrNull =
                focus
                    ?.let {
                        current ->
                        WorkingFocus(
                            state =
                                current.state.state.name,
                            stateRef =
                                current.stateRef,
                            stateFingerprint =
                                current.state.semanticFingerprint,
                            revisionRefOrNull =
                                current.revisionRefOrNull,
                            revisionFingerprintOrNull =
                                current.revisionOrNull
                                    ?.semanticFingerprint,
                            headFingerprint =
                                current.head.stateFingerprint,
                        )
                    },
            memoryFrontier =
                MemoryFrontier(
                    conversationHeadSha256 =
                        memory.conversationHeadSha256,
                    priorConversationHeadSha256 =
                        memory.priorConversationHeadSha256,
                    conversationSequence =
                        memory.conversationSequence,
                    scoreHeadSha256 =
                        memory.scoreHeadSha256,
                    scoreSourceConversationHeadSha256 =
                        memory.scoreSourceConversationHeadSha256,
                    semanticAuthorityHeadSha256 =
                        memory.semanticAuthorityHeadSha256,
                    dailyDreamHeadSha256 =
                        memory.dailyDreamHeadSha256,
                    dailySourceConversationHeadSha256 =
                        memory.dailySourceConversationHeadSha256,
                    dailySourceScoreHeadSha256 =
                        memory.dailySourceScoreHeadSha256,
                    dailySourceSemanticAuthorityHeadSha256 =
                        memory.dailySourceSemanticAuthorityHeadSha256,
                ),
            acceptedSemantic =
                AcceptedSemantic(
                    state = semantic.state,
                    projectionRef =
                        semantic.projectionRef,
                    projectionFingerprint =
                        semantic.semanticFingerprint,
                    scoreHeadSha256 =
                        semantic.scoreHeadSha256,
                    semanticAuthorityHeadSha256 =
                        semantic.semanticAuthorityHeadSha256,
                    statementRefs =
                        semantic.statements
                            .map {
                                it.statementRef
                            }
                            .distinct()
                            .sorted(),
                    semanticAcceptanceRefs =
                        semantic.statements
                            .map {
                                it.semanticAcceptanceRef
                            }
                            .distinct()
                            .sorted(),
                    sourceConversationHeadSha256s =
                        semantic.statements
                            .map {
                                it.sourceConversationHeadSha256
                            }
                            .distinct()
                            .sorted(),
                    crossThreadObservationMustReobserve =
                        true,
                ),
        )
    }

    private fun turnRefs(
        productHome: Path,
        address: VexLifeConversationRetirementFamily.Address,
    ): List<String> =
        DirectConversationStore(
            productHome = productHome,
            threadRef = address.threadRef,
            channelRef = address.channelRef,
        )
            .current()
            .canonicalEvents
            .map(
                DirectConversationStore.Event::turnRef,
            )
            .distinct()
            .sorted()

    private fun requestResources(
        productHome: Path,
        retiringThreadRef: String,
        addresses: List<DirectConversationAddressDirectory.Binding>,
    ): List<RequestResource> {
        val artifactStore =
            VexLifeLocalArtifactStore(
                productHome,
            )
        val observations =
            addresses.flatMap {
                address ->
                DirectConversationStore(
                    productHome = productHome,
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
                    .mapNotNull {
                        event ->
                        artifactStore
                            .historicalBindingFor(
                                event.eventHash,
                            )
                            ?.let {
                                binding ->
                                require(
                                    binding.requestEventRef ==
                                        event.eventRef &&
                                        binding.requestEventHash ==
                                            event.eventHash
                                ) {
                                    "request resource binding differs from canonical Conversation REQUEST identity"
                                }
                                RequestBindingObservation(
                                    threadRef =
                                        address.threadRef,
                                    requestEventRef =
                                        event.eventRef,
                                    requestEventHash =
                                        event.eventHash,
                                    binding =
                                        binding,
                                )
                            }
                    }
                    .toList()
            }

        val surviving =
            observations.filter {
                it.threadRef !=
                    retiringThreadRef
            }

        return observations
            .filter {
                it.threadRef ==
                    retiringThreadRef
            }
            .flatMap {
                target ->
                target.binding.attachments.mapIndexed {
                    index,
                    attachment,
                    ->
                    val survivingArtifact =
                        surviving
                            .filter {
                                observation ->
                                observation.binding.attachments.any {
                                    it.artifactRef ==
                                        attachment.artifactRef
                                }
                            }
                            .map(
                                RequestBindingObservation::requestEventHash,
                            )
                            .distinct()
                            .sorted()
                    val survivingProjection =
                        surviving
                            .filter {
                                observation ->
                                observation.binding.attachments.any {
                                    it.artifactRef ==
                                        attachment.artifactRef &&
                                        it.projectionRef ==
                                            attachment.projectionRef
                                }
                            }
                            .map(
                                RequestBindingObservation::requestEventHash,
                            )
                            .distinct()
                            .sorted()

                    val visualInterpretation =
                        artifactStore.historicalVisualInterpretationFor(
                            requestEventHash =
                                target.requestEventHash,
                            projectionRef =
                                attachment.projectionRef,
                        )

                    RequestResource(
                        requestEventRef =
                            target.requestEventRef,
                        requestEventHash =
                            target.requestEventHash,
                        requestResourceRef =
                            VexLifeLocalArtifact.requestResourceRef(
                                requestEventHash =
                                    target.requestEventHash,
                                ordinal =
                                    index +
                                        1,
                            ),
                        artifactRef =
                            attachment.artifactRef,
                        projectionRef =
                            attachment.projectionRef,
                        visualInterpretationRefOrNull =
                            visualInterpretation
                                ?.interpretationRef,
                        visualInterpretationSha256OrNull =
                            visualInterpretation
                                ?.interpretationSha256,
                        survivingArtifactRequestEventHashes =
                            survivingArtifact,
                        survivingProjectionRequestEventHashes =
                            survivingProjection,
                    )
                }
            }
            .sortedWith(
                compareBy<RequestResource>(
                    RequestResource::requestEventHash,
                    RequestResource::requestResourceRef,
                ),
            )
    }
}

// [VXG RealForever]
